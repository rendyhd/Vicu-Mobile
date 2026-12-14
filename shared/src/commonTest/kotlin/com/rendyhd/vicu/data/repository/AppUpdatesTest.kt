package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.data.local.UpdatePrefsStore
import com.rendyhd.vicu.util.FixedTimeSource
import com.rendyhd.vicu.util.InstallSource
import com.rendyhd.vicu.util.TimeSource
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class AppUpdatesTest {
    private val release = """
        {"tag_name":"v3.0.3","html_url":"https://github.com/rendyhd/Vicu-Mobile/releases/tag/v3.0.3",
         "body":"# Vicu 3.0.3\n\n### New\n\n- **An About page.** In Settings.",
         "published_at":"2026-12-16T10:00:00Z",
         "assets":[{"name":"vicu-3.0.3.aab","browser_download_url":"https://x/vicu.aab"},
                   {"name":"vicu-3.0.3.apk","browser_download_url":"https://x/vicu.apk"}]}
    """.trimIndent()

    private var requests = 0
    private var lastUserAgent: String? = null
    private var status = HttpStatusCode.OK

    private val engine = MockEngine { request ->
        requests++
        lastUserAgent = request.headers[HttpHeaders.UserAgent]
        respond(release, status, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    private class MovableTime(var now: Instant) : TimeSource {
        override fun now(): Instant = now
        override fun zone(): TimeZone = TimeZone.UTC
    }

    private fun TestScope.updates(
        source: InstallSource = InstallSource.GITHUB,
        version: String = "3.0.2",
        time: TimeSource = FixedTimeSource(Instant.parse("2026-12-15T09:00:00Z"), TimeZone.UTC),
        store: UpdatePrefsStore = UpdatePrefsStore(InMemoryPreferencesDataStore()),
        scope: CoroutineScope = backgroundScope,
    ) = AppUpdates(engine, store, time, scope, source, version)

    @Test
    fun aCheckFindsTheNewerVersionAndItsApk() = runTest {
        val updates = updates()
        assertTrue(updates.check())
        val state = updates.state.first { it.latest != null }
        assertEquals("3.0.3", state.available?.version)
        assertEquals("https://x/vicu.apk", state.available?.downloadUrl)
        assertTrue(state.showsDot)
        assertEquals("3.0.3", state.toAnnounce?.version)
        assertEquals("Vicu/3.0.2", lastUserAgent)
    }

    @Test
    fun theSameVersionIsNotAnUpdate() = runTest {
        val updates = updates(version = "3.0.3")
        updates.check()
        val state = updates.state.first { it.latest != null }
        assertNull(state.available)
        assertFalse(state.showsDot)
    }

    @Test
    fun skippingSilencesTheDotAndTheNotice() = runTest {
        val updates = updates()
        updates.check()
        updates.skip("3.0.3")
        val state = updates.state.first { it.skippedVersion == "3.0.3" }
        assertTrue(state.isSkipped)
        assertFalse(state.showsDot)
        assertNull(state.toAnnounce)
    }

    @Test
    fun aVersionIsAnnouncedOnce() = runTest {
        val updates = updates()
        updates.check()
        updates.announced("3.0.3")
        val state = updates.state.first { it.announcedVersion == "3.0.3" }
        assertNull(state.toAnnounce)
        assertTrue(state.showsDot)
    }

    @Test
    fun storeInstallsAndTestBuildsNeverAskGitHub() = runTest {
        for (source in listOf(InstallSource.GOOGLE_PLAY, InstallSource.APP_STORE, InstallSource.TESTFLIGHT, InstallSource.TEST_BUILD)) {
            val updates = updates(source = source)
            assertFalse(updates.check())
            assertNull(updates.checkNow())
            assertNull(updates.checkIfDue())
        }
        assertEquals(0, requests)
    }

    @Test
    fun theDailyCheckWaitsADay() = runTest {
        val time = MovableTime(Instant.parse("2026-12-15T09:00:00Z"))
        val store = UpdatePrefsStore(InMemoryPreferencesDataStore())
        val updates = updates(time = time, store = store)
        updates.checkIfDue()?.join()
        assertEquals(1, requests)

        time.now = Instant.parse("2026-12-15T20:00:00Z")
        updates.checkIfDue()?.join()
        assertEquals(1, requests)

        time.now = Instant.parse("2026-12-16T09:30:00Z")
        updates.checkIfDue()?.join()
        assertEquals(2, requests)
    }

    @Test
    fun theSwitchOffStopsTheDailyCheck() = runTest {
        val store = UpdatePrefsStore(InMemoryPreferencesDataStore())
        store.setAutoCheck(false)
        val updates = updates(store = store)
        updates.checkIfDue()?.join()
        assertEquals(0, requests)
        // Check now still asks.
        updates.checkNow()?.join()
        assertEquals(1, requests)
    }

    @Test
    fun aFailedCheckKeepsWhatWasKnown() = runTest {
        val updates = updates()
        updates.check()
        status = HttpStatusCode.Forbidden
        assertFalse(updates.check())
        val state = updates.state.first { it.failed }
        assertEquals("3.0.3", state.latest?.version)
    }
}
