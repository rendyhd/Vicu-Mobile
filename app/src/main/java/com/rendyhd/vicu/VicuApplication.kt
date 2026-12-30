package com.rendyhd.vicu

import com.rendyhd.vicu.util.DateWords
import com.rendyhd.vicu.i18n.loadDateWords
import android.content.res.Configuration
import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.rendyhd.vicu.auth.AuthDebugLog
import com.rendyhd.vicu.auth.AuthManager
import com.rendyhd.vicu.location.LocationReminderCoordinator
import com.rendyhd.vicu.notification.NotificationChannelManager
import com.rendyhd.vicu.util.BuildInfo
import com.rendyhd.vicu.util.DayChangeReceiver
import com.rendyhd.vicu.data.repository.WeekStartPreferences
import com.rendyhd.vicu.data.repository.WhenChoicesPreferences
import com.rendyhd.vicu.util.DayClock
import com.rendyhd.vicu.util.NetworkMonitor
import com.rendyhd.vicu.widget.WidgetUpdateScheduler
import com.rendyhd.vicu.worker.RoutineMaintenanceScheduler
import com.rendyhd.vicu.worker.SyncScheduler
import com.rendyhd.vicu.util.reconnections
import com.rendyhd.vicu.voice.LauncherShortcuts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.androidx.workmanager.koin.workManagerFactory
import com.rendyhd.vicu.di.androidAppModules
import com.rendyhd.vicu.di.sharedModules

class VicuApplication : Application(), SingletonImageLoader.Factory, KoinComponent {

    private val notificationChannelManager: NotificationChannelManager by inject()
    private val imageLoader: ImageLoader by inject()
    private val dayClock: DayClock by inject()
    private val weekStartPreferences: WeekStartPreferences by inject()
    private val whenChoicesPreferences: WhenChoicesPreferences by inject()
    private val networkMonitor: NetworkMonitor by inject()
    private val authManager: AuthManager by inject()
    private val appScope: CoroutineScope by inject()
    private val locationReminders: LocationReminderCoordinator by inject()

    override fun onCreate() {
        super.onCreate()
        // Tell the shared module which build this is before anything logs or builds the HTTP
        // client: release builds get no request logging, no debug logs and no auth log file.
        BuildInfo.configure(
            isDebug = BuildConfig.DEBUG,
            versionName = BuildConfig.VERSION_NAME,
            buildNumber = BuildConfig.VERSION_CODE.toString(),
        )
        AuthDebugLog.init(this)
        startKoin {
            androidContext(this@VicuApplication)
            workManagerFactory()
            modules(sharedModules + androidAppModules)
        }
        notificationChannelManager.createChannels()
        // The date words ("Today", "3 days ago") of widgets and other text off the screens, in the
        // language the app is shown in; the screens read their own (contract section 28).
        refreshDateWords()
        LauncherShortcuts.publish(this)
        DayChangeReceiver.register(this, dayClock)
        // Every ClockDay carries the account's week start from here on (contract section 2.1).
        dayClock.follow(weekStartPreferences.weekStart)
        // The quick-add parser reads the account's times of day (contract section 5.6).
        whenChoicesPreferences.follow(appScope)
        // Location reminders: follow changes from now on, and hand the regions over again (Play
        // services forgets them after a reboot and when location was off).
        locationReminders.start()
        appScope.launch { locationReminders.replan(force = true) }
        appScope.launch {
            // Only for an account: sign-out cancels the account's background work, and scheduling
            // it again at every start would undo that. Signing in schedules it (MainActivity).
            if (!authManager.getVikunjaUrl().isNullOrBlank()) {
                WidgetUpdateScheduler.schedulePeriodicRefresh(this@VicuApplication)
                RoutineMaintenanceScheduler.schedule(this@VicuApplication)
            }
        }
        // A sync that failed while the device was offline waits out its backoff, minutes to hours,
        // even after the network is back. Start it as soon as the network returns instead.
        appScope.launch {
            networkMonitor.isOnline.reconnections().collect {
                if (!authManager.getVikunjaUrl().isNullOrBlank()) {
                    SyncScheduler.enqueueWhenOnline(this@VicuApplication)
                }
            }
        }
    }

    // The app's language changed in the system's settings (or the device's, which it follows).
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshDateWords()
    }

    private fun refreshDateWords() {
        appScope.launch {
            // Keep loadDateWords() off Main. Compose Resources keeps its strings behind a shared
            // AsyncCache: getOrLoad() holds the cache mutex, starts the read on the caller's
            // dispatcher, and waits for that read. If that dispatcher is Main, the read is queued
            // on the main looper. The first composition's stringResource() can then ask for the
            // same cache while blocking Main in runBlocking, leaving the queued read with no thread
            // to run on. Main waits for the read and the read waits for Main, which is a deadlock.
            // The app never draws its first frame and stays on the white splash. 
            // 
            // Loading on IO lets the read finish there, and the outer appScope coroutine still 
            // resumes on Main to publish DateWords.current.
            runCatching {
                withContext(Dispatchers.IO) { loadDateWords() }
            }.onSuccess { DateWords.current = it }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader
}
