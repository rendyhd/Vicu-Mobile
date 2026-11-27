package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import com.rendyhd.vicu.permission.NotificationPermissionCoordinator
import com.rendyhd.vicu.permission.NotificationPermissionPlatform
import com.rendyhd.vicu.ui.components.settings.ExactAlarmBanner
import com.rendyhd.vicu.ui.components.settings.NotificationsDisabledBanner
import com.rendyhd.vicu.ui.components.location.PlacesSettingsSection
import com.rendyhd.vicu.ui.components.location.PlacesViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.settings_notif_add_control
import com.rendyhd.vicu.resources.settings_notif_afternoon
import com.rendyhd.vicu.resources.settings_notif_afternoon_description
import com.rendyhd.vicu.resources.settings_notif_afternoon_time
import com.rendyhd.vicu.resources.settings_notif_app_icon
import com.rendyhd.vicu.resources.settings_notif_badges_off
import com.rendyhd.vicu.resources.settings_notif_count_on_icon
import com.rendyhd.vicu.resources.settings_notif_count_on_icon_description
import com.rendyhd.vicu.resources.settings_notif_daily_enable
import com.rendyhd.vicu.resources.settings_notif_daily_enable_description
import com.rendyhd.vicu.resources.settings_notif_daily_summary
import com.rendyhd.vicu.resources.settings_notif_default_reminder
import com.rendyhd.vicu.resources.settings_notif_due_today
import com.rendyhd.vicu.resources.settings_notif_due_today_description
import com.rendyhd.vicu.resources.settings_notif_open_settings
import com.rendyhd.vicu.resources.settings_notif_overdue
import com.rendyhd.vicu.resources.settings_notif_overdue_description
import com.rendyhd.vicu.resources.settings_notif_quick_add
import com.rendyhd.vicu.resources.settings_notif_quick_settings
import com.rendyhd.vicu.resources.settings_notif_relative_to
import com.rendyhd.vicu.resources.settings_notif_reminder_offset
import com.rendyhd.vicu.resources.settings_notif_reminders
import com.rendyhd.vicu.resources.settings_notif_send_test
import com.rendyhd.vicu.resources.settings_notif_sound
import com.rendyhd.vicu.resources.settings_notif_sound_description
import com.rendyhd.vicu.resources.settings_notif_summary_time
import com.rendyhd.vicu.resources.settings_notif_task_reminders
import com.rendyhd.vicu.resources.settings_notif_task_reminders_description
import com.rendyhd.vicu.resources.settings_notif_testing
import com.rendyhd.vicu.resources.settings_notif_tile
import com.rendyhd.vicu.resources.settings_notif_tile_add
import com.rendyhd.vicu.resources.settings_notif_tile_description
import com.rendyhd.vicu.resources.settings_notif_tomorrow
import com.rendyhd.vicu.resources.settings_notif_tomorrow_description
import com.rendyhd.vicu.resources.settings_reminder_15_min
import com.rendyhd.vicu.resources.settings_reminder_1_day
import com.rendyhd.vicu.resources.settings_reminder_1_hour
import com.rendyhd.vicu.resources.settings_reminder_30_min
import com.rendyhd.vicu.resources.settings_reminder_3_hours
import com.rendyhd.vicu.resources.settings_reminder_5_min
import com.rendyhd.vicu.resources.settings_reminder_at_due
import com.rendyhd.vicu.resources.settings_reminder_due_date
import com.rendyhd.vicu.resources.settings_reminder_end_date
import com.rendyhd.vicu.resources.settings_reminder_none
import com.rendyhd.vicu.resources.settings_reminder_start_date
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.text

@Composable
internal fun reminderOffsetOptions(): List<Pair<String, Int>> = listOf(
    stringResource(Res.string.settings_reminder_none) to 0,
    stringResource(Res.string.settings_reminder_at_due) to -1,
    stringResource(Res.string.settings_reminder_5_min) to 300,
    stringResource(Res.string.settings_reminder_15_min) to 900,
    stringResource(Res.string.settings_reminder_30_min) to 1800,
    stringResource(Res.string.settings_reminder_1_hour) to 3600,
    stringResource(Res.string.settings_reminder_3_hours) to 10800,
    stringResource(Res.string.settings_reminder_1_day) to 86400,
)

@Composable
internal fun reminderRelativeOptions(): List<Pair<String, String>> = listOf(
    stringResource(Res.string.settings_reminder_due_date) to "due_date",
    stringResource(Res.string.settings_reminder_start_date) to "start_date",
    stringResource(Res.string.settings_reminder_end_date) to "end_date",
)

// ========== Notifications Tab ==========

@Composable
internal fun NotificationsTab(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
    listState: LazyListState,
) {
    val permission: NotificationPermissionCoordinator = koinInject()
    val permissionPlatform: NotificationPermissionPlatform = koinInject()
    val placesViewModel: PlacesViewModel = koinViewModel()
    // Turning one of these on is the moment to ask for the notification permission, if it is missing.
    fun enabling(set: (Boolean) -> Unit): (Boolean) -> Unit = { on ->
        set(on)
        if (on) permission.onFeatureEnabled()
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
    ) {
        item(key = "notif_header") {
            SectionHeader(icon = Icons.Outlined.Notifications, title = stringResource(Res.string.settings_notif_reminders))
        }

        item(key = "notif_disabled_banner") {
            NotificationsDisabledBanner()
        }

        item(key = "notif_exact_alarm_banner") {
            ExactAlarmBanner()
        }

        if (state.supportsQuickAddTile) {
            item(key = "notif_quick_settings_header") {
                Text(
                    text = stringResource(Res.string.settings_notif_quick_settings),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                )
            }

            item(key = "notif_quick_add_tile") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.settings_notif_tile),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(Res.string.settings_notif_tile_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    FilledTonalButton(onClick = viewModel::requestQuickAddTile) {
                        Text(stringResource(Res.string.settings_notif_tile_add))
                    }
                }
            }

            item(key = "notif_divider_quick_settings") {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            }
        } else if (state.quickAddHint != null) {
            item(key = "notif_quick_settings_header") {
                Text(
                    text = stringResource(Res.string.settings_notif_quick_add),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                )
            }

            item(key = "notif_quick_add_hint") {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        text = stringResource(Res.string.settings_notif_add_control),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = state.quickAddHint.text(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "notif_divider_quick_settings") {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            }
        }

        item(key = "notif_task_reminders") {
            SwitchRow(
                label = stringResource(Res.string.settings_notif_task_reminders),
                description = stringResource(Res.string.settings_notif_task_reminders_description),
                checked = state.notificationPrefs.taskRemindersEnabled,
                onCheckedChange = enabling(viewModel::setTaskRemindersEnabled),
            )
        }

        item(key = "notif_sound") {
            SwitchRow(
                label = stringResource(Res.string.settings_notif_sound),
                description = stringResource(Res.string.settings_notif_sound_description),
                checked = state.notificationPrefs.soundEnabled,
                onCheckedChange = viewModel::setSoundEnabled,
            )
        }

        item(key = "notif_places") {
            PlacesSettingsSection(placesViewModel)
        }

        item(key = "notif_divider_places") {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        }

        item(key = "notif_divider_1") {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        }

        item(key = "notif_daily_header") {
            Text(
                text = stringResource(Res.string.settings_notif_daily_summary),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
            )
        }

        item(key = "notif_daily_summary") {
            SwitchRow(
                label = stringResource(Res.string.settings_notif_daily_enable),
                description = stringResource(Res.string.settings_notif_daily_enable_description),
                checked = state.notificationPrefs.dailySummaryEnabled,
                onCheckedChange = enabling(viewModel::setDailySummaryEnabled),
            )
        }

        if (state.notificationPrefs.dailySummaryEnabled) {
            item(key = "notif_daily_time") {
                TimePickerRow(
                    label = stringResource(Res.string.settings_notif_summary_time),
                    hour = state.notificationPrefs.dailySummaryHour,
                    minute = state.notificationPrefs.dailySummaryMinute,
                    onClick = { openDialog(SettingsDialog.DailySummaryTime) },
                )
            }
        }

        item(key = "notif_afternoon_enabled") {
            SwitchRow(
                label = stringResource(Res.string.settings_notif_afternoon),
                description = stringResource(Res.string.settings_notif_afternoon_description),
                checked = state.notificationPrefs.afternoonSummaryEnabled,
                onCheckedChange = enabling(viewModel::setAfternoonSummaryEnabled),
            )
        }

        if (state.notificationPrefs.afternoonSummaryEnabled) {
            item(key = "notif_afternoon_time") {
                TimePickerRow(
                    label = stringResource(Res.string.settings_notif_afternoon_time),
                    hour = state.notificationPrefs.afternoonSummaryHour,
                    minute = state.notificationPrefs.afternoonSummaryMinute,
                    onClick = { openDialog(SettingsDialog.AfternoonSummaryTime) },
                )
            }
        }

        item(key = "notif_overdue") {
            SwitchRow(
                label = stringResource(Res.string.settings_notif_overdue),
                description = stringResource(Res.string.settings_notif_overdue_description),
                checked = state.notificationPrefs.notifyOverdueEnabled,
                onCheckedChange = viewModel::setNotifyOverdueEnabled,
            )
        }

        item(key = "notif_due_today") {
            SwitchRow(
                label = stringResource(Res.string.settings_notif_due_today),
                description = stringResource(Res.string.settings_notif_due_today_description),
                checked = state.notificationPrefs.notifyDueTodayEnabled,
                onCheckedChange = viewModel::setNotifyDueTodayEnabled,
            )
        }

        item(key = "notif_upcoming") {
            SwitchRow(
                label = stringResource(Res.string.settings_notif_tomorrow),
                description = stringResource(Res.string.settings_notif_tomorrow_description),
                checked = state.notificationPrefs.notifyUpcomingEnabled,
                onCheckedChange = viewModel::setNotifyUpcomingEnabled,
            )
        }

        item(key = "notif_divider_app_icon") {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        }

        item(key = "notif_app_icon_header") {
            Text(
                text = stringResource(Res.string.settings_notif_app_icon),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
            )
        }

        item(key = "notif_app_icon_count") {
            AppIconCountSetting(
                checked = state.notificationPrefs.todayCountBadge,
                note = state.appIconCountNote,
                onCheckedChange = { on ->
                    viewModel.setTodayCountBadge(on)
                    if (on) {
                        permission.onFeatureEnabled()
                        permissionPlatform.requestBadges()
                    }
                },
                permissionPlatform = permissionPlatform,
            )
        }

        item(key = "notif_divider_reminder") {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        }

        item(key = "notif_reminder_header") {
            Text(
                text = stringResource(Res.string.settings_notif_default_reminder),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
            )
        }

        item(key = "notif_default_offset") {
            val offsetLabel = reminderOffsetOptions().firstOrNull {
                it.second == state.notificationPrefs.defaultReminderOffset
            }?.first ?: stringResource(Res.string.settings_reminder_none)
            SettingsValueRow(
                label = stringResource(Res.string.settings_notif_reminder_offset),
                value = offsetLabel,
                onClick = { openDialog(SettingsDialog.ReminderOffset) },
            )
        }

        if (state.notificationPrefs.defaultReminderOffset != 0) {
            item(key = "notif_default_relative") {
                val relativeLabel = reminderRelativeOptions().firstOrNull {
                    it.second == state.notificationPrefs.defaultReminderRelativeTo
                }?.first ?: stringResource(Res.string.settings_reminder_due_date)
                SettingsValueRow(
                    label = stringResource(Res.string.settings_notif_relative_to),
                    value = relativeLabel,
                    onClick = { openDialog(SettingsDialog.ReminderRelativeTo) },
                )
            }
        }

        item(key = "notif_divider_2") {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        }

        item(key = "notif_test_header") {
            Text(
                text = stringResource(Res.string.settings_notif_testing),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
            )
        }

        item(key = "notif_test") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                FilledTonalButton(onClick = viewModel::sendTestNotification) {
                    Text(stringResource(Res.string.settings_notif_send_test))
                }
            }
        }

        item(key = "notif_bottom_spacer") {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

/**
 * "Count on app icon" (this device only): the number of tasks on the Today list on the app icon
 * (`TodayBadge`). Under it the platform's [note], and on iOS, while badges are switched off for
 * Vicu in the system settings, a line that says so with the way there. Checked again on resume, so
 * it goes as soon as the user comes back with badges on.
 */
@Composable
private fun AppIconCountSetting(
    checked: Boolean,
    note: UiText?,
    onCheckedChange: (Boolean) -> Unit,
    permissionPlatform: NotificationPermissionPlatform,
) {
    fun badgesBlocked() = permissionPlatform.isGranted() && !permissionPlatform.badgesAllowed()
    var blocked by remember { mutableStateOf(badgesBlocked()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) blocked = badgesBlocked()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // The system answers a request for badges a moment later: read again after it.
    LaunchedEffect(checked) {
        blocked = badgesBlocked()
        delay(BADGE_RECHECK_MS)
        blocked = badgesBlocked()
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        SwitchRow(
            label = stringResource(Res.string.settings_notif_count_on_icon),
            description = stringResource(Res.string.settings_notif_count_on_icon_description),
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
        if (note != null) {
            Text(
                text = note.text(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            )
        }
        if (checked && blocked) {
            Text(
                text = stringResource(Res.string.settings_notif_badges_off),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            TextButton(
                onClick = permissionPlatform::openSystemSettings,
                modifier = Modifier.padding(start = 4.dp),
            ) {
                Text(stringResource(Res.string.settings_notif_open_settings))
            }
        }
    }
}

private const val BADGE_RECHECK_MS = 1_000L
