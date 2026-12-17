package com.rendyhd.vicu.ui.components.selection

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.ui.components.collab.BulkAssignSheet
import com.rendyhd.vicu.ui.components.picker.LabelPickerDialog
import com.rendyhd.vicu.ui.components.picker.PriorityPickerDialog
import com.rendyhd.vicu.ui.components.picker.ProjectPickerDialog
import com.rendyhd.vicu.ui.components.picker.WhenSheet
import com.rendyhd.vicu.ui.components.picker.SubtaskParentPicker
import com.rendyhd.vicu.util.Constants
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_close
import com.rendyhd.vicu.resources.common_remove
import com.rendyhd.vicu.resources.selection_complete_all
import com.rendyhd.vicu.resources.selection_complete_message
import com.rendyhd.vicu.resources.selection_complete_title
import com.rendyhd.vicu.resources.selection_remove_many
import com.rendyhd.vicu.resources.selection_remove_one
import com.rendyhd.vicu.resources.selection_remove_parent_message
import com.rendyhd.vicu.resources.selection_remove_parent_title
import com.rendyhd.vicu.resources.selection_remove_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Dialog-based actions available from the multi-select overflow menu. */
enum class SelectionAction {
    SCHEDULE,
    SET_PRIORITY,
    MOVE_PROJECT,
    APPLY_LABEL,
    REMOVE,
    ASSIGN,
    /** "Make subtask of..." (cross-app semantics 24). */
    MAKE_SUBTASK,
}

@Composable
fun SelectionPickers(
    selectionVm: SelectionViewModel,
    action: SelectionAction?,
    selectedCount: Int,
    onDismiss: () -> Unit,
) {
    // Both collectors are read before the early return below: a state read after a conditional
    // return only exists on some compositions.
    val pendingCompletionCount by selectionVm.pendingCompletionDescendantCount.collectAsStateWithLifecycle()
    val selectedDescendantCount by selectionVm.selectedDescendantCount.collectAsStateWithLifecycle()
    // The choice that applies a bulk action (not opening a picker) is confirmed with a haptic.
    val haptic = LocalHapticFeedback.current
    val confirm = { haptic.performHapticFeedback(HapticFeedbackType.Confirm) }
    if (pendingCompletionCount != null) {
        val count = pendingCompletionCount ?: 0
        AlertDialog(
            onDismissRequest = selectionVm::dismissBulkComplete,
            title = { Text(stringResource(Res.string.selection_complete_title)) },
            text = {
                Text(pluralStringResource(Res.plurals.selection_complete_message, count, count))
            },
            confirmButton = {
                TextButton(onClick = { confirm(); selectionVm.confirmBulkComplete() }) { Text(stringResource(Res.string.selection_complete_all)) }
            },
            dismissButton = {
                TextButton(onClick = selectionVm::dismissBulkComplete) { Text(stringResource(Res.string.common_cancel)) }
            },
        )
        return
    }

    when (action) {
        SelectionAction.ASSIGN -> {
            var tasks by remember { mutableStateOf<List<Task>?>(null) }
            var changed by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { tasks = selectionVm.selectedTasks() }
            val projects by selectionVm.projects.collectAsStateWithLifecycle()
            tasks?.let { selected ->
                val projectIds = selected.map { it.projectId }.distinct()
                BulkAssignSheet(
                    tasks = selected,
                    projectTitle = projectIds.singleOrNull()?.let { id -> projects.firstOrNull { it.id == id }?.title },
                    onChanged = { changed = true },
                    onDismiss = {
                        // Like the other bulk actions, a change ends the selection.
                        if (changed) selectionVm.clear()
                        onDismiss()
                    },
                )
            }
        }

        SelectionAction.MAKE_SUBTASK -> {
            val ids by selectionVm.selectedIds.collectAsStateWithLifecycle()
            // Kept while the picker is open: the selection ends once the tasks have gone.
            val attaching = remember { ids.toList() }
            SubtaskParentPicker(
                attaching = attaching,
                onPick = { parentId ->
                    confirm()
                    selectionVm.attachTo(attaching, parentId)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }

        SelectionAction.SCHEDULE -> WhenSheet(
            currentDate = null,
            onDateSelected = { confirm(); selectionVm.bulkSchedule(it) },
            onClearDate = { confirm(); selectionVm.bulkSchedule(Constants.NULL_DATE_STRING) },
            onDismiss = onDismiss,
            allowClear = true,
        )

        SelectionAction.SET_PRIORITY -> PriorityPickerDialog(
            current = null,
            onPick = { confirm(); selectionVm.bulkSetPriority(it) },
            onDismiss = onDismiss,
        )

        SelectionAction.MOVE_PROJECT -> {
            val projects by selectionVm.projects.collectAsStateWithLifecycle()
            ProjectPickerDialog(
                projects = projects,
                selectedProjectId = null,
                onProjectSelected = { confirm(); selectionVm.bulkMove(it) },
                onDismiss = onDismiss,
            )
        }

        SelectionAction.APPLY_LABEL -> {
            val labels by selectionVm.labels.collectAsStateWithLifecycle()
            LabelPickerDialog(
                allLabels = labels,
                selectedLabelIds = emptySet(),
                onToggleLabel = {
                    confirm()
                    selectionVm.bulkApplyLabel(it)
                    onDismiss()
                },
                onCreateLabel = { name, hexColor ->
                    confirm()
                    selectionVm.createLabelAndApply(name, hexColor)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }

        SelectionAction.REMOVE -> AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(
                    stringResource(
                        if (selectedDescendantCount > 0) Res.string.selection_remove_parent_title else Res.string.selection_remove_title,
                    ),
                )
            },
            text = {
                Text(
                    if (selectedDescendantCount > 0) {
                        pluralStringResource(Res.plurals.selection_remove_parent_message, selectedDescendantCount, selectedDescendantCount)
                    } else if (selectedCount == 1) {
                        stringResource(Res.string.selection_remove_one)
                    } else {
                        pluralStringResource(Res.plurals.selection_remove_many, selectedCount, selectedCount)
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (selectedDescendantCount == 0) {
                            confirm()
                            selectionVm.bulkRemove()
                        }
                        onDismiss()
                    },
                ) {
                    Text(stringResource(if (selectedDescendantCount > 0) Res.string.common_close else Res.string.common_remove))
                }
            },
            dismissButton = if (selectedDescendantCount == 0) {
                { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } }
            } else {
                null
            },
        )

        null -> Unit
    }
}
