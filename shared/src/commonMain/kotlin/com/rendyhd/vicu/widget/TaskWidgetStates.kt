package com.rendyhd.vicu.widget

import com.rendyhd.vicu.util.ProjectOrders
import com.rendyhd.vicu.util.ListSort
import com.rendyhd.vicu.util.GatheredOrder
import com.rendyhd.vicu.data.repository.AnytimePreferences
import com.rendyhd.vicu.data.repository.ProjectCategoryPreferences
import com.rendyhd.vicu.data.repository.WorkModeSource
import com.rendyhd.vicu.data.repository.WorkState
import com.rendyhd.vicu.data.repository.StandaloneProjectsSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import com.rendyhd.vicu.auth.TokenStorage
import com.rendyhd.vicu.data.local.BehaviorPrefsStore
import com.rendyhd.vicu.data.local.CustomListStore
import com.rendyhd.vicu.data.local.WidgetPrefsStore
import com.rendyhd.vicu.data.local.dao.ProjectDao
import com.rendyhd.vicu.data.local.dao.TaskDao
import com.rendyhd.vicu.data.local.entity.TaskEntity
import com.rendyhd.vicu.data.repository.TaskOrderPreferences
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskOrder
import com.rendyhd.vicu.domain.model.TaskOrderSettings
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.domain.repository.customListTasks
import com.rendyhd.vicu.util.ClockDay
import com.rendyhd.vicu.util.CustomListContext
import com.rendyhd.vicu.util.DateUtils
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.ProjectCategoryState
import com.rendyhd.vicu.util.StandaloneProject
import com.rendyhd.vicu.util.TimeBlocks
import com.rendyhd.vicu.util.TimeSource
import com.rendyhd.vicu.util.WeekStart
import com.rendyhd.vicu.util.sortProjectTasks
import kotlinx.coroutines.flow.first
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.load
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.widget_signed_out
import com.rendyhd.vicu.resources.widget_project_unavailable

/**
 * What a task list widget shows for its configured view, from the data on the device: the same
 * queries as the list screens, at most [MAX_WIDGET_TASKS] rows (or [MAX_ALL_TASKS_WIDGET_TASKS]
 * for Android's All tasks view) with the total, tasks of archived projects left out, and the
 * project the + button adds to. Android's Glance widget and the iOS widget snapshots are both
 * built here.
 */
class TaskWidgetStates(
    private val taskDao: TaskDao,
    private val projectDao: ProjectDao,
    private val taskRepository: TaskRepository,
    private val tokenStorage: TokenStorage,
    private val customListStore: CustomListStore,
    private val widgetPrefsStore: WidgetPrefsStore,
    private val behaviorPrefsStore: BehaviorPrefsStore,
    private val time: TimeSource,
    /** The members and signals stored on the device, for lists with collaboration conditions. */
    private val collaborationContext: suspend () -> CustomListContext,
    /** A project or Inbox widget lists in its project's task order (cross-app semantics 12); none: the default. */
    private val taskOrders: TaskOrderPreferences? = null,
    /**
     * The account's week start, read from the stored preferences: a widget can be drawn by a process
     * that has only just started, before the day clock has caught up with the setting.
     */
    private val weekStart: suspend () -> WeekStart = { WeekStart.DEFAULT },
    /** Work and Personal (contract 22.4): widgets and the app icon count follow the mode; none in tests. */
    private val workMode: WorkModeSource? = null,
    /** Standalone lists (contract 25.3): hidden from Anytime, All tasks, and default Custom List widgets; none in tests. */
    private val standaloneProjects: StandaloneProjectsSource? = null,
    /** "Hide dated tasks in Anytime" (contract 11.3); none in tests. */
    private val anytimePreferences: AnytimePreferences? = null,
    /** Project categories, for custom list widgets with `category_ids` (contract 3.2); none in tests. */
    private val categoryPreferences: ProjectCategoryPreferences? = null,
    /** Reads the widget's messages in the language shown; widgets draw in another process, so the text goes in the state. */
    private val text: suspend (UiText) -> String = { it.load() },
) {
    /** Signed in with a token the widget's data can belong to. */
    suspend fun isSignedIn(): Boolean =
        tokenStorage.getVikunjaUrl()?.isNotBlank() == true &&
            (tokenStorage.getJwt()?.isNotBlank() == true || tokenStorage.getApiToken()?.isNotBlank() == true)

    /** What a widget shows while nobody is signed in, instead of stale data. */
    suspend fun signedOut(): TaskWidgetState = TaskWidgetState(
        tasks = emptyList(),
        totalCount = 0,
        lastUpdated = time.now().toString(),
        error = text(SIGNED_OUT),
    )

    /** Reads what every widget needs once (projects, preferences) for the local [day]. */
    suspend fun prepare(day: ClockDay): Batch {
        val projects = projectDao.getAllSync()
        return Batch(
            day = day,
            projectNames = projects.associate { it.id to it.title },
            parentOf = projects.associate { it.id to it.parentProjectId },
            orders = taskOrders?.settings?.first() ?: TaskOrderSettings(),
            smartAdd = widgetPrefsStore.smartAdd.first(),
            contextNav = widgetPrefsStore.contextNav.first(),
            voiceButton = widgetPrefsStore.voiceButton.first(),
            inboxId = tokenStorage.getInboxProjectId() ?: 0L,
            work = workMode?.currentState() ?: WorkState.OFF,
            standaloneIds = standaloneProjects?.currentIds().orEmpty(),
            anytimeExcludeDated = anytimePreferences?.current() ?: false,
            scopeProjects = projects.map { StandaloneProject(it.id, it.parentProjectId.takeIf { p -> p > 0L }, it.isArchived) },
            projectCategories = categoryPreferences?.state?.first() ?: ProjectCategoryState.EMPTY,
        )
    }

    /** The number of tasks on the Today list of the local [day] (see [Batch.todayCount]). */
    suspend fun todayCount(day: ClockDay): Int = prepare(day).todayCount()

    inner class Batch internal constructor(
        val day: ClockDay,
        /** The projects that are not archived, by id. */
        val projectNames: Map<Long, String>,
        private val parentOf: Map<Long, Long>,
        private val orders: TaskOrderSettings,
        private val smartAdd: Boolean,
        private val contextNav: Boolean,
        private val voiceButton: Boolean,
        private val inboxId: Long,
        /** The mode in effect when the batch was read; [WorkState.OFF] in All. */
        private val work: WorkState = WorkState.OFF,
        /** Standalone project ids (contract 25.3). */
        private val standaloneIds: Set<Long> = emptySet(),
        /** "Hide dated tasks in Anytime" (contract 11.3). */
        private val anytimeExcludeDated: Boolean = false,
        /** Active projects with parent links, for `include_subprojects` and `category_ids` (contract 3.2). */
        private val scopeProjects: List<StandaloneProject> = emptyList(),
        /** Usable project categories and top-level assignments (contract 13). */
        private val projectCategories: ProjectCategoryState = ProjectCategoryState.EMPTY,
    ) {
        private val activeProjectIds: Set<Long> get() = projectNames.keys

        private val projectOrders = ProjectOrders(orders, parentOf, projectNames)

        /** The order [projectId] uses: its own, a parent's, or the global one. */
        fun orderOf(projectId: Long): TaskOrder = projectOrders.orderOf(projectId)

        /** [tasks] as the screen that gathers them lists them: by [sort], then as their projects (contract 12.7). */
        private fun gathered(tasks: List<Task>, sort: ListSort): List<Task> = GatheredOrder(sort, projectOrders).sorted(tasks)

        suspend fun build(config: WidgetConfig): TaskWidgetState {
            val projectUnavailable = config.viewType == WidgetViewType.PROJECT &&
                config.viewId.toLongOrNull() !in activeProjectIds
            val effectiveGroupByProject = config.groupByProject && config.viewType.supportsProjectGrouping
            val rows = query(config).filter {
                it.projectId in activeProjectIds && inMode(it) && (!effectiveGroupByProject || !it.done)
            }
            val limit = if (config.viewType == WidgetViewType.ALL_TASKS) MAX_ALL_TASKS_WIDGET_TASKS else MAX_WIDGET_TASKS
            val preview = rows.take(limit)
            val visibleRows = if (effectiveGroupByProject) {
                val byProject = preview.groupBy { it.projectId }
                val order = config.taskOrder
                config.orderedProjectIds(projectNames).flatMap { projectId ->
                    val tasks = byProject[projectId].orEmpty()
                    if (order == null) tasks else sortProjectTasks(tasks, order)
                }
            } else {
                preview
            }
            val addToProjectId = if (config.viewType == WidgetViewType.CUSTOM_LIST) {
                customListStore.getById(config.viewId).first()?.filter?.addToProjectId?.takeIf { it in activeProjectIds } ?: 0L
            } else {
                0L
            }
            return TaskWidgetState(
                viewType = config.viewType,
                viewId = config.viewId,
                viewName = config.viewName,
                tasks = visibleRows.map { row ->
                    WidgetTaskItem(
                        id = row.id,
                        title = row.title,
                        projectName = projectNames[row.projectId] ?: "",
                        dueDate = row.dueDate,
                        priority = row.priority,
                        done = row.done,
                        projectId = row.projectId,
                    )
                },
                totalCount = rows.size,
                groupByProject = effectiveGroupByProject,
                lastUpdated = time.now().toString(),
                smartAdd = smartAdd,
                contextNav = contextNav,
                voiceButton = voiceButton,
                addToProjectId = addToProjectId,
                error = if (projectUnavailable) text(PROJECT_UNAVAILABLE) else null,
            )
        }

        /**
         * The number of tasks on this day's Today list, tasks of archived projects left out: the
         * Today widget's count, and the count on the app icon (`TodayBadge`).
         */
        suspend fun todayCount(): Int =
            query(WidgetConfig(WidgetViewType.TODAY)).count { it.projectId in activeProjectIds && inMode(it) }

        /** Whether the mode lists the row (contract 22.4); always in All. */
        private fun inMode(row: Task): Boolean =
            !work.filtering || work.passes(row)

        private suspend fun query(config: WidgetConfig): List<Task> {
            // The same boundary as the Today and Upcoming screens: the start of the local tomorrow.
            val startOfTomorrow = DueDates.startOfTomorrow(day.date, day.zone).toString()
            // Every row is read and sorted before the widget takes its first ones: what SQL would cut
            // off by date or change can be what the projects' orders put first.
            return when (config.viewType) {
                // The same list as the Today screen, the exact rule included (contract section 2).
                WidgetViewType.TODAY -> gathered(
                    taskDao.getTodayTasksSync(DueDates.startOfDay(day.date, day.zone).toString(), startOfTomorrow)
                        .filter { TimeBlocks.isOnToday(it.dueDate, it.startDate, it.endDate, day.date, day.zone) }
                        .map { it.toWidgetTask() },
                    ListSort.DUE_DATE,
                )
                WidgetViewType.INBOX -> inProjectOrder(
                    taskDao.getInboxTasksSync(inboxId, NO_LIMIT, includeDated = !behaviorPrefsStore.getPrefs().first().inboxExcludeDated),
                    inboxId,
                )
                WidgetViewType.UPCOMING -> gathered(
                    taskDao.getUpcomingTasksSync(startOfTomorrow, NO_LIMIT).map { it.toWidgetTask() },
                    ListSort.DUE_DATE,
                )
                WidgetViewType.ANYTIME -> gathered(
                    taskDao.getAnytimeTasksSync(inboxId, NO_LIMIT)
                        .filterNot { it.projectId in standaloneIds }
                        .let { rows -> if (anytimeExcludeDated) rows.filter { DateUtils.parseIsoDate(it.dueDate) == null } else rows }
                        .map { it.toWidgetTask() },
                    ListSort.NONE,
                )
                WidgetViewType.ALL_TASKS -> taskDao
                    .getAllOpenTasksSync()
                    .filterNot { it.projectId in standaloneIds }
                    .map { it.toWidgetTask() }
                WidgetViewType.PROJECT -> {
                    val projectId = config.viewId.toLongOrNull() ?: 0L
                    inProjectOrder(taskDao.getByProjectIdSync(projectId, NO_LIMIT), projectId)
                }
                WidgetViewType.CUSTOM_LIST -> {
                    val customList = customListStore.getById(config.viewId).first() ?: return emptyList()
                    // The same source and evaluator as the list screen: every task (done ones when
                    // the list includes them), not a capped sample, filtered and sorted the same.
                    // The collaboration conditions read the members and signals stored on the device.
                    val doneStates = if (customList.filter.readsDoneStates) {
                        taskDao.observeDoneStates().first().associate { it.id to it.done }
                    } else {
                        emptyMap()
                    }
                    val context = (if (customList.filter.hasCollaborationCondition || customList.filter.hasReminderCondition) collaborationContext() else CustomListContext.NONE)
                        .copy(
                            weekStart = weekStart(),
                            standaloneProjectIds = standaloneIds,
                            projects = scopeProjects,
                            projectCategories = projectCategories,
                            inboxProjectId = inboxId.takeIf { it > 0L },
                            taskDone = doneStates,
                        )
                    taskRepository.customListTasks(customList.filter, day.date, day.zone, activeProjectIds, context, time.now(), projectOrders)
                }
            }
        }
    }

    /**
     * Every open task of [projectId] in the order its screen shows them, as rows: the whole list is
     * read and sorted before the widget takes its first rows.
     */
    private fun Batch.inProjectOrder(tasks: List<TaskEntity>, projectId: Long): List<Task> =
        sortProjectTasks(tasks.map { it.toWidgetTask() }, orderOf(projectId))

    private fun labelIdsOf(labelsJson: String): List<Long> =
        if (labelsJson.length <= 2) {
            emptyList()
        } else {
            runCatching {
                Json.parseToJsonElement(labelsJson).jsonArray.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.longOrNull }
            }.getOrDefault(emptyList())
        }

    /** What sorting a project's tasks reads of a stored task. */
    private fun TaskEntity.toWidgetTask() = Task(
        id = id,
        title = title,
        done = done,
        dueDate = dueDate,
        priority = priority,
        projectId = projectId,
        position = position,
        created = created,
        labels = labelIdsOf(labelsJson).map { Label(id = it, title = "") },
    )

    companion object {
        const val MAX_WIDGET_TASKS = 20

        /** Upper bound for Android's All tasks widget to stay safely within RemoteViews Binder limits. */
        const val MAX_ALL_TASKS_WIDGET_TASKS = 100

        /** SQLite's LIMIT for no limit. */
        private const val NO_LIMIT = -1
        val SIGNED_OUT: UiText = UiText.Res(Res.string.widget_signed_out)
        val PROJECT_UNAVAILABLE: UiText = UiText.Res(Res.string.widget_project_unavailable)
    }
}
