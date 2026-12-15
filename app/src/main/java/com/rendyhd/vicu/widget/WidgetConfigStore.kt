package com.rendyhd.vicu.widget

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

private val Context.widgetConfigDataStore: DataStore<Preferences>
    by preferencesDataStore(name = "widget_configs")

object WidgetConfigStore {

    // A value a newer version wrote (a background this one does not know) reads as the default
    // instead of losing the whole configuration.
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private fun configKey(appWidgetId: Int) =
        stringPreferencesKey("config_$appWidgetId")

    suspend fun saveConfig(context: Context, appWidgetId: Int, config: WidgetConfig) {
        context.widgetConfigDataStore.edit { prefs ->
            prefs[configKey(appWidgetId)] = json.encodeToString(WidgetConfig.serializer(), config)
        }
    }

    suspend fun getConfig(context: Context, appWidgetId: Int): WidgetConfig? {
        val prefs = context.widgetConfigDataStore.data.first()
        val raw = prefs[configKey(appWidgetId)] ?: return null
        return try {
            json.decodeFromString(WidgetConfig.serializer(), raw)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Sign-out: every widget falls back to the default view. Its look stays, because that belongs
     * to the home screen and not to the account.
     */
    suspend fun clearAll(context: Context) {
        context.widgetConfigDataStore.edit { prefs ->
            for ((key, value) in prefs.asMap().toMap()) {
                val kept = (value as? String)?.let(::withoutAccount)
                prefs.remove(key)
                if (kept != null) prefs[stringPreferencesKey(key.name)] = kept
            }
        }
    }

    /** What stays of a saved configuration at sign-out, or null when nothing does. */
    internal fun withoutAccount(raw: String): String? {
        val config = runCatching { json.decodeFromString(WidgetConfig.serializer(), raw) }.getOrNull() ?: return null
        val kept = config.withoutAccount()
        return if (kept.look == WidgetAppearance()) null else json.encodeToString(WidgetConfig.serializer(), kept)
    }

    suspend fun deleteConfig(context: Context, appWidgetId: Int) {
        context.widgetConfigDataStore.edit { prefs ->
            prefs.remove(configKey(appWidgetId))
        }
    }
}
