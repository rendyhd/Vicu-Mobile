package com.rendyhd.vicu.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.rendyhd.vicu.domain.model.BottomBarConfig
import com.rendyhd.vicu.domain.model.BottomBarSlot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * The bottom bar's device settings: the three slots after the Inbox, an optional second row of
 * three (reached by a swipe on the bar or a hold on the Inbox), the row the bar showed last, and
 * whether the one-time "swipe the bar" message was shown.
 */
class BottomBarPrefsStore(
    private val dataStore: DataStore<Preferences>,
) {
    companion object {
        private val KEY_SLOTS = stringPreferencesKey("bottom_bar_slots_json")
        private val KEY_SMART_LIST_COLORS = booleanPreferencesKey("bottom_bar_smart_list_colors")
        private val KEY_SECOND_ROW = stringPreferencesKey("bottom_bar_second_row_json")
        private val KEY_SECOND_ROW_ENABLED = booleanPreferencesKey("bottom_bar_second_row_enabled")
        private val KEY_SHOWN_ROW = intPreferencesKey("bottom_bar_shown_row")
        private val KEY_SWIPE_HINT_SHOWN = booleanPreferencesKey("bottom_bar_swipe_hint_shown")
        private val json = Json { ignoreUnknownKeys = true }
        private val serializer = ListSerializer(BottomBarSlot.serializer())

        /** The slot positions: 0 to 2 are the first row, 3 to 5 the second. */
        const val SLOT_COUNT = BottomBarSlot.ROW_SIZE * 2

        private fun decodeRow(raw: String?): List<BottomBarSlot>? {
            raw ?: return null
            return try {
                json.decodeFromString(serializer, raw).takeIf { it.size == BottomBarSlot.ROW_SIZE }
            } catch (_: Exception) {
                null
            }
        }

        private fun decodeSlots(raw: String?): List<BottomBarSlot> = decodeRow(raw) ?: BottomBarSlot.DEFAULT_SLOTS
    }

    val config: Flow<BottomBarConfig> =
        dataStore.data.map { prefs ->
            BottomBarConfig(
                slots = decodeSlots(prefs[KEY_SLOTS]),
                smartListColors = prefs[KEY_SMART_LIST_COLORS] ?: true,
                secondRow = decodeRow(prefs[KEY_SECOND_ROW]).orEmpty(),
                secondRowEnabled = prefs[KEY_SECOND_ROW_ENABLED] ?: false,
            )
        }.distinctUntilChanged()

    val slots: Flow<List<BottomBarSlot>> = config.map { it.slots }

    /** The row the bar shows: 0 the first, 1 the second. Kept through restarts. */
    val shownRow: Flow<Int> = dataStore.data.map { (it[KEY_SHOWN_ROW] ?: 0).coerceIn(0, 1) }.distinctUntilChanged()

    /** Whether "Swipe the bar for your second row" was shown; it shows once per device. */
    val swipeHintShown: Flow<Boolean> = dataStore.data.map { it[KEY_SWIPE_HINT_SHOWN] ?: false }.distinctUntilChanged()

    suspend fun saveSlots(slots: List<BottomBarSlot>) {
        require(slots.size == BottomBarSlot.ROW_SIZE) { "Bottom bar must have exactly 3 configurable slots" }
        dataStore.edit { prefs ->
            prefs[KEY_SLOTS] = json.encodeToString(serializer, slots)
        }
    }

    suspend fun setSmartListColors(enabled: Boolean) {
        dataStore.edit { it[KEY_SMART_LIST_COLORS] = enabled }
    }

    /**
     * Turns the second row on or off. Turned on for the first time, it starts with [seed]; a row
     * saved before is kept while it is off and comes back. Off also puts the bar on the first row.
     */
    suspend fun setSecondRowEnabled(enabled: Boolean, seed: List<BottomBarSlot>) {
        require(seed.size == BottomBarSlot.ROW_SIZE) { "A row has exactly 3 slots" }
        dataStore.edit { prefs ->
            prefs[KEY_SECOND_ROW_ENABLED] = enabled
            if (enabled && decodeRow(prefs[KEY_SECOND_ROW]) == null) {
                prefs[KEY_SECOND_ROW] = json.encodeToString(serializer, seed)
            }
            if (!enabled) prefs.remove(KEY_SHOWN_ROW)
        }
    }

    suspend fun setShownRow(row: Int) {
        dataStore.edit { it[KEY_SHOWN_ROW] = row.coerceIn(0, 1) }
    }

    suspend fun markSwipeHintShown() {
        dataStore.edit { it[KEY_SWIPE_HINT_SHOWN] = true }
    }

    /** The slots and the colours as they are out of the box: no second row, the first row showing. */
    suspend fun reset() {
        dataStore.edit { prefs ->
            prefs[KEY_SLOTS] = json.encodeToString(serializer, BottomBarSlot.DEFAULT_SLOTS)
            prefs.remove(KEY_SMART_LIST_COLORS)
            prefs.remove(KEY_SECOND_ROW)
            prefs.remove(KEY_SECOND_ROW_ENABLED)
            prefs.remove(KEY_SHOWN_ROW)
        }
    }

    suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    /** Sets the slot at [index]: 0 to 2 in the first row, 3 to 5 in the second ([SLOT_COUNT]). */
    suspend fun updateSlot(index: Int, slot: BottomBarSlot) {
        require(index in 0 until SLOT_COUNT) { "Slot index must be 0 to 5" }
        val key = if (index < BottomBarSlot.ROW_SIZE) KEY_SLOTS else KEY_SECOND_ROW
        dataStore.edit { prefs ->
            val current = (decodeRow(prefs[key]) ?: BottomBarSlot.DEFAULT_SLOTS).toMutableList()
            current[index % BottomBarSlot.ROW_SIZE] = slot
            prefs[key] = json.encodeToString(serializer, current)
        }
    }
}
