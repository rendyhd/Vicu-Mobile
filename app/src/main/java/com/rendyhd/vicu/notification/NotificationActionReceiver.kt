package com.rendyhd.vicu.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.rendyhd.vicu.util.NotificationActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import com.rendyhd.vicu.R

class NotificationActionReceiver : BroadcastReceiver(), KoinComponent {

    companion object {
        private const val TAG = "NotifActionReceiver"
        const val ACTION_COMPLETE = "com.rendyhd.vicu.ACTION_COMPLETE"
        const val ACTION_SNOOZE = "com.rendyhd.vicu.ACTION_SNOOZE"
    }

    private val actions: NotificationActions by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(AlarmReceiver.EXTRA_TASK_ID, 0L)
        if (taskId == 0L) return

        // Dismiss the notification
        NotificationManagerCompat.from(context).cancel(taskId.toInt())

        // The occurrence the notification was shown for; absent on ones posted by older versions.
        val occurrenceDue = intent.getStringExtra(TaskReminderNotification.EXTRA_OCCURRENCE_DUE)
        val occurrenceReminderAt = if (intent.hasExtra(TaskReminderNotification.EXTRA_OCCURRENCE_REMINDER_AT)) {
            intent.getLongExtra(TaskReminderNotification.EXTRA_OCCURRENCE_REMINDER_AT, 0L)
        } else {
            null
        }
        when (intent.action) {
            ACTION_COMPLETE -> handleComplete(taskId, occurrenceDue, occurrenceReminderAt)
            ACTION_SNOOZE -> handleSnooze(context, taskId, intent, occurrenceDue, occurrenceReminderAt)
        }
    }

    private fun handleComplete(taskId: Long, occurrenceDue: String?, occurrenceReminderAt: Long?) {
        Log.d(TAG, "Completing task $taskId")
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Stored and queued, not sent (see NotificationActions.completeTask): the queued
                // change triggers a sync, which WorkManager runs even if this process is gone.
                actions.completeTask(taskId, occurrenceDue, occurrenceReminderAt)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to complete task $taskId", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun handleSnooze(
        context: Context,
        taskId: Long,
        intent: Intent,
        occurrenceDue: String?,
        occurrenceReminderAt: Long?,
    ) {
        val taskTitle = intent.getStringExtra(AlarmReceiver.EXTRA_TASK_TITLE) ?: context.getString(R.string.notification_task_reminder_title)
        Log.d(TAG, "Snoozing task $taskId for 15 minutes")
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                actions.snoozeTask(taskId, taskTitle, occurrenceDue, occurrenceReminderAt)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
