package com.rendyhd.vicu.ui.screens.logbook

import com.rendyhd.vicu.data.repository.TaskRepositoryImpl
import com.rendyhd.vicu.data.repository.WorkModeSource
import com.rendyhd.vicu.data.repository.inWorkMode
import com.rendyhd.vicu.data.repository.StandaloneProjectsSource
import com.rendyhd.vicu.data.repository.withoutStandalone
import com.rendyhd.vicu.data.repository.parentTaskOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.repository.LabelRepository
import com.rendyhd.vicu.domain.repository.ProjectRepository
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.data.sync.ScreenRefresher
import com.rendyhd.vicu.data.sync.refreshErrorShown
import com.rendyhd.vicu.ui.navigation.NavigationTicker
import com.rendyhd.vicu.ui.screens.shared.CompletionHold
import com.rendyhd.vicu.util.Logger
import com.rendyhd.vicu.util.NetworkResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.rendyhd.vicu.i18n.UiText

data class LogbookUiState(
    val tasks: List<Task> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: UiText? = null,
    val uncompletedTaskIds: Set<Long> = emptySet(),
    /** Whether older completed tasks exist (on the server or already cached locally). */
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    /** Pages of completed tasks fetched from the server so far. */
    val pagesLoaded: Int = 0,
    /** Local cache window in pages (each [TaskRepositoryImpl.LOGBOOK_PAGE_SIZE] rows). */
    val localPages: Int = 1,
)

@OptIn(ExperimentalCoroutinesApi::class)
class LogbookViewModel(
    private val taskRepository: TaskRepository,
    private val projectRepository: ProjectRepository,
    private val labelRepository: LabelRepository,
    private val refresher: ScreenRefresher,
    navigationTicker: NavigationTicker = NavigationTicker(),
    /** Work and Personal (contract 22); none in tests. */
    private val workMode: WorkModeSource? = null,
    /** Standalone lists (contract 25.3); none in tests. */
    private val standaloneProjects: StandaloneProjectsSource? = null,
) : ViewModel() {

    private companion object {
        const val TAG = "LogbookViewModel"
    }

    private val _uiState = MutableStateFlow(LogbookUiState())
    val uiState: StateFlow<LogbookUiState> = _uiState.asStateFlow()

    /** Number of cached rows the Room query is allowed to read; grows a page at a time. */
    private val localPageLimit = MutableStateFlow(TaskRepositoryImpl.LOGBOOK_PAGE_SIZE)
    private var serverHasMore = false
    private var hasMoreCached = false

    /**
     * Rows reopened on this screen. Reopening changes the stored task at once, which takes it
     * out of the Logbook; the hold keeps it in place, drawn as open, so it can be completed again.
     */
    val completions = CompletionHold(viewModelScope, navigationTicker = navigationTicker)

    init {
        viewModelScope.launch {
            completions.heldIds.collect { ids -> _uiState.update { it.copy(uncompletedTaskIds = ids) } }
        }
        viewModelScope.launch {
            combine(
                localPageLimit.flatMapLatest { limit ->
                    val moreCached = MutableStateFlow(false)
                    taskRepository.getLogbookTasks(limit = limit + 1)
                        .map { raw ->
                            val hasMore = raw.size > limit
                            moreCached.value = hasMore
                            if (hasMore) raw.take(limit) else raw
                        }
                        .withoutStandalone(standaloneProjects, ::parentTaskOf)
                        .inWorkMode(workMode)
                        .map { filtered -> filtered to moreCached.value }
                },
                projectRepository.getAll(),
                completions.state,
            ) { (tasks, moreCached), projects, _ ->
                val activeIds = projects.mapTo(mutableSetOf()) { it.id }
                completions.merge(tasks.filter { it.projectId in activeIds }) to moreCached
            }.catch { e ->
                Logger.e(TAG, "Failed to observe logbook tasks: ${e.message}", e)
                _uiState.update { it.copy(isLoading = false) }
            }.collect { (visibleTasks, moreCached) ->
                hasMoreCached = moreCached
                _uiState.update {
                    it.copy(
                        tasks = visibleTasks,
                        isLoading = false,
                        hasMore = serverHasMore || hasMoreCached,
                    )
                }
            }
        }
        // Completed history is not part of the normal sync: the first page is fetched whenever
        // the screen opens (and on pull-to-refresh). The rest of a refresh runs when stale.
        if (refresher.isStale()) {
            refresh()
        } else {
            viewModelScope.launch {
                val result = loadFirstPage()
                _uiState.update { it.copy(error = result.refreshErrorShown(manual = false) ?: it.error) }
            }
        }
    }

    private suspend fun loadFirstPage(): NetworkResult<*> {
        val result = taskRepository.loadLogbookPage(1)
        if (result is NetworkResult.Success) {
            serverHasMore = result.data.hasMore
            localPageLimit.value = TaskRepositoryImpl.LOGBOOK_PAGE_SIZE
            _uiState.update {
                it.copy(
                    hasMore = serverHasMore || hasMoreCached,
                    pagesLoaded = 1,
                    localPages = 1,
                )
            }
        }
        return result
    }

    /** Fetches the next page of older completed tasks; the screen calls it when the list ends. */
    fun loadMore() {
        val current = _uiState.value
        if (!current.hasMore || current.isLoadingMore) return
        if (!serverHasMore || current.pagesLoaded == 0) {
            if (hasMoreCached) {
                val nextLocal = current.localPages + 1
                localPageLimit.value = nextLocal * TaskRepositoryImpl.LOGBOOK_PAGE_SIZE
                _uiState.update { it.copy(localPages = nextLocal) }
            }
            return
        }
        _uiState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            val next = current.pagesLoaded + 1
            when (val result = taskRepository.loadLogbookPage(next)) {
                is NetworkResult.Success -> {
                    serverHasMore = result.data.hasMore
                    val nextLocal = maxOf(current.localPages, next)
                    localPageLimit.value = nextLocal * TaskRepositoryImpl.LOGBOOK_PAGE_SIZE
                    _uiState.update {
                        it.copy(
                            isLoadingMore = false,
                            hasMore = serverHasMore || hasMoreCached,
                            pagesLoaded = next,
                            localPages = nextLocal,
                        )
                    }
                }
                is NetworkResult.Error -> {
                    if (result.offline && hasMoreCached) {
                        val nextLocal = current.localPages + 1
                        localPageLimit.value = nextLocal * TaskRepositoryImpl.LOGBOOK_PAGE_SIZE
                        _uiState.update {
                            it.copy(isLoadingMore = false, localPages = nextLocal, error = result.shown)
                        }
                    } else {
                        // The user scrolled to the end and asked for this, so say why it did not work.
                        _uiState.update { it.copy(isLoadingMore = false, error = result.shown) }
                    }
                }
                else -> _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun toggleDone(task: Task) {
        viewModelScope.launch {
            // Reopening takes the row out of the Logbook at once; the hold keeps it in place.
            if (task.done) completions.hold(task)
            when (val result = taskRepository.toggleDone(task)) {
                is NetworkResult.Error -> {
                    // Hard failure: put the row back to normal along with surfacing the error.
                    completions.release(task.id)
                    _uiState.update { it.copy(error = result.shown) }
                }
                else -> {}
            }
        }
    }

    /** Undo of a reopen: complete the task again (not another toggle, which would reopen it twice). */
    fun undoUncomplete(task: Task) {
        viewModelScope.launch {
            completions.undoing(task.id)
            val result = taskRepository.setDone(task.id, true)
            completions.release(task.id)
            if (result is NetworkResult.Error) _uiState.update { it.copy(error = result.shown) }
        }
    }

    fun refresh(showSpinner: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = showSpinner, error = null) }
            val result = refresher.refresh(manual = showSpinner)
            // The first page of completed history comes with every refresh, unless the server
            // could not be reached at all (a second attempt would only fail the same way).
            val completed = if (result is NetworkResult.Error && result.offline) null else loadFirstPage()
            val failure = if (result is NetworkResult.Error) result else completed
            _uiState.update {
                it.copy(
                    isRefreshing = false,
                    error = failure?.refreshErrorShown(showSpinner) ?: it.error,
                )
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}
