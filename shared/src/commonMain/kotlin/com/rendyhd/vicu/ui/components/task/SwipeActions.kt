package com.rendyhd.vicu.ui.components.task

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_complete
import com.rendyhd.vicu.resources.common_delete
import com.rendyhd.vicu.resources.nav_today
import com.rendyhd.vicu.resources.picker_when_clear
import com.rendyhd.vicu.resources.task_delete_all
import com.rendyhd.vicu.resources.task_delete_body
import com.rendyhd.vicu.resources.task_delete_keep_subtasks
import com.rendyhd.vicu.resources.task_delete_subtasks_body
import com.rendyhd.vicu.resources.task_delete_title
import com.rendyhd.vicu.resources.task_delete_title_subtasks
import com.rendyhd.vicu.resources.task_swipe_description_choose_when
import com.rendyhd.vicu.resources.task_swipe_description_clear_date
import com.rendyhd.vicu.resources.task_swipe_description_complete
import com.rendyhd.vicu.resources.task_swipe_description_delete
import com.rendyhd.vicu.resources.task_swipe_description_due_today
import com.rendyhd.vicu.resources.task_swipe_description_due_tomorrow
import com.rendyhd.vicu.resources.task_swipe_description_move
import com.rendyhd.vicu.resources.task_swipe_description_none
import com.rendyhd.vicu.resources.task_swipe_description_urgent
import com.rendyhd.vicu.resources.task_swipe_name_choose_when
import com.rendyhd.vicu.resources.task_swipe_name_due_today
import com.rendyhd.vicu.resources.task_swipe_name_due_tomorrow
import com.rendyhd.vicu.resources.task_swipe_name_move
import com.rendyhd.vicu.resources.task_swipe_name_none
import com.rendyhd.vicu.resources.task_swipe_name_urgent
import com.rendyhd.vicu.resources.task_swipe_word_move
import com.rendyhd.vicu.resources.task_swipe_word_schedule
import com.rendyhd.vicu.resources.task_swipe_word_tomorrow
import com.rendyhd.vicu.resources.task_swipe_word_urgent
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.PriorityHigh
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.rendyhd.vicu.data.local.SwipeAction
import com.rendyhd.vicu.ui.theme.LocalVicuColors
import com.rendyhd.vicu.ui.theme.VicuColorRole

/** How a swipe action is named and drawn: in Settings, Gestures and behind a row being swiped. */
internal object SwipeActions {
    /** The choice in Settings. */
    fun name(action: SwipeAction): UiText = when (action) {
        SwipeAction.COMPLETE -> UiText.Res(Res.string.common_complete)
        SwipeAction.CHOOSE_WHEN -> UiText.Res(Res.string.task_swipe_name_choose_when)
        SwipeAction.DUE_TODAY -> UiText.Res(Res.string.task_swipe_name_due_today)
        SwipeAction.DUE_TOMORROW -> UiText.Res(Res.string.task_swipe_name_due_tomorrow)
        SwipeAction.CLEAR_DATE -> UiText.Res(Res.string.picker_when_clear)
        SwipeAction.URGENT -> UiText.Res(Res.string.task_swipe_name_urgent)
        SwipeAction.MOVE -> UiText.Res(Res.string.task_swipe_name_move)
        SwipeAction.DELETE -> UiText.Res(Res.string.common_delete)
        SwipeAction.NONE -> UiText.Res(Res.string.task_swipe_name_none)
    }

    /** The word beside the icon behind the row. */
    fun word(action: SwipeAction): UiText = when (action) {
        SwipeAction.COMPLETE -> UiText.Res(Res.string.common_complete)
        SwipeAction.CHOOSE_WHEN -> UiText.Res(Res.string.task_swipe_word_schedule)
        SwipeAction.DUE_TODAY -> UiText.Res(Res.string.nav_today)
        SwipeAction.DUE_TOMORROW -> UiText.Res(Res.string.task_swipe_word_tomorrow)
        SwipeAction.CLEAR_DATE -> UiText.Res(Res.string.picker_when_clear)
        SwipeAction.URGENT -> UiText.Res(Res.string.task_swipe_word_urgent)
        SwipeAction.MOVE -> UiText.Res(Res.string.task_swipe_word_move)
        SwipeAction.DELETE -> UiText.Res(Res.string.common_delete)
        SwipeAction.NONE -> UiText.Raw("")
    }

    /** What the swipe does, as the Gestures tab says it. */
    fun description(action: SwipeAction): UiText = UiText.Res(
        when (action) {
            SwipeAction.COMPLETE -> Res.string.task_swipe_description_complete
            SwipeAction.CHOOSE_WHEN -> Res.string.task_swipe_description_choose_when
            SwipeAction.DUE_TODAY -> Res.string.task_swipe_description_due_today
            SwipeAction.DUE_TOMORROW -> Res.string.task_swipe_description_due_tomorrow
            SwipeAction.CLEAR_DATE -> Res.string.task_swipe_description_clear_date
            SwipeAction.URGENT -> Res.string.task_swipe_description_urgent
            SwipeAction.MOVE -> Res.string.task_swipe_description_move
            SwipeAction.DELETE -> Res.string.task_swipe_description_delete
            SwipeAction.NONE -> Res.string.task_swipe_description_none
        },
    )

    fun icon(action: SwipeAction): ImageVector = when (action) {
        SwipeAction.COMPLETE -> Icons.Outlined.Check
        SwipeAction.CHOOSE_WHEN -> Icons.Outlined.CalendarMonth
        SwipeAction.DUE_TODAY -> Icons.Outlined.Today
        SwipeAction.DUE_TOMORROW -> Icons.Outlined.Event
        SwipeAction.CLEAR_DATE -> Icons.Outlined.EventBusy
        SwipeAction.URGENT -> Icons.Outlined.PriorityHigh
        SwipeAction.MOVE -> Icons.AutoMirrored.Outlined.DriveFileMove
        SwipeAction.DELETE -> Icons.Outlined.Delete
        SwipeAction.NONE -> Icons.Outlined.Block
    }

    /**
     * The colour behind the row: Complete has its own, Delete is the scheme's error role, and every
     * other action changes the task without ending it, as scheduling does.
     */
    @Composable
    fun role(action: SwipeAction): VicuColorRole {
        val colors = LocalVicuColors.current
        val scheme = MaterialTheme.colorScheme
        return when (action) {
            SwipeAction.COMPLETE -> colors.swipeComplete
            SwipeAction.DELETE -> VicuColorRole(
                color = scheme.error,
                onColor = scheme.onError,
                container = scheme.errorContainer,
                onContainer = scheme.onErrorContainer,
            )
            else -> colors.swipeSchedule
        }
    }
}

/**
 * Asks before a task is deleted. A task with subtasks offers to keep them as standalone tasks;
 * [onDelete] gets whether the subtasks go too.
 */
@Composable
fun DeleteTaskDialog(
    descendantCount: Int,
    onDelete: (deleteSubtasks: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val hasDescendants = descendantCount > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (hasDescendants) Res.string.task_delete_title_subtasks else Res.string.task_delete_title)) },
        text = {
            Text(
                if (hasDescendants) {
                    pluralStringResource(Res.plurals.task_delete_subtasks_body, descendantCount, descendantCount)
                } else {
                    stringResource(Res.string.task_delete_body)
                },
            )
        },
        confirmButton = {
            Row {
                if (hasDescendants) {
                    TextButton(onClick = { onDelete(false) }) {
                        Text(stringResource(Res.string.task_delete_keep_subtasks))
                    }
                }
                TextButton(onClick = { onDelete(true) }) {
                    Text(stringResource(if (hasDescendants) Res.string.task_delete_all else Res.string.common_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.common_cancel))
            }
        },
    )
}
