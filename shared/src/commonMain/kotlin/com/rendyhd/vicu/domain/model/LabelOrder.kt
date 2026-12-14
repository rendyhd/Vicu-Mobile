package com.rendyhd.vicu.domain.model

import com.rendyhd.vicu.util.DateUtils
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.time.Instant

/**
 * How labels are ordered in the drawer, Settings, and label pickers
 * (docs/cross-app-semantics-v1.md, section 26). Synced across devices via `label_order` and
 * `label_order.manual` in `vicu-prefs:v1`.
 */
enum class LabelOrder(val key: String) {
    /** By title, A to Z (default). */
    TITLE("title"),

    /** By title, Z to A. */
    TITLE_DESC("title_desc"),

    /** Most recently created first. */
    NEWEST("newest"),

    /** Oldest created first. */
    OLDEST("oldest"),

    /** Manual drag order (`label_order.manual`), with remaining labels A to Z at the end. */
    MANUAL("manual"),
    ;

    val canReorder: Boolean get() = this == MANUAL

    companion object {
        val DEFAULT = TITLE

        fun fromKey(key: String?): LabelOrder? = entries.firstOrNull { it.key == key }

        fun parse(key: String?): LabelOrder = fromKey(key) ?: DEFAULT
    }
}

/**
 * The synced label sort mode and optional manual id list (section 26).
 */
data class LabelOrderSettings(
    val order: LabelOrder = LabelOrder.DEFAULT,
    val manualIds: List<Long> = emptyList(),
) {
    val canReorder: Boolean get() = order.canReorder

    /** Sorts [labels] by [order] (and [manualIds] in [LabelOrder.MANUAL]) per section 26.2. */
    fun sort(labels: List<Label>): List<Label> = sortLabels(labels, order, manualIds)

    companion object {
        private val NULL_DATE: Instant = Instant.parse("0001-01-01T00:00:00Z")
        private val byTitleAsc: Comparator<Label> = compareBy<Label> { it.title.lowercase() }.thenBy { it.id }
        private val byTitleDesc: Comparator<Label> = compareByDescending<Label> { it.title.lowercase() }.thenBy { it.id }

        private fun createdOf(label: Label): Instant? =
            DateUtils.parseIsoDate(label.created)?.takeIf { it > NULL_DATE }

        private val createdKnownFirst: Comparator<Label> = compareBy { createdOf(it) == null }

        fun readOrder(value: JsonElement?): LabelOrder {
            val text = (value as? JsonPrimitive)?.takeIf { it.isString }?.content
            return LabelOrder.parse(text)
        }

        /** Distinct positive whole label ids; invalid entries and non-arrays read as empty. */
        fun readManualIds(value: JsonElement?): List<Long> {
            val array = value as? JsonArray ?: return emptyList()
            val seen = HashSet<Long>()
            val result = ArrayList<Long>(array.size)
            for (item in array) {
                val id = parsePositiveWholeId(item) ?: continue
                if (seen.add(id)) result += id
            }
            return result
        }

        private fun parsePositiveWholeId(item: JsonElement): Long? {
            val primitive = item as? JsonPrimitive ?: return null
            if (primitive.isString) return null
            val raw = primitive.content
            // Reject decimals like 2.5 or exponents; require exact positive integer JSON number.
            if (raw.isEmpty() || !raw.all { it in '0'..'9' }) return null
            val id = primitive.longOrNull ?: return null
            return id.takeIf { it > 0L }
        }

        /** True for a key/value pair that may be written to `label_order` or `label_order.manual`. */
        fun isWritablePref(key: String, value: JsonElement?): Boolean {
            if (key == SyncedPrefKeys.LABEL_ORDER) {
                if (value == null || value is JsonNull) return true
                val text = (value as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return false
                return LabelOrder.fromKey(text) != null
            }
            if (key == SyncedPrefKeys.LABEL_ORDER_MANUAL) {
                if (value == null || value is JsonNull) return true
                val array = value as? JsonArray ?: return false
                val seen = HashSet<Long>()
                for (item in array) {
                    val id = parsePositiveWholeId(item) ?: return false
                    if (!seen.add(id)) return false
                }
                return true
            }
            return false
        }

        /** Distinct positive ids ready to write, or null when empty (never writes negative temp ids). */
        fun manualIdsToJson(ids: List<Long>): JsonElement? {
            val clean = ids.asSequence().filter { it > 0L }.distinct().toList()
            return if (clean.isEmpty()) null else JsonArray(clean.map { JsonPrimitive(it) })
        }

        fun fromEntries(entries: Map<String, JsonElement?>): LabelOrderSettings =
            LabelOrderSettings(
                order = readOrder(entries[SyncedPrefKeys.LABEL_ORDER]),
                manualIds = readManualIds(entries[SyncedPrefKeys.LABEL_ORDER_MANUAL]),
            )

        fun sortLabels(
            labels: List<Label>,
            order: LabelOrder = LabelOrder.DEFAULT,
            manualIds: List<Long> = emptyList(),
        ): List<Label> = when (order) {
            LabelOrder.TITLE -> labels.sortedWith(byTitleAsc)
            LabelOrder.TITLE_DESC -> labels.sortedWith(byTitleDesc)
            LabelOrder.NEWEST -> labels.sortedWith(
                createdKnownFirst.thenByDescending { createdOf(it) }.thenBy { it.id },
            )
            LabelOrder.OLDEST -> labels.sortedWith(
                createdKnownFirst.thenBy { createdOf(it) }.thenBy { it.id },
            )
            LabelOrder.MANUAL -> {
                val clean = manualIds.asSequence().filter { it > 0L }.distinct().toList()
                if (clean.isEmpty()) {
                    labels.sortedWith(byTitleAsc)
                } else {
                    val byId = labels.associateBy { it.id }
                    val placed = ArrayList<Label>(labels.size)
                    val placedIds = HashSet<Long>()
                    for (id in clean) {
                        val found = byId[id] ?: continue
                        placed += found
                        placedIds += id
                    }
                    val remaining = labels.filterNot { it.id in placedIds }.sortedWith(byTitleAsc)
                    placed + remaining
                }
            }
        }
    }
}
