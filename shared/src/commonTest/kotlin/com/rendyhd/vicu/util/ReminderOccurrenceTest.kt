package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskReminder
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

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
        val rangAt = Instant.parse("2026-11-20T11:08:00Z").toEpochMilliseconds()
        assertFalse(ReminderOccurrence.isStale(once, "2026-11-20T11:08:00Z"))
        assertFalse(ReminderOccurrence.isStale(once, "2026-11-20T11:08:00Z", rangAt))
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

    @Test
    fun aRepeatingTaskWithoutADueDateMovesOnByItsReminder() {
        val rangAt = Instant.parse("2026-11-20T11:08:00Z").toEpochMilliseconds()
        // The task after one completion in the app: no due date, and its reminder moved on.
        val undated = Task(
            id = 7,
            title = "test",
            dueDate = "0001-01-01T00:00:00Z",
            repeatAfter = 86_400,
            reminders = listOf(TaskReminder(reminder = "2026-11-21T11:08:00Z")),
        )
        // Cannot tell the occurrences apart only by due dates (the due dates are unset), but the reminder the
        // notification rang for is gone, so it belongs to a completed occurrence and must not
        // complete the next one (Vicu-Mobile#113).
        assertTrue(ReminderOccurrence.isStale(undated, "0001-01-01T00:00:00Z", rangAt))
        // The same task before the completion: the reminder is still there, so Mark Complete
        // should still work.
        val stillDue = undated.copy(reminders = listOf(TaskReminder(reminder = "2026-11-20T11:08:00Z")))
        assertFalse(ReminderOccurrence.isStale(stillDue, "0001-01-01T00:00:00Z", rangAt))
        // A notification from an older version has no reminder time, so only the due dates are
        // compared, as before.
        assertFalse(ReminderOccurrence.isStale(undated, "0001-01-01T00:00:00Z"))
    }
}
