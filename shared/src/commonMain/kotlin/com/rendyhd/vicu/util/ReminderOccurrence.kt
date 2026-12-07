package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task

/**
 * A reminder notification belongs to one occurrence of its task: the due date the task had when
 * the reminder was shown or snoozed, and the reminder time that rang (Vicu-Mobile#113). Once that
 * occurrence is completed, here or elsewhere, a repeating task is open again with a later due date,
 * and its reminders have moved on by the repeat interval too (even a task without a due date), so
 * the notification left on screen must neither complete the next occurrence nor ring again for it.
 */
object ReminderOccurrence {

    /** What a notification remembers of its occurrence: the due date, "" for none. */
    fun dueOf(task: Task): String = task.dueDate

    /**
     * Whether a notification shown for the occurrence due at [notifiedDue] and rung by the
     * reminder at [notifiedReminderAtMillis] no longer belongs to [task] as the phone holds it
     * now. A missing or done task is always stale. When both [notifiedDue] and
     * [notifiedReminderAtMillis] are null, the notification does not know its occurrence (posted
     * by an older version, or a location reminder): only done or missing then counts.
     *
     * The due date alone cannot tell a repeating task without one apart from its next occurrence
     * (e.g., both are "no date"): the reminder time is what moves on there.
     */
    fun isStale(task: Task?, notifiedDue: String?, notifiedReminderAtMillis: Long? = null): Boolean = when {
        task == null || task.done -> true
        !RepeatCompletion.repeats(task.repeatAfter, task.repeatMode) -> false
        // A later due date: the completion moved the task on.
        notifiedDue != null && !RepeatCompletion.sameInstant(notifiedDue, task.dueDate) -> true
        // The reminder that rang is no longer one of the task's: the occurrence has passed.
        notifiedReminderAtMillis != null && task.reminders.none {
            ReminderAlarms.resolveTriggerMillis(it, task) == notifiedReminderAtMillis
        } -> true
        else -> false
    }
}
