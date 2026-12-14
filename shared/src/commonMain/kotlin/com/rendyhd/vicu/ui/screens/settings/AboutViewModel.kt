package com.rendyhd.vicu.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rendyhd.vicu.auth.TokenStorage
import com.rendyhd.vicu.data.local.LatestRelease
import com.rendyhd.vicu.data.remote.api.VikunjaApiService
import com.rendyhd.vicu.data.repository.AppUpdates
import com.rendyhd.vicu.data.repository.UpdatesState
import com.rendyhd.vicu.util.BuildInfo
import com.rendyhd.vicu.util.InstallSource
import com.rendyhd.vicu.util.ReleaseNotes
import com.rendyhd.vicu.util.ReleaseNotesSource
import com.rendyhd.vicu.util.deviceName
import com.rendyhd.vicu.util.operatingSystemDescription
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AboutUiState(
    val versionName: String,
    val buildNumber: String,
    val updates: UpdatesState,
    /** The installed version's notes (or the newest the app carries, see [installedNotesVersion]). */
    val installedNotes: ReleaseNotes,
    val installedNotesVersion: String,
    /** The newer version's notes, from its GitHub release; null without one. */
    val newerNotes: ReleaseNotes? = null,
    val serverUrl: String = "",
    /** Vikunja's version from the server's `info`; empty until it answers. */
    val serverVersion: String = "",
) {
    val source: InstallSource get() = updates.source

    /** When the installed version was released, known only from a GitHub check of that same version. */
    val installedReleasedAt: String
        get() = updates.latest?.takeIf { it.version == installedNotesVersion }?.publishedAt.orEmpty()
}

/**
 * Settings, About (issue 123): the version and where it came from, the update check
 * ([AppUpdates]), the release notes the app carries ([ReleaseNotesSource]) and the details a bug
 * report needs.
 */
class AboutViewModel(
    private val updates: AppUpdates,
    private val tokenStorage: TokenStorage,
    private val api: VikunjaApiService,
) : ViewModel() {
    private val installedNotes = ReleaseNotes.parse(ReleaseNotesSource.markdown)
    private val server = MutableStateFlow("" to "")

    /** Parsed once per release text rather than on every state change. */
    private var parsedFor: LatestRelease? = null
    private var parsed: ReleaseNotes? = null

    val uiState: StateFlow<AboutUiState> = combine(updates.state, server) { u, (url, version) ->
        AboutUiState(
            versionName = BuildInfo.versionName,
            buildNumber = BuildInfo.buildNumber,
            updates = u,
            installedNotes = installedNotes,
            installedNotesVersion = installedNotes.version.ifEmpty { ReleaseNotesSource.VERSION },
            newerNotes = u.available?.let(::notesOf),
            serverUrl = url,
            serverVersion = version,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial())

    private fun initial() = AboutUiState(
        versionName = BuildInfo.versionName,
        buildNumber = BuildInfo.buildNumber,
        updates = updates.state.value,
        installedNotes = installedNotes,
        installedNotesVersion = installedNotes.version.ifEmpty { ReleaseNotesSource.VERSION },
    )

    private fun notesOf(release: LatestRelease): ReleaseNotes {
        if (release != parsedFor) {
            parsedFor = release
            parsed = ReleaseNotes.parse(release.notes).let { if (it.version.isEmpty()) it.copy(version = release.version) else it }
        }
        return parsed ?: ReleaseNotes.EMPTY
    }

    init {
        viewModelScope.launch {
            val url = tokenStorage.getVikunjaUrl().orEmpty()
            server.value = url to ""
            if (url.isEmpty()) return@launch
            val version = try {
                api.getServerInfo().version
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ""
            }
            server.value = url to version.removePrefix("v")
        }
    }

    fun checkNow() {
        updates.checkNow()
    }

    fun setAutoCheck(on: Boolean) {
        updates.setAutoCheck(on)
    }

    fun skip(version: String) = updates.skip(version)

    /** The text "Copy details for a bug report" puts on the clipboard. */
    fun bugReportDetails(): String {
        val state = uiState.value
        val version = if (state.buildNumber.isEmpty()) state.versionName else "${state.versionName} (${state.buildNumber})"
        return buildList {
            add("Vicu $version") // i18n-ignore: written for the issue tracker, which is in English
            add(sourceForReport(state.source))
            add("${operatingSystemDescription()}, ${deviceName()}")
            if (state.serverVersion.isNotEmpty()) add("Vikunja ${state.serverVersion}") // i18n-ignore: as above
        }.joinToString("\n")
    }

    private fun sourceForReport(source: InstallSource): String = when (source) {
        // i18n-ignore: the bug report is read in the issue tracker, which is in English
        InstallSource.GITHUB -> "Installed from GitHub"
        InstallSource.GOOGLE_PLAY -> "Installed from Google Play" // i18n-ignore: as above
        InstallSource.APP_STORE -> "Installed from the App Store" // i18n-ignore: as above
        InstallSource.TESTFLIGHT -> "Installed from TestFlight" // i18n-ignore: as above
        InstallSource.TEST_BUILD -> "Test build" // i18n-ignore: as above
    }
}
