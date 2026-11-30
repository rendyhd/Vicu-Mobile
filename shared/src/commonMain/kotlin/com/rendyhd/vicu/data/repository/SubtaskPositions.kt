package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.data.local.dao.PendingActionDao
import com.rendyhd.vicu.data.remote.api.TaskPositionDto
import com.rendyhd.vicu.data.remote.api.VikunjaApiService
import com.rendyhd.vicu.data.sync.TaskRefresher
import com.rendyhd.vicu.domain.model.User
import com.rendyhd.vicu.util.Logger
import com.rendyhd.vicu.util.SubtaskOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What one read of a subtask list's order view found (docs/cross-app-semantics-v1.md section 19.1). */
data class SubtaskPositionsRead(
    /** The parent project's order view, or null when it has none: then nothing can be moved. */
    val viewId: Long?,
    /** The position the order view gives each subtask it listed. */
    val positions: Map<Long, Double> = emptyMap(),
    /** Who made each subtask it listed (`created_by`, section 9.3). */
    val creators: Map<Long, User> = emptyMap(),
)

/**
 * The server side of a subtask list (section 19): its positions in the order view, the moves, and
 * reading the open task again (19.5). Online only, as a manual reorder of a list is.
 */
interface SubtaskPositions {
    /** The positions of [subtaskIds] in [projectId]'s order view; null when the server could not be asked. */
    suspend fun read(projectId: Long, subtaskIds: List<Long>): SubtaskPositionsRead?

    /** Sends [writes] one after the other with [viewId], stopping at the first refused; false when one was. */
    suspend fun write(viewId: Long, writes: List<SubtaskOrder.SubtaskWrite>): Boolean

    /** Reads task [taskId] (with its subtasks) from the server into the cache; false when it could not be read. */
    suspend fun refreshTask(taskId: Long): Boolean

    /** Whether changes for any of [taskIds] wait in the offline queue. */
    suspend fun hasWaitingChanges(taskIds: Collection<Long>): Boolean
}

class ApiSubtaskPositions(
    private val api: VikunjaApiService,
    private val refresher: TaskRefresher,
    private val pendingActionDao: PendingActionDao,
) : SubtaskPositions {
    private val mutex = Mutex()

    /** The order view of each project asked about, for the process; forgotten when a read fails. */
    private val orderViews = mutableMapOf<Long, Long?>()

    override suspend fun read(projectId: Long, subtaskIds: List<Long>): SubtaskPositionsRead? {
        if (projectId <= 0L) return null
        return try {
            val viewId = orderViewOf(projectId) ?: return SubtaskPositionsRead(viewId = null)
            val ids = subtaskIds.filter { it > 0L }.distinct()
            if (ids.isEmpty()) return SubtaskPositionsRead(viewId)
            val listed = api.getAllViewTasks(
                projectId,
                viewId,
                mapOf("filter" to "id in ${ids.joinToString(", ")}"), // i18n-ignore: Vikunja filter syntax
                expandSubtasks = false,
            )
            SubtaskPositionsRead(
                viewId = viewId,
                positions = listed.associate { it.id to it.position },
                creators = listed.mapNotNull { dto -> dto.createdBy?.let { dto.id to User(it.id, it.username, it.name) } }.toMap(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            mutex.withLock { orderViews.remove(projectId) }
            Logger.w(TAG, "Could not read the subtask order in project $projectId: ${e.message}")
            null
        }
    }

    override suspend fun write(viewId: Long, writes: List<SubtaskOrder.SubtaskWrite>): Boolean {
        for (write in writes) {
            if (write.id <= 0L) continue
            try {
                api.updateTaskPosition(write.id, TaskPositionDto(position = write.position, projectViewId = viewId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(TAG, "Could not set the position of subtask ${write.id}: ${e.message}")
                // The view may be gone, or belong to another account by now: asked again next time.
                mutex.withLock { orderViews.clear() }
                return false
            }
        }
        return true
    }

    override suspend fun refreshTask(taskId: Long): Boolean = taskId > 0L && refresher.refreshTasks(listOf(taskId))

    override suspend fun hasWaitingChanges(taskIds: Collection<Long>): Boolean =
        taskIds.any { pendingActionDao.hasWaitingForTask(it) }

    private suspend fun orderViewOf(projectId: Long): Long? {
        mutex.withLock { if (projectId in orderViews) return orderViews[projectId] }
        val views = api.getProjectViews(projectId)
            .map { SubtaskOrder.OrderViewCandidate(it.id, it.viewKind, it.position) }
        val id = SubtaskOrder.orderViewOf(views)
        mutex.withLock { orderViews[projectId] = id }
        return id
    }

    private companion object {
        const val TAG = "SubtaskPositions"
    }
}
