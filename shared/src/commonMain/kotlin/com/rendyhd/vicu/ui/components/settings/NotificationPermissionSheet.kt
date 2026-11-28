package com.rendyhd.vicu.ui.components.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.permission.NotificationPermissionCoordinator
import com.rendyhd.vicu.permission.NotificationPermissionStep
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.app_notify_allow
import com.rendyhd.vicu.resources.app_notify_not_now
import com.rendyhd.vicu.resources.app_notify_open_settings
import com.rendyhd.vicu.resources.app_notify_rationale
import com.rendyhd.vicu.resources.app_notify_settings_rationale
import com.rendyhd.vicu.resources.app_notify_settings_title
import com.rendyhd.vicu.resources.app_notify_title
import org.jetbrains.compose.resources.stringResource

/**
 * Explains why Vicu wants to show notifications, before the system prompt (or the settings page
 * when the system will not ask again). Shown from the coordinator's prompt; nothing when null.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationPermissionSheet(coordinator: NotificationPermissionCoordinator) {
    val prompt = coordinator.prompt.collectAsStateWithLifecycle().value ?: return
    val toSettings = prompt.step == NotificationPermissionStep.OPEN_SYSTEM_SETTINGS

    ModalBottomSheet(onDismissRequest = coordinator::dismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(if (toSettings) Res.string.app_notify_settings_title else Res.string.app_notify_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(
                    if (toSettings) Res.string.app_notify_settings_rationale else Res.string.app_notify_rationale,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = coordinator::confirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Text(stringResource(if (toSettings) Res.string.app_notify_open_settings else Res.string.app_notify_allow))
            }
            TextButton(
                onClick = coordinator::dismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(Res.string.app_notify_not_now))
            }
        }
    }
}
