package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.domain.model.SyncedPrefKeys
import com.rendyhd.vicu.util.SubtaskOrder
import com.rendyhd.vicu.util.SubtaskOrder.SubtaskDoneSetting
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/** A task's subtask list settings as the account syncs them (docs/cross-app-semantics-v1.md, section 19). */
data class SubtaskListSettings(
    /** The version 1 order entry (`subtask_order.<taskId>`), as stored; it orders the list while it holds ids. */
    val legacyOrder: JsonElement? = null,
    /** Where done subtasks show (`subtask_done.<taskId>`); null is in their place. */
    val done: SubtaskDoneSetting? = null,
) {
    val hasLegacyOrder: Boolean get() = SubtaskOrder.hasLegacyOrder(legacyOrder)
}

/** The synced settings of a task's subtask list (docs/cross-app-semantics-v1.md, sections 19.1 and 19.2). */
class SubtaskOrderPreferences(private val synced: SyncedEntries) {

    fun settingsOf(taskId: Long): Flow<SubtaskListSettings> = synced.entries
        .map { entries ->
            SubtaskListSettings(
                legacyOrder = entries[SyncedPrefKeys.subtaskOrderOf(taskId)],
                done = SubtaskOrder.readSubtaskDone(entries[SyncedPrefKeys.subtaskDoneOf(taskId)]),
            )
        }
        .distinctUntilChanged()

    /** The version 1 entry is written `null` after the first move, sort or Done to the end (section 19.1). */
    suspend fun clearLegacyOrder(taskId: Long) {
        synced.set(SyncedPrefKeys.subtaskOrderOf(taskId), null)
    }

    /** Keep done at the end, Hide done, or in their place (null, the default, on every device). */
    suspend fun setDone(taskId: Long, setting: SubtaskDoneSetting?) {
        synced.set(SyncedPrefKeys.subtaskDoneOf(taskId), setting?.let { JsonPrimitive(it.wire) })
    }
}
