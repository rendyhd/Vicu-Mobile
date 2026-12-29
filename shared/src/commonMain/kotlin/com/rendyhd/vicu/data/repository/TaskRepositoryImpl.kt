package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.data.local.BehaviorPrefsStore
import com.rendyhd.vicu.data.local.LogbookPrefsStore
import com.rendyhd.vicu.data.local.TempIdGenerator
import com.rendyhd.vicu.data.local.dao.PendingActionDao
import com.rendyhd.vicu.data.local.dao.TaskDao
import com.rendyhd.vicu.data.local.dao.RelationPayload
import com.rendyhd.vicu.data.local.dao.RelationQueue
import com.rendyhd.vicu.data.local.entity.PendingActionEntity
import com.rendyhd.vicu.data.local.entity.TaskEntity
import com.rendyhd.vicu.data.mapper.TaskMapper
import com.rendyhd.vicu.data.remote.api.MergePatches
import com.rendyhd.vicu.data.remote.api.TaskDto
import com.rendyhd.vicu.data.remote.api.VikunjaApiException
import com.rendyhd.vicu.data.remote.api.VikunjaApiService
import com.rendyhd.vicu.data.sync.TaskRefresher
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskOrder
import com.rendyhd.vicu.domain.repository.LogbookPage
import com.rendyhd.vicu.domain.repository.ProjectDonePage
import com.rendyhd.vicu.util.WorkModeClause
import com.rendyhd.vicu.util.StandaloneProjectsRules
import com.rendyhd.vicu.domain.repository.QuickDue
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.domain.repository.PlatformRepositoryHooks
import com.rendyhd.vicu.util.Constants
import com.rendyhd.vicu.util.DateUtils
import com.rendyhd.vicu.util.HiddenTasks
import com.rendyhd.vicu.util.DayClock
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.PositionUpdate
import com.rendyhd.vicu.util.isNetworkFailure
import com.rendyhd.vicu.util.isRetriableNetworkError
import com.rendyhd.vicu.util.mayHaveReachedServer
import com.rendyhd.vicu.util.Logger
import com.rendyhd.vicu.util.RelationKind
import com.rendyhd.vicu.util.NotesMerge
import com.rendyhd.vicu.util.RepeatCompletion
import com.rendyhd.vicu.util.SystemTimeSource
import com.rendyhd.vicu.util.TimeSource
import com.rendyhd.vicu.util.AppMessages
import com.rendyhd.vicu.util.RoutineEnvelope
import com.rendyhd.vicu.util.PlannerTimeline
import com.rendyhd.vicu.util.SqlLike
import com.rendyhd.vicu.util.TimeBlocks
import com.rendyhd.vicu.util.planDrop
import com.rendyhd.vicu.util.planDropInProject
import com.rendyhd.vicu.util.withoutNestedSubtasks
import com.rendyhd.vicu.util.withoutSubtasksOfOpenParents
import com.rendyhd.vicu.worker.MissingResourceCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import com.rendyhd.vicu.util.pro.RepeatRules
import kotlin.time.Instant
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.network_drop_not_read
import com.rendyhd.vicu.resources.network_drop_offline
import com.rendyhd.vicu.resources.network_order_not_saved
import com.rendyhd.vicu.resources.network_subtasks_not_moved
import com.rendyhd.vicu.resources.network_task_deleted_elsewhere
import com.rendyhd.vicu.resources.network_task_gone_here
import com.rendyhd.vicu.resources.network_unreachable
import com.rendyhd.vicu.util.failureOf
import com.rendyhd.vicu.resources.error_create_relation
import com.rendyhd.vicu.resources.picker_relation_offline_needs_sync
import com.rendyhd.vicu.resources.error_create_subtask
import com.rendyhd.vicu.resources.error_create_task
import com.rendyhd.vicu.resources.error_delete_relation
import com.rendyhd.vicu.resources.error_task_not_here
import com.rendyhd.vicu.resources.error_toggle_task
import com.rendyhd.vicu.resources.error_update_subtask
import com.rendyhd.vicu.resources.error_update_task

@OptIn(ExperimentalCoroutinesApi::class)
class TaskRepositoryImpl(
    private val taskDao: TaskDao,
    private val api: VikunjaApiService,
    private val pendingActionDao: PendingActionDao,
    private val taskMapper: TaskMapper,
    private val platformHooks: PlatformRepositoryHooks,
    private val json: Json,
    private val behaviorPrefsStore: BehaviorPrefsStore,
    private val logbookPrefsStore: LogbookPrefsStore,
    private val dayClock: DayClock,
    private val tempIds: TempIdGenerator,
    private val refresher: TaskRefresher,
    /** Puts new tasks at the end of their list, after the create has returned, and remembers what it asked. */
    private val positioner: ListPositioner,
    /** Sends a change to an existing task or queues it; shared with the label repository. */
    private val writeGate: TaskWriteGate = TaskWriteGate(pendingActionDao),
    /**
     * Where the Room rows of the live lists are mapped to domain tasks (JSON decoding, nesting).
     * Without it that work ran on the collector's dispatcher, the main thread, for every emission
     * of every live list (A-UI-19). Tests pass an unconfined dispatcher to stay deterministic.
     */
    private val mappingDispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** Says once that notes changed on two devices were merged. */
    private val messages: AppMessages? = null,
    /** Work and Personal (contract 22): narrows the Logbook's server listing to the mode; none in tests. */
    private val workMode: WorkModeSource? = null,
    /** Moves a new subtask to the end of its parent's list (cross-app semantics 19.1); none in tests. */
    private val subtaskPlacer: SubtaskPlacer? = null,
    /** Standalone lists (contract 25): narrows the Logbook's server listing; none in tests. */
    private val standaloneProjects: StandaloneProjectsSource? = null,
    /** The set days a task repeats on (contract 27): its completion sends the next dates. */
    repeatPatterns: RepeatPatternPreferences? = null,
    /** Pro's repeat rules (contract 21.13), which a completion follows; none in most tests. */
    private val repeatRules: RepeatRuleStore? = null,
    /** The repeating tasks completed lately, for Undo; shared with the sync engine. */
    private val completedRepeats: CompletedRepeats = CompletedRepeats(),
    time: TimeSource = SystemTimeSource,
) : TaskRepository {

    private val completionSender = CompletionSender(api, taskMapper, repeatRules, repeatPatterns, completedRepeats, time)

    private val carrierWriter = RoutineCarrierWriter(api, json)

    companion object {
        private const val TAG = "TaskRepoImpl"

        // i18n-ignore: kept English for logs and tests; the error carries its catalog text
        private const val ORDER_NOT_SAVED = "Could not save the new order"
        // i18n-ignore: kept English for logs and tests; the error carries its catalog text
        private const val DROP_NOT_READ = "Could not read the order of this list, so the task stayed where it was"
        // i18n-ignore: kept English for logs and tests; the error carries its catalog text
        private const val DROP_OFFLINE = "Can't reach the server, so the task stayed where it was"

        /** The new order was refused; the same in the catalog. */
        private fun orderNotSaved() = NetworkResult.Error(ORDER_NOT_SAVED, text = UiText.Res(Res.string.network_order_not_saved))

        /** The task stays where it was; the same in the catalog. */
        private fun taskGoneHere() = NetworkResult.Error(TASK_GONE_HERE, text = UiText.Res(Res.string.network_task_gone_here))

        private fun deletedElsewhere() =
            NetworkResult.Error(TASK_DELETED_ELSEWHERE, text = UiText.Res(Res.string.network_task_deleted_elsewhere))

        // i18n-ignore: kept English for logs and tests; the error carries its catalog text
        private const val TASK_GONE_HERE = "This task is no longer on this device"

        /** Completed tasks fetched per Logbook page. */
        const val LOGBOOK_PAGE_SIZE = 50

        /** Shown when a change is refused because the task was deleted on the server. */
        // i18n-ignore: kept English for logs and tests; the error carries its catalog text
        private const val TASK_DELETED_ELSEWHERE = "This task was deleted on another device"

        /**
         * The clause after `done = true` that narrows a completed listing to [projectId]'s own tasks
         * (contract 12.6), with the Work and Personal clause when the mode narrows (22.9); null when
         * the mode shows nothing of it, and nothing is asked.
         */
        internal fun projectDoneClause(projectId: Long, work: WorkModeClause?): String? =
            projectsDoneClause(setOf(projectId), work)

        /**
         * The clause after `done = true` that narrows a completed listing to [projectIds] (a project
         * and its active sections, contract 12.6 & 25.4), with the Work and Personal clause when
         * the mode narrows (22.9); null when nothing can match.
         */
        internal fun projectsDoneClause(projectIds: Set<Long>, work: WorkModeClause?): String? {
            if (projectIds.isEmpty() || work?.empty == true) return null
            val own = if (projectIds.size == 1) {
                "project = ${projectIds.first()}"
            } else {
                "project in ${projectIds.sorted().joinToString(", ")}"
            }
            val narrowed = work?.clause?.takeIf { it.isNotBlank() } ?: return own
            return "$own && $narrowed"
        }
    }

    private val missing = MissingResourceCheck(api)

    /**
     * Undo of a repeating task's completion that moved it on: puts the dates and reminders back with
     * a merge patch, and Pro's rule to what it was. The task is open already, so reopening it would
     * change nothing. Null when this is not such a task, or when it was edited since (then its dates
     * are the user's, not the completion's).
     */
    private suspend fun undoAdvance(current: Task): NetworkResult<Task>? {
        val entry = completedRepeats.of(current.id)?.takeUnless { it.ended } ?: return null
        completedRepeats.forget(current.id)
        if (!CompletedRepeats.sameDates(current, entry.after)) return null
        val result = update(
            current.copy(
                dueDate = entry.before.dueDate,
                startDate = entry.before.startDate,
                endDate = entry.before.endDate,
                reminders = entry.before.reminders,
            ),
        )
        if (result is NetworkResult.Success) entry.rule?.let { repeatRules?.restore(current.id, it) }
        return result
    }

    /**
     * The completion that ended the repeat of [current], when it is being reopened: its repeat comes
     * back with it. Null when it was given another repeat since.
     */
    private suspend fun endedRepeat(current: Task, targetDone: Boolean): CompletedRepeats.Entry? =
        if (targetDone) {
            null
        } else {
            completedRepeats.of(current.id)?.takeIf {
                it.ended && (!RepeatRules.repeats(current) || (current.repeatAfter == it.before.repeatAfter && current.repeatMode == it.before.repeatMode))
            }
        }

    /** The patch of a done state; reopening a task whose repeat had [ended] turns the repeat on again in the same request. */
    private fun donePatch(done: Boolean, ended: CompletedRepeats.Entry?): JsonObject {
        val patch = MergePatches.taskDone(done)
        if (ended == null) return patch
        return JsonObject(
            patch + mapOf(
                "repeat_after" to JsonPrimitive(ended.before.repeatAfter),
                "repeat_mode" to JsonPrimitive(ended.before.repeatMode),
            ),
        )
    }

    private fun TaskEntity.withRepeatOf(ended: CompletedRepeats.Entry?): TaskEntity =
        if (ended == null) this else copy(repeatAfter = ended.before.repeatAfter, repeatMode = ended.before.repeatMode)

    /** The task whose repeat had [ended] is open again (or queued to be): its rule and set days come back too. */
    private suspend fun restoreEnded(taskId: Long, ended: CompletedRepeats.Entry?) {
        if (ended == null) return
        completedRepeats.forget(taskId)
        ended.rule?.let { repeatRules?.restore(taskId, it) }
    }

    /**
     * A change to [taskId] was refused with [e]. When that says the task no longer exists on the
     * server (a 404 the server's task-missing code or a second look confirms), the cached row is a
     * ghost left by a deletion on another device: remove it. Returns whether it was removed.
     */
    private suspend fun dropIfDeleted(taskId: Long, e: Exception): Boolean {
        if (e !is VikunjaApiException || e.httpStatus != 404) return false
        if (!missing.taskGone(taskId, e)) return false
        safeCancelAlarm(taskId)
        taskDao.deleteById(taskId)
        platformHooks.updateWidgets()
        return true
    }

    /**
     * Local alarm scheduling is a best-effort OS side effect and must never fail or roll back a
     * task write that already succeeded on the server or in Room (issue #131).
     */
    private suspend fun safeScheduleAlarm(task: Task) {
        try {
            platformHooks.scheduleAlarm(task)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(TAG, "Could not schedule alarm for task ${task.id}: ${e.message}")
        }
    }

    private suspend fun safeCancelAlarm(taskId: Long) {
        try {
            platformHooks.cancelAlarm(taskId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(TAG, "Could not cancel alarm for task $taskId: ${e.message}")
        }
    }

    private val completionBatchesMutex = Mutex()
    private val parentReferenceMutex = Mutex()

    /** Drops run one at a time: each is planned from a read made after the one before it was sent. */
    private val dropMutex = Mutex()
    private val completionBatches = mutableMapOf<Long, List<DescendantLink>>()

    private data class DescendantLink(
        val parentId: Long,
        val task: Task,
    )

    private suspend fun descendantLinks(root: Task): List<DescendantLink> {
        val result = mutableListOf<DescendantLink>()
        val visited = mutableSetOf(root.id)

        suspend fun visit(parent: Task) {
            val cached = taskDao.getByIdSync(parent.id)?.let { with(taskMapper) { it.toDomain() } }
            val children = cached?.relatedTasks?.get(RelationKind.SUBTASK)
                ?.takeIf { it.isNotEmpty() }
                ?: parent.relatedTasks[RelationKind.SUBTASK].orEmpty()
            children.forEach { child ->
                if (visited.add(child.id)) {
                    val current = taskDao.getByIdSync(child.id)
                        ?.let { with(taskMapper) { it.toDomain() } }
                        ?: child
                    result += DescendantLink(parent.id, current)
                    visit(current)
                }
            }
        }

        visit(root)
        return result
    }

    override suspend fun dropInListView(
        projectId: Long,
        displayed: List<Task>,
        taskId: Long,
        order: TaskOrder,
    ): NetworkResult<Unit> = dropMutex.withLock {
        val listed = try {
            positioner.withoutPositionsChanging { readListRows(projectId) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(TAG, "Could not read the order of list $projectId for a drop: ${e.message}")
            val failure = refreshFailure(e, DROP_NOT_READ)
            return@withLock failure.copy(
                message = if (failure.offline) DROP_OFFLINE else DROP_NOT_READ,
                text = UiText.Res(if (failure.offline) Res.string.network_drop_offline else Res.string.network_drop_not_read),
            )
        }
        val project = listed?.let { projectRows(it, displayed) } ?: displayed
        val plan = (if (listed == null) planDrop(displayed, taskId, order) else planDropInProject(project, displayed, taskId, order))
            ?: return@withLock orderNotSaved()
        val before = project.associate { it.id to it.position }
        // A task that already lies between its neighbours keeps its place: nothing to send.
        val updates = plan.updates.filter { before[it.id] != it.position }
        // One transaction, so the list is drawn once: in the order the user just gave it.
        taskDao.updatePositions(before + updates.associate { it.id to it.position })
        if (sendPositions(projectId, updates)) return@withLock NetworkResult.Success(Unit)
        // Some of a renumbering may have arrived: what the server holds now is the order to show.
        if (refreshListPositions(projectId) is NetworkResult.Error) taskDao.updatePositions(before)
        orderNotSaved()
    }

    override suspend fun applyPositions(projectId: Long, updates: List<PositionUpdate>): NetworkResult<Unit> {
        if (updates.isEmpty()) return NetworkResult.Success(Unit)
        val before = taskDao.getByIds(updates.map { it.id }).associate { it.id to it.position }
        // The list is drawn from the cached rows, so the new order shows at once.
        taskDao.updatePositions(updates.associate { it.id to it.position })
        if (sendPositions(projectId, updates)) return NetworkResult.Success(Unit)
        // Refused, as in [dropInListView]: some of the moves may have arrived, so what the server
        // holds now is the order to show; when it cannot be read, the order from before comes back.
        if (refreshListPositions(projectId) is NetworkResult.Error) taskDao.updatePositions(before)
        return orderNotSaved()
    }

    /** Sends [updates] one after the other, stopping at the first the server refuses; false when one was. */
    private suspend fun sendPositions(projectId: Long, updates: List<PositionUpdate>): Boolean {
        for (update in updates) {
            // A task that only exists here has no position on the server yet; the sync gives it one.
            if (update.id < 0L) continue
            if (!positioner.setPosition(projectId, update.id, update.position)) return false
        }
        return true
    }

    /**
     * The whole list a drop is planned in: what the server [listed], with what this device knows of
     * each task (a change still on its way counts), and the tasks of [displayed] that only exist here.
     */
    private suspend fun projectRows(listed: List<Task>, displayed: List<Task>): List<Task> {
        val cached = taskDao.getByIds(listed.map { it.id }).associate { it.id to it.dueDate }
        val shown = displayed.associate { it.id to it.dueDate }
        return listed.map { it.copy(dueDate = shown[it.id] ?: cached[it.id] ?: it.dueDate) } + displayed.filter { it.id < 0L }
    }

    /**
     * The open tasks of [projectId]'s list view with their positions and due dates, or null when it
     * has no list view. Throws when the read fails.
     */
    private suspend fun readListRows(projectId: Long): List<Task>? {
        val viewId = positioner.listViewIdOrNull(projectId) ?: return null
        return api.getAllViewTasks(
            projectId,
            viewId,
            mapOf("filter" to "done = false", "sort_by" to "position", "order_by" to "asc"),
            expandSubtasks = false,
        ).map { Task(id = it.id, title = it.title, projectId = projectId, dueDate = it.dueDate, position = it.position) }
    }

    override suspend fun refreshListPositions(projectId: Long): NetworkResult<Unit> {
        return try {
            positioner.withoutPositionsChanging {
                val listed = readListRows(projectId)?.associate { it.id to it.position } ?: return@withoutPositionsChanging
                listed.values.maxOrNull()?.let { positioner.noteObservedMax(projectId, it) }
                val cached = taskDao.getByIds(listed.keys.toList()).associateBy { it.id }
                val changed = listed.filter { (id, position) -> cached[id]?.let { it.position != position } == true }
                if (changed.isNotEmpty()) taskDao.updatePositions(changed)
            }
            NetworkResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(TAG, "refreshListPositions($projectId) failed: ${e.message}")
            refreshFailure(e, "Failed to read the order of the list")
        }
    }

    private suspend fun queueTaskAction(entityId: Long, actionType: String, payload: String) {
        val action = PendingActionEntity(
            entityType = "task",
            entityId = entityId,
            actionType = actionType,
            payload = payload,
            createdAt = DateUtils.nowIso(),
            updatedAt = DateUtils.nowIso(),
        )
        if (actionType == "create") {
            pendingActionDao.insert(action)
        } else {
            pendingActionDao.queueTaskActionMerging(action)
        }
        platformHooks.triggerSync()
    }

    /**
     * [id] itself, or the server's id when [id] is the temporary id of a task whose create has gone
     * through since the caller read it: the sync swapped in the created task, and a screen or a
     * notification may still hold the old id.
     */
    private suspend fun currentId(id: Long): Long {
        if (id >= 0L || taskDao.getByIdSync(id) != null) return id
        return tempIds.realIdFor(id) ?: id
    }

    /** What happened to a change of a task that only exists on this device. */
    private sealed interface LocalChange<out T> {
        /** Made here and queued behind the task's create. */
        data class Done<T>(val result: NetworkResult<T>) : LocalChange<T>

        /** Nothing was done: the create has gone through and the task is [realId] now. */
        data class Created(val realId: Long) : LocalChange<Nothing>
    }

    /**
     * Runs [change] for the offline-created task [tempId] while the sync cannot swap in the created
     * task (it does that under the same lock), so the change either lands on the local row before
     * the swap, and moves to the real id with the other queued changes, or goes to the real task
     * after it. Without that it could bring a deleted local row back as a duplicate.
     */
    private suspend fun <T> changeLocalTask(tempId: Long, change: suspend () -> NetworkResult<T>): LocalChange<T> =
        writeGate.withTaskLock(tempId) {
            val realId = tempIds.realIdFor(tempId)
            if (realId != null) LocalChange.Created(realId) else LocalChange.Done(change())
        }

    /**
     * The row to store while an edit of [edited] is in flight or queued: the cached row with only
     * the edited fields replaced. Falls back to a full mapping when the task was never cached.
     */
    private fun optimisticEntity(cached: TaskEntity?, edited: Task): TaskEntity =
        with(taskMapper) {
            cached?.withEditedFields(edited) ?: edited.toDto().toEntity()
        }

    /** Like [optimisticEntity], for a completion toggle: only `done` and `done_at` change. */
    private fun optimisticDoneEntity(cached: TaskEntity?, toggled: Task): TaskEntity =
        with(taskMapper) {
            cached?.withDoneState(toggled.done, toggled.doneAt) ?: toggled.toDto().toEntity()
        }

    private fun queuedUpdatePayload(task: Task, patch: JsonObject): String =
        if (task.id < 0L) {
            json.encodeToString(Task.serializer(), task)
        } else {
            json.encodeToString(JsonObject.serializer(), patch)
        }

    /**
     * Every task, nested subtasks included; sync metadata tasks are never user tasks. The list
     * queries already leave them out in SQL; the check is a stored flag, not a description scan.
     */
    private fun List<TaskEntity>.toTasks(): List<Task> =
        filterNot { it.isMetadata }.map { with(taskMapper) { it.toDomain() } }

    private fun List<TaskEntity>.toTopLevelTasks(): List<Task> = toTasks().withoutNestedSubtasks()

    override fun getInboxTasks(inboxProjectId: Long): Flow<List<Task>> =
        behaviorPrefsStore.getPrefs()
            .map { it.inboxExcludeDated }
            .distinctUntilChanged()
            .flatMapLatest { excludeDated ->
                taskDao.getInboxTasks(inboxProjectId, includeDated = !excludeDated).distinctUntilChanged().map { entities ->
                    entities.toTopLevelTasks()
                }
            }
            .flowOn(mappingDispatcher)

    /**
     * The start of the local day after today: the exclusive end of today. Today is
     * `dueDate < startOfTomorrow` and Upcoming is `dueDate >= startOfTomorrow`. It moves at
     * midnight and when the time zone changes.
     */
    private fun startOfTomorrowFlow(): Flow<String> =
        dayClock.day.map { DueDates.startOfTomorrow(it.date, it.zone).toString() }

    override fun getTodayTasks(): Flow<List<Task>> =
        dayClock.day
            .flatMapLatest { day ->
                val startOfToday = DueDates.startOfDay(day.date, day.zone).toString()
                val startOfTomorrow = DueDates.startOfTomorrow(day.date, day.zone).toString()
                taskDao.getTodayTasks(startOfToday, startOfTomorrow).distinctUntilChanged().map { entities ->
                    // The query is a superset: a start date alone is no block (contract 16.1).
                    entities
                        .filter { TimeBlocks.isOnToday(it.dueDate, it.startDate, it.endDate, day.date, day.zone) }
                        .toTopLevelTasks()
                }
            }
            .flowOn(mappingDispatcher)

    override fun getPlanTasks(firstDay: LocalDate, lastDay: LocalDate): Flow<List<Task>> =
        dayClock.day
            .flatMapLatest { day ->
                taskDao.getPlanTasks(
                    fromInclusive = DueDates.startOfDay(firstDay, day.zone).toString(),
                    toExclusive = DueDates.startOfTomorrow(lastDay, day.zone).toString(),
                    startOfToday = DueDates.startOfDay(day.date, day.zone).toString(),
                    withOverdue = day.date in firstDay..lastDay,
                ).distinctUntilChanged().map { entities ->
                    // The query is a superset: a lone start date is no block (contract 21.3).
                    entities
                        .filter { PlannerTimeline.inPlanRange(it.dueDate, it.startDate, it.endDate, it.done, firstDay, lastDay, day.date, day.zone) }
                        .toTasks()
                }
            }
            .flowOn(mappingDispatcher)

    override suspend fun refreshPlanDay(day: LocalDate): NetworkResult<Unit> {
        val clock = dayClock.day.value
        return refreshAll(mapOf("filter" to PlannerTimeline.planRangeFilter(listOf(day), clock.date, clock.zone)))
    }

    override fun getUpcomingTasks(): Flow<List<Task>> =
        startOfTomorrowFlow()
            .distinctUntilChanged()
            .flatMapLatest { startOfTomorrow ->
                taskDao.getUpcomingTasks(startOfTomorrow).distinctUntilChanged().map { entities ->
                    entities.toTopLevelTasks()
                }
            }
            .flowOn(mappingDispatcher)

    override fun getAnytimeTasks(inboxProjectId: Long): Flow<List<Task>> =
        taskDao.getAnytimeTasks(inboxProjectId).distinctUntilChanged().map { entities ->
            entities.toTopLevelTasks()
        }.flowOn(mappingDispatcher)

    override fun getLogbookTasks(limit: Int?): Flow<List<Task>> =
        logbookPrefsStore.getPrefs()
            .map { if (it.enabled) DateUtils.isoDaysAgo(it.retentionDays) else "" }
            .distinctUntilChanged()
            .flatMapLatest { cutoff ->
                taskDao.getLogbookTasks(cutoff, limit ?: -1).distinctUntilChanged().map { entities ->
                    entities.toTopLevelTasks()
                }
            }
            .flowOn(mappingDispatcher)

    override fun getByProjectId(projectId: Long): Flow<List<Task>> =
        taskDao.getByProjectId(projectId).distinctUntilChanged().map { entities ->
            entities.toTopLevelTasks()
        }.flowOn(mappingDispatcher)

    override fun getProjectDoneTasks(projectId: Long): Flow<List<Task>> =
        taskDao.getByProjectId(projectId).distinctUntilChanged().map { entities ->
            entities.filter { it.done }.toTasks()
        }.flowOn(mappingDispatcher)

    override fun getProjectsDoneTasks(projectIds: Set<Long>): Flow<List<Task>> = when {
        projectIds.isEmpty() -> flowOf(emptyList())
        projectIds.size == 1 -> getProjectDoneTasks(projectIds.first())
        else -> taskDao.getAllTasksFlow().distinctUntilChanged().map { entities ->
            entities.filter { it.done && it.projectId in projectIds }.toTasks()
        }.flowOn(mappingDispatcher)
    }

    override fun getById(id: Long): Flow<Task?> =
        taskDao.getById(id).map { entity ->
            entity
                ?.takeUnless { it.isMetadata }
                ?.let { with(taskMapper) { it.toDomain() } }
        }.flowOn(mappingDispatcher)

    override fun searchTasks(query: String): Flow<List<Task>> {
        val text = query.trim()
        if (text.isEmpty()) return flowOf(emptyList())
        return taskDao.search(SqlLike.contains(text)).distinctUntilChanged().map { entities ->
            entities.toTasks()
        }.flowOn(mappingDispatcher)
    }

    override fun getAllOpenTasksFlat(): Flow<List<Task>> =
        taskDao.getAllOpenTasks().distinctUntilChanged().map { entities ->
            entities.toTasks()
        }.flowOn(mappingDispatcher)

    override fun getAllTasksFlat(): Flow<List<Task>> =
        taskDao.getAllTasksFlow().distinctUntilChanged().map { entities ->
            entities.toTasks()
        }.flowOn(mappingDispatcher)

    override fun taskDoneStates(): Flow<Map<Long, Boolean>> =
        taskDao.observeDoneStates().distinctUntilChanged().map { rows ->
            rows.associate { it.id to it.done }
        }.distinctUntilChanged().flowOn(mappingDispatcher)

    /**
     * Where a new task's row goes: behind every row of its list. The server puts a new task first and
     * its answer states no position, and moving the task to the end ([ListPositioner]) takes a moment
     * or waits for a connection. A row at 0 meanwhile would sort first and then jump. Hidden tasks are
     * in no list.
     */
    private suspend fun positionOfNewTask(task: Task): Double =
        if (HiddenTasks.isHidden(task.description)) {
            0.0
        } else {
            (taskDao.getLastPosition(task.projectId) ?: 0.0) + ListPositioner.GAP
        }

    override suspend fun create(task: Task): NetworkResult<Task> {
        return try {
            val createDto = with(taskMapper) { task.toCreateDto() }
            val responseDto = api.createTask(task.projectId, createDto)
            val responseEntity = with(taskMapper) { responseDto.toEntity() }.copy(position = positionOfNewTask(task))
            taskDao.upsert(responseEntity)
            val created = with(taskMapper) { responseEntity.toDomain() }
            safeScheduleAlarm(created)
            // The server puts a new task at the top; moving it to the end happens in the
            // background, so the create returns as soon as the task exists. Metadata tasks
            // (routine carriers) are hidden from every list, so their position does not matter.
            if (!HiddenTasks.isHidden(task.description)) {
                positioner.anchorAtEndInBackground(task.projectId, created.id)
            }
            platformHooks.updateWidgets()
            // A create body never holds the flag (contract 21.4): it is its own write, which the
            // queue keeps when it cannot be sent now. Only Pro's `!flag` asks for it.
            if (task.isFavorite && !created.isFavorite) {
                return when (val flagged = update(created.copy(isFavorite = true))) {
                    is NetworkResult.Success -> flagged
                    else -> NetworkResult.Success(created)
                }
            }
            NetworkResult.Success(created)
        } catch (e: Exception) {
            if (isRetriableNetworkError(e)) {
                // A timeout or a 5xx may have created the task after all: the sync looks for it
                // before creating it again.
                NetworkResult.Success(createLocally(task, maybeSent = mayHaveReachedServer(e)))
            } else {
                failureOf(e, "Failed to create task", UiText.Res(Res.string.error_create_task))
            }
        }
    }

    override suspend fun createQueued(task: Task): NetworkResult<Task> =
        NetworkResult.Success(createLocally(task, maybeSent = false))

    /** Stores [task] under a temporary id and queues its create; the sync sends it. */
    private suspend fun createLocally(task: Task, maybeSent: Boolean): Task {
        val tempId = tempIds.next()
        if (maybeSent) tempIds.markCreateMaybeSent(tempId)
        val localTask = task.copy(
            id = tempId,
            created = DateUtils.nowIso(),
            updated = DateUtils.nowIso(),
            position = positionOfNewTask(task),
        )
        val dto = with(taskMapper) { localTask.toDto() }
        val entity = with(taskMapper) { dto.toEntity() }
        taskDao.upsert(entity)
        queueTaskAction(tempId, "create", json.encodeToString(Task.serializer(), localTask))
        // The reminders must fire without waiting for the sync. The alarm is keyed by the
        // temporary id; the sync cancels it and schedules the real one when the create replays.
        safeScheduleAlarm(localTask)
        platformHooks.updateWidgets()
        return localTask
    }

    /**
     * [edited] as it is written: a new due date also moves or removes a block on its day, in the same
     * patch and on the local row (contract section 16.3). Every due date in the app comes through here.
     */
    private fun withDueRules(previous: Task?, edited: Task): Task {
        if (previous == null) return edited
        val day = dayClock.day.value
        return TimeBlocks.withDueChangeRules(previous, edited, day.date, day.zone)
    }

    override suspend fun update(task: Task): NetworkResult<Task> = updateWithNotesBase(task, null)

    override suspend fun updateWithNotesBase(task: Task, notesBase: String?): NetworkResult<Task> {
        if (task.id < 0L) {
            // Not on the server yet: there is no other version of its notes.
            return when (val outcome = changeLocalTask(task.id) { updateLocalTask(task) }) {
                is LocalChange.Done -> outcome.result
                is LocalChange.Created -> updateWithNotesBase(task.copy(id = outcome.realId), notesBase)
            }
        }
        val previous = taskDao.getByIdSync(task.id)
        val previousTask = previous?.let { with(taskMapper) { it.toDomain() } }
        return writeUpdate(previous, previousTask, withDueRules(previousTask, task), notesBase)
    }

    private suspend fun writeUpdate(
        previous: TaskEntity?,
        previousTask: Task?,
        task: Task,
        notesBase: String? = null,
    ): NetworkResult<Task> {
        val patch = MergePatches.task(previousTask, task)
        // Only an edit of the notes is checked, and never a hidden carrier: those have their own
        // conditional write (cross-app semantics 6.8).
        val base = notesBase?.takeIf {
            "description" in patch && !HiddenTasks.isHidden(task.description) && !HiddenTasks.isHidden(it)
        }
        taskDao.upsert(optimisticEntity(previous, task))
        if (previous != null && previous.projectId != task.projectId) {
            // The task changes lists: what is remembered about where each list ends is out of date.
            positioner.invalidate(previous.projectId)
            positioner.invalidate(task.projectId)
            // A position belongs to one list view: the old one means nothing in the new list. 0 is
            // "not known", so a list drawn in manual order asks the server for the real one.
            taskDao.updatePosition(task.id, 0.0)
        }

        if (patch.isEmpty()) return NetworkResult.Success(task)

        return writeGate.sendOrQueue(
            taskId = task.id,
            send = { sendUpdate(task, patch, base) },
            queue = {
                queueTaskAction(task.id, "update", queuedUpdatePayload(task, NotesMerge.withBase(patch, base)))
                // The reminders may have changed with this edit; the alarms follow the local row.
                if (!goneWithDelete(task.id)) safeScheduleAlarm(task)
                platformHooks.updateWidgets()
                NetworkResult.Success(task)
            },
            refused = { e ->
                if (dropIfDeleted(task.id, e)) {
                    deletedElsewhere()
                } else {
                    previous?.let { taskDao.upsertUnlessDeleted(it, pendingActionDao) }
                    failureOf(e, "Failed to update task", UiText.Res(Res.string.error_update_task))
                }
            },
        )
    }

    /** An edit of a task that only exists here: the local row changes and the queued create takes it. */
    private suspend fun updateLocalTask(edited: Task): NetworkResult<Task> {
        // Gone without having been created (deleted here, or its create was discarded): writing
        // it would bring back a task nobody can sync.
        val previous = taskDao.getByIdSync(edited.id)
            ?: return taskGoneHere()
        val task = withDueRules(with(taskMapper) { previous.toDomain() }, edited)
        taskDao.upsert(optimisticEntity(previous, task))
        if (previous.projectId != task.projectId) {
            positioner.invalidate(previous.projectId)
            positioner.invalidate(task.projectId)
            // Still a new task: the sync puts it at the end of the list it has moved to.
            taskDao.updatePosition(task.id, positionOfNewTask(task))
        }
        queueTaskAction(task.id, "update", json.encodeToString(Task.serializer(), task))
        // A task that only exists here: its reminders may have changed with this edit.
        safeScheduleAlarm(task)
        platformHooks.updateWidgets()
        return NetworkResult.Success(task)
    }

    private suspend fun sendUpdate(task: Task, patch: JsonObject, notesBase: String?): NetworkResult<Task> {
        // A routine carrier is merged with the server's copy and written conditionally, so a
        // change another device or person made meanwhile is kept (cross-app semantics 6.8).
        val carrierWrite = if (RoutineEnvelope.hasCarrierMarker(task.description)) {
            carrierWriter.write(task.id, task.description).task
        } else {
            null
        }
        val responseDto = carrierWrite ?: sendWithNotesCheck(task.id, patch, notesBase)
        val responseEntity = with(taskMapper) { responseDto.toEntity() }
        val stored = taskDao.upsertUnlessDeleted(responseEntity, pendingActionDao)

        val updated = with(taskMapper) { responseEntity.toDomain() }
        if (stored) safeScheduleAlarm(updated)
        platformHooks.updateWidgets()
        return NetworkResult.Success(updated)
    }

    /**
     * Sends [patch] to task [taskId]; a notes edit with its base reads the task first (description
     * format, "Notes changed in two places"): notes that need nothing sent are left out (nothing at all
     * left: the server's task is the answer), notes changed on both sides are merged and the app says
     * so. A read that fails because the server cannot be reached throws, so the gate queues the edit.
     */
    private suspend fun sendWithNotesCheck(taskId: Long, patch: JsonObject, notesBase: String?): TaskDto {
        val plan = TaskSendCheck.plan(api, taskId, patch, completedDue = null, notesBase = notesBase)
        val server = plan.server
        val response = if (plan.sendsNothing && server != null) server else api.updateTask(taskId, plan.patch)
        if (plan.notesMerged) messages?.post(NotesMerge.MERGED_MESSAGE)
        return response
    }

    override suspend fun getByIds(ids: Set<Long>): List<Task> =
        taskDao.getByIds(ids.toList())
            .filterNot { it.isMetadata }
            .map { with(taskMapper) { it.toDomain() } }

    override suspend fun setPriority(taskId: Long, priority: Int): NetworkResult<Task> {
        // Always start from the stored row: the swipe that triggered this may belong to a row
        // that was composed before the task changed elsewhere. update() diffs against the same
        // row, so the patch holds only the priority.
        val current = taskDao.getByIdSync(currentId(taskId))?.let { with(taskMapper) { it.toDomain() } }
            ?: return NetworkResult.Error("Task $taskId is not in the local cache", text = UiText.Res(Res.string.error_task_not_here))
        return update(current.copy(priority = priority))
    }

    override suspend fun scheduleDue(taskId: Long, due: QuickDue): NetworkResult<Task> {
        val current = taskDao.getByIdSync(currentId(taskId))?.let { with(taskMapper) { it.toDomain() } }
            ?: return NetworkResult.Error("Task $taskId is not in the local cache", text = UiText.Res(Res.string.error_task_not_here))
        val day = dayClock.day.value
        val instant = when (due) {
            QuickDue.TODAY -> DueDates.today(day.date, day.zone)
            QuickDue.TOMORROW -> DueDates.tomorrow(day.date, day.zone)
        }
        return update(current.copy(dueDate = instant.toString()))
    }

    override suspend fun clearDue(taskId: Long): NetworkResult<Task> {
        val current = taskDao.getByIdSync(currentId(taskId))?.let { with(taskMapper) { it.toDomain() } }
            ?: return NetworkResult.Error("Task $taskId is not in the local cache", text = UiText.Res(Res.string.error_task_not_here))
        if (DateUtils.isNullDate(current.dueDate)) return NetworkResult.Success(current)
        return update(current.copy(dueDate = Constants.NULL_DATE_STRING))
    }

    override suspend fun moveToProject(taskId: Long, newProjectId: Long): NetworkResult<Unit> {
        val entity = taskDao.getByIdSync(currentId(taskId))
            ?: return NetworkResult.Error("Task $taskId not in local cache; cannot move", text = UiText.Res(Res.string.error_task_not_here))
        val task = with(taskMapper) { entity.toDomain() }
        if (task.projectId == newProjectId) return NetworkResult.Success(Unit)
        return when (val r = update(task.copy(projectId = newProjectId))) {
            is NetworkResult.Success -> NetworkResult.Success(Unit)
            is NetworkResult.Error -> r
            NetworkResult.Loading -> NetworkResult.Success(Unit)
        }
    }

    override suspend fun moveDescendantsToProject(taskId: Long, newProjectId: Long): NetworkResult<Int> {
        val root = taskDao.getByIdSync(currentId(taskId))?.let { with(taskMapper) { it.toDomain() } }
            ?: return NetworkResult.Success(0)
        val descendants = descendantLinks(root).map { it.task }.filter { it.projectId != newProjectId }
        var moved = 0
        var failed = 0
        var firstError: NetworkResult.Error? = null
        for (descendant in descendants) {
            when (val result = moveToProject(descendant.id, newProjectId)) {
                is NetworkResult.Success -> moved++
                is NetworkResult.Error -> {
                    failed++
                    if (firstError == null) firstError = result
                }
                NetworkResult.Loading -> Unit
            }
        }
        return if (failed == 0) {
            NetworkResult.Success(moved)
        } else {
            NetworkResult.Error(
                "The task was moved, but $failed of ${descendants.size} subtasks could not be: ${firstError?.message}",
                text = UiText.Plural(
                    Res.plurals.network_subtasks_not_moved,
                    descendants.size,
                    listOf(failed, descendants.size, firstError?.shown ?: UiText.Raw("")),
                ),
            )
        }
    }

    override suspend fun delete(taskId: Long, deleteSubtasks: Boolean): NetworkResult<Unit> {
        val heldId = taskId
        @Suppress("NAME_SHADOWING")
        val taskId = currentId(heldId)
        if (deleteSubtasks) {
            val root = taskDao.getByIdSync(taskId)?.let { with(taskMapper) { it.toDomain() } }
            if (root != null) {
                for (link in descendantLinks(root).asReversed()) {
                    when (val result = deleteSingle(link.task.id)) {
                        is NetworkResult.Error -> return result
                        else -> Unit
                    }
                }
            }
        }
        completionBatchesMutex.withLock {
            completionBatches.remove(taskId)
            completionBatches.remove(heldId)
        }
        return deleteSingle(taskId)
    }

    private suspend fun deleteSingle(taskId: Long): NetworkResult<Unit> {
        if (taskId < 0L) {
            val outcome = changeLocalTask(taskId) {
                safeCancelAlarm(taskId)
                taskDao.deleteById(taskId)
                queueTaskAction(taskId, "delete", "")
                platformHooks.updateWidgets()
                NetworkResult.Success(Unit)
            }
            return when (outcome) {
                is LocalChange.Done -> outcome.result
                is LocalChange.Created -> deleteSingle(outcome.realId)
            }
        }
        // Not through the gate's "send it now": the delete is stored in the queue before the row goes,
        // and the sync sends it. Nobody waits for the server (one that accepts the connection and never
        // answers took 10 s per task, Vicu-Mobile#140), the delete survives the process being killed,
        // and the queued action keeps a refresh from bringing the row back. A refused delete becomes a
        // failed change; discarding it reads the task from the server again.
        withContext(NonCancellable) {
            queueTaskAction(taskId, "delete", "")
            safeCancelAlarm(taskId)
            taskDao.deleteById(taskId)
            platformHooks.updateWidgets()
        }
        return NetworkResult.Success(Unit)
    }

    /**
     * True when task [taskId] was deleted here and the delete is still on its way. A change to it that
     * was running at that moment has written its row again: it is removed.
     */
    private suspend fun goneWithDelete(taskId: Long): Boolean {
        if (taskId !in pendingActionDao.getTaskIdsWithPendingDelete()) return false
        taskDao.deleteById(taskId)
        return true
    }

    override suspend fun createSubtask(parentTaskId: Long, subtask: Task): NetworkResult<Task> {
        @Suppress("NAME_SHADOWING")
        val parentTaskId = currentId(parentTaskId)
        // A parent that only exists on this device cannot be linked on the server yet.
        if (parentTaskId < 0L) return queueSubtaskCreate(parentTaskId, subtask)
        var createdOnServer: Long? = null
        return try {
            val createDto = with(taskMapper) { subtask.toCreateDto() }
            val createdDto = api.createTask(subtask.projectId, createDto)
            createdOnServer = createdDto.id

            api.createRelation(
                parentTaskId,
                com.rendyhd.vicu.data.remote.api.CreateRelationDto(
                    otherTaskId = createdDto.id,
                    relationKind = RelationKind.SUBTASK,
                ),
            )
            val createdEntity = with(taskMapper) { createdDto.toEntity() }.copy(position = positionOfNewTask(subtask))
            taskDao.upsert(createdEntity)

            val linkedChildEntity = taskDao.getByIdSync(parentTaskId)?.let { parent ->
                with(taskMapper) {
                    taskDao.upsert(parent.withRelatedTaskAdded(RelationKind.SUBTASK, createdDto))
                    createdEntity.withRelatedTaskAdded(RelationKind.PARENTTASK, parent.toDomain().toDto())
                }
            } ?: createdEntity
            taskDao.upsert(linkedChildEntity)

            val createdSubtask = with(taskMapper) { linkedChildEntity.toDomain() }
            // Like any new task: its reminders are armed, and it goes to the end of its list.
            safeScheduleAlarm(createdSubtask)
            if (!HiddenTasks.isHidden(subtask.description)) {
                positioner.anchorAtEndInBackground(subtask.projectId, createdSubtask.id)
                // Vikunja puts a new task first in every view: the subtask goes to the end of its list.
                subtaskPlacer?.placeAtEndInBackground(parentTaskId, createdSubtask.id)
            }
            platformHooks.updateWidgets()
            NetworkResult.Success(createdSubtask)
        } catch (e: Exception) {
            if (isRetriableNetworkError(e)) {
                // Offline, or the server is down. This also covers a task that was created but
                // could not be linked: the sync engine takes that task (by its id) instead of
                // creating a second one, and links it.
                queueSubtaskCreate(parentTaskId, subtask, createdOnServer, maybeSent = mayHaveReachedServer(e))
            } else {
                failureOf(e, "Failed to create subtask", UiText.Res(Res.string.error_create_subtask))
            }
        }
    }

    /**
     * Stores a subtask that could not be created on the server yet: a local row with a temporary
     * id, shown under its parent, and a queued create that carries the parent so the sync engine
     * links the two once both exist.
     */
    private suspend fun queueSubtaskCreate(
        parentTaskId: Long,
        subtask: Task,
        /** The server's id when the create went through and only the link failed. */
        createdOnServer: Long? = null,
        /** An attempt that may have created the task without an answer. */
        maybeSent: Boolean = false,
    ): NetworkResult<Task> {
        val parentEntity = taskDao.getByIdSync(parentTaskId)
        val parentStub = parentEntity
            ?.let { with(taskMapper) { it.toDomain() } }
            ?.copy(relatedTasks = emptyMap(), attachments = emptyList())
            ?: Task(id = parentTaskId, title = "", projectId = subtask.projectId)
        val tempId = tempIds.next()
        if (createdOnServer != null) {
            tempIds.rememberRealId(tempId, createdOnServer)
        } else if (maybeSent) {
            tempIds.markCreateMaybeSent(tempId)
        }
        val now = DateUtils.nowIso()
        val localTask = subtask.copy(
            id = tempId,
            created = now,
            updated = now,
            relatedTasks = subtask.relatedTasks + (RelationKind.PARENTTASK to listOf(parentStub)),
            position = positionOfNewTask(subtask),
        )
        val localDto = with(taskMapper) { localTask.toDto() }
        taskDao.upsert(with(taskMapper) { localDto.toEntity() })
        parentEntity?.let { parent ->
            taskDao.upsert(with(taskMapper) { parent.withRelatedTaskAdded(RelationKind.SUBTASK, localDto) })
        }
        queueTaskAction(tempId, "create", json.encodeToString(Task.serializer(), localTask))
        platformHooks.updateWidgets()
        return NetworkResult.Success(localTask)
    }

    override suspend fun toggleSubtaskDone(parentTaskId: Long, subtask: Task): NetworkResult<Task> {
        return toggleTaskTree(current(subtask), currentId(parentTaskId))
    }

    /** [task], or the created task it became when its create has gone through since it was read. */
    private suspend fun current(task: Task): Task {
        val id = currentId(task.id)
        if (id == task.id) return task
        return taskDao.getByIdSync(id)?.let { with(taskMapper) { it.toDomain() } } ?: task.copy(id = id)
    }

    private suspend fun toggleTaskTree(
        task: Task,
        explicitParentId: Long? = null,
        /** Store and queue every change without sending it; see [setDoneInBackground]. */
        queueOnly: Boolean = false,
    ): NetworkResult<Task> {
        val targetDone = !task.done
        if (!targetDone) {
            val batch = completionBatchesMutex.withLock { completionBatches.remove(task.id) }.orEmpty()
            val rootResult = if (explicitParentId != null) {
                setLinkedTaskDone(explicitParentId, task, targetDone = false, playSound = false, queueOnly = queueOnly)
            } else {
                setTaskDone(task, targetDone = false, playSound = false, queueOnly = queueOnly)
            }
            if (rootResult !is NetworkResult.Success) return rootResult

            // Restore only descendants that were auto-completed with this parent. Descendants
            // already completed by the user before the cascade are deliberately left alone.
            batch.asReversed().forEach { link ->
                val current = taskDao.getByIdSync(link.task.id)
                    ?.let { with(taskMapper) { it.toDomain() } }
                    ?: link.task.copy(done = true)
                if (current.done) {
                    val restored = setLinkedTaskDone(
                        link.parentId,
                        current,
                        targetDone = false,
                        playSound = false,
                        queueOnly = queueOnly,
                    )
                    if (restored is NetworkResult.Error) {
                        Logger.w(TAG, "Could not restore auto-completed subtask ${link.task.id}: ${restored.message}")
                    }
                }
            }
            return rootResult
        }

        val autoCompleted = descendantLinks(task).filterNot { it.task.done }
        val completed = mutableListOf<DescendantLink>()
        for (link in autoCompleted.asReversed()) {
            when (val childResult = setLinkedTaskDone(
                link.parentId,
                link.task,
                targetDone = true,
                playSound = false,
                queueOnly = queueOnly,
            )) {
                is NetworkResult.Success -> completed += link
                is NetworkResult.Error -> {
                    rollbackAutoCompleted(completed, queueOnly)
                    return childResult
                }
                NetworkResult.Loading -> Unit
            }
        }

        val rootResult = if (explicitParentId != null) {
            setLinkedTaskDone(explicitParentId, task, targetDone = true, playSound = true, queueOnly = queueOnly)
        } else {
            setTaskDone(task, targetDone = true, playSound = true, queueOnly = queueOnly)
        }
        if (rootResult is NetworkResult.Success) {
            completionBatchesMutex.withLock { completionBatches[task.id] = autoCompleted }
        } else {
            rollbackAutoCompleted(completed, queueOnly)
        }
        return rootResult
    }

    private suspend fun rollbackAutoCompleted(completed: List<DescendantLink>, queueOnly: Boolean) {
        completed.forEach { link ->
            val current = taskDao.getByIdSync(link.task.id)
                ?.let { with(taskMapper) { it.toDomain() } }
                ?: link.task.copy(done = true)
            if (current.done) {
                setLinkedTaskDone(link.parentId, current, targetDone = false, playSound = false, queueOnly = queueOnly)
            }
        }
    }

    private suspend fun setLinkedTaskDone(
        parentTaskId: Long,
        subtask: Task,
        targetDone: Boolean,
        playSound: Boolean,
        queueOnly: Boolean = false,
    ): NetworkResult<Task> {
        val cached = taskDao.getByIdSync(subtask.id)
        val current = cached?.let { with(taskMapper) { it.toDomain() } } ?: subtask
        if (current.done == targetDone) {
            updateParentDoneReferences(current, targetDone, parentTaskId)
            return NetworkResult.Success(current)
        }
        val toggled = current.copy(
            done = targetDone,
            doneAt = if (targetDone) DateUtils.nowIso() else "",
        )
        if (playSound && toggled.done) {
            platformHooks.playCompletionSound()
        }

        updateParentDoneReferences(current, toggled.done, parentTaskId)

        val ended = endedRepeat(current, targetDone)
        val patch = donePatch(toggled.done, ended)
        val completedDue = completedDueOf(current.copy(id = subtask.id), targetDone)
        val attempt = CompletionSender.Attempt()
        if (subtask.id < 0L) {
            val outcome = changeLocalTask(subtask.id) {
                // Read again under the lock: a row the sync has just replaced must not come back.
                taskDao.getByIdSync(subtask.id)?.let {
                    taskDao.upsert(it.copy(done = toggled.done, doneAt = DateUtils.normalizeToUtc(toggled.doneAt)))
                }
                queueTaskAction(
                    subtask.id,
                    "toggle_done",
                    queuedUpdatePayload(toggled, patch),
                )
                if (toggled.done) safeCancelAlarm(subtask.id)
                platformHooks.updateWidgets()
                NetworkResult.Success(toggled)
            }
            return when (outcome) {
                is LocalChange.Done -> outcome.result
                is LocalChange.Created ->
                    setLinkedTaskDone(parentTaskId, subtask.copy(id = outcome.realId), targetDone, playSound = false, queueOnly = queueOnly)
            }
        }
        cached?.let {
            taskDao.upsert(it.copy(done = toggled.done, doneAt = DateUtils.normalizeToUtc(toggled.doneAt)).withRepeatOf(ended))
        }
        val queue: suspend () -> NetworkResult<Task> = {
            queueTaskAction(
                subtask.id,
                "toggle_done",
                queuedUpdatePayload(toggled, queuedDonePatch(patch, completedDue, attempt)),
            )
            restoreEnded(subtask.id, ended)
            if (toggled.done) safeCancelAlarm(subtask.id)
            goneWithDelete(subtask.id)
            platformHooks.updateWidgets()
            NetworkResult.Success(toggled)
        }
        if (queueOnly) return queue()
        return writeGate.sendOrQueue(
            taskId = subtask.id,
            send = {
                val responseDto = when (val answer = sendDone(current.copy(id = subtask.id), patch, completedDue, attempt)) {
                    is DoneAnswer.Sent -> answer.task
                    is DoneAnswer.Skipped -> {
                        updateParentDoneReferences(answer.task, answer.task.done, parentTaskId)
                        return@sendOrQueue NetworkResult.Success(answer.task)
                    }
                }
                val responseEntity = with(taskMapper) { responseDto.toEntity() }
                val stored = taskDao.upsertUnlessDeleted(responseEntity, pendingActionDao)
                val result = with(taskMapper) { responseEntity.toDomain() }
                restoreEnded(subtask.id, ended)
                updateParentDoneReferences(result, responseDto.done, parentTaskId)
                if (result.done || !stored) safeCancelAlarm(subtask.id) else safeScheduleAlarm(result)
                platformHooks.updateWidgets()
                NetworkResult.Success(result)
            },
            queue = queue,
            refused = { e ->
                if (dropIfDeleted(subtask.id, e)) {
                    deletedElsewhere()
                } else {
                    cached?.let { taskDao.upsertUnlessDeleted(it, pendingActionDao) }
                    updateParentDoneReferences(current, current.done, parentTaskId)
                    failureOf(e, "Failed to update subtask", UiText.Res(Res.string.error_update_subtask))
                }
            },
        )
    }

    private suspend fun updateParentDoneReferences(
        task: Task,
        done: Boolean,
        explicitParentId: Long? = null,
    ) {
        val relatedIds = buildSet {
            explicitParentId?.let(::add)
            task.relatedTasks[RelationKind.PARENTTASK].orEmpty().forEach { add(it.id) }
            task.relatedTasks[RelationKind.SUBTASK].orEmpty().forEach { add(it.id) }
            taskDao.getByIdSync(task.id)?.let { entity ->
                val cached = with(taskMapper) { entity.toDomain() }
                cached.relatedTasks[RelationKind.PARENTTASK].orEmpty().forEach { add(it.id) }
                cached.relatedTasks[RelationKind.SUBTASK].orEmpty().forEach { add(it.id) }
            }
            remove(task.id)
        }
        // Read, change and write one related row at a time: siblings completed together (a bulk
        // complete runs several at once) would otherwise overwrite each other's change.
        parentReferenceMutex.withLock {
            relatedIds.forEach { relatedId ->
                taskDao.getByIdSync(relatedId)?.let { related ->
                    val updated = with(taskMapper) { related.withRelatedTaskDone(task.id, done) }
                    if (updated != related) taskDao.upsert(updated)
                }
            }
        }
    }

    override suspend fun createRelation(
        taskId: Long,
        otherTaskId: Long,
        relationKind: String,
    ): NetworkResult<Unit> {
        @Suppress("NAME_SHADOWING")
        val taskId = currentId(taskId)
        @Suppress("NAME_SHADOWING")
        val otherTaskId = currentId(otherTaskId)
        if (queuesRelation(relationKind)) return writeQueuedRelation(taskId, otherTaskId, relationKind, add = true)
        if (taskId < 0L || otherTaskId < 0L) {
            return NetworkResult.Error(
                message = "Wait until this task syncs to add this relation.", // i18n-ignore: user sees shown
                text = UiText.Res(Res.string.picker_relation_offline_needs_sync),
            )
        }
        return try {
            api.createRelation(
                taskId,
                com.rendyhd.vicu.data.remote.api.CreateRelationDto(
                    otherTaskId = otherTaskId,
                    relationKind = relationKind,
                ),
            )
            val otherDto = try {
                api.getTask(otherTaskId).also { storeUnlessProtected(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            val baseEntity = taskDao.getByIdSync(taskId)
            if (otherDto != null && baseEntity != null) {
                taskDao.upsertUnlessDeleted(with(taskMapper) { baseEntity.withRelatedTaskAdded(relationKind, otherDto) }, pendingActionDao)
            } else {
                storeUnlessProtected(api.getTask(taskId))
            }
            NetworkResult.Success(Unit)
        } catch (e: Exception) {
            failureOf(e, "Failed to create relation", UiText.Res(Res.string.error_create_relation))
        }
    }

    override suspend fun deleteRelation(
        taskId: Long,
        relationKind: String,
        otherTaskId: Long,
    ): NetworkResult<Unit> {
        @Suppress("NAME_SHADOWING")
        val taskId = currentId(taskId)
        @Suppress("NAME_SHADOWING")
        val otherTaskId = currentId(otherTaskId)
        if (queuesRelation(relationKind)) return writeQueuedRelation(taskId, otherTaskId, relationKind, add = false)
        if (taskId < 0L || otherTaskId < 0L) {
            return NetworkResult.Error(
                message = "Wait until this task syncs to add this relation.", // i18n-ignore: user sees shown
                text = UiText.Res(Res.string.picker_relation_offline_needs_sync),
            )
        }
        return try {
            api.deleteRelation(taskId, relationKind, otherTaskId)
            taskDao.getByIdSync(taskId)?.let { base ->
                taskDao.upsertUnlessDeleted(with(taskMapper) { base.withRelatedTaskRemoved(relationKind, otherTaskId) }, pendingActionDao)
            }
            try {
                storeUnlessProtected(api.getTask(otherTaskId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
            }
            NetworkResult.Success(Unit)
        } catch (e: Exception) {
            failureOf(e, "Failed to delete relation", UiText.Res(Res.string.error_delete_relation))
        }
    }

    /**
     * Pro's "after" (a `blocked` relation, contract 21.2) goes through the offline queue (decision
     * 24) while Pro is on, and a `subtask` relation always does (making a task a subtask and taking
     * it out again, contract 24.5). With Pro off every other relation is sent as before.
     */
    /** Subtasks (section 24) and blocked by (3.10; Blocking is written as Blocked by on the other task) go through the queue. */
    private fun queuesRelation(kind: String): Boolean =
        kind == RelationKind.SUBTASK || kind == RelationKind.BLOCKED

    /** Shows the relation on the local rows at once: [taskId]'s side, and the server's inverse on the other's. */
    private suspend fun setRelationLocally(taskId: Long, otherTaskId: Long, kind: String, add: Boolean) {
        val inverse = when (kind) {
            RelationKind.BLOCKED -> RelationKind.BLOCKING
            RelationKind.SUBTASK -> RelationKind.PARENTTASK
            else -> null
        }
        val base = taskDao.getByIdSync(taskId)
        val other = taskDao.getByIdSync(otherTaskId)
        with(taskMapper) {
            if (base != null) {
                taskDao.upsert(
                    when {
                        !add -> base.withRelatedTaskRemoved(kind, otherTaskId)
                        other != null -> base.withRelatedTaskAdded(kind, other.toDomain().toDto())
                        else -> base
                    },
                )
            }
            if (other != null && inverse != null) {
                val fresh = taskDao.getByIdSync(otherTaskId) ?: other
                taskDao.upsert(
                    when {
                        !add -> fresh.withRelatedTaskRemoved(inverse, taskId)
                        base != null -> fresh.withRelatedTaskAdded(inverse, base.toDomain().toDto())
                        else -> fresh
                    },
                )
            }
        }
    }

    private suspend fun queueRelation(taskId: Long, otherTaskId: Long, kind: String, add: Boolean) {
        val now = DateUtils.nowIso()
        pendingActionDao.queueRelationAction(
            PendingActionEntity(
                entityType = RelationQueue.ENTITY_TYPE,
                entityId = taskId,
                actionType = if (add) RelationQueue.ADD else RelationQueue.REMOVE,
                payload = RelationQueue.encode(RelationPayload(otherTaskId = otherTaskId, kind = kind)),
                createdAt = now,
                updatedAt = now,
            ),
        )
        platformHooks.triggerSync()
    }

    /**
     * Adds or removes a relation through the offline queue: shown at once, sent now when nothing
     * waits for the task, queued while offline, behind a waiting change, or while either task only
     * exists on this device. Already there (409) on an add and already gone (404) on a removal are
     * what was asked for.
     */
    private suspend fun writeQueuedRelation(taskId: Long, otherTaskId: Long, kind: String, add: Boolean): NetworkResult<Unit> {
        setRelationLocally(taskId, otherTaskId, kind, add)
        val queue: suspend () -> NetworkResult<Unit> = {
            queueRelation(taskId, otherTaskId, kind, add)
            NetworkResult.Success(Unit)
        }
        if (taskId < 0L || otherTaskId < 0L) return queue()
        return writeGate.sendOrQueue(
            taskId = taskId,
            send = {
                try {
                    if (add) {
                        api.createRelation(taskId, com.rendyhd.vicu.data.remote.api.CreateRelationDto(otherTaskId = otherTaskId, relationKind = kind))
                    } else {
                        api.deleteRelation(taskId, kind, otherTaskId)
                    }
                } catch (e: VikunjaApiException) {
                    if (!(add && e.httpStatus == 409) && !(!add && e.httpStatus == 404)) throw e
                }
                NetworkResult.Success(Unit)
            },
            queue = queue,
            refused = { e ->
                setRelationLocally(taskId, otherTaskId, kind, !add)
                if (add) failureOf(e, "Failed to create relation", UiText.Res(Res.string.error_create_relation)) else failureOf(e, "Failed to delete relation", UiText.Res(Res.string.error_delete_relation))
            },
        )
    }

    /**
     * Stores a task read back from the server, unless its local row holds changes the server does
     * not have yet (queued or failed): like the refreshers, the queued values stay on screen until
     * they have been sent.
     */
    private suspend fun storeUnlessProtected(dto: com.rendyhd.vicu.data.remote.api.TaskDto) {
        if (dto.id in pendingActionDao.getTaskIdsWithPendingActions()) return
        taskDao.upsert(with(taskMapper) { dto.toEntity() })
    }

    /**
     * The completed due of a completion of [current] (cross-app semantics 7.5), or null when it
     * needs no check: not a completion, a task that only exists here, or one that does not repeat.
     */
    private fun completedDueOf(current: Task, targetDone: Boolean): String? =
        if (current.id <= 0L) null
        else RepeatCompletion.completedDueFor(targetDone, current.repeatAfter, current.repeatMode, current.dueDate)

    /** [patch] as queued: a completion of a repeating task keeps its completed due, and what [attempt] knows, for the replay. */
    private fun queuedDonePatch(patch: JsonObject, completedDue: String?, attempt: CompletionSender.Attempt): JsonObject {
        if (completedDue == null) return patch
        val queued = RepeatCompletion.withCompletedDue(patch, completedDue)
        return if (attempt.unanswered) RepeatCompletion.withUnanswered(queued) else queued
    }

    /**
     * Sends [patch], the done state of a task. Before the completion of a repeating task the task is
     * read and decided on (cross-app semantics 7.5): on a skip another device has completed this
     * occurrence already, nothing is sent, the server's task is stored and returned, and it is not an
     * error. A repeat pattern sends the next dates instead (27.4) and Pro's repeat rule is followed
     * (21.13); [CompletionSender] does both. [before] is the task as it was, for Undo. Throws when the
     * read fails, so the caller queues (offline) or refuses (404).
     */
    private suspend fun sendDone(
        before: Task,
        patch: JsonObject,
        completedDue: String?,
        attempt: CompletionSender.Attempt,
    ): DoneAnswer {
        val taskId = before.id
        val sent = completionSender.send(taskId, patch, completedDue, notesBase = null, attempt = attempt, before = before)
        sent.unsent?.let { queueTaskAction(taskId, "update", it.toString()) }
        if (!sent.skipped) return DoneAnswer.Sent(sent.task)
        Logger.d(TAG, "Task $taskId: this occurrence was completed elsewhere; the completion is not sent")
        val entity = with(taskMapper) { sent.task.toEntity() }
        val stored = taskDao.upsertUnlessDeleted(entity, pendingActionDao)
        val result = with(taskMapper) { entity.toDomain() }
        if (result.done || !stored) safeCancelAlarm(taskId) else safeScheduleAlarm(result)
        platformHooks.updateWidgets()
        return DoneAnswer.Skipped(result)
    }

    private sealed interface DoneAnswer {
        /** The server's answer to the completion. */
        class Sent(val task: TaskDto) : DoneAnswer

        /** This occurrence was completed elsewhere: the task as the server holds it, already stored. */
        class Skipped(val task: Task) : DoneAnswer
    }

    override suspend fun toggleDone(task: Task): NetworkResult<Task> {
        return toggleTaskTree(current(task))
    }

    override suspend fun setDone(taskId: Long, done: Boolean): NetworkResult<Task> {
        val current = taskDao.getByIdSync(currentId(taskId))?.let { with(taskMapper) { it.toDomain() } }
            ?: return NetworkResult.Error("Task $taskId is not in the local cache", text = UiText.Res(Res.string.error_task_not_here))
        if (current.done == done) {
            // A repeating task comes back from its completion open: undoing it moves its dates back.
            if (!done) undoAdvance(current)?.let { return it }
            return NetworkResult.Success(current)
        }
        // The task is not in the requested state, so flipping it reaches that state; this goes
        // through the same path (subtask cascade, queueing) as completing from a list.
        return toggleTaskTree(current)
    }

    override suspend fun setDoneInBackground(taskId: Long, done: Boolean): NetworkResult<Task> {
        val current = taskDao.getByIdSync(currentId(taskId))?.let { with(taskMapper) { it.toDomain() } }
            ?: return NetworkResult.Error("Task $taskId is not in the local cache", text = UiText.Res(Res.string.error_task_not_here))
        if (current.done == done) return NetworkResult.Success(current)
        return toggleTaskTree(current, queueOnly = true)
    }

    private suspend fun setTaskDone(
        task: Task,
        targetDone: Boolean,
        playSound: Boolean,
        queueOnly: Boolean = false,
    ): NetworkResult<Task> {
        val cachedEntity = taskDao.getByIdSync(task.id)
        val cached = cachedEntity?.let { with(taskMapper) { it.toDomain() } }
        val current = cached ?: task
        val toggled = task.copy(
            relatedTasks = current.relatedTasks.ifEmpty { task.relatedTasks },
            done = targetDone,
            doneAt = if (targetDone) DateUtils.nowIso() else "",
        )
        if (playSound && toggled.done) {
            platformHooks.playCompletionSound()
        }
        val ended = endedRepeat(current, targetDone)
        val patch = donePatch(toggled.done, ended)
        val completedDue = completedDueOf(current.copy(id = task.id), targetDone)
        val attempt = CompletionSender.Attempt()
        if (task.id < 0L) {
            val outcome = changeLocalTask(task.id) {
                // Read again under the lock: a row the sync has just replaced must not come back.
                val local = taskDao.getByIdSync(task.id)
                    ?: return@changeLocalTask taskGoneHere()
                taskDao.upsert(optimisticDoneEntity(local, toggled))
                queueTaskAction(
                    task.id,
                    "toggle_done",
                    queuedUpdatePayload(toggled, patch),
                )
                updateParentDoneReferences(toggled, toggled.done)
                if (toggled.done) safeCancelAlarm(task.id)
                platformHooks.updateWidgets()
                NetworkResult.Success(toggled)
            }
            return when (outcome) {
                is LocalChange.Done -> outcome.result
                is LocalChange.Created ->
                    setTaskDone(task.copy(id = outcome.realId), targetDone, playSound = false, queueOnly = queueOnly)
            }
        }
        val queue: suspend () -> NetworkResult<Task> = {
            taskDao.upsert(optimisticDoneEntity(cachedEntity, toggled).withRepeatOf(ended))
            queueTaskAction(
                task.id,
                "toggle_done",
                queuedUpdatePayload(toggled, queuedDonePatch(patch, completedDue, attempt)),
            )
            restoreEnded(task.id, ended)
            updateParentDoneReferences(toggled, toggled.done)
            if (toggled.done) {
                safeCancelAlarm(task.id)
            }
            goneWithDelete(task.id)
            platformHooks.updateWidgets()
            NetworkResult.Success(toggled)
        }
        if (queueOnly) return queue()
        return writeGate.sendOrQueue(
            taskId = task.id,
            send = {
                val responseDto = when (val answer = sendDone(current.copy(id = task.id), patch, completedDue, attempt)) {
                    is DoneAnswer.Sent -> answer.task
                    is DoneAnswer.Skipped -> {
                        updateParentDoneReferences(answer.task, answer.task.done)
                        return@sendOrQueue NetworkResult.Success(answer.task)
                    }
                }
                val responseEntity = with(taskMapper) { responseDto.toEntity() }
                // Store what the server answered: the task as it is now, with its relations and
                // attachments. A repeating task comes back still open with its next due date.
                // Lists keep the row on screen themselves for a moment (CompletionHold).
                val stored = taskDao.upsertUnlessDeleted(responseEntity, pendingActionDao)
                val result = with(taskMapper) { responseEntity.toDomain() }
                restoreEnded(task.id, ended)
                updateParentDoneReferences(toggled, responseDto.done)
                if (result.done || !stored) {
                    safeCancelAlarm(task.id)
                } else {
                    safeScheduleAlarm(result)
                }
                platformHooks.updateWidgets()
                NetworkResult.Success(result)
            },
            queue = queue,
            refused = { e ->
                if (dropIfDeleted(task.id, e)) {
                    deletedElsewhere()
                } else {
                    failureOf(e, "Failed to toggle task", UiText.Res(Res.string.error_toggle_task))
                }
            },
        )
    }

    override suspend fun deleteLocalByIds(ids: Set<Long>) {
        if (ids.isNotEmpty()) taskDao.deleteByIds(ids.toList())
    }

    override suspend fun refreshAll(filters: Map<String, String>, full: Boolean): NetworkResult<Unit> {
        Logger.d(TAG, "refreshAll() called with filters=$filters full=$full")
        return try {
            if (filters.isEmpty()) {
                refresher.refresh(forceFull = full)
            } else {
                refresher.refreshMatching(filters)
            }
            NetworkResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(TAG, "refreshAll() FAILED: ${e.message}", e)
            refreshFailure(e, "Failed to refresh tasks")
        }
    }

    override suspend fun loadLogbookPage(page: Int): NetworkResult<LogbookPage> {
        return try {
            val prefs = logbookPrefsStore.getPrefs().first()
            // Only the retention window is fetched when it is set; seconds are enough for a cutoff.
            val completedSince = if (prefs.enabled) {
                DateUtils.parseIsoDate(DateUtils.isoDaysAgo(prefs.retentionDays))
                    ?.let { Instant.fromEpochSeconds(it.epochSeconds).toString() }
            } else {
                null
            }
            // In Work or Personal the listing is narrowed (22.9), and standalone lists are excluded (25.3).
            val workClause = workMode?.currentState()?.takeIf { it.filtering }?.clause
            if (workClause?.empty == true) return NetworkResult.Success(LogbookPage(page, false))
            val standaloneIds = standaloneProjects?.currentIds().orEmpty()
            val combined = StandaloneProjectsRules.combineLogbookClauses(workClause?.clause, standaloneIds)
            val loaded = refresher.loadCompletedPage(page, LOGBOOK_PAGE_SIZE, completedSince, combined)
            NetworkResult.Success(LogbookPage(page, loaded.hasMore))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(TAG, "loadLogbookPage($page) FAILED: ${e.message}", e)
            refreshFailure(e, "Failed to load completed tasks")
        }
    }

    override suspend fun loadProjectDonePage(projectId: Long, page: Int, pageSize: Int): NetworkResult<ProjectDonePage> =
        loadProjectsDonePage(setOf(projectId), page, pageSize)

    override suspend fun loadProjectsDonePage(projectIds: Set<Long>, page: Int, pageSize: Int): NetworkResult<ProjectDonePage> {
        return try {
            val clause = projectsDoneClause(projectIds, workMode?.currentState()?.takeIf { it.filtering }?.clause)
                ?: return NetworkResult.Success(ProjectDonePage(page, total = 0, hasMore = false))
            // A narrowed listing: the refresher reconciles nothing cached from it.
            val loaded = refresher.loadCompletedPage(page, pageSize, completedSince = null, extraClause = clause)
            NetworkResult.Success(ProjectDonePage(page, total = loaded.total.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(), hasMore = loaded.hasMore))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(TAG, "loadProjectsDonePage($projectIds, $page) FAILED: ${e.message}", e)
            refreshFailure(e, "Failed to load completed tasks")
        }
    }

    override suspend fun reopenProjectDoneTasks(projectIds: Set<Long>, showAll: Boolean): NetworkResult<Int> {
        if (projectIds.isEmpty()) return NetworkResult.Success(0)
        // Best-effort refresh so older completed tasks not yet cached in Room are included when online.
        var page = 1
        while (page <= 10) {
            val loaded = loadProjectsDonePage(projectIds, page, 100)
            if (loaded !is NetworkResult.Success || !loaded.data.hasMore) break
            page++
        }
        val state = if (showAll) WorkState.OFF else workMode?.currentState() ?: WorkState.OFF
        val openIds = getAllOpenTasksFlat().first().mapTo(HashSet()) { it.id }
        val targets = getProjectsDoneTasks(projectIds).first()
            .filter { it.done && !HiddenTasks.isHidden(it.description) }
            .withoutSubtasksOfOpenParents(openTaskIds = openIds)
            .filter { state.passes(it) }
        var reopened = 0
        var lastError: NetworkResult.Error? = null
        for (task in targets) {
            when (val res = setDone(task.id, done = false)) {
                is NetworkResult.Success -> reopened++
                is NetworkResult.Error -> lastError = res
                is NetworkResult.Loading -> Unit
            }
        }
        return if (lastError != null && reopened == 0) lastError else NetworkResult.Success(reopened)
    }

    private fun refreshFailure(e: Exception, fallback: String): NetworkResult.Error {
        val offline = isNetworkFailure(e)
        return NetworkResult.Error(
            message = if (offline) "Can't reach the server" else e.message?.takeIf { it.isNotBlank() } ?: fallback,
            text = if (offline) UiText.Res(Res.string.network_unreachable) else null,
            code = (e as? VikunjaApiException)?.httpStatus,
            offline = offline,
        )
    }
}
