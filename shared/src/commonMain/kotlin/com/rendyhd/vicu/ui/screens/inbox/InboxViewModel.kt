package com.rendyhd.vicu.ui.screens.inbox

import com.rendyhd.vicu.data.repository.WorkModeSource
import com.rendyhd.vicu.data.repository.inWorkMode
import com.rendyhd.vicu.util.Logger
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rendyhd.vicu.auth.AuthManager
import com.rendyhd.vicu.data.repository.TaskOrderPreferences
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskOrder
import com.rendyhd.vicu.domain.repository.LabelRepository
import com.rendyhd.vicu.domain.repository.ProjectRepository
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.ui.navigation.NavigationTicker
import com.rendyhd.vicu.ui.screens.shared.CompletedRowState
import com.rendyhd.vicu.ui.screens.shared.CompletionHold
import com.rendyhd.vicu.ui.screens.shared.ProjectCompletedRows
import com.rendyhd.vicu.ui.screens.shared.CompletionToast
import com.rendyhd.vicu.ui.screens.shared.NoCompletionToast
import com.rendyhd.vicu.data.sync.ScreenRefresher
import com.rendyhd.vicu.data.sync.refreshErrorShown
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.moveTaskInList
import com.rendyhd.vicu.util.neighbourForMove
import com.rendyhd.vicu.util.planDrop
import com.rendyhd.vicu.util.sortProjectTasks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.inbox_archived
import com.rendyhd.vicu.resources.inbox_none_selected

data class InboxUiState(
    val tasks: List<Task> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    /**
     * A failure to tell the user about once (a snackbar): a refresh, a completion or a reorder the
     * server refused. The Inbox is still usable, so it never takes the add button away.
     */
    val error: UiText? = null,
    /**
     * A standing reason there is no usable Inbox (none chosen, or the chosen one archived). It
     * stays until the Inbox is usable again; it replaces the list and hides the add button.
     */
    val notice: UiText? = null,
    val completedTaskIds: Set<Long> = emptySet(),
    val inboxProjectId: Long? = null,
    /** The order [tasks] are in: the Inbox project's own, its parent's, or the global one. */
    val taskOrder: TaskOrder = TaskOrder.DEFAULT,
    /** The Inbox project's own order ("Sort tasks"); null when it follows [inheritedTaskOrder]. */
    val ownTaskOrder: TaskOrder? = null,
    val inheritedTaskOrder: TaskOrder = TaskOrder.DEFAULT,
)

class InboxViewModel(
    private val taskRepository: TaskRepository,
    private val projectRepository: ProjectRepository,
    private val labelRepository: LabelRepository,
    private val authManager: AuthManager,
    private val refresher: ScreenRefresher,
    private val taskOrderPreferences: TaskOrderPreferences,
    navigationTicker: NavigationTicker = NavigationTicker(),
    completionToast: CompletionToast = NoCompletionToast,
    /** Work and Personal (contract 22); none in tests. */
    private val workMode: WorkModeSource? = null,
    /** The Completed row at the end of the list (contract 12.6); none in tests, where it is not shown. */
    completedRows: ProjectCompletedRows? = null,
) : ViewModel() {

    companion object {
        private const val TAG = "InboxViewModel"
        private val ARCHIVED_MESSAGE = UiText.Res(Res.string.inbox_archived)
        private val NO_INBOX_MESSAGE = UiText.Res(Res.string.inbox_none_selected)
    }

    private val _uiState = MutableStateFlow(InboxUiState())
    val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()
    /** Rows completed on this screen, kept in place for a moment (see [CompletionHold]). */
    val completions = CompletionHold(viewModelScope, navigationTicker = navigationTicker, toast = completionToast)

    /** The Inbox project's own done tasks behind the Completed row (contract 12.6); follows the Inbox chosen. */
    private val completedRow = completedRows?.create(viewModelScope, authManager.inboxProjectId, completions.heldIds)

    /** What the Completed row draws; hidden while "Show completed tasks" is off. */
    val completed: StateFlow<CompletedRowState> = completedRow?.state ?: MutableStateFlow(CompletedRowState.HIDDEN)

    fun toggleCompleted() {
        completedRow?.toggle()
    }

    fun showMoreCompleted() {
        completedRow?.showMore()
    }

    init {
        viewModelScope.launch {
            completions.heldIds.collect { ids -> _uiState.update { it.copy(completedTaskIds = ids) } }
        }
        Logger.d(TAG, "init: InboxViewModel created")
        viewModelScope.launch {
            // The Inbox project can change while this screen is open (picked in Settings, or set
            // by the setup that follows a sign-in), so it is observed, not read once.
            authManager.inboxProjectId.collectLatest { inboxId ->
                Logger.d(TAG, "inboxProjectId=$inboxId")
                _uiState.update { it.copy(inboxProjectId = inboxId) }
                if (inboxId == null) {
                    // Signed in but not set up (the app was closed between sign-in and choosing the
                    // Inbox): say so, and carry on when the choice is made.
                    _uiState.update { it.copy(tasks = emptyList(), isLoading = false, notice = NO_INBOX_MESSAGE) }
                    return@collectLatest
                }
                combine(
                    taskRepository.getInboxTasks(inboxId).inWorkMode(workMode),
                    projectRepository.getAll(),
                    taskOrderPreferences.settings,
                    completions.state,
                ) { tasks, activeProjects, taskOrders, _ ->
                    // The Inbox project's order; by default dated tasks first (by date), then the
                    // rest in the order of the list view: the same order the desktop app shows.
                    // Held rows go back where they were.
                    val parentOf = activeProjects.associate { it.id to it.parentProjectId }
                    val order = taskOrders.orderFor(inboxId, parentOf)
                    InboxContent(
                        tasks = completions.merge(sortProjectTasks(tasks, order)),
                        inboxIsActive = activeProjects.any { it.id == inboxId },
                        order = order,
                        ownOrder = taskOrders.projectOverrides[inboxId],
                        inheritedOrder = taskOrders.inheritedOrderFor(inboxId, parentOf),
                    )
                }.collect { content ->
                    val tasks = content.tasks
                    val inboxIsActive = content.inboxIsActive
                    Logger.d(TAG, "Flow emission: ${tasks.size} tasks for inboxId=$inboxId, active=$inboxIsActive")
                    askForUnknownPositions(inboxId, tasks)
                    // The order and the rows it sorted change together, in one update.
                    _uiState.update {
                        it.copy(
                            taskOrder = content.order,
                            ownTaskOrder = content.ownOrder,
                            inheritedTaskOrder = content.inheritedOrder,
                            tasks = if (inboxIsActive) tasks else emptyList(),
                            isLoading = false,
                            // The notice follows the Inbox; a refresh error that is waiting to be
                            // shown is a separate message and stays.
                            notice = if (inboxIsActive) null else ARCHIVED_MESSAGE,
                        )
                    }
                }
            }
        }
        if (refresher.isStale()) refresh()
    }

    /** One emission of the Inbox: its rows and the order that sorted them. */
    private class InboxContent(
        val tasks: List<Task>,
        val inboxIsActive: Boolean,
        val order: TaskOrder,
        val ownOrder: TaskOrder?,
        val inheritedOrder: TaskOrder,
    )

    /** Tasks whose position the server has been asked for (or is being asked for). */
    private val askedForPosition = HashSet<Long>()

    /**
     * The task lists do not carry positions (the server states them only for a list view), so a
     * task the cache knows no position for (0) means the order is not known yet: a first look at
     * the Inbox, or a task another device added. The Inbox's list view is read once for each such
     * task; a pull to refresh reads it again whatever is known.
     */
    private fun askForUnknownPositions(inboxId: Long, tasks: List<Task>) {
        val unknown = tasks.filter { it.position == 0.0 && it.id > 0L && askedForPosition.add(it.id) }
        if (unknown.isEmpty()) return
        viewModelScope.launch { taskRepository.refreshListPositions(inboxId) }
    }

    /** What Retry does: the operation that failed last, or a refresh when none is waiting. */
    private var retryAction: (() -> Unit)? = null

    fun refresh(showSpinner: Boolean = false) {
        retryAction = null
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = showSpinner, error = null) }
            val result = refresher.refresh(manual = showSpinner)
            // A failed refresh is shown (an offline one only when the user asked for it) and
            // leaves the app stale, so the next screen tries again.
            _uiState.update { it.copy(isRefreshing = false, error = result.refreshErrorShown(showSpinner) ?: it.error) }
            if (showSpinner) {
                completedRow?.refresh()
                // Another device may have reordered the Inbox.
                _uiState.value.inboxProjectId?.let { taskRepository.refreshListPositions(it) }
            }
        }
    }

    /**
     * Live reorder while dragging: move [fromId] into the slot of [toId], where the order lets the
     * two trade places (by default: the same due date, or none). Returns true when a move was
     * applied; the explicit compare-and-set ties the answer to the attempt that landed.
     */
    fun onTaskMoved(fromId: Long, toId: Long): Boolean {
        while (true) {
            val current = _uiState.value
            val reordered = moveTaskInList(current.tasks, fromId, toId, current.taskOrder) ?: return false
            if (_uiState.compareAndSet(current, current.copy(tasks = reordered))) return true
        }
    }

    /**
     * The screen reader's "Move up" / "Move down": the task takes the slot of the one [offset]
     * places away and is stored as the drop of a drag to that slot is. Returns false when there is
     * no such slot (an end of the list, a task with another due date).
     */
    fun moveTaskBy(taskId: Long, offset: Int): Boolean {
        val state = _uiState.value
        val toId = neighbourForMove(state.tasks, taskId, offset, state.taskOrder) ?: return false
        if (!onTaskMoved(taskId, toId)) return false
        onTaskDropped(taskId)
        return true
    }

    /**
     * The drag was released: store and send the dropped task's new position (and, when its
     * neighbours left no room, the others'). When the server refuses, say so and read its order
     * back, which puts the list as the server has it.
     */
    fun onTaskDropped(taskId: Long) {
        val state = _uiState.value
        val inboxId = state.inboxProjectId ?: return
        val plan = planDrop(state.tasks, taskId, state.taskOrder) ?: return
        viewModelScope.launch {
            val result = taskRepository.applyPositions(inboxId, plan.updates)
            if (result is NetworkResult.Error) {
                // A drag cannot be replayed: the list is read back as the server has it instead.
                retryAction = null
                _uiState.update { it.copy(error = result.shown) }
                taskRepository.refreshListPositions(inboxId)
            }
        }
    }

    /** "Sort tasks": gives the Inbox project its own order, or with null makes it follow the default again. */
    fun setTaskOrder(order: TaskOrder?) {
        val inboxId = _uiState.value.inboxProjectId ?: return
        viewModelScope.launch { taskOrderPreferences.setProjectOrder(inboxId, order) }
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
                    retryAction = { toggleDone(task) }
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
            if (result is NetworkResult.Error) {
                retryAction = { undoComplete(task) }
                _uiState.update { it.copy(error = result.shown) }
            }
        }
    }

    /** The Retry of the failure message: repeats the failed completion, or refreshes. */
    fun retry() {
        val action = retryAction
        retryAction = null
        _uiState.update { it.copy(error = null) }
        if (action != null) action() else refresh(showSpinner = true)
    }

    fun clearError() {
        retryAction = null
        _uiState.update { it.copy(error = null) }
    }
}
