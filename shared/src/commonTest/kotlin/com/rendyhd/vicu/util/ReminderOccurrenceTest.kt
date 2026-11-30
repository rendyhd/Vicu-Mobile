package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReminderOccurrenceTest {

    private val daily = Task(id = 7, title = "Water the plants", dueDate = "2026-11-20T11:08:00Z", repeatAfter = 86_400)

    @Test
    fun theOccurrenceStillDueIsNotStale() {
        assertFalse(ReminderOccurrence.isStale(daily, "2026-11-20T11:08:00Z"))
        // Compared as instants, not as text.
        assertFalse(ReminderOccurrence.isStale(daily, "2026-11-20T12:08:00+01:00"))
    }

    @Test
    fun aRepeatingTaskThatMovedOnLeftTheNotificationBehind() {
        val next = daily.copy(dueDate = "2026-11-21T11:08:00Z")
        assertTrue(ReminderOccurrence.isStale(next, "2026-11-20T11:08:00Z"))
    }

    @Test
    fun doneOrMissingIsAlwaysStale() {
        assertTrue(ReminderOccurrence.isStale(daily.copy(done = true), "2026-11-20T11:08:00Z"))
        assertTrue(ReminderOccurrence.isStale(daily.copy(done = true), null))
        assertTrue(ReminderOccurrence.isStale(null, null))
    }

    @Test
    fun aTaskThatDoesNotRepeatKeepsItsNotificationWhenTheDateMoves() {
        val once = daily.copy(repeatAfter = 0, dueDate = "2026-11-22T09:00:00Z")
        assertFalse(ReminderOccurrence.isStale(once, "2026-11-20T11:08:00Z"))
    }

    @Test
    fun aNotificationFromAnOlderVersionKnowsNoOccurrence() {
        assertFalse(ReminderOccurrence.isStale(daily.copy(dueDate = "2026-11-21T11:08:00Z"), null))
    }

    @Test
    fun noDateOnBothSidesIsTheSameOccurrence() {
        val undated = daily.copy(dueDate = "")
        assertFalse(ReminderOccurrence.isStale(undated, ""))
        assertFalse(ReminderOccurrence.isStale(undated, "0001-01-01T00:00:00Z"))
        assertTrue(ReminderOccurrence.isStale(daily, ""))
    }
}
