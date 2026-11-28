package com.rendyhd.vicu.ui.components.selection

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.ui.components.collab.BulkAssign
import com.rendyhd.vicu.ui.components.collab.LocalCollab
import com.rendyhd.vicu.ui.components.shared.copyPlainText
import kotlinx.coroutines.launch
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_complete
import com.rendyhd.vicu.resources.nav_today
import com.rendyhd.vicu.resources.selection_apply_label
import com.rendyhd.vicu.resources.selection_assign
import com.rendyhd.vicu.resources.selection_cancel
import com.rendyhd.vicu.resources.selection_copy_titles
import com.rendyhd.vicu.resources.selection_count
import com.rendyhd.vicu.resources.selection_duplicate
import com.rendyhd.vicu.resources.selection_more_actions
import com.rendyhd.vicu.resources.selection_move_project
import com.rendyhd.vicu.resources.selection_remove
import com.rendyhd.vicu.resources.selection_schedule
import com.rendyhd.vicu.resources.selection_set_priority
import com.rendyhd.vicu.resources.selection_titles_clip
import com.rendyhd.vicu.resources.task_attach_make_subtask_of
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Contextual app bar shown while multi-select is active. Today and Complete stay one tap away;
 * less-frequent actions live in the overflow menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(
    count: Int,
    onClose: () -> Unit,
    onToday: () -> Unit,
    onComplete: () -> Unit,
    onSchedule: () -> Unit,
    onSetPriority: () -> Unit,
    onMove: () -> Unit,
    onApplyLabel: () -> Unit,
    onRemove: () -> Unit,
    /** Assign, only while every selected task is in a shared project you may write (semantics 9.2). */
    onAssign: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    /** "Make subtask of..." (cross-app semantics 24): puts the selected tasks under one task. */
    onMakeSubtask: (() -> Unit)? = null,
    /** The selected tasks' titles for Copy titles, one per line on the clipboard (semantics 15). */
    copyTitles: (suspend () -> List<String>)? = null,
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val titlesClipLabel = stringResource(Res.string.selection_titles_clip)

    TopAppBar(
        title = { Text(pluralStringResource(Res.plurals.selection_count, count, count)) },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.selection_cancel))
            }
        },
        actions = {
            IconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); onToday() }) {
                Icon(Icons.Default.CalendarToday, contentDescription = stringResource(Res.string.nav_today))
            }
            IconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); onComplete() }) {
                Icon(Icons.Default.Check, contentDescription = stringResource(Res.string.common_complete))
            }
            IconButton(onClick = { overflowExpanded = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.selection_more_actions))
            }
            DropdownMenu(
                expanded = overflowExpanded,
                onDismissRequest = { overflowExpanded = false },
            ) {
                SelectionMenuItem(stringResource(Res.string.selection_schedule)) {
                    overflowExpanded = false
                    onSchedule()
                }
                SelectionMenuItem(stringResource(Res.string.selection_set_priority)) {
                    overflowExpanded = false
                    onSetPriority()
                }
                SelectionMenuItem(stringResource(Res.string.selection_move_project)) {
                    overflowExpanded = false
                    onMove()
                }
                if (onMakeSubtask != null) {
                    SelectionMenuItem(stringResource(Res.string.task_attach_make_subtask_of)) {
                        overflowExpanded = false
                        onMakeSubtask()
                    }
                }
                SelectionMenuItem(stringResource(Res.string.selection_apply_label)) {
                    overflowExpanded = false
                    onApplyLabel()
                }
                if (onAssign != null) {
                    SelectionMenuItem(stringResource(Res.string.selection_assign)) {
                        overflowExpanded = false
                        onAssign()
                    }
                }
                if (onDuplicate != null) {
                    SelectionMenuItem(stringResource(Res.string.selection_duplicate)) {
                        overflowExpanded = false
                        onDuplicate()
                    }
                }
                if (copyTitles != null) {
                    SelectionMenuItem(pluralStringResource(Res.plurals.selection_copy_titles, count)) {
                        overflowExpanded = false
                        scope.launch {
                            val titles = copyTitles()
                            if (titles.isNotEmpty()) clipboard.copyPlainText(titlesClipLabel, titles.joinToString("\n"))
                        }
                    }
                }
                SelectionMenuItem(stringResource(Res.string.selection_remove)) {
                    overflowExpanded = false
                    onRemove()
                }
            }
        },
    )
}

@Composable
private fun SelectionMenuItem(
    label: String,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
    )
}

/** Assign in the selection's menu while it can be used (cross-app semantics 9.2), else null. */
@Composable
fun SelectionViewModel.assignAction(open: () -> Unit): (() -> Unit)? {
    val projectIds by selectedProjectIds.collectAsStateWithLifecycle()
    return if (BulkAssign.canAssign(projectIds, LocalCollab.current.state)) open else null
}
