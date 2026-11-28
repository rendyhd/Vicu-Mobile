package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task

/**
 * A reminder notification belongs to one occurrence of its task: the due date the task had when
 * the reminder was shown or snoozed (Vicu-Mobile#113). Once that occurrence is completed, here or
 * elsewhere, a repeating task is open again with a later due date, and the notification left on
 * screen must neither complete the next occurrence nor ring again for it.
 */
object ReminderOccurrence {

    /** What a notification remembers of its occurrence: the due date, "" for none. */
    fun dueOf(task: Task): String = task.dueDate

    /**
     * Whether a notification shown for the occurrence due at [notifiedDue] no longer belongs to
     * [task] as the phone holds it now. A missing or done task is always stale. [notifiedDue] null
     * means the notification does not know its occurrence (posted by an older version): only
     * done or missing then counts.
     */
    fun isStale(task: Task?, notifiedDue: String?): Boolean = when {
        task == null || task.done -> true
        notifiedDue == null -> false
        !RepeatCompletion.repeats(task.repeatAfter, task.repeatMode) -> false
        else -> !RepeatCompletion.sameInstant(notifiedDue, task.dueDate)
    }
}
