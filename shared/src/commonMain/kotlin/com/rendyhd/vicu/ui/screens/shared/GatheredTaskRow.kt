package com.rendyhd.vicu.ui.screens.shared

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.ui.components.task.ReorderableTaskRow
import com.rendyhd.vicu.ui.components.task.RowView
import com.rendyhd.vicu.util.GatheredOrder
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState

/** The drag of a list's rows: the library's state, and whether the drag under way has moved its row. */
class RowDrag internal constructor(
    val reorderable: ReorderableLazyListState,
    private val moved: Moved,
) {
    internal class Moved(var value: Boolean = false)

    internal fun started() {
        moved.value = false
    }

    internal val hasMoved: Boolean get() = moved.value
}

/** Key of a task row in a list whose headers have text keys too; [taskIdOfKey] reads it back. */
internal fun taskRowKey(taskId: Long): String = "task_$taskId"

/** The task a lazy-list key stands for: its id, or a [taskRowKey]. Null for a header. */
internal fun taskIdOfKey(key: Any): Long? = when (key) {
    is Long -> key
    is String -> key.takeIf { it.startsWith("task_") }?.removePrefix("task_")?.toLongOrNull()
    else -> null
}

/** Lets the task rows of [listState] be dragged; [rows] decides which places a row can go to. */
@Composable
fun rememberRowDrag(listState: LazyListState, rows: GatheredRows<*>): RowDrag {
    val haptic = LocalHapticFeedback.current
    val moved = remember { RowDrag.Moved() }
    val reorderable = rememberReorderableLazyListState(listState) { from, to ->
        val fromId = taskIdOfKey(from.key)
        val toId = taskIdOfKey(to.key)
        if (fromId != null && toId != null && rows.moved(fromId, toId)) {
            moved.value = true
            haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) // a reorder step (design-system-v1, haptics)
        }
    }
    return remember(reorderable, moved) { RowDrag(reorderable, moved) }
}

/**
 * A task row of a list that gathers tasks from projects. Where [order] lets [task] trade places with
 * the row [above] or [below] it, a long press that moves drags it and a screen reader gets Move up
 * and Move down; a long press that does not move selects it, as on every other row.
 */
@Composable
fun LazyItemScope.GatheredTaskRow(
    drag: RowDrag,
    rows: GatheredRows<*>,
    order: GatheredOrder,
    task: Task,
    above: Task?,
    below: Task?,
    /** Completed here and still shown for a moment (see [CompletionHold]). */
    held: Boolean,
    onToggleDone: () -> Unit,
    onClick: () -> Unit,
    onSubtaskToggleDone: (Task) -> Unit,
    onSubtaskClick: (Task) -> Unit,
    /** Selects the row; null on a list without a selection. */
    onSelect: (() -> Unit)? = null,
    selectionActive: Boolean = false,
    selected: Boolean = false,
    contentStartPadding: Dp = 0.dp,
    rowView: RowView? = null,
    key: Any = task.id,
) {
    val moves = remember(order, task, above, below) { order.movesOf(task, above, below) }
    val canDrag = !selectionActive && !held && moves.any
    ReorderableTaskRow(
        reorderableState = drag.reorderable,
        task = task,
        displayTask = if (held) task.copy(done = true) else task,
        canDrag = canDrag,
        selectionActive = selectionActive,
        selected = selected,
        onDragStarted = drag::started,
        onDragStopped = { if (drag.hasMoved) rows.dropped(task.id) else onSelect?.invoke() },
        onToggleDone = onToggleDone,
        onClick = onClick,
        onSubtaskToggleDone = onSubtaskToggleDone,
        onSubtaskClick = onSubtaskClick,
        // A draggable row is selected by lifting it without moving (onDragStopped above).
        onLongClick = if (canDrag) null else onSelect,
        contentStartPadding = contentStartPadding,
        onMoveUp = if (canDrag && moves.up) ({ rows.step(task.id, -1); Unit }) else null,
        onMoveDown = if (canDrag && moves.down) ({ rows.step(task.id, 1); Unit }) else null,
        rowView = rowView,
        key = key,
    )
}
