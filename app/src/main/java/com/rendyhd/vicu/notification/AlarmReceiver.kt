package com.rendyhd.vicu.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.rendyhd.vicu.data.local.NotificationPrefsStore
import com.rendyhd.vicu.data.local.SnoozeStore
import com.rendyhd.vicu.data.local.dao.TaskDao
import com.rendyhd.vicu.data.mapper.TaskMapper
import com.rendyhd.vicu.util.ReminderAlarms
import com.rendyhd.vicu.util.ReminderFireDecision
import com.rendyhd.vicu.util.ReminderOccurrence
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import com.rendyhd.vicu.R

class AlarmReceiver : BroadcastReceiver(), KoinComponent {

    companion object {
        private const val TAG = "AlarmReceiver"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TASK_TITLE = "task_title"
        const val EXTRA_IS_SNOOZE = "is_snooze"

        /** The time the alarm was scheduled for; absent on alarms scheduled by older versions. */
        const val EXTRA_TRIGGER_AT_MILLIS = "trigger_at_millis"
    }

    private val prefsStore: NotificationPrefsStore by inject()
    private val snoozeStore: SnoozeStore by inject()
    private val taskDao: TaskDao by inject()
    private val taskMapper: TaskMapper by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L)
        val scheduledTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: context.getString(R.string.notification_task_reminder_title)
        val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
        val triggerAtMillis = if (intent.hasExtra(EXTRA_TRIGGER_AT_MILLIS)) {
            intent.getLongExtra(EXTRA_TRIGGER_AT_MILLIS, 0L)
        } else {
            null
        }
        Log.d(TAG, "Alarm fired for taskId=$taskId")

        // A snooze remembers the occurrence it was snoozed for.
        val snoozeEntry = if (isSnooze) {
            runBlocking {
                val entry = snoozeStore.all().firstOrNull { it.taskId == taskId }
                snoozeStore.remove(taskId)
                entry
            }
        } else {
            null
        }

        // The task may have been completed, deleted or re-timed on another device since this
        // alarm was set; show nothing unless it still has the reminder that fired.
        val task = runBlocking {
            taskDao.getByIdSync(taskId)?.let { entity -> with(taskMapper) { entity.toDomain() } }
        }
        // A repeating task completed since the snooze has moved on to its next occurrence.
        if (isSnooze && ReminderOccurrence.isStale(task, snoozeEntry?.due, snoozeEntry?.reminderAtMillis)) {
            Log.d(TAG, "Snooze of taskId=$taskId is for an occurrence completed since, showing nothing")
            return
        }
        val taskTitle = when (val decision = ReminderAlarms.decideFire(task, triggerAtMillis, isSnooze)) {
            is ReminderFireDecision.Show -> decision.title.ifBlank { scheduledTitle }
            is ReminderFireDecision.Skip -> {
                Log.d(TAG, "Stale reminder for taskId=$taskId (${decision.reason}), showing nothing")
                return
            }
        }

        // Check if reminders are enabled
        val prefs = runBlocking { prefsStore.getPrefs().first() }
        if (!prefs.taskRemindersEnabled) {
            Log.d(TAG, "Task reminders disabled, skipping")
            return
        }

        val occurrenceDue = snoozeEntry?.due ?: task?.let { ReminderOccurrence.dueOf(it) }
        // A fresh reminder is for the time the alarm was set for. A snooze keeps the one it was
        // snoozed for (its alarm is at the snooze time, not the reminder's).
        val occurrenceReminderAt = if (isSnooze) snoozeEntry?.reminderAtMillis else triggerAtMillis
        TaskReminderNotification.post(
            context,
            taskId,
            taskTitle,
            context.getString(R.string.notification_task_reminder_text),
            prefs.soundEnabled,
            occurrenceDue,
            occurrenceReminderAt,
        )
    }
}
