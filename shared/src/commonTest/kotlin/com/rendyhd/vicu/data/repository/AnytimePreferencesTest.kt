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

/** `anytime.exclude_dated` (contract 11.3): `true` or null, off by default on every device. */
class AnytimePreferencesTest {

    @Test
    fun withNothingStoredItIsOff() = runTest {
        assertFalse(AnytimePreferences(InMemorySyncedEntries()).excludeDated.first())
    }

    @Test
    fun trueFromAnotherDeviceTurnsItOn() = runTest {
        val prefs = AnytimePreferences(InMemorySyncedEntries(mapOf(SyncedPrefKeys.ANYTIME_EXCLUDE_DATED to JsonPrimitive(true))))
        assertTrue(prefs.excludeDated.first())
    }

    @Test
    fun anyOtherValueActsAsTheDefault() = runTest {
        for (value in listOf(JsonPrimitive("true"), JsonPrimitive(1), JsonPrimitive(false), JsonPrimitive("yes"))) {
            val prefs = AnytimePreferences(InMemorySyncedEntries(mapOf(SyncedPrefKeys.ANYTIME_EXCLUDE_DATED to value)))
            assertFalse(prefs.excludeDated.first(), "$value")
        }
    }

    @Test
    fun onIsWrittenAsTrueAndOffAsNull() = runTest {
        val synced = InMemorySyncedEntries()
        val prefs = AnytimePreferences(synced)

        prefs.set(true)
        assertEquals(JsonPrimitive(true), synced.entries.first()[SyncedPrefKeys.ANYTIME_EXCLUDE_DATED])
        assertTrue(prefs.excludeDated.first())

        prefs.set(false)
        assertTrue(SyncedPrefKeys.ANYTIME_EXCLUDE_DATED in synced.entries.first())
        assertNull(synced.entries.first()[SyncedPrefKeys.ANYTIME_EXCLUDE_DATED])
        assertFalse(prefs.excludeDated.first())
    }

    @Test
    fun theKeyIsTheRegistrysName() {
        assertEquals("anytime.exclude_dated", SyncedPrefKeys.ANYTIME_EXCLUDE_DATED)
    }
}
