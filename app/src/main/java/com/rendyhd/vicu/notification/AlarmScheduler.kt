package com.rendyhd.vicu.notification

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.rendyhd.vicu.data.local.ReminderAlarmRegistry
import com.rendyhd.vicu.data.local.SnoozeEntry
import com.rendyhd.vicu.data.local.SnoozeStore
import com.rendyhd.vicu.data.local.dao.TaskDao
import com.rendyhd.vicu.data.mapper.TaskMapper
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.util.ReminderAlarmBackend
import com.rendyhd.vicu.util.ReminderAlarmCoordinator
import com.rendyhd.vicu.util.ReminderAlarmSpec
import com.rendyhd.vicu.util.ReminderOccurrence
import com.rendyhd.vicu.util.SnoozeRules
import com.rendyhd.vicu.util.TaskReminderNotifications
import com.rendyhd.vicu.util.TimeSource
import kotlinx.coroutines.CancellationException

/**
 * Registers task reminder alarms with AlarmManager. Which alarms exist is tracked in
 * [ReminderAlarmRegistry], so an alarm can be cancelled exactly (completed or deleted task,
 * removed reminder, sign-out) instead of probing request codes. The pure rules live in
 * [com.rendyhd.vicu.util.ReminderAlarms]; [AlarmReceiver] re-checks the task when an alarm fires.
 */
class AlarmScheduler(
    private val context: Context,
    private val taskDao: TaskDao,
    private val taskMapper: TaskMapper,
    private val snoozeStore: SnoozeStore,
    registry: ReminderAlarmRegistry,
    private val time: TimeSource,
) : TaskReminderNotifications {
    companion object {
        private const val TAG = "AlarmScheduler"
    }

    private val alarmManager: AlarmManager
        get() = context.getSystemService(AlarmManager::class.java)

    private val coordinator = ReminderAlarmCoordinator(
        registry = registry,
        backend = object : ReminderAlarmBackend {
            override fun schedule(alarm: ReminderAlarmSpec, taskTitle: String) =
                registerReminderAlarm(alarm, taskTitle)

            override fun cancel(requestCode: Int) = cancelReminderAlarm(requestCode)
        },
        nowMillis = { time.now().toEpochMilliseconds() },
        allTasksProvider = {
            taskDao.getAllWithReminders().map { entity -> with(taskMapper) { entity.toDomain() } }
        },
    )

    /** Replaces the alarms of [task] with the ones its reminders call for right now. */
    suspend fun scheduleForTask(task: Task) {
        try {
            coordinator.scheduleForTask(task)
            dismissStaleReminders(mapOf(task.id to task))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "scheduleForTask(${task.id}) failed", e)
        }
    }

    suspend fun rescheduleAll() {
        Log.d(TAG, "rescheduleAll() start")
        try {
            val entities = taskDao.getAllWithReminders()
            val tasks = entities.map { entity -> with(taskMapper) { entity.toDomain() } }
            // A full pass also cancels alarms of tasks that are no longer open with reminders.
            coordinator.reconcileAll(tasks)
            Log.d(TAG, "rescheduleAll() reconciled ${tasks.size} tasks")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "rescheduleAll() failed", e)
        }
    }

    /**
     * After a sync: brings the alarms of [changed] tasks in line and cancels those of
     * [removedTaskIds], one registry pass for the whole batch. A task that is done or gone also
     * loses a pending snooze.
     */
    suspend fun updateAlarms(changed: List<Task>, removedTaskIds: Set<Long>) {
        try {
            coordinator.reconcileTasks(changed, removedTaskIds)
            changed.filter { it.done }.forEach { cancelSnooze(it.id) }
            removedTaskIds.forEach { cancelSnooze(it) }
            dismissStaleReminders(changed.associateBy { it.id } + removedTaskIds.associateWith { null })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "updateAlarms() failed", e)
        }
    }

    /** Cancels everything for a task, including a pending snooze (task done/deleted). */
    override suspend fun cancelForTask(taskId: Long) {
        try {
            coordinator.cancelForTask(taskId)
            cancelSnooze(taskId)
            val task = taskDao.getByIdSync(taskId)?.let { entity -> with(taskMapper) { entity.toDomain() } }
            dismissStaleReminders(mapOf(taskId to task))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "cancelForTask($taskId) failed", e)
        }
    }

    /**
     * Takes away the reminder notifications on screen of [tasks] (id to the task as stored now,
     * null when gone) that no longer belong to their task: completed or deleted, here, in a widget
     * or on another device, or a repeating task that moved on to its next occurrence
     * (Vicu-Mobile#113). A notification for the occurrence still due stays.
     */
    private fun dismissStaleReminders(tasks: Map<Long, Task?>) {
        if (tasks.isEmpty()) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val shown = try {
            manager.activeNotifications.filter {
                it.tag == null && it.notification.channelId == NotificationChannelManager.CHANNEL_TASK_REMINDERS
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not read the notifications on screen", e)
            return
        }
        for (entry in shown) {
            val taskId = tasks.keys.firstOrNull { it.toInt() == entry.id } ?: continue
            val extras = entry.notification.extras
            val notifiedDue = extras.getString(TaskReminderNotification.EXTRA_OCCURRENCE_DUE)
            val notifiedReminderAt = if (extras.containsKey(TaskReminderNotification.EXTRA_OCCURRENCE_REMINDER_AT)) {
                extras.getLong(TaskReminderNotification.EXTRA_OCCURRENCE_REMINDER_AT)
            } else {
                null
            }
            val stale = ReminderOccurrence.isStale(tasks[taskId], notifiedDue, notifiedReminderAt)
            if (stale) manager.cancel(entry.id)
        }
    }

    /** Sign-out: cancels every reminder alarm and every pending snooze. */
    suspend fun cancelAll() {
        try {
            coordinator.cancelAll()
            snoozeStore.all().forEach { cancelSnooze(it.taskId) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "cancelAll() failed", e)
        }
    }

    /** The "Snooze" notification action: fires the reminder again one snooze period from now. */
    override suspend fun snooze(taskId: Long, taskTitle: String, due: String?, reminderAtMillis: Long?) {
        scheduleSnooze(
            taskId,
            taskTitle,
            SnoozeRules.triggerAfterSnooze(time.now().toEpochMilliseconds()),
            due,
            reminderAtMillis,
        )
    }

    suspend fun scheduleSnooze(
        taskId: Long,
        taskTitle: String,
        triggerAtMillis: Long,
        due: String?,
        reminderAtMillis: Long? = null,
    ) {
        snoozeStore.put(SnoozeEntry(taskId, taskTitle, triggerAtMillis, due, reminderAtMillis))
        try {
            registerSnoozeAlarm(taskId, taskTitle, triggerAtMillis)
        } catch (e: Exception) {
            Log.e(TAG, "scheduleSnooze($taskId) failed", e)
        }
    }

    suspend fun cancelSnooze(taskId: Long) {
        try {
            val pending = PendingIntent.getBroadcast(
                context,
                snoozeRequestCode(taskId),
                Intent(context, AlarmReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        } catch (e: Exception) {
            Log.e(TAG, "cancelSnooze($taskId) failed", e)
        }
        snoozeStore.remove(taskId)
    }

    /** Re-registers persisted snoozes after a reboot; past-due ones fire one minute out. */
    suspend fun rescheduleSnoozes() {
        val now = time.now().toEpochMilliseconds()
        snoozeStore.all().forEach { entry ->
            try {
                registerSnoozeAlarm(entry.taskId, entry.title, SnoozeRules.triggerAfterRestore(entry.triggerAtMillis, now))
            } catch (e: Exception) {
                Log.e(TAG, "rescheduleSnoozes(${entry.taskId}) failed", e)
            }
        }
    }

    /** Snoozes live in their own request-code space so the reminder sweep can't hit them. */
    private fun snoozeRequestCode(taskId: Long): Int = "snooze:$taskId".hashCode()

    private fun registerSnoozeAlarm(taskId: Long, taskTitle: String, triggerAtMillis: Long) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_TASK_ID, taskId)
            putExtra(AlarmReceiver.EXTRA_TASK_TITLE, taskTitle)
            putExtra(AlarmReceiver.EXTRA_IS_SNOOZE, true)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            snoozeRequestCode(taskId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            return
        }
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
    }

    private fun cancelReminderAlarm(requestCode: Int) {
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pending != null) {
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }

    private fun registerReminderAlarm(alarm: ReminderAlarmSpec, taskTitle: String) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_TASK_ID, alarm.taskId)
            putExtra(AlarmReceiver.EXTRA_TASK_TITLE, taskTitle)
            // The receiver checks that the task still has a reminder resolving to this time.
            putExtra(AlarmReceiver.EXTRA_TRIGGER_AT_MILLIS, alarm.triggerAtMillis)
        }
        fun buildPending(): PendingIntent = PendingIntent.getBroadcast(
            context,
            alarm.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun setAlarm(pending: PendingIntent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                // Without the exact-alarm permission, fall back to an inexact alarm so the
                // reminder still fires (approximately) instead of silently dying. The Settings
                // banner prompts the user to grant exact alarms for precise timing.
                Log.w(TAG, "Exact alarms not permitted - scheduling inexact fallback")
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.triggerAtMillis, pending)
                return
            }
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                alarm.triggerAtMillis,
                pending,
            )
        }

        try {
            setAlarm(buildPending())
        } catch (e: IllegalStateException) {
            // AlarmManager checks the 500-alarm UID limit before replacing a matching PendingIntent.
            // Cancelling this code first frees its slot for an in-place update.
            cancelReminderAlarm(alarm.requestCode)
            setAlarm(buildPending())
        }
        Log.d(TAG, "Scheduled alarm taskId=${alarm.taskId} index=${alarm.reminderIndex} at ${alarm.triggerAtMillis}")
    }
}
