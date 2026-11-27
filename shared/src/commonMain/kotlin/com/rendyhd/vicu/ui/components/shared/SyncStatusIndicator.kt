package com.rendyhd.vicu.ui.components.shared

import com.rendyhd.vicu.util.countOf
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_discard
import com.rendyhd.vicu.resources.common_keep
import com.rendyhd.vicu.resources.common_retry
import com.rendyhd.vicu.resources.shared_sync_discard_message
import com.rendyhd.vicu.resources.shared_sync_discard_title
import com.rendyhd.vicu.resources.shared_sync_failed
import com.rendyhd.vicu.resources.shared_sync_offline
import com.rendyhd.vicu.resources.shared_sync_offline_pending
import com.rendyhd.vicu.resources.shared_sync_unreachable
import com.rendyhd.vicu.resources.shared_sync_unreachable_pending
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the banner says while changes cannot be sent: no network, or a network and a server that
 * does not answer. Null when neither holds.
 */
internal fun offlineBannerText(isOffline: Boolean, serverUnreachable: Boolean, pendingCount: Int): UiText? = when {
    isOffline -> if (pendingCount > 0) UiText.Plural(Res.plurals.shared_sync_offline_pending, pendingCount)
    else UiText.Res(Res.string.shared_sync_offline)
    serverUnreachable -> if (pendingCount > 0) UiText.Plural(Res.plurals.shared_sync_unreachable_pending, pendingCount)
    else UiText.Res(Res.string.shared_sync_unreachable)
    else -> null
}

/**
 * A quiet band: nothing is wrong with the user's work, it waits. The bands sit at the top of the
 * screen, so each pays for the status bar itself; the band above and the screen below take that
 * off through consumed insets (see the banners' place in VicuApp).
 *
 * [modifier] goes on a box that stays when the band has closed, so a size read from it comes back
 * to 0. On the band itself it would keep the last height measured: with animations off that is the
 * whole band, and the screens under it would lose the status bar's inset (issue 110).
 */
@Composable
fun OfflineBanner(
    isOffline: Boolean,
    serverUnreachable: Boolean,
    pendingCount: Int,
    modifier: Modifier = Modifier,
) {
    val text = offlineBannerText(isOffline, serverUnreachable, pendingCount)
    // The last words stay while the band closes.
    val shown = remember { mutableStateOf<UiText?>(null) }
    if (text != null) shown.value = text
    Box(modifier) {
        AnimatedVisibility(
            visible = text != null,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = shown.value?.text().orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Shown while changes the server refused are waiting. The user can try them again or discard
 * them; discarding asks first, because the changes are lost on this device.
 *
 * [modifier] goes on a box that stays when the band has closed, as in [OfflineBanner].
 */
@Composable
fun FailedActionsBanner(
    failedCount: Int,
    onRetry: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmingDiscard by remember { mutableStateOf(false) }

    Box(modifier) {
        AnimatedVisibility(
            visible = failedCount > 0,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                FailedActionsText(failedCount)
                TextButton(onClick = onRetry) { Text(stringResource(Res.string.common_retry)) }
                TextButton(onClick = { confirmingDiscard = true }) { Text(stringResource(Res.string.common_discard)) }
            }
        }
    }

    if (confirmingDiscard) {
        AlertDialog(
            onDismissRequest = { confirmingDiscard = false },
            title = { Text(stringResource(Res.string.shared_sync_discard_title)) },
            text = {
                Text(pluralStringResource(Res.plurals.shared_sync_discard_message, failedCount, failedCount))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDiscard = false
                        onDiscard()
                    },
                ) { Text(stringResource(Res.string.common_discard)) }
            },
            dismissButton = { TextButton(onClick = { confirmingDiscard = false }) { Text(stringResource(Res.string.common_keep)) } },
        )
    }
}

@Composable
private fun RowScope.FailedActionsText(failedCount: Int) {
    Text(
        text = pluralStringResource(Res.plurals.shared_sync_failed, failedCount, failedCount),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.weight(1f),
    )
}

