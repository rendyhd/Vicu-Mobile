package com.rendyhd.vicu.ui.screens.settings

import com.rendyhd.vicu.ios.BackgroundActivityLog
import com.rendyhd.vicu.notification.IosNotificationScheduler
import com.rendyhd.vicu.permission.NotificationPermissionPlatform
import com.rendyhd.vicu.widget.IosWidgetSnapshots
import com.rendyhd.vicu.worker.SyncRequester
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.settings_msg_test_sent
import com.rendyhd.vicu.resources.settings_quick_add_hint_ios
import com.rendyhd.vicu.i18n.UiText

/** The iOS side of Settings. */
class IosSettingsHooks(
    private val syncRequester: () -> SyncRequester,
    private val notifications: () -> IosNotificationScheduler,
    private val permission: NotificationPermissionPlatform,
    private val backgroundLog: BackgroundActivityLog,
    private val widgets: () -> IosWidgetSnapshots,
) : PlatformSettingsHooks {
    // The Control Center control takes the tile's place on iOS.
    override val supportsQuickAddTile: Boolean = false

    override val quickAddHint: UiText = UiText.Res(Res.string.settings_quick_add_hint_ios)

    override fun updateWidgets() {
        widgets().requestWrite()
        notifications().requestReplan()
    }

    override fun scheduleSync(enabled: Boolean) {
        if (enabled) syncRequester().request()
    }

    /** The summaries are planned with the other notifications, from the settings as they are now. */
    override fun scheduleDailySummary(slot: String, enabled: Boolean, hour: Int, minute: Int) {
        notifications().requestReplan()
    }

    override fun sendTestNotification(): UiText? {
        if (!permission.isGranted()) throw NotificationPermissionMissingException()
        notifications().sendTest()
        return UiText.Res(Res.string.settings_msg_test_sent)
    }

    override fun requestQuickAddTile(onResult: (UiText) -> Unit) {}

    override fun triggerImmediateSync() {
        syncRequester().request()
    }

    override val hasBackgroundActivityLog: Boolean = true

    override suspend fun readBackgroundActivityLog(): String = backgroundLog.read()
}
