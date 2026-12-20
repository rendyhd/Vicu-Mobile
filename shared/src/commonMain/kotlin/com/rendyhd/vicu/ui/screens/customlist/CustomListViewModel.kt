package com.rendyhd.vicu.ui.screens.customlist

import com.rendyhd.vicu.util.ProjectOrders
import com.rendyhd.vicu.util.ListSort
import com.rendyhd.vicu.util.GatheredOrder
import com.rendyhd.vicu.ui.screens.shared.GatheredLists
import com.rendyhd.vicu.location.LocationRepository
import com.rendyhd.vicu.data.repository.ProActions
import com.rendyhd.vicu.data.repository.ProjectCategoryPreferences
import com.rendyhd.vicu.data.repository.WorkModeSource
import com.rendyhd.vicu.data.repository.stateOrOff
import com.rendyhd.vicu.data.repository.StandaloneProjectsSource
import com.rendyhd.vicu.data.repository.idsOrEmpty
import com.rendyhd.vicu.data.repository.ProListState
import com.rendyhd.vicu.data.repository.ProWorldSource
import com.rendyhd.vicu.ui.screens.pro.toListView
import com.rendyhd.vicu.util.pro.AvailabilityView
import com.rendyhd.vicu.util.pro.ProListKeys
import com.rendyhd.vicu.util.Logger
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rendyhd.vicu.auth.AuthManager
import com.rendyhd.vicu.domain.model.CustomList
import com.rendyhd.vicu.domain.model.CustomListFilter
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.data.sync.ScreenRefresher
import com.rendyhd.vicu.data.sync.refreshErrorShown
import com.rendyhd.vicu.domain.repository.LabelRepository
import com.rendyhd.vicu.domain.repository.ProjectRepository
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.ui.navigation.NavigationTicker
import com.rendyhd.vicu.ui.screens.shared.CompletionHold
import com.rendyhd.vicu.ui.screens.shared.CompletionToast
import com.rendyhd.vicu.ui.screens.shared.NoCompletionToast
import com.rendyhd.vicu.domain.repository.CollaborationRepository
import com.rendyhd.vicu.domain.repository.CustomListRepository
import com.rendyhd.vicu.domain.repository.customListSource
import com.rendyhd.vicu.util.BlockedTasks
import com.rendyhd.vicu.util.CustomListContext
import com.rendyhd.vicu.util.CustomListFilterBuilder
import com.rendyhd.vicu.util.ProjectCategoryState
import com.rendyhd.vicu.util.StandaloneProject
import com.rendyhd.vicu.data.sync.SavedFilterImporter
import com.rendyhd.vicu.util.DayClock
import com.rendyhd.vicu.util.SystemTimeSource
import com.rendyhd.vicu.util.TimeSource
import com.rendyhd.vicu.util.NetworkResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.custom_list_delete_failed
import com.rendyhd.vicu.i18n.AppSentences

data class CustomListUiState(
    val customList: CustomList? = null,
    val tasks: List<Task> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isDeleted: Boolean = false,
    val error: UiText? = null,
    val completedTaskIds: Set<Long> = emptySet(),
    val inboxProjectId: Long = 0L,
    /** The first-open notice of a list imported from a saved filter (cross-app semantics 3.7). */
    val showImportNotice: Boolean = false,
    /** Available, Remaining or All while Pro's availability layer is on (contract 21.2); null otherwise. */
    val proView: AvailabilityView? = null,
    /** Open tasks the view leaves out. */
    val proHidden: Int = 0,
    /** How the list is sorted, and so which rows trade places (contract 12.7). */
    val order: GatheredOrder = GatheredOrder(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class CustomListViewModel(
    savedStateHandle: SavedStateHandle,
    private val taskRepository: TaskRepository,
    private val projectRepository: ProjectRepository,
    private val labelRepository: LabelRepository,
    private val customListRepository: CustomListRepository,
    private val authManager: AuthManager,
    private val dayClock: DayClock,
    private val refresher: ScreenRefresher,
    /** Who you are, the shared projects and the comment signals, for the conditions of section 3.3. */
    private val collaboration: CollaborationRepository? = null,
    navigationTicker: NavigationTicker = NavigationTicker(),
    completionToast: CompletionToast = NoCompletionToast,
    /** The moment a rule's `now` means (section 3.5). */
    private val time: TimeSource = SystemTimeSource,
    /** Whether this device has closed an imported list's notice. */
    private val savedFilters: SavedFilterImporter? = null,
    /** Pro's Available / Remaining / All (contract 21.2); none in tests. */
    private val proWorld: ProWorldSource? = null,
    private val proActions: ProActions? = null,
    /** Work and Personal (contract 22); none in tests. */
    private val workMode: WorkModeSource? = null,
    /** The location reminders, for the reminder condition (semantics 3.2); none in tests. */
    private val locations: LocationRepository? = null,
    /** Standalone lists (contract 25.3); none in tests. */
    private val standaloneProjects: StandaloneProjectsSource? = null,
    /** Project categories, for `category_ids` (contract 3.2, 13); none in tests. */
    private val categoryPreferences: ProjectCategoryPreferences? = null,
    gathered: GatheredLists = GatheredLists(taskRepository),
) : ViewModel() {

    private val listId: String = savedStateHandle["listId"]!!

    private val _uiState = MutableStateFlow(CustomListUiState())
    val uiState: StateFlow<CustomListUiState> = _uiState.asStateFlow()

    /** Rows completed on this screen, kept in place for a moment (see [CompletionHold]). */
    val completions = CompletionHold(viewModelScope, navigationTicker = navigationTicker, toast = completionToast)

    /** Dragging a task among those of its project the list's sort leaves together; kept as the project's order. */
    val rows = gathered.rows(
        scope = viewModelScope,
        state = _uiState,
        orderOf = { it.order },
        edit = { change -> change(tasks)?.let { copy(tasks = it) } },
        onError = { failure -> _uiState.update { it.copy(error = failure.shown) } },
    )

    val projects: StateFlow<List<Project>> = projectRepository.getAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val labels: StateFlow<List<Label>> = labelRepository.getAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val collabContext = combine(
        collaboration
            ?.let { repo -> combine(repo.state, repo.signals) { state, signals -> CustomListContext.of(state, signals) } }
            ?: flowOf(CustomListContext.NONE),
        locations?.reminders?.map { reminders -> reminders.mapTo(HashSet()) { it.taskId } } ?: flowOf(emptySet()),
        standaloneProjects.idsOrEmpty(),
        categoryPreferences?.state ?: flowOf(ProjectCategoryState.EMPTY),
        authManager.inboxProjectId,
    ) { context, located, standalone, categories, inboxId ->
        context.copy(
            locatedTaskIds = located,
            standaloneProjectIds = standalone,
            projectCategories = categories,
            inboxProjectId = inboxId?.takeIf { it > 0L },
        )
    }

    private val readHere = ReadKeeper()

    init {
        viewModelScope.launch {
            completions.heldIds.collect { ids -> _uiState.update { it.copy(completedTaskIds = ids) } }
        }
        // Render from Room with client-side filter + sort. flatMapLatest cancels the previous
        // collector when the list config changes (the old code leaked one collector per edit).
        viewModelScope.launch {
            customListRepository.lists.map { lists -> lists.find { it.id == listId } }
                .flatMapLatest { customList ->
                    if (customList == null) {
                        flowOf(CustomListShown(null, emptyList(), GatheredOrder(), null, 0))
                    } else {
                        // Flat: the list's conditions apply to every task, and nested subtasks are
                        // hidden afterwards among the matches (a matching subtask shows even when
                        // its parent does not match). The widget reads the same source and runs the
                        // same evaluator, so it always shows what this screen shows.
                        val source = taskRepository.customListSource(customList.filter)
                        // The windows follow the local day, so the list is re-evaluated at midnight and
                        // when the time zone changes.
                        combine(
                            combine(
                                source,
                                combine(projectRepository.getAll(), rows.settings) { projects, orders -> projects to orders },
                                completions.state,
                                dayClock.day,
                                // The blocked condition and Blockers first read what the phone's copies say is done (3.10).
                                if (customList.filter.readsDoneStates) {
                                    combine(collabContext, taskRepository.taskDoneStates()) { context, done -> context.copy(taskDone = done) }
                                } else {
                                    collabContext
                                },
                            ) { tasks, (projects, orders), _, day, context ->
                                val activeIds = projects.mapTo(mutableSetOf()) { it.id }
                                val scopeProjects = projects.map { StandaloneProject(it.id, it.parentProjectId.takeIf { p -> p > 0L }, it.isArchived) }
                                val listContext = readHere.contextFor(context, customList.filter.comments)
                                    .copy(weekStart = day.weekStart, projects = scopeProjects)
                                val projectOrders = ProjectOrders.of(orders, projects)
                                val sorted = CustomListFilterBuilder.arrangedTasks(
                                    tasks, customList.filter.copy(blockersFirst = false), day.date, day.zone, activeIds, listContext, now = time.now(), orders = projectOrders,
                                ).tasks
                                val doneById = if (customList.filter.blockersFirst) {
                                    buildMap {
                                        for (t in tasks) put(t.id, t.done)
                                        putAll(listContext.taskDone)
                                    }
                                } else {
                                    emptyMap()
                                }
                                Triple(sorted, projectOrders, doneById)
                            },
                            proWorld?.listState(ProListKeys.customList(listId)) ?: flowOf(ProListState.OFF),
                            workMode.stateOrOff(),
                        ) { (matching, projectOrders, doneById), pro, work ->
                            // The mode applies after the list's own conditions, before Pro's view and the count (contract 22.4).
                            val visible = work.filter(matching)
                            // With Pro off the filter keeps every task (contract 21.1, O1).
                            val viewed = pro.filter(visible)
                            // Blockers first runs on the rows actually shown (3.6), so hidden tasks never move a blocker or lock dragging.
                            val arranged = if (customList.filter.blockersFirst) {
                                BlockedTasks.blockersFirst(viewed.tasks) { doneById[it] }
                            } else {
                                com.rendyhd.vicu.util.BlockersFirst(viewed.tasks, emptySet())
                            }
                            val order = GatheredOrder(ListSort.of(customList.filter), projectOrders, arranged.moved)
                            CustomListShown(customList, completions.merge(arranged.tasks), order, pro.view, viewed.hidden)
                        }
                    }
                }
                .collect { shown ->
                    rows.shows(shown.tasks, shown.order)
                    _uiState.update {
                        it.copy(
                            customList = shown.customList,
                            tasks = shown.tasks,
                            isLoading = false,
                            proView = shown.view,
                            proHidden = shown.hidden,
                            order = shown.order,
                        )
                    }
                }
        }
        // Background network refresh, once per distinct filter config and local day (Room paints
        // first). The server filter is built from the local day's boundaries.
        viewModelScope.launch {
            combine(
                customListRepository.lists.map { lists -> lists.find { it.id == listId }?.filter },
                dayClock.day,
            ) { filter, day -> filter to day }
                .distinctUntilChanged()
                .collect { (filter, day) ->
                    if (filter != null) {
                        val params = CustomListFilterBuilder.buildQueryParams(filter, day.date, day.zone, day.weekStart)
                        val result = taskRepository.refreshAll(params)
                        refreshDoneSignals(filter, params)
                        _uiState.update { it.copy(error = result.refreshErrorShown(manual = false) ?: it.error) }
                    }
                }
        }
        viewModelScope.launch {
            authManager.inboxProjectId.collect { inboxId ->
                _uiState.update { it.copy(inboxProjectId = inboxId ?: 0L) }
            }
        }
        savedFilters?.let { importer ->
            viewModelScope.launch {
                combine(customListRepository.lists.map { lists -> lists.find { it.id == listId } }, importer.noticeClosed) { list, closed ->
                    (list?.savedFilterId != null || list?.projectView != null) && listId !in closed
                }.distinctUntilChanged().collect { show -> _uiState.update { it.copy(showImportNotice = show) } }
            }
        }
    }

    /** Got it on the imported list's notice: it does not come back on this device. */
    fun closeImportNotice() {
        _uiState.update { it.copy(showImportNotice = false) }
        viewModelScope.launch { savedFilters?.closeNotice(listId) }
    }

    fun refresh(showSpinner: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = showSpinner, error = null) }
            // A foreground refresh also pulls custom-list edits made by another client.
            customListRepository.sync()
            val customList = _uiState.value.customList
            // The list's own tasks come from a filtered fetch; projects and labels refresh as usual.
            val listTasks: (suspend () -> NetworkResult<Unit>)? = customList?.let { list ->
                {
                    val day = dayClock.day.value
                    val params = CustomListFilterBuilder.buildQueryParams(list.filter, day.date, day.zone, day.weekStart)
                    taskRepository.refreshAll(params).also { refreshDoneSignals(list.filter, params) }
                }
            }
            val result = refresher.refresh(manual = showSpinner, tasks = listTasks)
            _uiState.update { it.copy(isRefreshing = false, error = result.refreshErrorShown(showSpinner) ?: it.error) }
            if (showSpinner) rows.readAgain()
        }
    }

    /**
     * The comment signals of done tasks, which the regular signal refresh (open tasks only) does
     * not read, for a list that shows done tasks and looks at comments.
     */
    private suspend fun refreshDoneSignals(filter: CustomListFilter, params: Map<String, String>) {
        if (filter.includeDone && filter.needsCommentSignals) collaboration?.refreshSignalsFor(params["filter"].orEmpty())
    }

    fun toggleDone(task: Task) {
        viewModelScope.launch {
            // The stored task changes at once; the hold keeps the row on screen, struck through.
            if (!task.done) completions.hold(task)
            when (val result = taskRepository.toggleDone(task)) {
                is NetworkResult.Error -> {
                    // Hard failure: put the row back to normal along with surfacing the error,
                    // otherwise it stays struck through.
                    completions.release(task.id)
                    _uiState.update { it.copy(error = result.shown) }
                }
                else -> {}
            }
        }
    }

    fun undoComplete(task: Task) {
        viewModelScope.launch {
            // Draw the row as open at once but keep it in place until the task is stored as
            // open again. setDone is idempotent: it reopens the task whatever state it is in now.
            completions.undoing(task.id)
            val result = taskRepository.setDone(task.id, false)
            completions.release(task.id)
            if (result is NetworkResult.Error) _uiState.update { it.copy(error = result.shown) }
        }
    }

    fun saveCustomList(customList: CustomList) {
        viewModelScope.launch {
            customListRepository.upsert(customList)
        }
    }

    fun deleteCustomList() {
        viewModelScope.launch {
            try {
                customListRepository.delete(listId)
                _uiState.update { it.copy(isDeleted = true) }
            } catch (e: Exception) {
                Logger.e("CustomListViewModel", "deleteCustomList() failed: ${e.message}", e)
                _uiState.update { it.copy(error = e.message?.let(AppSentences::shown) ?: UiText.Res(Res.string.custom_list_delete_failed)) }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    /** What the list shows while Pro's availability layer is on; per device and list. */
    fun setProView(view: AvailabilityView) {
        proActions?.setListView(ProListKeys.customList(listId), view.toListView())
    }
}

private class CustomListShown(
    val customList: CustomList?,
    val tasks: List<Task>,
    val order: GatheredOrder,
    val view: AvailabilityView?,
    val hidden: Int,
)
