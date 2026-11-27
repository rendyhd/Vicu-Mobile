package com.rendyhd.vicu.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.rendyhd.vicu.R

class NotificationChannelManager(
    private val context: Context,
) {
    companion object {
        const val CHANNEL_TASK_REMINDERS = "task_reminders"
        const val CHANNEL_DAILY_SUMMARY = "daily_summary"
        const val CHANNEL_ROUTINES = "routine_reminders"
        const val CHANNEL_PLANNER = "planner_nudge"
        const val CHANNEL_TODAY_COUNT = "today_count"
    }

    fun createChannels() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val taskReminders = NotificationChannel(
            CHANNEL_TASK_REMINDERS,
            context.getString(R.string.channel_task_reminders_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_task_reminders_description)
        }

        val dailySummary = NotificationChannel(
            CHANNEL_DAILY_SUMMARY,
            context.getString(R.string.channel_daily_summary_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_daily_summary_description)
        }

        val routines = NotificationChannel(
            CHANNEL_ROUTINES,
            context.getString(R.string.channel_routines_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_routines_description)
        }

        val planner = NotificationChannel(
            CHANNEL_PLANNER,
            context.getString(R.string.channel_planner_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_planner_description)
        }

        // The count on the app icon (TodayCountNotification): launchers take badges from
        // notifications, so this one is silent and does not peek, but shows its badge.
        val todayCount = NotificationChannel(
            CHANNEL_TODAY_COUNT,
            context.getString(R.string.channel_today_count_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.channel_today_count_description)
            setShowBadge(true)
        }

        manager.createNotificationChannels(listOf(taskReminders, dailySummary, routines, planner, todayCount))
    }
}
