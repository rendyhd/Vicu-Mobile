package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.data.local.LatestRelease
import com.rendyhd.vicu.data.local.UpdatePrefs
import com.rendyhd.vicu.data.local.UpdatePrefsStore
import com.rendyhd.vicu.util.AppVersion
import com.rendyhd.vicu.util.InstallSource
import com.rendyhd.vicu.util.Logger
import com.rendyhd.vicu.util.TimeSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Instant

/** What Settings, About and the notice show about updates. */
data class UpdatesState(
    val source: InstallSource,
    val currentVersion: String,
    val autoCheck: Boolean = true,
    val checking: Boolean = false,
    /** When a check last reached GitHub; null for never. */
    val lastCheckedAt: Instant? = null,
    /** The last check could not reach GitHub or read its answer. */
    val failed: Boolean = false,
    val latest: LatestRelease? = null,
    val skippedVersion: String? = null,
    val announcedVersion: String? = null,
) {
    /** The newer version this install can get from GitHub, or null. */
    val available: LatestRelease?
        get() = latest?.takeIf { source.checksGitHub && AppVersion.isNewer(currentVersion, it.version) }

    val isSkipped: Boolean get() = available != null && available?.version == skippedVersion

    /** The dot on the drawer's Settings entry and the About tab. */
    val showsDot: Boolean get() = available != null && !isSkipped

    /** A version the snackbar has not announced yet (once per version). */
    val toAnnounce: LatestRelease? get() = available?.takeIf { !isSkipped && it.version != announcedVersion }
}

/**
 * The update check of Settings, About (issue 123). Only an install from GitHub looks: it reads
 * GitHub's latest release of Vicu-Mobile when About asks and, with "Tell me about new versions"
 * on, at most once a day while the app is open ([checkIfDue]). Google Play, the App Store and
 * TestFlight update the app themselves; checking GitHub there would announce versions the store
 * does not have yet. The request carries only "Vicu/<version>" as its User-Agent.
 */
class AppUpdates(
    engine: HttpClientEngine,
    private val store: UpdatePrefsStore,
    private val time: TimeSource,
    private val scope: CoroutineScope,
    val source: InstallSource,
    private val currentVersion: String,
) {
    private val http = HttpClient(engine) {
        install(HttpTimeout) {
            requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS
            connectTimeoutMillis = REQUEST_TIMEOUT_MILLIS
        }
        expectSuccess = false
        followRedirects = true
    }
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val checking = MutableStateFlow(false)
    private val failed = MutableStateFlow(false)

    /** The last attempt in this run, so a failing network is not asked again on every resume. */
    private var lastAttemptMillis = 0L

    val state: StateFlow<UpdatesState> = combine(store.prefs, checking, failed) { prefs, isChecking, hasFailed ->
        stateOf(prefs).copy(checking = isChecking, failed = hasFailed)
    }.stateIn(scope, SharingStarted.Lazily, UpdatesState(source, currentVersion))

    private fun stateOf(prefs: UpdatePrefs) = UpdatesState(
        source = source,
        currentVersion = currentVersion,
        autoCheck = prefs.autoCheck,
        lastCheckedAt = prefs.lastCheckMillis.takeIf { it > 0 }?.let { Instant.fromEpochMilliseconds(it) },
        latest = prefs.latest,
        skippedVersion = prefs.skippedVersion,
        announcedVersion = prefs.announcedVersion,
    )

    /** Check now, from About's Check now. Returns the check, or null when this install never checks. */
    fun checkNow(): Job? {
        if (!source.checksGitHub) return null
        return scope.launch { check() }
    }

    /** Called when the app comes to the front: checks when the switch is on and a day has passed. */
    fun checkIfDue(): Job? {
        if (!source.checksGitHub) return null
        return scope.launch {
            val prefs = store.prefs.first()
            val now = time.now().toEpochMilliseconds()
            if (!prefs.autoCheck) return@launch
            if (now - prefs.lastCheckMillis < CHECK_INTERVAL_MILLIS) return@launch
            if (now - lastAttemptMillis < RETRY_INTERVAL_MILLIS) return@launch
            check()
        }
    }

    /** Reads GitHub's latest release; returns whether it got an answer. */
    suspend fun check(): Boolean {
        if (!source.checksGitHub) return false
        return mutex.withLock {
            checking.value = true
            lastAttemptMillis = time.now().toEpochMilliseconds()
            try {
                val latest = fetchLatest()
                store.saveCheck(time.now().toEpochMilliseconds(), latest)
                failed.value = false
                true
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Logger.w(TAG, "Update check failed: ${e.message}")
                failed.value = true
                false
            } finally {
                checking.value = false
            }
        }
    }

    private suspend fun fetchLatest(): LatestRelease {
        val response = http.get(LATEST_RELEASE_URL) {
            header(HttpHeaders.Accept, "application/vnd.github+json")
            header(HttpHeaders.UserAgent, if (currentVersion.isEmpty()) "Vicu" else "Vicu/$currentVersion")
        }
        if (!response.status.isSuccess()) error("GitHub answered ${response.status.value}")
        val release = json.decodeFromString(GitHubRelease.serializer(), response.bodyAsText())
        return release.toLatest()
    }

    fun setAutoCheck(on: Boolean): Job =
        scope.launch {
            store.setAutoCheck(on)
            if (on) checkIfDue()?.join()
        }

    fun skip(version: String) {
        scope.launch { store.setSkipped(version) }
    }

    fun announced(version: String) {
        scope.launch { store.setAnnounced(version) }
    }

    private val _aboutRequested = MutableStateFlow(false)

    /** The notice's "What's new" asks Settings to open on its About tab; Settings takes it with [aboutShown]. */
    val aboutRequested: StateFlow<Boolean> = _aboutRequested

    fun requestAbout() {
        _aboutRequested.value = true
    }

    fun aboutShown() {
        _aboutRequested.value = false
    }

    companion object {
        private const val TAG = "AppUpdates"
        const val REPOSITORY = "rendyhd/Vicu-Mobile"
        const val LATEST_RELEASE_URL = "https://api.github.com/repos/$REPOSITORY/releases/latest"
        const val CHECK_INTERVAL_MILLIS = 24L * 60 * 60 * 1000
        private const val RETRY_INTERVAL_MILLIS = 60L * 60 * 1000
        private const val REQUEST_TIMEOUT_MILLIS = 15_000L
    }
}

@Serializable
internal data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    @SerialName("html_url") val htmlUrl: String = "",
    val body: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
) {
    fun toLatest(): LatestRelease {
        val version = tagName.trim().removePrefix("v").removePrefix("V")
        require(version.isNotEmpty()) { "The release has no version" }
        val apk = assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) && !it.name.contains("debug", ignoreCase = true) }
        val page = htmlUrl.ifEmpty { "https://github.com/${AppUpdates.REPOSITORY}/releases/tag/$tagName" }
        return LatestRelease(
            version = version,
            pageUrl = page,
            downloadUrl = apk?.downloadUrl?.takeIf { it.isNotBlank() } ?: page,
            notes = body.orEmpty(),
            publishedAt = publishedAt.orEmpty(),
        )
    }
}

@Serializable
internal data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
)
