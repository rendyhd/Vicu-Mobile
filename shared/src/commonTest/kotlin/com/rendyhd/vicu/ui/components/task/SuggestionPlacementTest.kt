package com.rendyhd.vicu.ui.components.task

import kotlin.test.Test
import kotlin.test.assertEquals

/** Where the project, label and people suggestions open (issue 132): never over the keyboard. */
class SuggestionPlacementTest {

    // A 2400 px window: the status bar ends at 100, the keyboard starts at 1500.
    private fun place(fieldTop: Int, fieldBottom: Int, height: Int = 600, bottom: Int = 1500) = placeSuggestions(
        fieldTop = fieldTop,
        fieldBottom = fieldBottom,
        top = 100,
        bottom = bottom,
        wanted = 600,
        minimum = 250,
        height = height,
    )

    @Test
    fun `a field with room under it has the list under it`() {
        // The editor and quick add at full height: the title is at the top of the screen.
        assertEquals(SuggestionPlacement(y = 400, maxHeight = 600, above = false), place(fieldTop = 250, fieldBottom = 400))
        // Exactly enough room still counts.
        assertEquals(SuggestionPlacement(y = 900, maxHeight = 600, above = false), place(fieldTop = 750, fieldBottom = 900))
    }

    @Test
    fun `a field that sits on the keyboard has the list above it and ending at the field`() {
        // Compact quick add: only the row of chips is between the title and the keyboard.
        assertEquals(SuggestionPlacement(y = 600, maxHeight = 600, above = true), place(fieldTop = 1200, fieldBottom = 1350))
        // A shorter list still ends at the field.
        assertEquals(SuggestionPlacement(y = 1068, maxHeight = 600, above = true), place(fieldTop = 1200, fieldBottom = 1350, height = 132))
    }

    @Test
    fun `the side does not change as the list gets shorter`() {
        // One match would fit between the title and the keyboard, and still opens above.
        val one = place(fieldTop = 1200, fieldBottom = 1350, height = 132)
        assertEquals(true, one.above)
    }

    @Test
    fun `too little room on both sides takes the side with more and no taller than that room`() {
        // More above: the list is cut to the room under the status bar.
        assertEquals(SuggestionPlacement(y = 100, maxHeight = 400, above = true), place(fieldTop = 500, fieldBottom = 1300))
        // More under: it stays under the field and ends at the keyboard.
        assertEquals(SuggestionPlacement(y = 600, maxHeight = 500, above = false), place(fieldTop = 450, fieldBottom = 600, bottom = 1100))
    }

    @Test
    fun `no room at all keeps the list under the field at full height`() {
        // A phone on its side: the sheet fills what the keyboard leaves.
        assertEquals(SuggestionPlacement(y = 400, maxHeight = 600, above = false), place(fieldTop = 200, fieldBottom = 400, bottom = 500))
    }
}
