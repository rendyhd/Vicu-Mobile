package com.rendyhd.vicu.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class BottomBarSlotType {
    TODAY,

    /** The day planner; the bar leaves it out while the planner is off. */
    PLAN,
    UPCOMING,
    ANYTIME,
    PROJECT,
    CUSTOM_LIST,
}

@Serializable
data class BottomBarSlot(
    val type: BottomBarSlotType,
    val referenceId: String = "",
    val iconKey: String = "",
    /** The icon colour of a project or custom list slot (one of `PRESET_COLORS`); empty for none. */
    val colorHex: String = "",
) {
    companion object {
        val DEFAULT_SLOTS = listOf(
            BottomBarSlot(BottomBarSlotType.TODAY),
            BottomBarSlot(BottomBarSlotType.UPCOMING),
            BottomBarSlot(BottomBarSlotType.ANYTIME),
        )

        /** Slots per row: the Inbox comes first and is not one of them. */
        const val ROW_SIZE = 3

        /**
         * What a second row starts with when it is first turned on: the custom lists the first row
         * does not hold, in their order, then the smart lists it does not hold, then the defaults,
         * three in all. The user changes them in Settings.
         */
        fun secondRowSeed(firstRow: List<BottomBarSlot>, customListIds: List<String>): List<BottomBarSlot> {
            val onFirst = firstRow.toSet()
            val lists = customListIds.map { BottomBarSlot(BottomBarSlotType.CUSTOM_LIST, referenceId = it) }
            return (lists + DEFAULT_SLOTS)
                .filter { candidate -> onFirst.none { it.type == candidate.type && it.referenceId == candidate.referenceId } }
                .plus(DEFAULT_SLOTS)
                .distinct()
                .take(ROW_SIZE)
        }
    }
}

/** The bottom bar as the user set it up in Settings. */
data class BottomBarConfig(
    val slots: List<BottomBarSlot> = BottomBarSlot.DEFAULT_SLOTS,
    /** Whether the Inbox, Today, Upcoming and Anytime icons are drawn in their identity colours. */
    val smartListColors: Boolean = true,
    /**
     * The second row's slots, reached by a swipe on the bar or a hold on the Inbox. Kept while the
     * row is off, so turning it on again brings them back; empty until it is first turned on.
     */
    val secondRow: List<BottomBarSlot> = emptyList(),
    val secondRowEnabled: Boolean = false,
) {
    /** The second row the bar shows: its slots while it is on, else none. */
    val shownSecondRow: List<BottomBarSlot>
        get() = if (secondRowEnabled && secondRow.size == BottomBarSlot.ROW_SIZE) secondRow else emptyList()
}
