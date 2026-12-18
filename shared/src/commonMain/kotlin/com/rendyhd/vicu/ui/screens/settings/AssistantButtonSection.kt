package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Headset
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.SettingsVoice
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.settings_assistant_button
import com.rendyhd.vicu.resources.settings_assistant_button_add
import com.rendyhd.vicu.resources.settings_assistant_button_add_description
import com.rendyhd.vicu.resources.settings_assistant_button_allow_bt
import com.rendyhd.vicu.resources.settings_assistant_button_allow_mic
import com.rendyhd.vicu.resources.settings_assistant_button_app
import com.rendyhd.vicu.resources.settings_assistant_button_app_none
import com.rendyhd.vicu.resources.settings_assistant_button_bt_denied
import com.rendyhd.vicu.resources.settings_assistant_button_bt_needed
import com.rendyhd.vicu.resources.settings_assistant_button_change
import com.rendyhd.vicu.resources.settings_assistant_button_diagnostics
import com.rendyhd.vicu.resources.settings_assistant_button_diagnostics_copy_label
import com.rendyhd.vicu.resources.settings_assistant_button_diagnostics_description
import com.rendyhd.vicu.resources.settings_assistant_button_diagnostics_title
import com.rendyhd.vicu.resources.settings_assistant_button_headset
import com.rendyhd.vicu.resources.settings_assistant_button_headset_not_chosen
import com.rendyhd.vicu.resources.settings_assistant_button_headset_other
import com.rendyhd.vicu.resources.settings_assistant_button_headset_vicu
import com.rendyhd.vicu.resources.settings_assistant_button_lock
import com.rendyhd.vicu.resources.settings_assistant_button_lock_description
import com.rendyhd.vicu.resources.settings_assistant_button_lock_mic_denied
import com.rendyhd.vicu.resources.settings_assistant_button_lock_needs_mic
import com.rendyhd.vicu.resources.settings_assistant_button_lock_needs_model
import com.rendyhd.vicu.resources.settings_assistant_button_lock_no_local_speech
import com.rendyhd.vicu.resources.settings_assistant_button_open_app_settings
import com.rendyhd.vicu.resources.settings_assistant_button_open_hearing
import com.rendyhd.vicu.resources.settings_assistant_button_pressed
import com.rendyhd.vicu.resources.settings_assistant_button_read_back
import com.rendyhd.vicu.resources.settings_assistant_button_read_back_description
import com.rendyhd.vicu.resources.settings_assistant_button_set_up
import com.rendyhd.vicu.resources.settings_assistant_button_talk
import com.rendyhd.vicu.resources.settings_assistant_button_talk_description
import com.rendyhd.vicu.resources.settings_assistant_button_tones
import com.rendyhd.vicu.resources.settings_assistant_button_vibrate
import com.rendyhd.vicu.voice.AssistantButtonPrefs
import com.rendyhd.vicu.voice.AssistantPress
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** What Settings shows about Vicu as the phone's assistant, read again whenever the screen comes back. */
data class AssistantButtonStatus(
    /** The label of the app that holds the digital assistant role; null when none does. */
    val assistantApp: String? = null,
    val vicuIsAssistant: Boolean = false,
    /** The app a headset's voice button starts; null when the phone asks each time. */
    val headsetApp: String? = null,
    /** Package name of [headsetApp], so Settings can open its App info to clear defaults. */
    val headsetPackage: String? = null,
    val vicuAnswersHeadset: Boolean = false,
    /** Android 12+: Nearby devices (`BLUETOOTH_CONNECT`) is not granted yet for Bluetooth headset mic routing. */
    val bluetoothNeeded: Boolean = false,
    /** Android 12+: Nearby devices was refused (so app settings is needed rather than the runtime prompt). */
    val bluetoothDenied: Boolean = false,
    /** The native speech engine can run on this device. */
    val localSpeechAvailable: Boolean = true,
    /** A local speech model is chosen and on the device: the only way to listen over the lock screen. */
    val localModel: Boolean = false,
    val micGranted: Boolean = false,
    /** The microphone was refused (so Android settings is needed rather than the runtime prompt). */
    val micDenied: Boolean = false,
)

/**
 * The platform side of the assistant button (Android only: iOS has Siri and the Control Center
 * control, so nothing binds it there and the section does not show).
 */
interface AssistantButtonPlatform {
    suspend fun status(): AssistantButtonStatus

    /** The system's Default apps screen, where the digital assistant app is chosen. */
    fun openDefaultApps()

    /** Starts what a headset's voice button starts, so the phone asks once which app answers it. */
    fun setUpHeadset()

    /** Opens App info for [packageName] so the user can clear its default for the headset button. */
    fun openAppInfo(packageName: String)

    /** Asks the system for the microphone permission directly from Settings. */
    fun requestMicrophone(onResult: (Boolean) -> Unit)

    /** Opens Vicu's App info screen so the user can allow the microphone while using the app. */
    fun openMicrophoneSettings()

    /** Asks Android 12+ for Nearby devices (`BLUETOOTH_CONNECT`) directly from Settings. */
    fun requestBluetooth(onResult: (Boolean) -> Unit)

    /** Reads privacy-safe audio/timing diagnostics for recent assistant button presses. */
    suspend fun readDiagnostics(): String

    /** Clears recorded assistant button diagnostic runs from memory. */
    fun clearDiagnostics()
}

/** Settings, Input, Assistant button. */
internal fun LazyListScope.assistantButtonSection(
    platform: AssistantButtonPlatform,
    prefs: AssistantButtonPrefs,
    viewModel: SettingsViewModel,
    onOpenHearing: () -> Unit,
) {
    item(key = "assistant_button_header") {
        SectionHeader(icon = Icons.Outlined.SettingsVoice, title = stringResource(Res.string.settings_assistant_button))
    }
    item(key = "assistant_button_rows") {
        var status by remember { mutableStateOf<AssistantButtonStatus?>(null) }
        var showDiagnostics by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { scope.launch { status = platform.status() } }
        val current = status ?: AssistantButtonStatus()
        Column(Modifier.fillMaxWidth()) {
            AssistantRow(
                icon = Icons.Outlined.Headset,
                title = stringResource(Res.string.settings_assistant_button_app),
                description = current.assistantApp ?: stringResource(Res.string.settings_assistant_button_app_none),
            ) {
                OutlinedButton(onClick = platform::openDefaultApps) { Text(stringResource(Res.string.settings_assistant_button_change)) }
            }
            AssistantRow(
                icon = Icons.Outlined.Headphones,
                title = stringResource(Res.string.settings_assistant_button_headset),
                description = when {
                    current.vicuAnswersHeadset -> stringResource(Res.string.settings_assistant_button_headset_vicu)
                    current.headsetApp != null -> stringResource(Res.string.settings_assistant_button_headset_other, current.headsetApp)
                    else -> stringResource(Res.string.settings_assistant_button_headset_not_chosen)
                },
            ) {
                val holderPackage = current.headsetPackage
                if (holderPackage != null) {
                    OutlinedButton(onClick = { platform.openAppInfo(holderPackage) }) {
                        Text(stringResource(Res.string.settings_assistant_button_change))
                    }
                } else {
                    OutlinedButton(onClick = platform::setUpHeadset) {
                        Text(stringResource(Res.string.settings_assistant_button_set_up))
                    }
                }
            }
            if (status != null && current.bluetoothNeeded) {
                Text(
                    stringResource(
                        if (current.bluetoothDenied) {
                            Res.string.settings_assistant_button_bt_denied
                        } else {
                            Res.string.settings_assistant_button_bt_needed
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 56.dp, end = 16.dp),
                )
                TextButton(
                    onClick = {
                        if (current.bluetoothDenied) {
                            platform.openMicrophoneSettings()
                        } else {
                            platform.requestBluetooth { scope.launch { status = platform.status() } }
                        }
                    },
                    modifier = Modifier.padding(start = 52.dp),
                ) {
                    Text(
                        stringResource(
                            if (current.bluetoothDenied) {
                                Res.string.settings_assistant_button_open_app_settings
                            } else {
                                Res.string.settings_assistant_button_allow_bt
                            },
                        ),
                    )
                }
            }

            Text(
                stringResource(Res.string.settings_assistant_button_pressed),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
            )
            PressChoice(
                title = stringResource(Res.string.settings_assistant_button_add),
                description = stringResource(Res.string.settings_assistant_button_add_description),
                selected = prefs.press == AssistantPress.ADD_TASK,
                onSelect = { viewModel.setAssistantPress(AssistantPress.ADD_TASK) },
            )
            PressChoice(
                title = stringResource(Res.string.settings_assistant_button_talk),
                description = stringResource(Res.string.settings_assistant_button_talk_description),
                selected = prefs.press == AssistantPress.TALK_TO_ASK,
                onSelect = { viewModel.setAssistantPress(AssistantPress.TALK_TO_ASK) },
            )

            val lockNote = when {
                status == null -> null
                !current.localSpeechAvailable -> Res.string.settings_assistant_button_lock_no_local_speech
                !current.localModel -> Res.string.settings_assistant_button_lock_needs_model
                current.micDenied -> Res.string.settings_assistant_button_lock_mic_denied
                !current.micGranted -> Res.string.settings_assistant_button_lock_needs_mic
                else -> null
            }
            AssistantSwitch(
                icon = Icons.Outlined.Lock,
                title = stringResource(Res.string.settings_assistant_button_lock),
                description = stringResource(lockNote ?: Res.string.settings_assistant_button_lock_description),
                checked = prefs.overLockScreen,
                onCheckedChange = viewModel::setAssistantOverLockScreen,
            )
            when (lockNote) {
                Res.string.settings_assistant_button_lock_needs_model -> {
                    TextButton(onClick = onOpenHearing, modifier = Modifier.padding(start = 52.dp)) {
                        Text(stringResource(Res.string.settings_assistant_button_open_hearing))
                    }
                }
                Res.string.settings_assistant_button_lock_needs_mic -> {
                    TextButton(
                        onClick = { platform.requestMicrophone { scope.launch { status = platform.status() } } },
                        modifier = Modifier.padding(start = 52.dp),
                    ) {
                        Text(stringResource(Res.string.settings_assistant_button_allow_mic))
                    }
                }
                Res.string.settings_assistant_button_lock_mic_denied -> {
                    TextButton(
                        onClick = platform::openMicrophoneSettings,
                        modifier = Modifier.padding(start = 52.dp),
                    ) {
                        Text(stringResource(Res.string.settings_assistant_button_open_app_settings))
                    }
                }
                else -> Unit
            }
            AssistantSwitch(
                icon = Icons.Outlined.MusicNote,
                title = stringResource(Res.string.settings_assistant_button_tones),
                description = null,
                checked = prefs.tones,
                onCheckedChange = viewModel::setAssistantTones,
            )
            AssistantSwitch(
                icon = Icons.Outlined.Vibration,
                title = stringResource(Res.string.settings_assistant_button_vibrate),
                description = null,
                checked = prefs.vibrate,
                onCheckedChange = viewModel::setAssistantVibrate,
            )
            AssistantSwitch(
                icon = Icons.Outlined.RecordVoiceOver,
                title = stringResource(Res.string.settings_assistant_button_read_back),
                description = stringResource(Res.string.settings_assistant_button_read_back_description),
                checked = prefs.readBack,
                onCheckedChange = viewModel::setAssistantReadBack,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(onClick = { showDiagnostics = true })
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.BugReport,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.settings_assistant_button_diagnostics), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(Res.string.settings_assistant_button_diagnostics_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (showDiagnostics) {
            LogTextDialog(
                title = stringResource(Res.string.settings_assistant_button_diagnostics_title),
                copyLabel = stringResource(Res.string.settings_assistant_button_diagnostics_copy_label),
                read = platform::readDiagnostics,
                newestLast = true,
                onClear = platform::clearDiagnostics,
                onDismiss = { showDiagnostics = false },
            )
        }
    }
    item(key = "assistant_button_divider") { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }
}

@Composable
private fun AssistantRow(icon: ImageVector, title: String, description: String?, trailing: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

@Composable
private fun AssistantSwitch(
    icon: ImageVector,
    title: String,
    description: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun PressChoice(title: String, description: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // In line with the icons of the other rows.
        Row(Modifier.size(24.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
            RadioButton(selected = selected, onClick = null)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
