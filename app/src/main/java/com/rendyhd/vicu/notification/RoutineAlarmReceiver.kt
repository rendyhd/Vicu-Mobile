package com.rendyhd.vicu.notification

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.rendyhd.vicu.MainActivity
import com.rendyhd.vicu.putViewTarget
import com.rendyhd.vicu.ui.navigation.ViewTarget
import com.rendyhd.vicu.R
import com.rendyhd.vicu.util.RoutineReminderCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class RoutineAlarmReceiver : BroadcastReceiver(), KoinComponent {
    companion object {
        const val EXTRA_OCCURRENCE_KEY = "routine_occurrence_key"
        const val EXTRA_ROUTINE_ID = "routine_id"
        const val EXTRA_DATE = "routine_date"
        const val EXTRA_SLOT_ID = "routine_slot_id"
        const val EXTRA_TITLE = "routine_title"
        const val EXTRA_FOLLOW_UP = "routine_follow_up"
    }

    private val check: RoutineReminderCheck by inject()
    private val alarmScheduler: RoutineAlarmScheduler by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val routineId = intent.getStringExtra(EXTRA_ROUTINE_ID) ?: return
        val date = intent.getStringExtra(EXTRA_DATE) ?: return
        val slotId = intent.getStringExtra(EXTRA_SLOT_ID) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Routine"
        val key = intent.getStringExtra(EXTRA_OCCURRENCE_KEY) ?: "$routineId:$date:$slotId"
        val followUp = intent.getBooleanExtra(EXTRA_FOLLOW_UP, false)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (check.stillDue(routineId, date, key)) post(context, routineId, date, slotId, title, key, followUp)
                // Extend the rolling window if coverage is running low (for example if midnight maintenance was delayed).
                alarmScheduler.topUpIfLow()
            } finally {
                pending.finish()
            }
        }
    }

    private fun post(
        context: Context,
        routineId: String,
        date: String,
        slotId: String,
        title: String,
        key: String,
        followUp: Boolean,
    ) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putViewTarget(ViewTarget.Routines)
        }
        val openPending = PendingIntent.getActivity(
            context,
            "open:$key".hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun actionPending(action: String): PendingIntent {
            val actionIntent = Intent(context, RoutineNotificationActionReceiver::class.java).apply {
                this.action = action
                putExtra(EXTRA_ROUTINE_ID, routineId)
                putExtra(EXTRA_DATE, date)
                putExtra(EXTRA_SLOT_ID, slotId)
                putExtra(EXTRA_OCCURRENCE_KEY, key)
            }
            return PendingIntent.getBroadcast(
                context,
                "$action:$key".hashCode(),
                actionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        val notification = NotificationCompat.Builder(context, NotificationChannelManager.CHANNEL_ROUTINES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (followUp) context.getString(R.string.routine_notification_still_time, title) else title)
            .setContentText(context.getString(if (followUp) R.string.routine_notification_follow_up else R.string.routine_notification_reminder))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, context.getString(R.string.notification_action_complete), actionPending(RoutineNotificationActionReceiver.ACTION_COMPLETE))
            .addAction(0, context.getString(R.string.notification_action_skip), actionPending(RoutineNotificationActionReceiver.ACTION_SKIP))
            .build()
        try {
            NotificationManagerCompat.from(context).notify("routine:$key".hashCode(), notification)
        } catch (_: SecurityException) {
            // Notification permission may have been declined; alarms stay scheduled.
        }
    }
}
