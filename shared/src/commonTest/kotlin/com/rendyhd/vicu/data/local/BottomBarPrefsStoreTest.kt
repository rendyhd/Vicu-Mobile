package com.rendyhd.vicu.data.local

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.rendyhd.vicu.data.repository.InMemoryPreferencesDataStore
import com.rendyhd.vicu.domain.model.BottomBarConfig
import com.rendyhd.vicu.domain.model.BottomBarSlot
import com.rendyhd.vicu.domain.model.BottomBarSlotType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BottomBarPrefsStoreTest {

    @Test
    fun `out of the box the bar has the default slots and coloured smart lists`() = runTest {
        val store = BottomBarPrefsStore(InMemoryPreferencesDataStore())
        assertEquals(BottomBarConfig(), store.config.first())
        assertTrue(store.config.first().smartListColors)
    }

    @Test
    fun `the smart list colours can be turned off and on`() = runTest {
        val store = BottomBarPrefsStore(InMemoryPreferencesDataStore())
        store.setSmartListColors(false)
        assertFalse(store.config.first().smartListColors)
        store.setSmartListColors(true)
        assertTrue(store.config.first().smartListColors)
    }

    @Test
    fun `a slot keeps the colour chosen for it`() = runTest {
        val store = BottomBarPrefsStore(InMemoryPreferencesDataStore())
        val project = BottomBarSlot(BottomBarSlotType.PROJECT, referenceId = "7", iconKey = "work", colorHex = "#4186e0")
        store.updateSlot(2, project)
        assertEquals(project, store.slots.first()[2])
    }

    @Test
    fun `slots saved before colours existed read as having none`() = runTest {
        val data = InMemoryPreferencesDataStore()
        data.edit {
            it[stringPreferencesKey("bottom_bar_slots_json")] =
                """[{"type":"TODAY"},{"type":"PROJECT","referenceId":"7","iconKey":"work"},{"type":"ANYTIME"}]"""
        }
        val slots = BottomBarPrefsStore(data).slots.first()
        assertEquals(BottomBarSlot(BottomBarSlotType.PROJECT, referenceId = "7", iconKey = "work"), slots[1])
        assertEquals("", slots[1].colorHex)
    }

    @Test
    fun `reset puts back the default slots and the smart list colours`() = runTest {
        val store = BottomBarPrefsStore(InMemoryPreferencesDataStore())
        store.updateSlot(0, BottomBarSlot(BottomBarSlotType.CUSTOM_LIST, referenceId = "l1", colorHex = "#e8384f"))
        store.setSmartListColors(false)

        store.reset()

        assertEquals(BottomBarConfig(), store.config.first())
    }

    // --- the second row ---

    private val focus = BottomBarSlot(BottomBarSlotType.CUSTOM_LIST, referenceId = "focus")
    private val waiting = BottomBarSlot(BottomBarSlotType.CUSTOM_LIST, referenceId = "waiting")
    private val seed = listOf(focus, waiting, BottomBarSlot(BottomBarSlotType.PLAN))

    @Test
    fun `out of the box there is no second row and the first row shows`() = runTest {
        val store = BottomBarPrefsStore(InMemoryPreferencesDataStore())
        val config = store.config.first()
        assertFalse(config.secondRowEnabled)
        assertEquals(emptyList(), config.shownSecondRow)
        assertEquals(0, store.shownRow.first())
        assertFalse(store.swipeHintShown.first())
    }

    @Test
    fun `turned on for the first time the second row starts with the seed`() = runTest {
        val store = BottomBarPrefsStore(InMemoryPreferencesDataStore())
        store.setSecondRowEnabled(true, seed)
        val config = store.config.first()
        assertTrue(config.secondRowEnabled)
        assertEquals(seed, config.shownSecondRow)
    }

    @Test
    fun `a second row is kept while it is off and comes back as it was`() = runTest {
        val store = BottomBarPrefsStore(InMemoryPreferencesDataStore())
        store.setSecondRowEnabled(true, seed)
        val project = BottomBarSlot(BottomBarSlotType.PROJECT, referenceId = "7", colorHex = "#e8384f")
        store.updateSlot(4, project)

        store.setSecondRowEnabled(false, BottomBarSlot.DEFAULT_SLOTS)
        assertEquals(emptyList(), store.config.first().shownSecondRow)

        store.setSecondRowEnabled(true, BottomBarSlot.DEFAULT_SLOTS)
        assertEquals(listOf(focus, project, BottomBarSlot(BottomBarSlotType.PLAN)), store.config.first().shownSecondRow)
    }

    @Test
    fun `slots 3 to 5 are the second row and leave the first alone`() = runTest {
        val store = BottomBarPrefsStore(InMemoryPreferencesDataStore())
        store.setSecondRowEnabled(true, seed)
        val list = BottomBarSlot(BottomBarSlotType.CUSTOM_LIST, referenceId = "errands", iconKey = "cart")
        store.updateSlot(5, list)
        val config = store.config.first()
        assertEquals(BottomBarSlot.DEFAULT_SLOTS, config.slots)
        assertEquals(list, config.secondRow[2])
    }

    @Test
    fun `the row on show is kept and turning the second row off goes back to the first`() = runTest {
        val store = BottomBarPrefsStore(InMemoryPreferencesDataStore())
        store.setSecondRowEnabled(true, seed)
        store.setShownRow(1)
        assertEquals(1, store.shownRow.first())

        store.setSecondRowEnabled(false, seed)
        assertEquals(0, store.shownRow.first())
    }

    @Test
    fun `reset takes the second row away but the swipe message stays shown`() = runTest {
        val store = BottomBarPrefsStore(InMemoryPreferencesDataStore())
        store.setSecondRowEnabled(true, seed)
        store.setShownRow(1)
        store.markSwipeHintShown()

        store.reset()

        assertEquals(BottomBarConfig(), store.config.first())
        assertEquals(0, store.shownRow.first())
        assertTrue(store.swipeHintShown.first())
    }

    @Test
    fun `a second row seeds with the custom lists the first row lacks`() {
        val first = listOf(BottomBarSlot(BottomBarSlotType.TODAY), focus, BottomBarSlot(BottomBarSlotType.ANYTIME))
        val errands = BottomBarSlot(BottomBarSlotType.CUSTOM_LIST, referenceId = "errands")
        val later = BottomBarSlot(BottomBarSlotType.CUSTOM_LIST, referenceId = "later")
        assertEquals(listOf(waiting, errands, later), BottomBarSlot.secondRowSeed(first, listOf("focus", "waiting", "errands", "later")))
        // Fewer lists than slots: the smart lists the first row lacks fill the rest.
        assertEquals(listOf(waiting, BottomBarSlot(BottomBarSlotType.UPCOMING), first[0]), BottomBarSlot.secondRowSeed(first, listOf("waiting")))
    }

    @Test
    fun `without lists the seed takes the smart lists the first row lacks then the defaults - never twice`() {
        val first = listOf(
            BottomBarSlot(BottomBarSlotType.UPCOMING),
            BottomBarSlot(BottomBarSlotType.PROJECT, referenceId = "7"),
            BottomBarSlot(BottomBarSlotType.CUSTOM_LIST, referenceId = "l"),
        )
        assertEquals(
            listOf(BottomBarSlot(BottomBarSlotType.TODAY), BottomBarSlot(BottomBarSlotType.ANYTIME), BottomBarSlot(BottomBarSlotType.UPCOMING)),
            BottomBarSlot.secondRowSeed(first, emptyList()),
        )
        assertEquals(BottomBarSlot.DEFAULT_SLOTS, BottomBarSlot.secondRowSeed(BottomBarSlot.DEFAULT_SLOTS, emptyList()))
    }
}
