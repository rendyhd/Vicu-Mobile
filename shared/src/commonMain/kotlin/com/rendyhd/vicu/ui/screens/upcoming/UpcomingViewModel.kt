package com.rendyhd.vicu.ui.screens.upcoming

import com.rendyhd.vicu.util.GatheredOrder
import com.rendyhd.vicu.ui.screens.shared.GatheredLists
import com.rendyhd.vicu.domain.model.TaskOrderSettings
import com.rendyhd.vicu.data.repository.WorkModeSource
import com.rendyhd.vicu.data.repository.inWorkMode
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.repository.LabelRepository
import com.rendyhd.vicu.domain.repository.ProjectRepository
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.ui.navigation.NavigationTicker
import com.rendyhd.vicu.ui.screens.shared.CompletionHold
import com.rendyhd.vicu.ui.screens.shared.CompletionToast
import com.rendyhd.vicu.ui.screens.shared.NoCompletionToast
import com.rendyhd.vicu.data.sync.ScreenRefresher
import com.rendyhd.vicu.data.sync.refreshErrorShown
import com.rendyhd.vicu.util.DayClock
import com.rendyhd.vicu.util.NetworkResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.rendyhd.vicu.i18n.UiText

data class UpcomingUiState(
    val days: List<UpcomingDay> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: UiText? = null,
    val completedTaskIds: Set<Long> = emptySet(),
    /** How each day is sorted, and so which rows trade places (contract 12.7). */
    val order: GatheredOrder = upcomingOrder(TaskOrderSettings(), emptyList()),
)

class UpcomingViewModel(
    private val taskRepository: TaskRepository,
    private val projectRepository: ProjectRepository,
    private val labelRepository: LabelRepository,
    private val refresher: ScreenRefresher,
    private val dayClock: DayClock,
    navigationTicker: NavigationTicker = NavigationTicker(),
    completionToast: CompletionToast = NoCompletionToast,
    /** Work and Personal (contract 22); none in tests. */
    private val workMode: WorkModeSource? = null,
    gathered: GatheredLists = GatheredLists(taskRepository),
) : ViewModel() {

    private val _uiState = MutableStateFlow(UpcomingUiState())
    val uiState: StateFlow<UpcomingUiState> = _uiState.asStateFlow()
    /** Rows completed on this screen, kept in place for a moment (see [CompletionHold]). */
    val completions = CompletionHold(viewModelScope, navigationTicker = navigationTicker, toast = completionToast)

    /** Dragging a task among those of its project with the same due date; kept as the project's order. */
    val rows = gathered.rows(
        scope = viewModelScope,
        state = _uiState,
        orderOf = { it.order },
        edit = { change -> days.editDays(change)?.let { copy(days = it) } },
        onError = { failure -> _uiState.update { it.copy(error = failure.shown) } },
    )

    init {
        viewModelScope.launch {
            completions.heldIds.collect { ids -> _uiState.update { it.copy(completedTaskIds = ids) } }
        }
        viewModelScope.launch {
            combine(
                taskRepository.getUpcomingTasks().inWorkMode(workMode),
                projectRepository.getAll(),
                completions.state,
                // The days follow the local day: tomorrow's heading moves up at midnight.
                dayClock.day,
                rows.settings,
            ) { tasks, projects, _, day, orders ->
                val order = upcomingOrder(orders, projects)
                buildUpcomingDays(completions.merge(tasks), projects, day.date, day.zone, order) to order
            }.collect { (days, order) ->
                rows.shows(days.flatMap { it.tasks }, order)
                _uiState.update { it.copy(days = days, order = order, isLoading = false) }
            }
        }
        if (refresher.isStale()) refresh()
    }

    fun refresh(showSpinner: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = showSpinner, error = null) }
            val result = refresher.refresh(manual = showSpinner)
            // A failed refresh is shown (an offline one only when the user asked for it) and
            // leaves the app stale, so the next screen tries again.
            _uiState.update { it.copy(isRefreshing = false, error = result.refreshErrorShown(showSpinner) ?: it.error) }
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
}
