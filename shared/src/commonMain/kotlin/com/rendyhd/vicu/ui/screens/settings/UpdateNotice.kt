package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.rendyhd.vicu.data.repository.AppUpdates
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.about_notice_action
import com.rendyhd.vicu.resources.about_update_available
import com.rendyhd.vicu.util.AppMessages
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject

/**
 * The gentle notice of a new version (issue 123), for an install from GitHub: each time the app
 * comes to the front it checks GitHub when a day has passed ([AppUpdates.checkIfDue]), and a
 * version it has not announced yet gets one app-wide message, "Vicu 3.0.3 is available", whose
 * What's new opens Settings, About ([onOpenAbout]). The dots on the drawer's Settings entry and
 * the About tab stay until the update is installed or skipped. No system notification.
 */
@Composable
fun UpdateNotice(enabled: Boolean, onOpenAbout: () -> Unit) {
    if (!enabled) return
    val updates: AppUpdates = koinInject()
    if (!updates.source.checksGitHub) return
    val messages: AppMessages = koinInject()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(updates, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            updates.checkIfDue()
            updates.state
                .map { it.toAnnounce }
                .distinctUntilChanged()
                .collect { release ->
                    if (release == null) return@collect
                    updates.announced(release.version)
                    messages.post(
                        message = UiText.Res(Res.string.about_update_available, release.version),
                        action = UiText.Res(Res.string.about_notice_action),
                    ) {
                        updates.requestAbout()
                        onOpenAbout()
                    }
                }
        }
    }
}
