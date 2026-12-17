package com.rendyhd.vicu.ui.screens.shared

import com.rendyhd.vicu.data.repository.TaskOrderPreferences
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskOrderSettings
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.util.GatheredOrder
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.SystemTimeSource
import com.rendyhd.vicu.util.TimeSource
import com.rendyhd.vicu.util.moveTaskInList
import com.rendyhd.vicu.util.neighbourForMove
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.minutes

/**
 * What the screens that gather tasks from projects share (Today, Upcoming, Anytime, a label,
 * Flagged, custom lists; contract 12.7): the orders of the projects, their positions read from the
 * server, and a drag that is stored as the project's own order.
 *
 * One for the app, so a project's positions are read once for all of them.
 */
class GatheredLists(
    private val tasks: TaskRepository,
    /** None in tests, where every project has the default order. */
    taskOrders: TaskOrderPreferences? = null,
    private val time: TimeSource = SystemTimeSource,
) {
    private companion object {
        /** How long positions are trusted before a list that shows them reads them again. */
        val MAX_AGE = 5.minutes

        /** Projects read in one go; what is left is read with the next change of the list. */
        const val MAX_READS = 40
    }

    internal val settings: Flow<TaskOrderSettings> = taskOrders?.settings ?: flowOf(TaskOrderSettings())

    /**
     * The rows of one screen, dragged by hand. [edit] offers each list of rows the screen keeps
     * apart to its argument and returns the state with the first one that was changed, or null when
     * none was.
     */
    fun <S> rows(
        scope: CoroutineScope,
        state: MutableStateFlow<S>,
        orderOf: (S) -> GatheredOrder,
        edit: S.(change: (List<Task>) -> List<Task>?) -> S?,
        onError: (NetworkResult.Error) -> Unit,
    ): GatheredRows<S> = GatheredRows(this, tasks, scope, state, orderOf, edit, onError)

    private val reading = Mutex()
    private val readAt = HashMap<Long, Long>()
    private val askedAt = HashMap<Long, Long>()

    /**
     * Reads the positions of the projects of [rows] that a position decides the order of: those not
     * read lately, and those with a task whose position nobody has stated yet (asked for once, then
     * as the rest). [again] reads them all. A task's position is only stated by its project's list
     * view, so another app's reorder shows here when that view is read.
     */
    internal suspend fun readPositions(rows: List<Task>, order: GatheredOrder, again: Boolean = false) {
        val projects = order.projectsByPosition(rows)
        if (projects.isEmpty()) return
        reading.withLock {
            val now = time.now().toEpochMilliseconds()
            fun lately(at: Long?) = at != null && now - at in 0 until MAX_AGE.inWholeMilliseconds
            val unknown = rows
                .filter { it.projectId in projects && it.id > 0L && it.position == 0.0 && !it.done && !lately(askedAt[it.id]) }
                .groupBy({ it.projectId }, { it.id })
            val wanted = projects
                .filter { again || it in unknown || !lately(readAt[it]) }
                .sortedWith(compareBy({ it !in unknown }, { readAt[it] ?: 0L }))
                .take(MAX_READS)
            for (projectId in wanted) {
                val result = tasks.refreshListPositions(projectId)
                // No connection: the next project would fail the same way.
                if (result is NetworkResult.Error && result.offline) return
                readAt[projectId] = now
                unknown[projectId]?.forEach { askedAt[it] = now }
            }
        }
    }
}

/** The rows of one screen of [GatheredLists]: sorted by their projects' orders and dragged by hand. */
class GatheredRows<S> internal constructor(
    private val lists: GatheredLists,
    private val tasks: TaskRepository,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<S>,
    private val orderOf: (S) -> GatheredOrder,
    private val edit: S.(change: (List<Task>) -> List<Task>?) -> S?,
    private val onError: (NetworkResult.Error) -> Unit,
) {
    private class Shown(val rows: List<Task>, val order: GatheredOrder)

    private val redraw = MutableStateFlow(0)
    private val shown = MutableStateFlow<Shown?>(null)

    /** The order of each project. Emits again when a drop was refused, to draw the rows where they were. */
    val settings: Flow<TaskOrderSettings> = combine(lists.settings, redraw) { settings, _ -> settings }

    init {
        // Conflated: of the changes that come in during a read only the last one counts.
        scope.launch { shown.filterNotNull().collect { lists.readPositions(it.rows, it.order) } }
    }

    /** The screen shows [rows], sorted by [order]: positions that have to be known are read. */
    fun shows(rows: List<Task>, order: GatheredOrder) {
        shown.value = Shown(rows, order)
    }

    /** A refresh by hand: another device may have reordered the projects shown. */
    suspend fun readAgain() {
        shown.value?.let { lists.readPositions(it.rows, it.order, again = true) }
    }

    /**
     * Live reorder while dragging: moves [fromId] into the slot of [toId], where the two can trade
     * places ([GatheredOrder.canTrade]). Returns true when a move was applied; the compare-and-set
     * ties the answer to the attempt that landed.
     */
    fun moved(fromId: Long, toId: Long): Boolean {
        while (true) {
            val current = state.value
            val order = orderOf(current)
            val next = current.edit { rows -> moveTaskInList(rows, fromId, toId, order::canTrade) } ?: return false
            if (state.compareAndSet(current, next)) return true
        }
    }

    /** The screen reader's "Move up" (-1) and "Move down" (1), stored as the drop of a drag is. */
    fun step(taskId: Long, offset: Int): Boolean {
        val current = state.value
        val toId = neighbourForMove(rowsWith(current, taskId), taskId, offset, orderOf(current)::canTrade) ?: return false
        if (!moved(taskId, toId)) return false
        dropped(taskId)
        return true
    }

    /**
     * The drag was released: the task gets its new place in its project's own list, on the server
     * too. When that is refused the rows go back to where they were and the reason is shown.
     */
    fun dropped(taskId: Long) {
        val current = state.value
        val order = orderOf(current)
        val rows = rowsWith(current, taskId)
        val task = rows.firstOrNull { it.id == taskId } ?: return
        val tradable = rows.filter { it.id == taskId || order.canTrade(task, it) }
        scope.launch {
            val result = tasks.dropInListView(task.projectId, tradable, taskId, order.dropOrder(task.projectId))
            if (result is NetworkResult.Error) {
                onError(result)
                redraw.value++
            }
        }
    }

    private fun rowsWith(current: S, taskId: Long): List<Task> {
        var found = emptyList<Task>()
        current.edit { rows ->
            if (rows.any { it.id == taskId }) found = rows
            null
        }
        return found
    }
}
