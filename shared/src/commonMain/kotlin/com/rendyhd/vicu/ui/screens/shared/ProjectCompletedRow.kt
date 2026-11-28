package com.rendyhd.vicu.ui.screens.shared

import com.rendyhd.vicu.data.repository.ProjectShowDonePreferences
import com.rendyhd.vicu.data.repository.WorkModeSource
import com.rendyhd.vicu.data.repository.WorkState
import com.rendyhd.vicu.data.repository.stateOrOff
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.repository.ProjectProgressSource
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.util.DateUtils
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.WorkMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What a project's Completed row draws (docs/cross-app-semantics-v1.md, section 12.6). */
data class CompletedRowState(
    /** The setting is on and there is a project to show it for. */
    val shown: Boolean = false,
    val expanded: Boolean = false,
    /** How many done tasks the project has itself. */
    val count: Int = 0,
    /** The rows listed while [expanded]: newest completion first, as many as have been asked for. */
    val tasks: List<Task> = emptyList(),
    /** "Show more" is offered: the project has more done tasks than [tasks] lists. */
    val hasMore: Boolean = false,
) {
    companion object {
        val HIDDEN = CompletedRowState()
    }
}

/**
 * What the server said of the project's done tasks: [total] under the mode's clause, hidden tasks
 * taken off; [matchingAtLoad] the cached done tasks that clause covers when the answer came, so
 * [total] minus it is how many the phone has not seen yet.
 */
internal data class CompletedServerCount(
    val total: Int,
    val matchingAtLoad: Int,
    val hasMore: Boolean,
    val pagesLoaded: Int,
)

/** The rules of the Completed row, pure (contract 12.6). */
internal object CompletedRows {
    /** Rows listed per step: the first opening and each "Show more". */
    const val PAGE_SIZE = 20

    private fun doneAtSeconds(task: Task): Long =
        if (DateUtils.isNullDate(task.doneAt)) Long.MIN_VALUE else DateUtils.parseIsoDate(task.doneAt)?.epochSeconds ?: Long.MIN_VALUE

    /** Newest completion first, then the higher id; a task without a completion time last. */
    private val ORDER: Comparator<Task> = compareByDescending<Task> { doneAtSeconds(it) }.thenByDescending { it.id }

    /** The done tasks among [tasks], in the row's order. */
    fun ordered(tasks: List<Task>): List<Task> = tasks.filter { it.done }.sortedWith(ORDER)

    /**
     * The row for [done] (the cached done tasks the mode shows, ordered), [held] the ones still kept
     * in the open list after a completion here, [pages] steps of [PAGE_SIZE] asked for. The count is
     * what is cached plus what the server has that the phone has not seen; offline ([server] null)
     * it is what is cached.
     */
    fun state(
        done: List<Task>,
        held: Set<Long>,
        expanded: Boolean,
        pages: Int,
        server: CompletedServerCount?,
    ): CompletedRowState {
        val visible = if (held.isEmpty()) done else done.filter { it.id !in held }
        val unseen = server?.let { (it.total - it.matchingAtLoad).coerceAtLeast(0) } ?: 0
        val count = visible.size + unseen
        val listed = visible.take(pages.coerceAtLeast(1) * PAGE_SIZE)
        return CompletedRowState(
            shown = true,
            expanded = expanded,
            count = count,
            tasks = if (expanded) listed else emptyList(),
            hasMore = expanded && count > listed.size,
        )
    }

    /**
     * The cached done tasks the server's narrowed listing covers (contract 22.9): in Work the clause
     * is the mode's own rule, in All and Personal it covers every task of a project it lets through.
     */
    fun matching(done: List<Task>, work: WorkState): Int =
        if (work.mode == WorkMode.WORK) work.filter(done).size else done.size
}

/**
 * One screen's Completed row (contract 12.6): whether it is open, how many rows are asked for, and
 * the server's count. It lives as long as its view model, so being open is forgotten when the
 * screen is left. A failed page (offline) says nothing: the row counts what is cached.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProjectCompletedRow internal constructor(
    private val scope: CoroutineScope,
    private val tasks: TaskRepository,
    projectId: Flow<Long?>,
    enabled: Flow<Boolean>,
    work: Flow<WorkState>,
    held: Flow<Set<Long>>,
    private val hiddenDone: suspend (Long) -> Int,
) {
    private data class Target(val projectId: Long, val work: WorkState)

    private val expanded = MutableStateFlow(false)
    private val pages = MutableStateFlow(1)
    private val server = MutableStateFlow<CompletedServerCount?>(null)
    private val loading = Mutex()

    private val target: StateFlow<Target?> = combine(enabled, projectId, work) { on, id, mode ->
        if (on && id != null) Target(id, mode) else null
    }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    val state: StateFlow<CompletedRowState> = target.flatMapLatest { t ->
        if (t == null) {
            flowOf(CompletedRowState.HIDDEN)
        } else {
            combine(
                tasks.getProjectDoneTasks(t.projectId).map { CompletedRows.ordered(t.work.filter(it)) },
                held,
                expanded,
                pages,
                server,
            ) { done, heldIds, open, asked, count -> CompletedRows.state(done, heldIds, open, asked, count) }
        }
    }.stateIn(scope, SharingStarted.Eagerly, CompletedRowState.HIDDEN)

    init {
        // The count shows while the row is folded, so the first page is asked for at once.
        scope.launch {
            target.collectLatest { t ->
                pages.value = 1
                server.value = null
                // Hidden (the setting turned off): it comes back folded.
                if (t == null) expanded.value = false else loading.withLock { load(t, 1) }
            }
        }
    }

    fun toggle() {
        expanded.update { !it }
    }

    /** "Show more": the next [CompletedRows.PAGE_SIZE] rows, and the server's pages behind them. */
    fun showMore() {
        val t = target.value ?: return
        pages.update { it + 1 }
        scope.launch {
            loading.withLock {
                if (server.value == null) load(t, 1)
                while (true) {
                    val known = server.value ?: return@withLock
                    if (!known.hasMore || known.pagesLoaded >= pages.value || target.value != t) return@withLock
                    load(t, known.pagesLoaded + 1)
                    if (server.value?.pagesLoaded == known.pagesLoaded) return@withLock
                }
            }
        }
    }

    /** Pull to refresh: the count again from the server's first page. */
    fun refresh() {
        val t = target.value ?: return
        scope.launch { loading.withLock { load(t, 1) } }
    }

    private suspend fun load(t: Target, page: Int) {
        val result = tasks.loadProjectDonePage(t.projectId, page, CompletedRows.PAGE_SIZE)
        if (result !is NetworkResult.Success) return
        val hidden = hiddenDone(t.projectId)
        val cached = tasks.getProjectDoneTasks(t.projectId).first()
        if (target.value != t) return
        val total = (result.data.total - hidden).coerceAtLeast(0)
        server.update { previous ->
            CompletedServerCount(
                total = total,
                matchingAtLoad = CompletedRows.matching(cached, t.work),
                hasMore = if (page >= (previous?.pagesLoaded ?: 0)) result.data.hasMore else previous?.hasMore ?: result.data.hasMore,
                pagesLoaded = maxOf(previous?.pagesLoaded ?: 0, page),
            )
        }
    }
}

/** Makes each screen's [ProjectCompletedRow]; one in the app, shared by the Project and Inbox screens. */
class ProjectCompletedRows(
    private val tasks: TaskRepository,
    private val preferences: ProjectShowDonePreferences,
    private val workMode: WorkModeSource? = null,
    private val progress: ProjectProgressSource? = null,
) {
    fun create(scope: CoroutineScope, projectId: Flow<Long?>, held: Flow<Set<Long>>): ProjectCompletedRow =
        ProjectCompletedRow(
            scope = scope,
            tasks = tasks,
            projectId = projectId,
            enabled = preferences.showDone,
            work = workMode.stateOrOff(),
            held = held,
            hiddenDone = { id -> progress?.hiddenDoneCount(id) ?: 0 },
        )
}
