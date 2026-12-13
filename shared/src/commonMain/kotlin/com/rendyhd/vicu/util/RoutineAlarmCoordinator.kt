package com.rendyhd.vicu.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The platform half of routine alarms: register and cancel one alarm by request code. */
interface RoutineAlarmBackend {
    fun schedule(spec: RoutineAlarmSpec, requestCode: Int)
    fun cancel(requestCode: Int)
}

/**
 * Persists currently registered routine alarm request codes and their scheduled trigger times
 * (`0L` when migrated from an older version that only stored request codes).
 */
interface RoutineAlarmRegistry {
    fun load(): Map<Int, Long>
    fun save(entries: Map<Int, Long>)
    fun isLegacySweepDone(): Boolean
    fun markLegacySweepDone()
}

/**
 * Serializes and tracks routine alarm registrations so concurrent reschedules cannot interleave,
 * partial AlarmManager failures never orphan already-registered alarms, and low-water top-ups
 * extend the rolling window without cancelling live same-day follow-ups.
 */
class RoutineAlarmCoordinator(
    private val registry: RoutineAlarmRegistry,
    private val backend: RoutineAlarmBackend,
    private val maxAlarms: Int = RoutineAlarmPlanner.ANDROID_MAX_ALARMS,
) {
    private val mutex = Mutex()

    companion object {
        private const val TAG = "RoutineAlarmCoordinator"

        /** Stable PendingIntent request code matching previous app versions. */
        fun requestCode(occurrenceKey: String, followUp: Boolean): Int =
            "routine:$occurrenceKey:${if (followUp) 1 else 0}".hashCode()
    }

    /**
     * Replaces all registered routine alarms with [specs] when [enabled] is true, or cancels them
     * all when false. On the first run after upgrading from older 45-day builds, [legacySpecsProvider]
     * is probed to clear any alarms that were orphaned when an earlier reschedule hit the 500-alarm cap.
     */
    suspend fun reschedule(
        enabled: Boolean,
        specsProvider: suspend () -> List<RoutineAlarmSpec>,
        legacySpecsProvider: (suspend () -> List<RoutineAlarmSpec>)? = null,
    ): Int = mutex.withLock {
        cancelTrackedLocked()
        if (!registry.isLegacySweepDone() && legacySpecsProvider != null) {
            sweepLegacyLocked(legacySpecsProvider())
            registry.markLegacySweepDone()
        }
        if (!enabled) return@withLock 0

        val specs = specsProvider().take(maxAlarms.coerceAtLeast(0))
        val scheduled = LinkedHashMap<Int, Long>()
        try {
            for (spec in specs) {
                val code = requestCode(spec.occurrenceKey, spec.followUp)
                try {
                    backend.schedule(spec, code)
                    scheduled[code] = spec.triggerAt.toEpochMilliseconds()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(TAG, "Stopping routine alarm schedule after ${scheduled.size}/${specs.size}: ${e.message}")
                    break
                }
            }
        } finally {
            withContext(NonCancellable) {
                registry.save(scheduled)
            }
        }
        scheduled.size
    }

    /**
     * Extends the rolling routine alarm window when remaining coverage drops below
     * [minCoverageMillis] (for example, if midnight maintenance was delayed by an OEM battery saver).
     * Never cancels existing future alarms, so an armed same-day follow-up is preserved.
     */
    suspend fun topUpIfLow(
        enabled: Boolean,
        nowMillis: Long,
        minCoverageMillis: Long,
        specsProvider: suspend () -> List<RoutineAlarmSpec>,
    ): Int = mutex.withLock {
        val tracked = registry.load()
        if (!enabled) {
            if (tracked.isNotEmpty()) cancelTrackedLocked()
            return@withLock 0
        }
        val activeFuture = tracked.filterValues { it > nowMillis }
        val maxTrigger = activeFuture.values.maxOrNull()
        if (maxTrigger != null && maxTrigger - nowMillis >= minCoverageMillis) {
            return@withLock 0
        }

        val updated = LinkedHashMap(activeFuture)
        val remainingBudget = (maxAlarms - updated.size).coerceAtLeast(0)
        if (remainingBudget == 0) {
            if (updated.size != tracked.size) registry.save(updated)
            return@withLock 0
        }

        var added = 0
        val specs = specsProvider()
        try {
            for (spec in specs) {
                if (added >= remainingBudget) break
                val code = requestCode(spec.occurrenceKey, spec.followUp)
                if (code in updated) continue
                try {
                    backend.schedule(spec, code)
                    updated[code] = spec.triggerAt.toEpochMilliseconds()
                    added++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(TAG, "Stopping routine alarm top-up after $added added: ${e.message}")
                    break
                }
            }
        } finally {
            withContext(NonCancellable) {
                if (added > 0 || updated.size != tracked.size) {
                    registry.save(updated)
                }
            }
        }
        added
    }

    /** Cancels every tracked routine alarm and clears the registry. */
    suspend fun cancelAll() = mutex.withLock {
        cancelTrackedLocked()
    }

    private suspend fun cancelTrackedLocked() {
        val tracked = registry.load()
        if (tracked.isEmpty()) return
        val remaining = LinkedHashMap(tracked)
        try {
            for (code in tracked.keys) {
                try {
                    backend.cancel(code)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(TAG, "Could not cancel routine alarm $code: ${e.message}")
                }
                remaining.remove(code)
            }
        } finally {
            withContext(NonCancellable) {
                registry.save(remaining)
            }
        }
    }

    private fun sweepLegacyLocked(legacySpecs: List<RoutineAlarmSpec>) {
        val codes = LinkedHashSet<Int>()
        for (spec in legacySpecs) {
            codes += requestCode(spec.occurrenceKey, spec.followUp)
        }
        for (code in codes) {
            try {
                backend.cancel(code)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(TAG, "Could not sweep legacy routine alarm $code: ${e.message}")
            }
        }
    }
}
