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
): List<Task>? = moveTaskInList(tasks, fromId, toId) { a, b -> canTradePlaces(a, b, order) }

/** [moveTaskInList] for a list with its own rule for which rows trade places ([GatheredOrder.canTrade]). */
fun moveTaskInList(
    tasks: List<Task>,
    fromId: Long,
    toId: Long,
    canTrade: (Task, Task) -> Boolean,
): List<Task>? {
    val fromIdx = tasks.indexOfFirst { it.id == fromId }
    val toIdx = tasks.indexOfFirst { it.id == toId }
    if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return null
    if (!canTrade(tasks[fromIdx], tasks[toIdx])) return null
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
): Long? = neighbourForMove(tasks, taskId, offset) { a, b -> canTradePlaces(a, b, order) }

/** [neighbourForMove] for a list with its own rule for which rows trade places. */
fun neighbourForMove(
    tasks: List<Task>,
    taskId: Long,
    offset: Int,
    canTrade: (Task, Task) -> Boolean,
): Long? {
    val index = tasks.indexOfFirst { it.id == taskId }
    if (index < 0) return null
    val target = tasks.getOrNull(index + offset) ?: return null
    return target.id.takeIf { moveTaskInList(tasks, taskId, target.id, canTrade) != null }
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
fun moveOptions(tasks: List<Task>, order: TaskOrder = TaskOrder.DEFAULT): Map<Long, MoveOptions> =
    moveOptions(tasks) { a, b -> canTradePlaces(a, b, order) }

/** [moveOptions] for a list with its own rule for which rows trade places. */
fun moveOptions(tasks: List<Task>, canTrade: (Task, Task) -> Boolean): Map<Long, MoveOptions> {
    val options = HashMap<Long, MoveOptions>(tasks.size * 2)
    tasks.forEachIndexed { index, task ->
        options[task.id] = MoveOptions(
            up = index > 0 && canTrade(task, tasks[index - 1]),
            down = index < tasks.lastIndex && canTrade(task, tasks[index + 1]),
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
 * Where [taskId] belongs in its project's own list after a drag in a list that may show only some of
 * the project's tasks (contract 12.7, "The drop"). [project] is every open task of the project with
 * its position, [displayed] the rows on screen the task can trade places with, the task already in
 * its new place (no other rows: one the list keeps apart, such as a task of another day, says
 * nothing about where it goes), and [order] which tasks of the project it can trade places with.
 *
 * The task passes no more tasks than it has to: directly before the row now below it when it comes
 * from further down, directly after the row now above it when it comes from further up. When it
 * already lies between the two its position stays (the update repeats it). Null when the task is not
 * in the project's list or cannot be dragged. The position itself is [planDropAmong]'s.
 */
fun planDropInProject(
    project: List<Task>,
    displayed: List<Task>,
    taskId: Long,
    order: TaskOrder = TaskOrder.DEFAULT,
): DropPlan? {
    val moved = displayed.firstOrNull { it.id == taskId } ?: return null
    val rows = project.filter { canTradePlaces(moved, it, order) }.sortedWith(taskComparator(TaskOrder.MANUAL))
    val from = rows.indexOfFirst { it.id == taskId }
    if (from < 0) return null
    val others = rows.filter { it.id != taskId }
    val placeOf = others.withIndex().associate { (index, task) -> task.id to index }
    // Only rows the project's list has count: one completed meanwhile says nothing about a place.
    val shown = displayed.filter { it.id == taskId || it.id in placeOf }
    val at = shown.indexOfFirst { it.id == taskId }
    val above = shown.getOrNull(at - 1)?.let { placeOf.getValue(it.id) }
    val below = shown.getOrNull(at + 1)?.let { placeOf.getValue(it.id) }
    val target = when {
        above != null && from <= above -> above + 1
        below != null && from > below -> below
        else -> return DropPlan(PositionUpdate(taskId, rows[from].position), emptyList())
    }
    val placed = others.toMutableList().apply { add(target, rows[from]) }
    return planDropAmong(placed.map { PositionedId(it.id, it.position) }, taskId)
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
