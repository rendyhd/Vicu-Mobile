package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.data.remote.api.VikunjaApiService
import com.rendyhd.vicu.util.Logger
import com.rendyhd.vicu.util.RelationKind
import com.rendyhd.vicu.util.SubtaskOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * New subtasks (docs/cross-app-semantics-v1.md section 19.1): Vikunja gives a new task half of the
 * lowest position in each view, which would put every new subtask first. Whatever makes a subtask
 * (the add field, a template, a brain dump, a copy's subtasks) hands it here once it has its server
 * id, and it is moved to the end of its parent's list as Move to bottom does; a Duplicate goes just
 * after its original instead (19.4). Moves run one at a time in the order they were asked for, so
 * several subtasks made in one go keep that order. Best effort: a failure is logged and the subtask
 * stays where the server put it.
 */
class SubtaskPlacer(
    private val api: VikunjaApiService,
    private val positions: SubtaskPositions,
    /** The list's synced settings (its version 1 order); resolved when first needed. */
    private val orderPreferences: () -> SubtaskOrderPreferences?,
    private val scope: CoroutineScope,
) {
    private data class Request(val parentId: Long, val childId: Long, val afterId: Long?)

    private val requests = Channel<Request>(Channel.UNLIMITED)
    private val _placed = MutableSharedFlow<Long>(extraBufferCapacity = 16)

    /** The parent of each list a subtask was just placed in: an open editor reads its order again. */
    val placed: SharedFlow<Long> = _placed.asSharedFlow()

    init {
        scope.launch {
            for (request in requests) {
                try {
                    place(request)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(TAG, "Could not place subtask ${request.childId} of ${request.parentId} (non-fatal): ${e.message}")
                }
                _placed.tryEmit(request.parentId)
            }
        }
    }

    /** Moves the new subtask [childId] to the end of [parentId]'s list, after any asked for before it. */
    fun placeAtEndInBackground(parentId: Long, childId: Long) {
        if (parentId > 0L && childId > 0L) requests.trySend(Request(parentId, childId, afterId = null))
    }

    /** Moves the copy [childId] to just after [afterId] in [parentId]'s list (Duplicate, 19.4). */
    fun placeAfterInBackground(parentId: Long, childId: Long, afterId: Long) {
        if (parentId > 0L && childId > 0L) requests.trySend(Request(parentId, childId, afterId))
    }

    private suspend fun place(request: Request) {
        // The server's list, so a subtask linked a moment ago (by a replay too) is in it.
        val parent = api.getTask(request.parentId)
        val subtasks = parent.relatedTasks?.get(RelationKind.SUBTASK).orEmpty()
        val sameProject = subtasks.filter { it.projectId == parent.projectId }
        val read = positions.read(parent.projectId, sameProject.map { it.id }) ?: return
        val viewId = read.viewId ?: return
        val prefs = orderPreferences()
        val legacy = prefs?.settingsOf(request.parentId)?.first()?.legacyOrder
        fun positionOf(id: Long, projectId: Long): Double? = if (projectId == parent.projectId) read.positions[id] else null
        val shown = SubtaskOrder.orderSubtasks(subtasks, { positionOf(it.id, it.projectId) }, legacy) { it.id }
            .map { SubtaskOrder.ShownSubtask(it.id, positionOf(it.id, it.projectId), elsewhere = it.projectId != parent.projectId) }
        if (shown.none { it.id == request.childId }) return
        val to = when (val after = request.afterId) {
            null -> shown.lastIndex
            else -> shown.filter { it.id != request.childId }.indexOfFirst { it.id == after } + 1
        }
        if (to <= 0 && request.afterId != null) return
        val plan = SubtaskOrder.planSubtaskMove(shown, request.childId, to, SubtaskOrder.hasLegacyOrder(legacy)) ?: return
        if (plan.writes.isEmpty()) return
        if (positions.write(viewId, plan.writes) && plan.clearLegacy) prefs?.clearLegacyOrder(request.parentId)
    }

    private companion object {
        const val TAG = "SubtaskPlacer"
    }
}
