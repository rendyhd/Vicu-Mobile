package com.rendyhd.vicu.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.edit
import com.rendyhd.vicu.data.local.RoutinePrefsStore
import com.rendyhd.vicu.domain.repository.RoutineRepository
import com.rendyhd.vicu.util.RoutineAlarmBackend
import com.rendyhd.vicu.util.RoutineAlarmCoordinator
import com.rendyhd.vicu.util.RoutineAlarmPlanner
import com.rendyhd.vicu.util.RoutineAlarmRegistry
import com.rendyhd.vicu.util.RoutineAlarmSpec
import com.rendyhd.vicu.util.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlin.time.Duration.Companion.hours

class RoutineAlarmScheduler(
    private val context: Context,
    private val repository: RoutineRepository,
    private val prefsStore: RoutinePrefsStore,
    private val time: TimeSource,
) {
    companion object {
        private const val TAG = "RoutineAlarmScheduler"
        private const val HORIZON_DAYS = RoutineAlarmPlanner.ANDROID_HORIZON_DAYS
        private const val MAX_ALARMS = RoutineAlarmPlanner.ANDROID_MAX_ALARMS
        private const val LEGACY_HORIZON_DAYS = RoutineAlarmPlanner.LEGACY_ANDROID_HORIZON_DAYS
        private const val PREFS = "routine_alarm_ids"
        private const val KEY_IDS = "request_codes"
        private const val KEY_ENTRIES = "alarm_entries_v2"
        private const val KEY_LEGACY_SWEEP_DONE = "legacy_45d_sweep_done"
        private val MIN_COVERAGE = 36.hours
    }

    private val alarmManager: AlarmManager get() = context.getSystemService(AlarmManager::class.java)

    private val registry = object : RoutineAlarmRegistry {
        private fun prefs() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        override fun load(): Map<Int, Long> {
            val p = prefs()
            val result = LinkedHashMap<Int, Long>()
            // Backwards-compatible read of v3.0.0–v3.0.2 request codes so they are cancelled cleanly.
            p.getStringSet(KEY_IDS, emptySet()).orEmpty().forEach { raw ->
                raw.toIntOrNull()?.let { result[it] = 0L }
            }
            p.getStringSet(KEY_ENTRIES, emptySet()).orEmpty().forEach { raw ->
                val sep = raw.indexOf(':')
                if (sep <= 0) return@forEach
                val code = raw.substring(0, sep).toIntOrNull() ?: return@forEach
                val triggerAt = raw.substring(sep + 1).toLongOrNull() ?: 0L
                result[code] = triggerAt
            }
            return result
        }

        override fun save(entries: Map<Int, Long>) {
            prefs().edit {
                remove(KEY_IDS)
                if (entries.isEmpty()) {
                    remove(KEY_ENTRIES)
                } else {
                    putStringSet(
                        KEY_ENTRIES,
                        entries.entries.mapTo(HashSet()) { (code, at) -> "$code:$at" },
                    )
                }
            }
        }

        override fun isLegacySweepDone(): Boolean = prefs().getBoolean(KEY_LEGACY_SWEEP_DONE, false)

        override fun markLegacySweepDone() {
            prefs().edit { putBoolean(KEY_LEGACY_SWEEP_DONE, true) }
        }
    }

    private val coordinator = RoutineAlarmCoordinator(
        registry = registry,
        backend = object : RoutineAlarmBackend {
            override fun schedule(spec: RoutineAlarmSpec, requestCode: Int) =
                registerAlarm(spec, requestCode)

            override fun cancel(requestCode: Int) = cancelAlarm(requestCode)
        },
        maxAlarms = MAX_ALARMS,
    )

    suspend fun rescheduleAll() {
        try {
            // Paused from the Routines screen, or routines turned off in Settings.
            val enabled = prefsStore.remindersEnabled.first() && prefsStore.enabled.first()
            // Not the routines this account hid or turned off, nor read-only ones (cross-app semantics 6.9).
            val routines by lazy { mutableListOf<com.rendyhd.vicu.domain.model.Routine>() }
            var loaded = false
            suspend fun loadRoutines(): List<com.rendyhd.vicu.domain.model.Routine> {
                if (!loaded) {
                    routines.addAll(repository.observeReminderRoutines().first())
                    loaded = true
                }
                return routines
            }
            val now = time.now()
            val zone = time.zone()
            val count = coordinator.reschedule(
                enabled = enabled,
                specsProvider = {
                    RoutineAlarmPlanner.plan(loadRoutines(), now, zone, HORIZON_DAYS, MAX_ALARMS)
                },
                legacySpecsProvider = {
                    RoutineAlarmPlanner.plan(loadRoutines(), now, zone, LEGACY_HORIZON_DAYS)
                },
            )
            Log.d(TAG, "Scheduled $count routine alarms")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "rescheduleAll() failed", e)
        }
    }

    /**
     * Extends the rolling window when remaining coverage drops below [MIN_COVERAGE], without
     * cancelling live future alarms (so an armed same-day follow-up is preserved).
     */
    suspend fun topUpIfLow() {
        try {
            val enabled = prefsStore.remindersEnabled.first() && prefsStore.enabled.first()
            val now = time.now()
            val zone = time.zone()
            val added = coordinator.topUpIfLow(
                enabled = enabled,
                nowMillis = now.toEpochMilliseconds(),
                minCoverageMillis = MIN_COVERAGE.inWholeMilliseconds,
                specsProvider = {
                    val routines = repository.observeReminderRoutines().first()
                    RoutineAlarmPlanner.plan(routines, now, zone, HORIZON_DAYS, MAX_ALARMS)
                },
            )
            if (added > 0) Log.d(TAG, "Topped up $added routine alarms")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "topUpIfLow() failed", e)
        }
    }

    /** Cancels every routine alarm that is registered (sign-out, account switch). */
    suspend fun cancelAll() {
        try {
            coordinator.cancelAll()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "cancelAll() failed", e)
        }
    }

    private fun registerAlarm(alarm: RoutineAlarmSpec, requestCode: Int) {
        val intent = Intent(context, RoutineAlarmReceiver::class.java).apply {
            putExtra(RoutineAlarmReceiver.EXTRA_OCCURRENCE_KEY, alarm.occurrenceKey)
            putExtra(RoutineAlarmReceiver.EXTRA_ROUTINE_ID, alarm.routineId)
            putExtra(RoutineAlarmReceiver.EXTRA_DATE, alarm.date)
            putExtra(RoutineAlarmReceiver.EXTRA_SLOT_ID, alarm.slotId)
            putExtra(RoutineAlarmReceiver.EXTRA_TITLE, alarm.title)
            putExtra(RoutineAlarmReceiver.EXTRA_FOLLOW_UP, alarm.followUp)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val triggerAtMillis = alarm.triggerAt.toEpochMilliseconds()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }

    private fun cancelAlarm(requestCode: Int) {
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, RoutineAlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pending != null) {
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }
}
