package com.rendyhd.vicu.ui.screens.settings

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.settings_app_icon_note_android
import com.rendyhd.vicu.resources.settings_msg_test_sent
import com.rendyhd.vicu.resources.settings_msg_tile_added
import com.rendyhd.vicu.resources.settings_msg_tile_already
import com.rendyhd.vicu.resources.settings_msg_tile_failed
import com.rendyhd.vicu.resources.settings_msg_tile_howto
import com.rendyhd.vicu.resources.settings_msg_tile_not_added

/**
 * Texts the platform hooks hand back. The app module reads no resources itself (the catalog is in
 * the shared module), so it takes them from here.
 */
object SettingsHookTexts {
    val appIconCountNoteAndroid: UiText get() = UiText.Res(Res.string.settings_app_icon_note_android)
    val testNotificationSent: UiText get() = UiText.Res(Res.string.settings_msg_test_sent)
    val tileHowTo: UiText get() = UiText.Res(Res.string.settings_msg_tile_howto)
    val tileAdded: UiText get() = UiText.Res(Res.string.settings_msg_tile_added)
    val tileAlreadyAdded: UiText get() = UiText.Res(Res.string.settings_msg_tile_already)
    val tileNotAdded: UiText get() = UiText.Res(Res.string.settings_msg_tile_not_added)
    val tileFailed: UiText get() = UiText.Res(Res.string.settings_msg_tile_failed)
}

/** Thrown by [PlatformSettingsHooks.sendTestNotification] when the notification permission is missing. */
class NotificationPermissionMissingException : Exception("Notification permission not granted")

interface PlatformSettingsHooks {
    val supportsQuickAddTile: Boolean

    /**
     * Where the platform without a quick-add tile offers quick add instead (the iOS Control
     * Center control), shown in Settings in place of the tile; null shows nothing.
     */
    val quickAddHint: UiText? get() = null

    /**
     * Said under "Count on app icon" in Settings, Notifications: how this platform shows the count
     * (Android: a silent notification, which some launchers show as a dot); null says nothing.
     */
    val appIconCountNote: UiText? get() = null

    /** The task list widget has a microphone button that Settings can hide (Android). */
    val hasWidgetVoiceButton: Boolean get() = false

    fun updateWidgets()
    fun scheduleSync(enabled: Boolean)
    fun scheduleDailySummary(slot: String, enabled: Boolean, hour: Int, minute: Int)
    fun sendTestNotification(): UiText?
    fun requestQuickAddTile(onResult: (UiText) -> Unit)
    fun triggerImmediateSync()

    /**
     * A record of the work the platform ran in the background (iOS decides when its background
     * refresh runs), shown in Settings when there is one.
     */
    val hasBackgroundActivityLog: Boolean get() = false

    suspend fun readBackgroundActivityLog(): String = ""
}
