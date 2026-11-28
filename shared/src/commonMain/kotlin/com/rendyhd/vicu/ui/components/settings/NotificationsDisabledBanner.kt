package com.rendyhd.vicu.ui.components.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rendyhd.vicu.permission.NotificationPermissionCoordinator
import com.rendyhd.vicu.permission.NotificationPermissionPlatform
import org.koin.compose.koinInject
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.app_notify_off_message
import com.rendyhd.vicu.resources.app_notify_off_title
import com.rendyhd.vicu.resources.app_notify_turn_on
import org.jetbrains.compose.resources.stringResource

/**
 * Shown when system notifications are disabled for the app: reminders and summaries cannot
 * fire, so every toggle below is inert until the user turns them on again. The button asks for the
 * permission while the system still shows its prompt, and opens the system settings page after.
 * Re-checks on resume so it disappears as soon as the user comes back from settings.
 */
@Composable
fun NotificationsDisabledBanner() {
    val platform: NotificationPermissionPlatform = koinInject()
    val permission: NotificationPermissionCoordinator = koinInject()
    val lifecycleOwner = LocalLifecycleOwner.current
    var notificationsEnabled by remember { mutableStateOf(platform.areNotificationsEnabled()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = platform.areNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (notificationsEnabled) return

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(Res.string.app_notify_off_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = stringResource(Res.string.app_notify_off_message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            TextButton(onClick = permission::requestFromSettings) {
                Text(stringResource(Res.string.app_notify_turn_on))
            }
        }
    }
}
