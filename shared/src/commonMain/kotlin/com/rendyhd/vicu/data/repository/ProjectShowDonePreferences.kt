package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.domain.model.SyncedPrefKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * "Show completed tasks" (docs/cross-app-semantics-v1.md, sections 11.3 and 12.6), a synced setting:
 * while it is on, a project's list and the Inbox end with a folded Completed row. Off is the default
 * and is written as null, so turning it off reaches the other devices as a reset. Only the JSON
 * `true` turns it on; any other value acts as the default.
 */
class ProjectShowDonePreferences(private val synced: SyncedEntries) {

    val showDone: Flow<Boolean> = synced.entries
        .map { read(it[SyncedPrefKeys.PROJECTS_SHOW_DONE]) }
        .distinctUntilChanged()

    suspend fun set(show: Boolean) {
        synced.set(SyncedPrefKeys.PROJECTS_SHOW_DONE, if (show) JsonPrimitive(true) else null)
    }

    companion object {
        /** True only for the boolean `true` (a string "true" is another value, which reads as off). */
        fun read(value: JsonElement?): Boolean {
            val primitive = value as? JsonPrimitive ?: return false
            return !primitive.isString && primitive.content == "true"
        }
    }
}
