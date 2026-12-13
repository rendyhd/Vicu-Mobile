package com.rendyhd.vicu.util

import com.rendyhd.vicu.data.local.ReminderAlarmRegistry
import com.rendyhd.vicu.domain.model.Task
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/** The platform half of reminder alarms: set and cancel one alarm by request code. */
interface ReminderAlarmBackend {
    fun schedule(alarm: ReminderAlarmSpec, taskTitle: String)
    fun cancel(requestCode: Int)
}

/**
 * Keeps the system's reminder alarms and the persisted [ReminderAlarmRegistry] in step with the
 * tasks. All operations are serialized, so a reschedule triggered by a sync cannot interleave
 * with a cancel triggered by completing the task.
 *
 * Total registered task reminder alarms are bounded by [maxAlarms] (keeping the soonest triggers)
 * so Android stays safely below AlarmManager's per-UID 500-alarm limit alongside routine alarms
 * and snoozes. When a single-task or incremental update would exceed [maxAlarms] and
 * [allTasksProvider] is supplied, a full reconcile runs so an imminent reminder can evict a
 * far-future one.
 */
class ReminderAlarmCoordinator(
    private val registry: ReminderAlarmRegistry,
    private val backend: ReminderAlarmBackend,
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val maxAlarms: Int = DEFAULT_MAX_ALARMS,
    private val allTasksProvider: (suspend () -> List<Task>)? = null,
) {
    companion object {
        /** Leaves room for routine alarms, snoozes, and system headroom under Android's 500 cap. */
        const val DEFAULT_MAX_ALARMS = 300

        private val SOONEST_FIRST = compareBy<ReminderAlarmSpec>(
            { it.triggerAtMillis },
            { it.taskId },
            { it.reminderIndex },
        )
    }

    private val mutex = Mutex()

    /** Replaces the alarms of one task with the ones its reminders call for right now. */
    suspend fun scheduleForTask(task: Task) = mutex.withLock {
        val specs = ReminderAlarms.desiredAlarms(task, nowMillis()).sortedWith(SOONEST_FIRST)
        applyScopedLocked(
            scope = setOf(task.id),
            specs = specs,
            titles = mapOf(task.id to task.title),
        )
    }

    /**
     * Brings the alarms of [changed] tasks in line with their reminders and cancels those of
     * [goneTaskIds]; every other registered alarm is left as it is. For a sync that changed a few
     * tasks, instead of a pass over all of them.
     */
    suspend fun reconcileTasks(changed: List<Task>, goneTaskIds: Set<Long>) = mutex.withLock {
        val now = nowMillis()
        val specs = changed.flatMap { ReminderAlarms.desiredAlarms(it, now) }.sortedWith(SOONEST_FIRST)
        applyScopedLocked(
            scope = changed.mapTo(HashSet()) { it.id } + goneTaskIds,
            specs = specs,
            titles = changed.associate { it.id to it.title },
        )
    }

    /** Cancels every registered alarm of one task. */
    suspend fun cancelForTask(taskId: Long) = mutex.withLock {
        apply(desired = emptyMap(), scope = setOf(taskId), toSchedule = emptyList(), titles = emptyMap())
    }

    /**
     * Full pass over [openTasksWithReminders] (every open task that has reminders). Registered
     * alarms of any task not in the list, and alarms of listed tasks that no reminder calls for
     * any more, are cancelled.
     */
    suspend fun reconcileAll(openTasksWithReminders: List<Task>) = mutex.withLock {
        reconcileAllLocked(openTasksWithReminders)
    }

    /** Cancels everything registered and forgets it (sign-out). */
    suspend fun cancelAll() = mutex.withLock {
        apply(desired = emptyMap(), scope = null, toSchedule = emptyList(), titles = emptyMap())
    }

    private suspend fun applyScopedLocked(
        scope: Set<Long>,
        specs: List<ReminderAlarmSpec>,
        titles: Map<Long, String>,
    ) {
        val current = registry.all()
        val carriedOverCount = current.filterKeys { it !in scope }.values.flatten().toSet().size
        val budget = maxAlarms.coerceAtLeast(0)
        if (carriedOverCount + specs.size > budget && allTasksProvider != null) {
            reconcileAllLocked(allTasksProvider.invoke())
            return
        }
        val bounded = specs.take((budget - carriedOverCount).coerceAtLeast(0))
        apply(
            desired = bounded.groupBy({ it.taskId }, { it.requestCode }).mapValues { it.value.toSet() },
            scope = scope,
            toSchedule = bounded,
            titles = titles,
            previous = current,
        )
    }

    private suspend fun reconcileAllLocked(openTasksWithReminders: List<Task>) {
        val now = nowMillis()
        val specs = openTasksWithReminders
            .flatMap { ReminderAlarms.desiredAlarms(it, now) }
            .sortedWith(SOONEST_FIRST)
            .take(maxAlarms.coerceAtLeast(0))
        apply(
            desired = specs.groupBy({ it.taskId }, { it.requestCode }).mapValues { it.value.toSet() },
            scope = null,
            toSchedule = specs,
            titles = openTasksWithReminders.associate { it.id to it.title },
        )
    }

    private suspend fun apply(
        desired: Map<Long, Set<Int>>,
        scope: Set<Long>?,
        toSchedule: List<ReminderAlarmSpec>,
        titles: Map<Long, String>,
        previous: Map<Long, Set<Int>>? = null,
    ) {
        val before = previous ?: registry.all()
        val diff = ReminderAlarms.diffRegistry(before, desired, scope)
        val cancelled = HashSet<Int>()
        val scheduledByTask = HashMap<Long, MutableSet<Int>>()
        var completed = false
        try {
            for (code in diff.cancelCodes) {
                backend.cancel(code)
                cancelled += code
            }
            for (spec in toSchedule) {
                backend.schedule(spec, titles[spec.taskId].orEmpty())
                scheduledByTask.getOrPut(spec.taskId) { LinkedHashSet() }.add(spec.requestCode)
            }
            completed = true
        } finally {
            val persisted = if (completed) {
                diff.registry
            } else {
                // Keep the persisted registry accurate even if scheduling threw mid-batch.
                val merged = LinkedHashMap<Long, MutableSet<Int>>()
                for ((taskId, codes) in before) {
                    val kept = codes - cancelled
                    if (kept.isNotEmpty()) merged[taskId] = kept.toMutableSet()
                }
                for ((taskId, codes) in scheduledByTask) {
                    merged.getOrPut(taskId) { LinkedHashSet() }.addAll(codes)
                }
                merged
            }
            withContext(NonCancellable) {
                registry.replaceAll(persisted)
            }
        }
    }
}
