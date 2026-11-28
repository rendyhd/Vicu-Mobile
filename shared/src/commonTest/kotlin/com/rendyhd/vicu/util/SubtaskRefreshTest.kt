package com.rendyhd.vicu.util

import com.rendyhd.vicu.util.SubtaskRefresh.Tick
import kotlin.test.Test
import kotlin.test.assertEquals

class SubtaskRefreshTest {
    private fun tick(
        dragging: Boolean = false,
        writingOrder: Boolean = false,
        unsavedText: Boolean = false,
        waitingChanges: Boolean = false,
        positionsKnown: Boolean = true,
    ) = SubtaskRefresh.tick(dragging, writingOrder, unsavedText, waitingChanges, positionsKnown)

    @Test
    fun anIdleListIsReadEveryFifteenSeconds() {
        assertEquals(15_000L, SubtaskRefresh.INTERVAL_MS)
        assertEquals(Tick.READ, tick())
        assertEquals(Tick.READ, tick(positionsKnown = false))
    }

    @Test
    fun nothingIsReadWhileASubtaskIsDragged() {
        assertEquals(Tick.SKIP, tick(dragging = true))
        assertEquals(Tick.SKIP, tick(dragging = true, positionsKnown = false))
    }

    @Test
    fun nothingIsReadWhileANewOrderIsBeingWritten() {
        assertEquals(Tick.SKIP, tick(writingOrder = true, positionsKnown = false))
    }

    @Test
    fun unsavedTextSkipsTheTaskButNotTheFirstPositions() {
        assertEquals(Tick.SKIP, tick(unsavedText = true))
        assertEquals(Tick.POSITIONS_ONLY, tick(unsavedText = true, positionsKnown = false))
    }

    @Test
    fun waitingChangesSkipTheTaskButNotTheFirstPositions() {
        assertEquals(Tick.SKIP, tick(waitingChanges = true))
        assertEquals(Tick.POSITIONS_ONLY, tick(waitingChanges = true, positionsKnown = false))
    }
}
