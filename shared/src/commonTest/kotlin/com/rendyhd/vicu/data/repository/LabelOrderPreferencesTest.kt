package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.LabelOrder
import com.rendyhd.vicu.domain.model.LabelOrderSettings
import com.rendyhd.vicu.domain.model.SyncedPrefKeys
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Label order as synced settings (docs/cross-app-semantics-v1.md, sections 11.3 and 26). */
class LabelOrderPreferencesTest {

    @Test
    fun `nothing chosen is alphabetical A to Z with empty manual ids`() = runTest {
        assertEquals(LabelOrderSettings(), LabelOrderPreferences(InMemorySyncedEntries()).settings.first())
    }

    @Test
    fun `choosing the default order writes no value until resetting a non-default choice`() = runTest {
        val entries = InMemorySyncedEntries()
        val prefs = LabelOrderPreferences(entries)

        prefs.setOrder(LabelOrder.TITLE)
        assertFalse(SyncedPrefKeys.LABEL_ORDER in entries.entries.first(), "a default is never written")

        prefs.setOrder(LabelOrder.NEWEST)
        assertEquals(LabelOrder.NEWEST, prefs.settings.first().order)

        prefs.setOrder(LabelOrder.TITLE)
        assertEquals(null, entries.entries.first()[SyncedPrefKeys.LABEL_ORDER], "a reset reaches every device as null")
        assertEquals(LabelOrder.TITLE, prefs.settings.first().order)
    }

    @Test
    fun `manual order filters non-positive temp ids and duplicates`() = runTest {
        val entries = InMemorySyncedEntries()
        val prefs = LabelOrderPreferences(entries)

        prefs.setOrder(LabelOrder.MANUAL)
        prefs.setManualOrder(listOf(-1L, 5L, 0L, 2L, 5L, 9L))

        assertEquals(
            JsonArray(listOf(JsonPrimitive(5L), JsonPrimitive(2L), JsonPrimitive(9L))),
            entries.entries.first()[SyncedPrefKeys.LABEL_ORDER_MANUAL],
        )
        assertEquals(listOf(5L, 2L, 9L), prefs.settings.first().manualIds)

        prefs.setManualOrder(listOf(-2L, 0L))
        assertEquals(null, entries.entries.first()[SyncedPrefKeys.LABEL_ORDER_MANUAL])
        assertEquals(emptyList(), prefs.settings.first().manualIds)
    }

    @Test
    fun `sortFlow follows synced order changes`() = runTest {
        val entries = InMemorySyncedEntries()
        val prefs = LabelOrderPreferences(entries)
        val raw = flowOf(
            listOf(
                Label(id = 1, title = "Work", created = "2026-10-01T00:00:00Z"),
                Label(id = 2, title = "admin", created = "2026-10-05T00:00:00Z"),
                Label(id = 3, title = "Beta", created = "2026-10-03T00:00:00Z"),
            ),
        )

        assertEquals(listOf(2L, 3L, 1L), prefs.sortFlow(raw).first().map { it.id })

        prefs.setOrder(LabelOrder.TITLE_DESC)
        assertEquals(listOf(1L, 3L, 2L), prefs.sortFlow(raw).first().map { it.id })

        prefs.setOrder(LabelOrder.NEWEST)
        assertEquals(listOf(2L, 3L, 1L), prefs.sortFlow(raw).first().map { it.id })

        prefs.setOrder(LabelOrder.OLDEST)
        assertEquals(listOf(1L, 3L, 2L), prefs.sortFlow(raw).first().map { it.id })

        prefs.setOrder(LabelOrder.MANUAL)
        prefs.setManualOrder(listOf(3L, 1L))
        assertEquals(listOf(3L, 1L, 2L), prefs.sortFlow(raw).first().map { it.id })
    }
}
