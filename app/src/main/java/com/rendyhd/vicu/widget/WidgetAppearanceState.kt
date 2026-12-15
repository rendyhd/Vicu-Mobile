package com.rendyhd.vicu.widget

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.serialization.json.Json

/**
 * The appearance of a widget that has no other settings (Routines, Quick add), kept in the
 * widget's own Glance state: the widget redraws when it changes, and it goes when the widget is
 * removed. It is no part of the account, so sign-out leaves it. The Tasks widget keeps its
 * appearance with the list it shows ([WidgetConfig]).
 */
internal object WidgetAppearanceState {
    val KEY = stringPreferencesKey("widget_appearance")

    // A value a newer version wrote reads as the default instead of losing the rest.
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    fun read(prefs: Preferences): WidgetAppearance {
        val raw = prefs[KEY] ?: return WidgetAppearance()
        return runCatching { json.decodeFromString(WidgetAppearance.serializer(), raw) }
            .getOrDefault(WidgetAppearance())
    }

    fun write(prefs: Preferences, appearance: WidgetAppearance): Preferences =
        prefs.toMutablePreferences().apply {
            this[KEY] = json.encodeToString(WidgetAppearance.serializer(), appearance)
        }
}
