package com.rendyhd.vicu.ui.components.task

import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_complete
import com.rendyhd.vicu.resources.common_move_down
import com.rendyhd.vicu.resources.common_move_up
import com.rendyhd.vicu.resources.editor_quick_due_today
import com.rendyhd.vicu.resources.editor_quick_due_tomorrow
import com.rendyhd.vicu.resources.task_action_reopen
import com.rendyhd.vicu.resources.task_priority_description_do_now
import com.rendyhd.vicu.resources.task_priority_description_high
import com.rendyhd.vicu.resources.task_priority_description_low
import com.rendyhd.vicu.resources.task_priority_description_medium
import com.rendyhd.vicu.resources.task_priority_description_urgent
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.StringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.data.local.SwipeAction
import com.rendyhd.vicu.domain.repository.QuickDue
import com.rendyhd.vicu.ui.theme.VicuColors

/** The smallest touch target Android accessibility guidance allows for something that is tapped. */
internal val MIN_TOUCH_TARGET: Dp = 48.dp

/**
 * What the app gives a task row: the quick due dates a screen reader offers, and the swipe actions
 * the user chose (Settings, Gestures). Provided once at the app root; a row without a provider
 * offers no schedule actions, completes on a swipe to the right and does not swipe to the left.
 */
interface TaskRowActions {
    /** Sets the due date of [taskId] to the end of [due]'s local day. */
    fun scheduleDue(taskId: Long, due: QuickDue)

    /** What a swipe from the start to the end of the row does. */
    val swipeRight: SwipeAction get() = SwipeAction.COMPLETE

    /** What a swipe from the end to the start of the row does. */
    val swipeLeft: SwipeAction get() = SwipeAction.NONE

    /**
     * Runs a swipe's [action] on [taskId]. Complete never comes here: the row completes the task
     * itself, through its screen, so the completion hold and the subtask question apply.
     */
    fun swipe(taskId: Long, action: SwipeAction)
}

val LocalTaskRowActions = staticCompositionLocalOf<TaskRowActions?> { null }

/** The things a screen reader can do to a task row besides the row's own tap (open) and long press (select). */
internal enum class TaskRowAction(val label: StringResource) {
    COMPLETE(Res.string.common_complete),
    REOPEN(Res.string.task_action_reopen),
    DUE_TODAY(Res.string.editor_quick_due_today),
    DUE_TOMORROW(Res.string.editor_quick_due_tomorrow),
    MOVE_UP(Res.string.common_move_up),
    MOVE_DOWN(Res.string.common_move_down),
}

/** Complete or reopen always; scheduling only for an open task, and only when something can do it. */
internal fun taskRowActions(
    done: Boolean,
    canSchedule: Boolean,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
): List<TaskRowAction> = buildList {
    add(if (done) TaskRowAction.REOPEN else TaskRowAction.COMPLETE)
    if (!done && canSchedule) {
        add(TaskRowAction.DUE_TODAY)
        add(TaskRowAction.DUE_TOMORROW)
    }
    // The drag has no equivalent for a screen reader: these are the same move, one place at a time.
    if (canMoveUp) add(TaskRowAction.MOVE_UP)
    if (canMoveDown) add(TaskRowAction.MOVE_DOWN)
}

/**
 * TalkBack "Move up" / "Move down" for a row that can be dragged to reorder (a drawer entry, say).
 * A null callback means the move is not possible from there, and its action is not offered.
 */
@Composable
internal fun Modifier.moveCustomActions(onMoveUp: (() -> Unit)?, onMoveDown: (() -> Unit)?): Modifier =
    taskRowCustomActions(
        listOfNotNull(
            onMoveUp?.let { TaskRowAction.MOVE_UP to it },
            onMoveDown?.let { TaskRowAction.MOVE_DOWN to it },
        ),
    )

/** TalkBack custom actions for the row: each entry of [actions] runs its lambda. */
@Composable
internal fun Modifier.taskRowCustomActions(actions: List<Pair<TaskRowAction, () -> Unit>>): Modifier {
    val labels = actions.map { stringResource(it.first.label) }
    return if (actions.isEmpty()) {
        this
    } else {
        semantics {
            customActions = actions.mapIndexed { index, (_, run) ->
                CustomAccessibilityAction(labels[index]) {
                    run()
                    true
                }
            }
        }
    }
}

/** The spoken form of a priority, or null when there is none. */
internal fun priorityDescription(priority: Int): StringResource? = when (priority) {
    1 -> Res.string.task_priority_description_low
    2 -> Res.string.task_priority_description_medium
    3 -> Res.string.task_priority_description_high
    4 -> Res.string.task_priority_description_urgent
    5 -> Res.string.task_priority_description_do_now
    else -> null
}

/** The colour of a priority mark: the priority role of the theme (4 and 5 are urgent), or null for none. */
internal fun priorityMarkColor(priority: Int, colors: VicuColors): Color? = colors.priority(priority)
