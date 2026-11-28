package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.domain.model.SyncedPrefKeys
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `projects.show_done` (contract 11.3 and 12.6): `true` or null, off by default on every device. */
class ProjectShowDonePreferencesTest {

    @Test
    fun withNothingStoredItIsOff() = runTest {
        assertFalse(ProjectShowDonePreferences(InMemorySyncedEntries()).showDone.first())
    }

    @Test
    fun trueFromAnotherDeviceTurnsItOn() = runTest {
        val prefs = ProjectShowDonePreferences(InMemorySyncedEntries(mapOf(SyncedPrefKeys.PROJECTS_SHOW_DONE to JsonPrimitive(true))))
        assertTrue(prefs.showDone.first())
    }

    @Test
    fun anyOtherValueActsAsTheDefault() = runTest {
        for (value in listOf(JsonPrimitive("true"), JsonPrimitive(1), JsonPrimitive(false), JsonPrimitive("yes"))) {
            val prefs = ProjectShowDonePreferences(InMemorySyncedEntries(mapOf(SyncedPrefKeys.PROJECTS_SHOW_DONE to value)))
            assertFalse(prefs.showDone.first(), "$value")
        }
    }

    @Test
    fun onIsWrittenAsTrueAndOffAsNull() = runTest {
        val synced = InMemorySyncedEntries()
        val prefs = ProjectShowDonePreferences(synced)

        prefs.set(true)
        assertEquals(JsonPrimitive(true), synced.entries.first()[SyncedPrefKeys.PROJECTS_SHOW_DONE])
        assertTrue(prefs.showDone.first())

        prefs.set(false)
        assertTrue(SyncedPrefKeys.PROJECTS_SHOW_DONE in synced.entries.first())
        assertNull(synced.entries.first()[SyncedPrefKeys.PROJECTS_SHOW_DONE])
        assertFalse(prefs.showDone.first())
    }

    @Test
    fun theKeyIsTheRegistrysName() {
        assertEquals("projects.show_done", SyncedPrefKeys.PROJECTS_SHOW_DONE)
    }
}
