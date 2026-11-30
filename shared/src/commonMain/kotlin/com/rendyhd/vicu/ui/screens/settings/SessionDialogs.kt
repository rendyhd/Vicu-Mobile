package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.settings_clear_cache_button
import com.rendyhd.vicu.resources.settings_clear_cache_discard
import com.rendyhd.vicu.resources.settings_clear_cache_question
import com.rendyhd.vicu.resources.settings_clear_cache_routine
import com.rendyhd.vicu.resources.settings_clear_cache_title
import com.rendyhd.vicu.resources.settings_clear_failed_button
import com.rendyhd.vicu.resources.settings_clear_failed_question
import com.rendyhd.vicu.resources.settings_clear_failed_title
import com.rendyhd.vicu.resources.settings_sign_out_discard
import com.rendyhd.vicu.resources.settings_sign_out_question
import com.rendyhd.vicu.resources.settings_sign_out_routine_history
import com.rendyhd.vicu.resources.settings_sign_out_synced_data
import com.rendyhd.vicu.resources.settings_sign_out_title
import com.rendyhd.vicu.resources.settings_unsynced_failed
import com.rendyhd.vicu.resources.settings_unsynced_kept
import com.rendyhd.vicu.resources.settings_unsynced_lost
import com.rendyhd.vicu.resources.settings_unsynced_summary
import com.rendyhd.vicu.resources.settings_unsynced_waiting
import com.rendyhd.vicu.resources.settings_unsynced_waiting_failed
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource

/** "3 unsynced changes (2 waiting, 1 failed)" for the dialogs below. */
@Composable
internal fun unsyncedChangesSummary(pending: Int, failed: Int): String {
    val breakdown = when {
        pending > 0 && failed > 0 -> stringResource(Res.string.settings_unsynced_waiting_failed, pending, failed)
        pending > 0 -> stringResource(Res.string.settings_unsynced_waiting, pending)
        else -> stringResource(Res.string.settings_unsynced_failed, failed)
    }
    return pluralStringResource(Res.plurals.settings_unsynced_summary, pending + failed, pending + failed, breakdown)
}

/** The sign-out warning: "1 unsynced change (1 waiting) has not reached the server ...". */
@Composable
internal fun unsyncedChangesLostWarning(pending: Int, failed: Int): String =
    pluralStringResource(Res.plurals.settings_unsynced_lost, pending + failed, unsyncedChangesSummary(pending, failed))

/** The clear-cache note: the queued changes stay unless discarded. */
@Composable
internal fun unsyncedChangesKeptNote(pending: Int, failed: Int): String =
    pluralStringResource(Res.plurals.settings_unsynced_kept, pending + failed, unsyncedChangesSummary(pending, failed))

/**
 * Sign-out deletes everything on this device, including offline changes that never reached the
 * server, so when there are any the user has to tick an explicit "discard" box first.
 */
@Composable
internal fun SignOutDialog(
    pendingCount: Int,
    failedCount: Int,
    routineHistoryCount: Int,
    syncedDataUnsynced: Boolean,
    onConfirm: (discardUnsynced: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val unsynced = pendingCount + failedCount
    val anythingUnsynced = unsynced > 0 || syncedDataUnsynced
    var discard by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.settings_sign_out_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.settings_sign_out_question))
                // Routine history lives on the server. Only entries from before it moved there and
                // that have not been uploaded yet exist nowhere else.
                if (routineHistoryCount > 0) {
                    Text(
                        pluralStringResource(Res.plurals.settings_sign_out_routine_history, routineHistoryCount, routineHistoryCount),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (unsynced > 0) {
                    Text(
                        unsyncedChangesLostWarning(pendingCount, failedCount),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (syncedDataUnsynced) {
                    Text(
                        stringResource(Res.string.settings_sign_out_synced_data),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (anythingUnsynced) {
                    DiscardCheckRow(
                        checked = discard,
                        onCheckedChange = { discard = it },
                        label = stringResource(Res.string.settings_sign_out_discard),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(anythingUnsynced) },
                enabled = !anythingUnsynced || discard,
            ) {
                Text(stringResource(Res.string.settings_sign_out_title), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}

/**
 * Clearing the cache keeps offline changes by default. Discarding the offline queue too is an
 * explicit, separate choice. Routine history is stored on the server and is not touched.
 */
@Composable
internal fun ClearCacheDialog(
    pendingCount: Int,
    failedCount: Int,
    onConfirm: (discardUnsynced: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val unsynced = pendingCount + failedCount
    var discard by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.settings_clear_cache_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.settings_clear_cache_question))
                if (unsynced > 0) {
                    Text(unsyncedChangesKeptNote(pendingCount, failedCount))
                    DiscardCheckRow(
                        checked = discard,
                        onCheckedChange = { discard = it },
                        label = stringResource(Res.string.settings_clear_cache_discard),
                    )
                } else {
                    Text(stringResource(Res.string.settings_clear_cache_routine))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(discard && unsynced > 0) }) { Text(stringResource(Res.string.settings_clear_cache_button)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}

/**
 * "Clear Failed" discards the changes that could not be sent: they are deleted from the queue for
 * good, so it asks first. The rows they touched are refreshed from the server afterwards.
 */
@Composable
internal fun ClearFailedActionsDialog(
    failedCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.settings_clear_failed_title)) },
        text = {
            Text(pluralStringResource(Res.plurals.settings_clear_failed_question, failedCount, failedCount))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(Res.string.settings_clear_failed_button), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}

@Composable
private fun DiscardCheckRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(text = label, modifier = Modifier.padding(start = 12.dp))
    }
}
