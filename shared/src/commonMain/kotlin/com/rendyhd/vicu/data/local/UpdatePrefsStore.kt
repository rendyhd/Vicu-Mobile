package com.rendyhd.vicu.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The newest release GitHub named at the last check, kept so the notice survives a restart offline. */
@Serializable
data class LatestRelease(
    val version: String,
    /** The release page on GitHub. */
    val pageUrl: String,
    /** The APK to download, or the release page when the release has none. */
    val downloadUrl: String,
    /** The release text (Markdown), made from docs/releases/vX.Y.Z.md. */
    val notes: String = "",
    /** ISO-8601, as GitHub writes it; empty when unknown. */
    val publishedAt: String = "",
)

data class UpdatePrefs(
    /** "Tell me about new versions": look on GitHub once a day. On unless turned off. */
    val autoCheck: Boolean = true,
    /** When the last check that reached GitHub ended, in epoch milliseconds; 0 for never. */
    val lastCheckMillis: Long = 0,
    val latest: LatestRelease? = null,
    /** The version "Skip this version" silenced. */
    val skippedVersion: String? = null,
    /** The version the snackbar has already announced, once. */
    val announcedVersion: String? = null,
)

/**
 * Settings, About's update check (DataStore `update_check`): a device setting that never syncs and
 * that sign-out and an account switch leave alone (it is about the app, not the account).
 */
class UpdatePrefsStore(private val dataStore: DataStore<Preferences>) {
    private companion object {
        val AUTO_CHECK = booleanPreferencesKey("auto_check")
        val LAST_CHECK = longPreferencesKey("last_check")
        val LATEST = stringPreferencesKey("latest")
        val SKIPPED = stringPreferencesKey("skipped_version")
        val ANNOUNCED = stringPreferencesKey("announced_version")
        val json = Json { ignoreUnknownKeys = true }
    }

    val prefs: Flow<UpdatePrefs> = dataStore.data.map { p ->
        UpdatePrefs(
            autoCheck = p[AUTO_CHECK] ?: true,
            lastCheckMillis = p[LAST_CHECK] ?: 0,
            latest = p[LATEST]?.let { runCatching { json.decodeFromString(LatestRelease.serializer(), it) }.getOrNull() },
            skippedVersion = p[SKIPPED],
            announcedVersion = p[ANNOUNCED],
        )
    }

    suspend fun setAutoCheck(on: Boolean) {
        dataStore.edit { it[AUTO_CHECK] = on }
    }

    suspend fun saveCheck(atMillis: Long, latest: LatestRelease?) {
        dataStore.edit {
            it[LAST_CHECK] = atMillis
            if (latest == null) it.remove(LATEST) else it[LATEST] = json.encodeToString(LatestRelease.serializer(), latest)
        }
    }

    suspend fun setSkipped(version: String?) {
        dataStore.edit { if (version == null) it.remove(SKIPPED) else it[SKIPPED] = version }
    }

    suspend fun setAnnounced(version: String) {
        dataStore.edit { it[ANNOUNCED] = version }
    }
}
