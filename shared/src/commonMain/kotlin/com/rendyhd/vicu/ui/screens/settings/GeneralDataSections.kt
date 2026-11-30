package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.auth.AuthDebugLog
import com.rendyhd.vicu.util.BuildInfo
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.settings_auth_log_title
import com.rendyhd.vicu.resources.settings_background_activity
import com.rendyhd.vicu.resources.settings_data_auth_log_description
import com.rendyhd.vicu.resources.settings_data_background_description
import com.rendyhd.vicu.resources.settings_data_clear_cache
import com.rendyhd.vicu.resources.settings_data_clear_cache_description
import com.rendyhd.vicu.resources.settings_data_clear_failed
import com.rendyhd.vicu.resources.settings_data_connected
import com.rendyhd.vicu.resources.settings_data_failed
import com.rendyhd.vicu.resources.settings_data_offline
import com.rendyhd.vicu.resources.settings_data_pending
import com.rendyhd.vicu.resources.settings_data_retry_all
import com.rendyhd.vicu.resources.settings_data_sync_now
import com.rendyhd.vicu.resources.settings_data_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource

internal fun LazyListScope.dataSyncSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
    backgroundActivity: Boolean = false,
) {
    item(key = "data_header") {
        SectionHeader(icon = Icons.Outlined.Sync, title = stringResource(Res.string.settings_data_title))
    }

    item(key = "sync_status") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (state.isOnline) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = if (state.isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (state.isOnline) stringResource(Res.string.settings_data_connected) else stringResource(Res.string.settings_data_offline),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (state.pendingActionCount > 0) {
                    Text(
                        text = pluralStringResource(Res.plurals.settings_data_pending, state.pendingActionCount, state.pendingActionCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.failedActionCount > 0) {
                    Text(
                        text = pluralStringResource(Res.plurals.settings_data_failed, state.failedActionCount, state.failedActionCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    item(key = "sync_buttons") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = viewModel::triggerSync,
                enabled = state.isOnline,
            ) {
                Text(stringResource(Res.string.settings_data_sync_now))
            }
            if (state.failedActionCount > 0) {
                FilledTonalButton(onClick = viewModel::retryFailedActions) {
                    Text(stringResource(Res.string.settings_data_retry_all))
                }
                TextButton(onClick = { openDialog(SettingsDialog.ClearFailedActions) }) {
                    Text(stringResource(Res.string.settings_data_clear_failed))
                }
            }
        }
    }

    item(key = "clear_cache") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = { openDialog(SettingsDialog.ClearCache) })
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.DeleteSweep,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(Res.string.settings_data_clear_cache),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(Res.string.settings_data_clear_cache_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (backgroundActivity) item(key = "background_activity") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = { openDialog(SettingsDialog.BackgroundActivity) })
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(Res.string.settings_background_activity),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(Res.string.settings_data_background_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    // The auth debug log only exists in debug builds.
    if (BuildInfo.isDebug) item(key = "auth_debug_log") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = { openDialog(SettingsDialog.AuthDebugLog) })
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(Res.string.settings_auth_log_title),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(Res.string.settings_data_auth_log_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    item(key = "data_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}
