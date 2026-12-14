package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.LabelOrder
import com.rendyhd.vicu.domain.model.LabelOrderSettings
import com.rendyhd.vicu.domain.model.SyncedPrefKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonPrimitive

/**
 * Label order (docs/cross-app-semantics-v1.md, section 26) as synced settings: `label_order` for
 * the sort mode (default `"title"` written as `null`) and `label_order.manual` for the custom id
 * order in manual mode.
 */
class LabelOrderPreferences(private val synced: SyncedEntries) {

    val settings: Flow<LabelOrderSettings> =
        synced.entries.map { LabelOrderSettings.fromEntries(it) }.distinctUntilChanged()

    suspend fun setOrder(order: LabelOrder) {
        synced.set(
            SyncedPrefKeys.LABEL_ORDER,
            order.takeUnless { it == LabelOrder.DEFAULT }?.let { JsonPrimitive(it.key) },
        )
    }

    /** Saves the manual label id order (distinct positive ids only; empty clears the entry). */
    suspend fun setManualOrder(ids: List<Long>) {
        synced.set(SyncedPrefKeys.LABEL_ORDER_MANUAL, LabelOrderSettings.manualIdsToJson(ids))
    }

    /** Applies the current synced label order to any label flow. */
    fun sortFlow(labels: Flow<List<Label>>): Flow<List<Label>> =
        combine(labels, settings) { list, prefs -> prefs.sort(list) }
}
