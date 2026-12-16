package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskOrder

/** Vikunja position spacing used when appending to the end of a list view. */
const val POSITION_STEP = 65_536.0

/**
 * Whether [a] and [b] can trade places by hand in a list sorted by [order] (contract 12.4): any two
 * in the manual order; in the default order two with the same due date, or two without one, since
 * only the position tells those apart; in the other orders none (the sort decides every place).
 * The rows a task can trade places with are next to each other in the sorted list.
 */
fun canTradePlaces(a: Task, b: Task, order: TaskOrder = TaskOrder.DEFAULT): Boolean = when (order) {
    TaskOrder.DUE_DATE_FIRST -> haveSameDue(a, b)
    TaskOrder.MANUAL -> true
    else -> false
}

/**
 * Move [fromId] to the slot currently occupied by [toId]. Returns null (move vetoed)
 * when either id is missing or the two cannot trade places in [order] ([canTradePlaces]): the sort
 * would put the row straight back.
 */
fun moveTaskInList(
    tasks: List<Task>,
    fromId: Long,
    toId: Long,
    order: TaskOrder = TaskOrder.DEFAULT,
): List<Task>? {
    val fromIdx = tasks.indexOfFirst { it.id == fromId }
    val toIdx = tasks.indexOfFirst { it.id == toId }
    if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return null
    if (!canTradePlaces(tasks[fromIdx], tasks[toIdx], order)) return null
    return tasks.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
}

/**
 * The task whose slot [taskId] takes when it is moved [offset] places (-1 up, 1 down) in [tasks],
 * the list as displayed; the one-step move a screen reader makes in place of a drag. Null when
 * there is no such slot or the move is vetoed (see [moveTaskInList]: in the default order nothing
 * moves past a task with another due date).
 */
fun neighbourForMove(
    tasks: List<Task>,
    taskId: Long,
    offset: Int,
    order: TaskOrder = TaskOrder.DEFAULT,
): Long? {
    val index = tasks.indexOfFirst { it.id == taskId }
    if (index < 0) return null
    val target = tasks.getOrNull(index + offset) ?: return null
    return target.id.takeIf { moveTaskInList(tasks, taskId, target.id, order) != null }
}

/** Which one-step moves a task can make. */
data class MoveOptions(val up: Boolean, val down: Boolean) {
    /** Whether there is a place to drag the task to: the rows it trades places with are next to it. */
    val any: Boolean get() = up || down
}

/**
 * The one-step moves each task of [tasks] (as displayed) can make, by id, in one pass: the same
 * answer [neighbourForMove] gives task by task.
 */
fun moveOptions(tasks: List<Task>, order: TaskOrder = TaskOrder.DEFAULT): Map<Long, MoveOptions> {
    val options = HashMap<Long, MoveOptions>(tasks.size * 2)
    tasks.forEachIndexed { index, task ->
        options[task.id] = MoveOptions(
            up = index > 0 && canTradePlaces(task, tasks[index - 1], order),
            down = index < tasks.lastIndex && canTradePlaces(task, tasks[index + 1], order),
        )
    }
    return options
}

/** [ids] with [id] moved [offset] places, or null when it is not listed or would leave the list. */
fun <T> moveIdBy(ids: List<T>, id: T, offset: Int): List<T>? {
    val index = ids.indexOf(id)
    val target = index + offset
    if (index < 0 || target < 0 || target > ids.lastIndex || offset == 0) return null
    return ids.toMutableList().apply { add(target, removeAt(index)) }
}

/**
 * [tasks] with the positions a list view just [listed], for planning a drop. A task the server did
 * not list (completed, or moved away by another device) has no place in that list and is left out,
 * so no position is worked out from it. A task that only exists on this device stays, with the
 * position it has here: it is never sent.
 */
fun withListedPositions(tasks: List<Task>, listed: Map<Long, Double>): List<Task> =
    tasks.mapNotNull { task ->
        if (task.id < 0L) task else listed[task.id]?.let { task.copy(position = it) }
    }

/** Neighbours closer than this have no room for another task between them. */
const val MIN_POSITION_GAP = 1.0

/** An item of an ordered list (a task, a project) and the position it is to be given. */
data class PositionUpdate(val id: Long, val position: Double)

/** An item of an ordered list and the position it holds now. */
data class PositionedId(val id: Long, val position: Double)

/**
 * What to send when an item is dropped: its own new position and, when the neighbours left no room
 * for it, fresh positions for the other items of the list.
 */
data class DropPlan(val moved: PositionUpdate, val renumbered: List<PositionUpdate>) {
    /** The updates in the order to send them: the other items first, the dragged one last. */
    val updates: List<PositionUpdate> get() = renumbered + moved
}

/**
 * Where [taskId] belongs after a drag, given the list as it is now displayed ([tasks], the dragged
 * task already in its new place). Only the tasks it can trade places with in [order] count (in the
 * default order the ones with the same due date): the others are placed by their date, so their
 * positions say nothing about where it goes, and they keep them. Null when the task is not in the
 * list or cannot be dragged. The plan itself is [planDropAmong].
 */
fun planDrop(tasks: List<Task>, taskId: Long, order: TaskOrder = TaskOrder.DEFAULT): DropPlan? {
    val moved = tasks.firstOrNull { it.id == taskId } ?: return null
    // Empty in a sorted order, where no task trades places even with itself.
    return planDropAmong(
        tasks.filter { canTradePlaces(moved, it, order) }.map { PositionedId(it.id, it.position) },
        taskId,
    )
}

/**
 * Where [movedId] belongs after a drag, given the items in the order they are now displayed
 * ([items], the dragged one already in its new place). The same plan the desktop app makes
 * (`planMove`):
 *
 * - normally one position, halfway between the items above and below (half of the first one at the
 *   top, one step past the last one at the end), and nothing else changes;
 * - when those two are equal or closer than [MIN_POSITION_GAP] there is no room: the middle of two
 *   equal numbers is the same number, so the drag would change nothing. Every item then gets a fresh
 *   position one [POSITION_STEP] apart in the displayed order, and only the ones whose position
 *   changes are listed.
 *
 * Null when [movedId] is not in [items].
 */
fun planDropAmong(items: List<PositionedId>, movedId: Long): DropPlan? {
    val index = items.indexOfFirst { it.id == movedId }
    if (index < 0) return null

    val above = if (index > 0) items[index - 1].position else 0.0
    val below = items.getOrNull(index + 1)?.position

    // At the end there is always room: one step past the last item, as new tasks are placed.
    if (below == null) return DropPlan(PositionUpdate(movedId, above + POSITION_STEP), emptyList())
    if (below - above >= MIN_POSITION_GAP) {
        return DropPlan(PositionUpdate(movedId, (above + below) / 2.0), emptyList())
    }

    var next = POSITION_STEP
    var movedPosition = next
    val renumbered = mutableListOf<PositionUpdate>()
    for (item in items) {
        val position = next
        next += POSITION_STEP
        if (item.id == movedId) {
            movedPosition = position
        } else if (item.position != position) {
            renumbered += PositionUpdate(item.id, position)
        }
    }
    return DropPlan(PositionUpdate(movedId, movedPosition), renumbered)
}
