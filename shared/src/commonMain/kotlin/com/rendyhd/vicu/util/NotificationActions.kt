package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.OccurrenceStatus
import com.rendyhd.vicu.domain.repository.PlatformRepositoryHooks
import com.rendyhd.vicu.domain.repository.RoutineRepository
import com.rendyhd.vicu.domain.repository.TaskRepository

/** The platform's task reminders, as the notification actions need them. */
interface TaskReminderNotifications {
    /** Cancels the reminders and a pending snooze of [taskId] (it was completed or deleted). */
    suspend fun cancelForTask(taskId: Long)

    /**
     * Rings the reminder of [taskId] again one snooze period from now, for the occurrence due at
     * [due] (null when the notification did not know it).
     */
    suspend fun snooze(taskId: Long, taskTitle: String, due: String? = null)
}

/**
 * What the buttons on a reminder or routine notification do, the same on every platform. The
 * platform only dismisses the notification and keeps itself running until the call returns.
 */
class NotificationActions(
    private val taskRepository: TaskRepository,
    private val routineRepository: RoutineRepository,
    private val reminders: TaskReminderNotifications,
    private val hooks: PlatformRepositoryHooks,
) {
    /**
     * "Mark Complete": an explicit completion, never a toggle, so a task that sync already stored
     * as done (completed on another device) stays done. It is stored and queued, not sent: the
     * platform may stop the app at any moment, and the queued change triggers a sync.
     *
     * [notifiedDue] is the occurrence the notification was shown for (ReminderOccurrence). When
     * that occurrence was completed already, here or on another device, a repeating task is open
     * again with a later due date: the button then does nothing, instead of completing the next
     * occurrence too (Vicu-Mobile#113). Null for a notification that does not know it.
     */
    suspend fun completeTask(taskId: Long, notifiedDue: String? = null) {
        if (notifiedDue != null) {
            val task = taskRepository.getByIds(setOf(taskId)).firstOrNull()
            if (task != null && ReminderOccurrence.isStale(task, notifiedDue)) return
        }
        taskRepository.setDoneInBackground(taskId, true)
        reminders.cancelForTask(taskId)
        hooks.updateWidgets()
    }

    /** "Snooze": the reminder rings again one snooze period from now. */
    suspend fun snoozeTask(taskId: Long, taskTitle: String, notifiedDue: String? = null) {
        reminders.snooze(taskId, taskTitle, notifiedDue)
    }

    /** "Complete" or "Skip" on a routine reminder. */
    suspend fun setRoutineStatus(routineId: String, date: String, slotId: String, status: OccurrenceStatus) {
        routineRepository.setOccurrenceStatus(routineId, date, slotId, status)
        hooks.routinesChanged()
    }
}
