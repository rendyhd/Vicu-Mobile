package com.rendyhd.vicu.ui.screens.tag

import com.rendyhd.vicu.util.ProjectOrders
import com.rendyhd.vicu.util.GatheredOrder
import com.rendyhd.vicu.ui.screens.shared.editRows
import com.rendyhd.vicu.ui.screens.shared.GatheredLists
import com.rendyhd.vicu.data.repository.WorkModeSource
import com.rendyhd.vicu.data.repository.stateOrOff
import com.rendyhd.vicu.ui.components.WorkHidden
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rendyhd.vicu.data.repository.ProActions
import com.rendyhd.vicu.data.repository.ProListState
import com.rendyhd.vicu.data.repository.ProWorldSource
import com.rendyhd.vicu.ui.screens.pro.toListView
import com.rendyhd.vicu.util.pro.AvailabilityView
import com.rendyhd.vicu.util.pro.ProListKeys
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.repository.LabelRepository
import com.rendyhd.vicu.domain.repository.ProjectRepository
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.ui.navigation.NavigationTicker
import com.rendyhd.vicu.ui.screens.shared.CompletionHold
import com.rendyhd.vicu.ui.screens.shared.CompletionToast
import com.rendyhd.vicu.ui.screens.shared.NoCompletionToast
import com.rendyhd.vicu.ui.screens.shared.TaskProjectGroup
import com.rendyhd.vicu.ui.screens.shared.buildTaskProjectGroups
import com.rendyhd.vicu.data.sync.ScreenRefresher
import com.rendyhd.vicu.data.sync.refreshErrorShown
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.withoutNestedSubtasks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.rendyhd.vicu.i18n.UiText

data class TagUiState(
    val label: Label? = null,
    val tasks: List<Task> = emptyList(),
    /** [tasks] grouped by project, the way the desktop Tag view shows them. */
    val groups: List<TaskProjectGroup> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: UiText? = null,
    val completedTaskIds: Set<Long> = emptySet(),
    /** Available, Remaining or All while Pro's availability layer is on (contract 21.2); null otherwise. */
    val proView: AvailabilityView? = null,
    /** Open tasks the view leaves out. */
    val proHidden: Int = 0,
    /** Tasks the Work or Personal mode leaves out, with a way to show them until the screen is left (contract 22.4). */
    val workHidden: WorkHidden = WorkHidden.NONE,
    /** How each group is sorted, and so which rows trade places: as its project (contract 12.7). */
    val order: GatheredOrder = GatheredOrder(),
)

class TagViewModel(
    savedStateHandle: SavedStateHandle,
    private val taskRepository: TaskRepository,
    private val projectRepository: ProjectRepository,
    private val labelRepository: LabelRepository,
    private val refresher: ScreenRefresher,
    navigationTicker: NavigationTicker = NavigationTicker(),
    completionToast: CompletionToast = NoCompletionToast,
    /** Pro's Available / Remaining / All (contract 21.2); none in tests. */
    private val proWorld: ProWorldSource? = null,
    private val proActions: ProActions? = null,
    /** Work and Personal (contract 22); none in tests. */
    private val workMode: WorkModeSource? = null,
    gathered: GatheredLists = GatheredLists(taskRepository),
) : ViewModel() {

    private val labelId: Long = savedStateHandle["labelId"]!!

    private val _uiState = MutableStateFlow(TagUiState())
    val uiState: StateFlow<TagUiState> = _uiState.asStateFlow()

    /** Rows completed on this screen, kept in place for a moment (see [CompletionHold]). */
    val completions = CompletionHold(viewModelScope, navigationTicker = navigationTicker, toast = completionToast)

    /** Dragging a task as on its project's own screen; kept as the project's order. */
    val rows = gathered.rows(
        scope = viewModelScope,
        state = _uiState,
        orderOf = { it.order },
        edit = { change -> groups.editRows(change)?.let { copy(groups = it) } },
        onError = { failure -> _uiState.update { it.copy(error = failure.shown) } },
    )

    /** The tasks of the other mode are shown for now; lasts until this screen is left. */
    private val showWorkHidden = MutableStateFlow(false)

    fun setShowWorkHidden(show: Boolean) {
        showWorkHidden.value = show
    }

    init {
        viewModelScope.launch {
            completions.heldIds.collect { ids -> _uiState.update { it.copy(completedTaskIds = ids) } }
        }
        viewModelScope.launch {
            val label = labelRepository.getById(labelId)
            _uiState.update { it.copy(label = label) }
        }
        viewModelScope.launch {
            combine(
                taskRepository.getAllOpenTasksFlat(),
                combine(projectRepository.getAll(), rows.settings) { projects, orders -> projects to orders },
                completions.state,
                proWorld?.listState(ProListKeys.tag(labelId)) ?: flowOf(ProListState.OFF),
                combine(workMode.stateOrOff(), showWorkHidden) { work, showing -> work to showing },
            ) { tasks, (projects, orders), _, pro, (work, showing) ->
                val order = GatheredOrder(projects = ProjectOrders.of(orders, projects))
                val activeIds = projects.mapTo(mutableSetOf()) { it.id }
                // Filter first, then hide nested subtasks among the matches: a labeled subtask
                // shows even when its parent does not carry the label (X-16).
                val labelled = tasks
                    .filter { task -> task.projectId in activeIds && task.labels.any { it.id == labelId } }
                    .withoutNestedSubtasks(hideChildrenOfCompletedParents = false)
                // The mode applies after the label, before Pro's view and the count (contract 22.4).
                val split = work.split(labelled, showing)
                val filtered = split.tasks
                // With Pro off the filter keeps every task (contract 21.1, O1).
                val viewed = pro.filter(filtered)
                val shown = completions.merge(viewed.tasks)
                TagLists(shown, buildTaskProjectGroups(shown, projects, inboxId = null, order), order, pro.view, viewed.hidden, WorkHidden(split.hidden, work.otherMode, showing))
            }.collect { lists ->
                rows.shows(lists.groups.flatMap { it.tasks }, lists.order)
                _uiState.update {
                    it.copy(tasks = lists.shown, groups = lists.groups, order = lists.order, isLoading = false, proView = lists.view, proHidden = lists.hidden, workHidden = lists.workHidden)
                }
            }
        }
        if (refresher.isStale()) refresh()
    }

    fun refresh(showSpinner: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = showSpinner, error = null) }
            val result = refresher.refresh(manual = showSpinner)
            // Re-fetch the label in case it was updated
            val label = labelRepository.getById(labelId)
            _uiState.update {
                it.copy(
                    label = label,
                    isRefreshing = false,
                    error = result.refreshErrorShown(showSpinner) ?: it.error,
                )
            }
            if (showSpinner) rows.readAgain()
        }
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

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    /** What the list shows while Pro's availability layer is on; per device and list. */
    fun setProView(view: AvailabilityView) {
        proActions?.setListView(ProListKeys.tag(labelId), view.toListView())
    }
}

private class TagLists(
    val shown: List<Task>,
    val groups: List<TaskProjectGroup>,
    val order: GatheredOrder,
    val view: AvailabilityView?,
    val hidden: Int,
    val workHidden: WorkHidden = WorkHidden.NONE,
)
