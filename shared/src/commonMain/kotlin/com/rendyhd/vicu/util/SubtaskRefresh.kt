package com.rendyhd.vicu.util

/**
 * Reading an open subtask list again (docs/cross-app-semantics-v1.md section 19.5): while the
 * editor is on screen and the app in front, the task and its subtasks' positions are read every
 * [INTERVAL_MS]; coming back to the foreground reads at once (the editor's loop starts again then).
 */
object SubtaskRefresh {
    const val INTERVAL_MS = 15_000L

    /** What one tick of the loop does. */
    enum class Tick {
        /** The task from the server, then the positions. */
        READ,

        /** Only the positions: the list has never had them, and reading the task now is not allowed. */
        POSITIONS_ONLY,

        /** Nothing this time. */
        SKIP,
    }

    /**
     * The tick for this moment. Nothing is read while a subtask is dragged or its new order is
     * being written (a read would move rows under the finger or bring the old order back). The task
     * is not read while a field of it has unsaved text or changes for it or its subtasks wait in the
     * queue; a list that never had its positions still gets them, since they change no field.
     */
    fun tick(
        dragging: Boolean,
        writingOrder: Boolean,
        unsavedText: Boolean,
        waitingChanges: Boolean,
        positionsKnown: Boolean,
    ): Tick = when {
        dragging || writingOrder -> Tick.SKIP
        unsavedText || waitingChanges -> if (positionsKnown) Tick.SKIP else Tick.POSITIONS_ONLY
        else -> Tick.READ
    }
}
