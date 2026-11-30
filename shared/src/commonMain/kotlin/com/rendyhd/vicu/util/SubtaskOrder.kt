package com.rendyhd.vicu.util

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Subtask lists (docs/cross-app-semantics-v1.md section 19): the order is the subtasks' positions
 * in the parent project's order view, which everyone on a shared project reads; where done subtasks
 * show is the account's `subtask_done.<taskId>`; the add field also finds subtasks. Version 1 kept
 * the order in the account's `subtask_order.<taskId>`, which is still read until the next move.
 *
 * A port of the desktop's `src/shared/subtask-order.ts` with the same names; both run the
 * `subtaskOrder` vectors of the contract fixture.
 */
object SubtaskOrder {
    /** The distance between two subtasks when a list is renumbered (section 19.1). */
    const val SUBTASK_POSITION_STEP = 65_536.0

    /** Neighbours closer than this leave no room between them. */
    private const val MIN_GAP = 1.0

    // --- Order view ------------------------------------------------------------------------------

    /** A project view as the order view rule reads it. */
    data class OrderViewCandidate(val id: Long, val viewKind: String, val position: Double = 0.0)

    /** The project's order view: its first table view, else its first list view, else null. */
    fun orderViewOf(views: List<OrderViewCandidate>): Long? {
        val ranked = views.sortedWith(compareBy<OrderViewCandidate> { it.position }.thenBy { it.id })
        return ranked.firstOrNull { it.viewKind == "table" }?.id
            ?: ranked.firstOrNull { it.viewKind == "list" }?.id
    }

    // --- Sorting ---------------------------------------------------------------------------------

    /** A position that counts: a finite number above 0. Anything else is no position. */
    fun hasSubtaskPosition(position: Double?): Boolean = position != null && position.isFinite() && position > 0.0

    /**
     * The subtasks in the order of section 19.1: those with a position by position (equal positions
     * keep the server's order), then those without one in the server's order. [items] is the
     * server's order.
     */
    fun <T> sortByPosition(items: List<T>, positionOf: (T) -> Double?): List<T> {
        // sortedBy is stable: equal positions keep the server's order.
        val placed = items.filter { hasSubtaskPosition(positionOf(it)) }.sortedBy { positionOf(it)!! }
        val rest = items.filterNot { hasSubtaskPosition(positionOf(it)) }
        return placed + rest
    }

    // --- Version 1: the account's `subtask_order.<taskId>` --------------------------------------

    fun subtaskOrderKey(taskId: Long): String = "subtask_order.$taskId"

    /** The ids a version 1 entry holds; anything else acts as no entry. */
    fun readSubtaskOrder(value: JsonElement?): List<Long> =
        (value as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.longOrNull }.orEmpty()

    /** Whether a version 1 entry still orders the list. */
    fun hasLegacyOrder(value: JsonElement?): Boolean = readSubtaskOrder(value).isNotEmpty()

    /** Version 1: ids listed first, in the listed order; the others follow as they came. */
    fun <T> sortSubtasks(items: List<T>, order: List<Long>, id: (T) -> Long): List<T> {
        if (order.isEmpty()) return items
        val place = order.withIndex().associate { (index, value) -> value to index }
        return items.sortedBy { place[id(it)] ?: Int.MAX_VALUE }
    }

    /**
     * The order a list is shown in: the version 1 entry while it holds ids, else the positions.
     * [items] is the server's order.
     */
    fun <T> orderSubtasks(items: List<T>, positionOf: (T) -> Double?, legacyValue: JsonElement?, id: (T) -> Long): List<T> {
        val legacy = readSubtaskOrder(legacyValue)
        return if (legacy.isNotEmpty()) sortSubtasks(items, legacy, id) else sortByPosition(items, positionOf)
    }

    // --- Moving ----------------------------------------------------------------------------------

    /**
     * A subtask as shown, in order. [elsewhere]: it is in another project than its parent. [title]
     * and [done] are read by Sort A to Z and Done to the end only.
     */
    data class ShownSubtask(
        val id: Long,
        val position: Double?,
        val elsewhere: Boolean = false,
        val title: String = "",
        val done: Boolean = false,
    )

    data class SubtaskWrite(val id: Long, val position: Double)

    data class SubtaskOrderPlan(
        /** The ids in their new order. */
        val order: List<Long>,
        /** The positions to write, one at a time, in this order. Empty when nothing changes. */
        val writes: List<SubtaskWrite>,
        /** Whether the version 1 entry is to be written `null` after the writes. */
        val clearLegacy: Boolean,
    )

    /** Every subtask in the parent's project, in [list]'s order, at 65536 times its place counted from 1. */
    fun renumberSubtasks(list: List<ShownSubtask>, legacy: Boolean = false): SubtaskOrderPlan {
        val writes = mutableListOf<SubtaskWrite>()
        for (item in list) {
            if (item.elsewhere) continue
            writes += SubtaskWrite(item.id, SUBTASK_POSITION_STEP * (writes.size + 1))
        }
        return SubtaskOrderPlan(list.map { it.id }, writes, clearLegacy = legacy)
    }

    /**
     * Moving subtask [id] so that it ends up at index [to] of the list. Null when it cannot move: not
     * listed, in another project, or [to] outside the list. One position when there is room, the
     * whole list renumbered when there is not or while the version 1 entry orders the list.
     */
    fun planSubtaskMove(list: List<ShownSubtask>, id: Long, to: Int, legacy: Boolean = false): SubtaskOrderPlan? {
        val from = list.indexOfFirst { it.id == id }
        if (from < 0 || to < 0 || to >= list.size) return null
        val moving = list[from]
        if (moving.elsewhere) return null
        val next = list.toMutableList().apply {
            removeAt(from)
            add(to, moving)
        }
        if (from == to) return SubtaskOrderPlan(next.map { it.id }, emptyList(), clearLegacy = false)
        if (legacy) return renumberSubtasks(next, legacy = true)

        val above = next.getOrNull(to - 1)?.position.takeIf { to > 0 }
        val below = next.getOrNull(to + 1)?.position
        val hasAbove = to > 0
        val hasBelow = to < next.lastIndex
        val position: Double? = when {
            hasAbove && hasBelow ->
                if (above != null && below != null && hasSubtaskPosition(above) && hasSubtaskPosition(below) && below - above >= MIN_GAP) {
                    (above + below) / 2
                } else {
                    null
                }
            hasBelow -> if (below != null && hasSubtaskPosition(below) && below >= MIN_GAP) below / 2 else null
            hasAbove -> if (above != null && hasSubtaskPosition(above)) above + SUBTASK_POSITION_STEP else null
            else -> null
        }
        if (position == null) return renumberSubtasks(next, legacy = false)
        return SubtaskOrderPlan(next.map { it.id }, listOf(SubtaskWrite(id, position)), clearLegacy = false)
    }

    /**
     * Sort A to Z: the list renumbered by title, [compare] being the reader's locale comparison that
     * ignores case and accents; equal titles keep their order.
     */
    fun planSortAZ(list: List<ShownSubtask>, compare: Comparator<String> = titleCompare(), legacy: Boolean = false): SubtaskOrderPlan =
        // sortedWith is stable: equal titles keep their order.
        renumberSubtasks(list.sortedWith { a, b -> compare.compare(a.title, b.title) }, legacy)

    /** Done to the end: the open subtasks in their order, then the done ones in theirs, renumbered. */
    fun planDoneToEnd(list: List<ShownSubtask>, legacy: Boolean = false): SubtaskOrderPlan =
        renumberSubtasks(list.filter { !it.done } + list.filter { it.done }, legacy)

    /** The comparison Sort A to Z uses: the reader's locale, ignoring case and accents. */
    fun titleCompare(): Comparator<String> = localeTitleComparator()

    // --- Done subtasks (section 19.2) ------------------------------------------------------------

    enum class SubtaskDoneSetting(val wire: String) { END("end"), HIDE("hide") }

    fun subtaskDoneKey(taskId: Long): String = "subtask_done.$taskId"

    /** `"end"` or `"hide"`; anything else is the default, done subtasks in their place. */
    fun readSubtaskDone(value: JsonElement?): SubtaskDoneSetting? {
        val primitive = value as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        return SubtaskDoneSetting.entries.firstOrNull { it.wire == primitive.content }
    }

    data class DoneLayout(
        /** The rows shown first, in order: everything for the default, else the open ones and the held. */
        val main: List<Long>,
        /** The done rows that go after: under the Done heading (`end`) or behind the line (`hide`). */
        val rest: List<Long>,
    )

    /** A row of a list as [doneLayout] reads it. */
    data class DoneItem(val id: Long, val done: Boolean)

    /**
     * Where the rows of a list go. [items] is in order; [held] are the ids that became done while
     * the list was on screen, which keep their place until it is opened again.
     */
    fun doneLayout(items: List<DoneItem>, setting: JsonElement?, held: Set<Long> = emptySet()): DoneLayout =
        doneLayout(items, readSubtaskDone(setting), held)

    fun doneLayout(items: List<DoneItem>, setting: SubtaskDoneSetting?, held: Set<Long> = emptySet()): DoneLayout {
        if (setting == null) return DoneLayout(items.map { it.id }, emptyList())
        val (rest, main) = items.partition { it.done && it.id !in held }
        return DoneLayout(main.map { it.id }, rest.map { it.id })
    }

    // --- Finding (section 19.3) ------------------------------------------------------------------

    /** How many matches the add field lists. */
    const val SUBTASK_FIND_LIMIT = 5

    /** A subtask as finding reads it. */
    data class FindItem(val id: Long, val title: String, val done: Boolean)

    /** Text folded for finding: decomposed, combining marks dropped, lower case without a locale. */
    fun foldForFind(text: String): String = foldTextForFind(text)

    /**
     * The subtasks whose title contains [text] (trimmed, folded): open ones first, then done ones,
     * each in the list's order, at most [limit]. Nothing for text without a character that is not a
     * space.
     */
    fun findSubtasks(items: List<FindItem>, text: String, limit: Int = SUBTASK_FIND_LIMIT): List<Long> {
        val needle = foldForFind(text.trim())
        if (needle.isEmpty()) return emptyList()
        val hits = items.filter { foldForFind(it.title).contains(needle) }
        return (hits.filter { !it.done } + hits.filter { it.done }).take(limit).map { it.id }
    }

    /** Every subtask that matches, in the list's order (the desktop's Find). */
    fun <T> filterSubtasks(items: List<T>, text: String, title: (T) -> String): List<T> {
        val needle = foldForFind(text.trim())
        if (needle.isEmpty()) return items
        return items.filter { foldForFind(title(it)).contains(needle) }
    }

    /** [ids] with [id] moved [delta] places, or null when it cannot go there. */
    fun movedId(ids: List<Long>, id: Long, delta: Int): List<Long>? {
        val from = ids.indexOf(id)
        val to = from + delta
        if (from < 0 || to < 0 || to >= ids.size) return null
        return ids.toMutableList().apply {
            removeAt(from)
            add(to, id)
        }
    }
}
