package com.rendyhd.vicu.ui.components.shared

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.ui.screens.routines.RoutineSharing
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.routines_archive_project_note
import com.rendyhd.vicu.resources.common_archive
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_delete
import com.rendyhd.vicu.resources.shared_project_archive_message
import com.rendyhd.vicu.resources.shared_project_archive_title
import com.rendyhd.vicu.resources.shared_project_delete_message
import com.rendyhd.vicu.resources.shared_project_delete_title
import org.jetbrains.compose.resources.stringResource

/**
 * Asks before archiving [project]. Archiving keeps the tasks and can be reversed, so the button is
 * not drawn as destructive. Used by Settings and the project screen.
 */
@Composable
fun ArchiveProjectDialog(
    project: Project,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    /** The shared routines it holds (cross-app semantics 6.9): they become read only. */
    sharedRoutineNames: List<String> = emptyList(),
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.shared_project_archive_title)) },
        text = {
            Text(
                stringResource(Res.string.shared_project_archive_message, project.title) +
                    if (sharedRoutineNames.isEmpty()) "" else "\n\n${stringResource(Res.string.routines_archive_project_note)}",
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(Res.string.common_archive)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } },
    )
}

/**
 * Asks before deleting [project] and its tasks (shown only while "Confirm before deleting" is on).
 * Used by Settings and the project screen.
 */
@Composable
fun DeleteProjectDialog(
    project: Project,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    /** The shared routines it holds (cross-app semantics 6.9): deleted for everyone with it. */
    sharedRoutineNames: List<String> = emptyList(),
) {
    val note = RoutineSharing.deleteProjectNote(sharedRoutineNames)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.shared_project_delete_title)) },
        text = {
            Text(
                stringResource(Res.string.shared_project_delete_message, project.title) +
                    if (note == null) "" else "\n\n${note.text()}",
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(Res.string.common_delete), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } },
    )
}
