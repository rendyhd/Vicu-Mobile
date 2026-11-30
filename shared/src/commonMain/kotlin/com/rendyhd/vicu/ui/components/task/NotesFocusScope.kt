package com.rendyhd.vicu.ui.components.task

import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager

/**
 * The focus manager the notes editor is given. Cascade clears the window's focus whenever none of
 * its lines has focus, and it checks that as soon as it is composed, so notes that appear next to a
 * focused field took the focus from it: a new task opened at full height, or with shared text in its
 * notes, kept the keyboard up with nothing to type into (Vicu-Mobile#116). Through this the editor
 * can only clear focus it holds itself; [holdsFocus] says whether the focus is inside the notes.
 */
internal class NotesFocusScope(
    private val window: FocusManager,
    private val holdsFocus: () -> Boolean,
) : FocusManager {
    override fun clearFocus(force: Boolean) {
        if (holdsFocus()) window.clearFocus(force)
    }

    override fun moveFocus(focusDirection: FocusDirection): Boolean = window.moveFocus(focusDirection)
}
