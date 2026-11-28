package com.rendyhd.vicu.ui.screens.setup

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.setup_discard_back
import com.rendyhd.vicu.resources.setup_discard_confirm
import com.rendyhd.vicu.resources.setup_discard_text
import com.rendyhd.vicu.resources.setup_discard_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Shown when the credentials just verified belong to a different account than the one on this
 * device and the old account still has changes that never reached the server. Nothing has been
 * deleted yet; going back leaves everything as it was.
 */
@Composable
internal fun DiscardOnSignInDialog(
    prompt: DiscardPrompt,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(Res.string.setup_discard_title)) },
        text = {
            Text(pluralStringResource(Res.plurals.setup_discard_text, prompt.unsyncedChanges, prompt.unsyncedChanges))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(Res.string.setup_discard_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(Res.string.setup_discard_back)) }
        },
    )
}
