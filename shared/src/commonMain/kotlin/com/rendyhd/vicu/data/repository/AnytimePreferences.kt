package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.domain.model.SyncedPrefKeys
import com.rendyhd.vicu.domain.repository.PlatformRepositoryHooks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * "Hide dated tasks in Anytime" (docs/cross-app-semantics-v1.md, section 11.3), a synced setting:
 * while it is on, Anytime (the screen, widgets, Ask) leaves out tasks that have a due date. Off is
 * the default and is written as null, so turning it off reaches the other devices as a reset. Only
 * the JSON `true` turns it on; any other value acts as the default.
 */
class AnytimePreferences(
    private val synced: SyncedEntries,
    /** Redraws Anytime widgets when the switch changes; none in tests. */
    private val hooks: PlatformRepositoryHooks? = null,
) {

    val excludeDated: Flow<Boolean> = synced.entries
        .map { read(it[SyncedPrefKeys.ANYTIME_EXCLUDE_DATED]) }
        .distinctUntilChanged()

    suspend fun current(): Boolean = excludeDated.first()

    suspend fun set(exclude: Boolean) {
        synced.set(SyncedPrefKeys.ANYTIME_EXCLUDE_DATED, if (exclude) JsonPrimitive(true) else null)
        hooks?.updateWidgets()
    }

    companion object {
        /** True only for the boolean `true` (a string "true" is another value, which reads as off). */
        fun read(value: JsonElement?): Boolean {
            val primitive = value as? JsonPrimitive ?: return false
            return !primitive.isString && primitive.content == "true"
        }
    }
}
