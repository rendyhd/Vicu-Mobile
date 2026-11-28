package com.rendyhd.vicu.ui.components.task

import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NotesFocusScopeTest {
    private class RecordingFocusManager : FocusManager {
        val cleared = mutableListOf<Boolean>()
        val moved = mutableListOf<FocusDirection>()
        override fun clearFocus(force: Boolean) {
            cleared += force
        }
        override fun moveFocus(focusDirection: FocusDirection): Boolean {
            moved += focusDirection
            return true
        }
    }

    @Test
    fun theNotesCannotClearFocusHeldElsewhere() {
        // Vicu-Mobile#116: the editor clears the focus as it appears, while the title holds it.
        val window = RecordingFocusManager()
        val scope = NotesFocusScope(window) { false }

        scope.clearFocus()
        scope.clearFocus(force = true)

        assertEquals(emptyList(), window.cleared)
    }

    @Test
    fun theNotesClearTheirOwnFocus() {
        val window = RecordingFocusManager()
        var inNotes = true
        val scope = NotesFocusScope(window) { inNotes }

        scope.clearFocus(force = true)
        inNotes = false
        scope.clearFocus()

        assertEquals(listOf(true), window.cleared)
    }

    @Test
    fun movingFocusIsPassedOn() {
        val window = RecordingFocusManager()
        val scope = NotesFocusScope(window) { false }

        assertTrue(scope.moveFocus(FocusDirection.Down))
        assertEquals(listOf(FocusDirection.Down), window.moved)
    }
}
