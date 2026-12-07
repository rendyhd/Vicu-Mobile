package com.rendyhd.vicu.util

import com.rendyhd.vicu.data.repository.RecordingRepositoryHooks
import com.rendyhd.vicu.domain.model.OccurrenceStatus
import com.rendyhd.vicu.domain.model.Routine
import com.rendyhd.vicu.domain.model.RoutineDay
import com.rendyhd.vicu.domain.model.RoutineDraft
import com.rendyhd.vicu.domain.model.RoutineOccurrenceRecord
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskReminder
import com.rendyhd.vicu.domain.repository.RoutineParseIssue
import com.rendyhd.vicu.domain.repository.RoutineRepository
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.ui.FakeTaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class NotificationActionsTest {

    private val doneCalls = mutableListOf<Pair<Long, Boolean>>()
    private val stored = mutableMapOf<Long, Task>()
    private val tasks = object : TaskRepository by FakeTaskRepository() {
        override suspend fun getByIds(ids: Set<Long>): List<Task> = ids.mapNotNull { stored[it] }

        override suspend fun setDoneInBackground(taskId: Long, done: Boolean): NetworkResult<Task> {
            doneCalls += taskId to done
            return NetworkResult.Error("not stored")
        }
    }

    private val routineCalls = mutableListOf<String>()
    private val routines = object : RoutineRepository {
        override fun observeActive(): Flow<List<Routine>> = flowOf(emptyList())
        override fun observeArchived(): Flow<List<Routine>> = flowOf(emptyList())
        override fun observeRoutine(routineId: String): Flow<Routine?> = flowOf(null)
        override fun observeDay(date: String): Flow<RoutineDay> = flowOf(RoutineDay(date, emptyList()))
        override fun observeHistory(routineId: String): Flow<List<RoutineOccurrenceRecord>> = flowOf(emptyList())
        override fun observeIssues(): Flow<List<RoutineParseIssue>> = flowOf(emptyList())
        override suspend fun create(draft: RoutineDraft): NetworkResult<Routine> = NetworkResult.Error("no")
        override suspend fun update(routineId: String, draft: RoutineDraft): NetworkResult<Routine> = NetworkResult.Error("no")
        override suspend fun setOccurrenceStatus(
            routineId: String,
            date: String,
            slotId: String,
            status: OccurrenceStatus,
            note: String,
        ): NetworkResult<Routine> {
            routineCalls += "$routineId $date $slotId $status"
            return NetworkResult.Error("not stored")
        }
        override suspend fun archive(routineId: String, archived: Boolean): NetworkResult<Routine> = NetworkResult.Error("no")
        override suspend fun deletePermanently(routineId: String): NetworkResult<Unit> = NetworkResult.Success(Unit)
        override suspend fun finalizeAndPrune(): NetworkResult<Unit> = NetworkResult.Success(Unit)
        override suspend fun exportCsv(): String = ""
    }

    private val reminderCalls = mutableListOf<String>()
    private val reminders = object : TaskReminderNotifications {
        override suspend fun cancelForTask(taskId: Long) {
            reminderCalls += "cancel $taskId"
        }

        override suspend fun snooze(taskId: Long, taskTitle: String, due: String?, reminderAtMillis: Long?) {
            reminderCalls += "snooze $taskId $taskTitle $due $reminderAtMillis"
        }
    }

    private val hooks = RecordingRepositoryHooks()
    private val actions = NotificationActions(tasks, routines, reminders, hooks)

    @Test
    fun completingFromANotificationMarksDoneCancelsTheRemindersAndUpdatesTheWidgets() = runTest {
        actions.completeTask(42)
        // Explicit completion (never a toggle), even when it could not be stored.
        assertEquals(listOf(42L to true), doneCalls)
        assertEquals(listOf("cancel 42"), reminderCalls)
        assertEquals(1, hooks.widgetUpdates)
    }

    @Test
    fun markCompleteOnANotificationLeftFromACompletedOccurrenceDoesNothing() = runTest {
        // Completed in the app since the reminder rang: the daily task moved on to the next day.
        stored[42] = Task(id = 42, title = "Stretch", dueDate = "2026-11-21T11:08:00Z", repeatAfter = 86_400)
        actions.completeTask(42, notifiedDue = "2026-11-20T11:08:00Z")
        assertEquals(emptyList(), doneCalls)
        assertEquals(emptyList(), reminderCalls)
    }

    @Test
    fun markCompleteForTheOccurrenceStillDueCompletesIt() = runTest {
        stored[42] = Task(id = 42, title = "Stretch", dueDate = "2026-11-20T11:08:00Z", repeatAfter = 86_400)
        actions.completeTask(42, notifiedDue = "2026-11-20T11:08:00Z")
        assertEquals(listOf(42L to true), doneCalls)
    }

    @Test
    fun snoozingRemembersTheOccurrence() = runTest {
        val rangAt = Instant.parse("2026-11-20T11:08:00Z").toEpochMilliseconds()
        actions.snoozeTask(42, "Stretch", notifiedDue = "2026-11-20T11:08:00Z", notifiedReminderAtMillis = rangAt)
        assertEquals(listOf("snooze 42 Stretch 2026-11-20T11:08:00Z $rangAt"), reminderCalls)
    }

    @Test
    fun snoozingGoesToThePlatformReminders() = runTest {
        actions.snoozeTask(42, "Call the plumber")
        assertEquals(listOf("snooze 42 Call the plumber null null"), reminderCalls)
        assertEquals(emptyList(), doneCalls)
    }

    @Test
    fun markCompleteOnAnUndatedRepeatingTaskWhoseReminderMovedOnDoesNothing() = runTest {
        // The case from Vicu-Mobile#113: no due date, the reminder is what moved on.
        stored[42] = Task(
            id = 42,
            title = "test",
            dueDate = "0001-01-01T00:00:00Z",
            repeatAfter = 86_400,
            reminders = listOf(TaskReminder(reminder = "2026-11-21T15:10:00Z")),
        )
        actions.completeTask(
            42,
            notifiedDue = "0001-01-01T00:00:00Z",
            notifiedReminderAtMillis = Instant.parse("2026-11-20T15:10:00Z").toEpochMilliseconds(),
        )
        assertEquals(emptyList(), doneCalls)
        assertEquals(emptyList(), reminderCalls)
    }

    @Test
    fun aRoutineActionStoresTheStatusAndTellsThePlatform() = runTest {
        actions.setRoutineStatus("vit", "2026-10-12", "am", OccurrenceStatus.SKIPPED)
        assertEquals(listOf("vit 2026-10-12 am SKIPPED"), routineCalls)
        // routinesChanged's default updates the widgets.
        assertEquals(1, hooks.widgetUpdates)
    }
}
