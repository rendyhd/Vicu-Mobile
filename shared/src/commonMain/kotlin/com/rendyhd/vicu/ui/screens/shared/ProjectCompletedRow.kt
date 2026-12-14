package com.rendyhd.vicu.ui.screens.shared

import com.rendyhd.vicu.data.repository.ProjectShowDonePreferences
import com.rendyhd.vicu.data.repository.StandaloneProjectsSource
import com.rendyhd.vicu.data.repository.WorkModeSource
import com.rendyhd.vicu.data.repository.WorkState
import com.rendyhd.vicu.data.repository.idsOrEmpty
import com.rendyhd.vicu.data.repository.stateOrOff
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.repository.ProjectProgressSource
import com.rendyhd.vicu.domain.repository.ProjectRepository
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.util.DateUtils
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.StandaloneProject
import com.rendyhd.vicu.util.StandaloneProjectsRules
import com.rendyhd.vicu.util.WorkMode
import com.rendyhd.vicu.util.withoutSubtasksOfOpenParents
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

/** What a project's Completed row draws (docs/cross-app-semantics-v1.md, sections 12.6 and 25.4). */
data class CompletedRowState(
    /** The setting is on (or the project is a standalone list), there is a project, and [count] > 0. */
    val shown: Boolean = false,
    val expanded: Boolean = false,
    /** How many eligible done tasks the project and its active descendant sections have. */
    val count: Int = 0,
    /** The rows listed while [expanded]: newest completion first, as many as have been asked for. */
    val tasks: List<Task> = emptyList(),
    /** "Show more" is offered: the project has more done tasks than [tasks] lists. */
    val hasMore: Boolean = false,
    /** Active descendant section titles by project id (for displaying section metadata on done rows). */
    val sectionNames: Map<Long, String> = emptyMap(),
) {
    companion object {
        val HIDDEN = CompletedRowState()
    }
}

/**
 * What the server said of the project tree's done tasks: [total] under the mode's clause, hidden
 * tasks taken off; [matchingAtLoad] the cached done tasks that clause covers when the answer came,
 * so [total] minus it is how many the phone has not seen yet.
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

    /** At most this many extra server pages are pulled in one expand / "Show more" step when filtered subtasks thin out a page. */
    const val MAX_TOP_UP_PAGES = 5

    private fun doneAtSeconds(task: Task): Long =
        if (DateUtils.isNullDate(task.doneAt)) Long.MIN_VALUE else DateUtils.parseIsoDate(task.doneAt)?.epochSeconds ?: Long.MIN_VALUE

    /** Newest completion first, then the higher id; a task without a completion time last. */
    private val ORDER: Comparator<Task> = compareByDescending<Task> { doneAtSeconds(it) }.thenByDescending { it.id }

    /** The done tasks among [tasks], in the row's order. */
    fun ordered(tasks: List<Task>): List<Task> = tasks.filter { it.done }.sortedWith(ORDER)

    /**
     * The cached done tasks eligible for the Completed row: excluding subtasks whose parent (or
     * ancestor) is still open or held in the open list above, filtered to [work], newest completion
     * first, and excluding tasks still held in the open list above.
     */
    fun visible(
        done: List<Task>,
        work: WorkState,
        openIds: Set<Long>,
        held: Set<Long>,
    ): List<Task> {
        val eligible = done.withoutSubtasksOfOpenParents(openTaskIds = openIds, heldParentIds = held)
        val ordered = ordered(work.filter(eligible))
        return if (held.isEmpty()) ordered else ordered.filter { it.id !in held }
    }

    /**
     * The row for [done] (the cached done tasks the mode shows, ordered), [held] the ones still kept
     * in the open list after a completion here, [pages] steps of [PAGE_SIZE] asked for. The count is
     * what is cached (after dropping subtasks of open/held parents and held rows) plus what the
     * server has that the phone has not seen; offline ([server] null) it is what is cached. When
     * [count] is 0 the row is hidden.
     */
    fun state(
        done: List<Task>,
        held: Set<Long>,
        expanded: Boolean,
        pages: Int,
        server: CompletedServerCount?,
        sectionNames: Map<Long, String> = emptyMap(),
        openIds: Set<Long> = emptySet(),
    ): CompletedRowState {
        val eligible = done.withoutSubtasksOfOpenParents(openTaskIds = openIds, heldParentIds = held)
        val visible = if (held.isEmpty()) eligible else eligible.filter { it.id !in held }
        return stateFromVisible(visible, expanded, pages, server, sectionNames)
    }

    internal fun stateFromVisible(
        visible: List<Task>,
        expanded: Boolean,
        pages: Int,
        server: CompletedServerCount?,
        sectionNames: Map<Long, String> = emptyMap(),
    ): CompletedRowState {
        val unseen = server?.let { (it.total - it.matchingAtLoad).coerceAtLeast(0) } ?: 0
        val count = visible.size + unseen
        if (count == 0) return CompletedRowState.HIDDEN
        val listed = visible.take(pages.coerceAtLeast(1) * PAGE_SIZE)
        return CompletedRowState(
            shown = true,
            expanded = expanded,
            count = count,
            tasks = if (expanded) listed else emptyList(),
            hasMore = expanded && count > listed.size,
            sectionNames = sectionNames,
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
 * One screen's Completed row (contract 12.6 & 25.4): whether it is open, how many rows are asked
 * for, and the server's rolled-up count across the project and its active descendant sections.
 * Shown whenever global "Show completed tasks" is on OR the project is a standalone list.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProjectCompletedRow internal constructor(
    private val scope: CoroutineScope,
    private val tasks: TaskRepository,
    projectId: Flow<Long?>,
    enabled: Flow<Boolean>,
    work: Flow<WorkState>,
    private val held: Flow<Set<Long>>,
    private val hiddenDone: suspend (Long) -> Int,
    projectTree: Flow<Pair<Set<Long>, Map<Long, String>>> = projectId.map { id ->
        if (id == null) emptySet<Long>() to emptyMap() else setOf(id) to emptyMap()
    },
    alwaysShowForIds: Flow<Set<Long>> = flowOf(emptySet()),
) {
    private data class Target(
        val projectId: Long,
        val projectIds: Set<Long>,
        val sectionNames: Map<Long, String>,
        val work: WorkState,
    )

    private val expanded = MutableStateFlow(false)
    private val pages = MutableStateFlow(1)
    private val server = MutableStateFlow<CompletedServerCount?>(null)
    private val loading = Mutex()

    private val openTaskIds: Flow<Set<Long>> = tasks.getAllOpenTasksFlat()
        .map { list -> list.mapTo(HashSet(list.size)) { it.id } }
        .distinctUntilChanged()

    private val target: StateFlow<Target?> = combine(
        enabled,
        projectId,
        work,
        projectTree,
        alwaysShowForIds,
    ) { on, id, mode, (treeIds, sectionNames), standaloneIds ->
        val show = id != null && (on || id in standaloneIds)
        if (show) {
            val ids = if (treeIds.isNotEmpty()) treeIds else setOf(id)
            Target(id, ids, sectionNames, mode)
        } else {
            null
        }
    }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    val state: StateFlow<CompletedRowState> = target.flatMapLatest { t ->
        if (t == null) {
            flowOf(CompletedRowState.HIDDEN)
        } else {
            val visibleDone = combine(
                tasks.getProjectsDoneTasks(t.projectIds),
                openTaskIds,
                held,
            ) { rawDone, openIds, heldIds ->
                CompletedRows.visible(rawDone, t.work, openIds, heldIds)
            }
            combine(
                visibleDone,
                expanded,
                pages,
                server,
            ) { visible, open, asked, count ->
                CompletedRows.stateFromVisible(visible, open, asked, count, t.sectionNames)
            }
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
        // When the last completed task disappears and the row hides, fold it so a later completion starts folded.
        scope.launch {
            state.collect { current ->
                if (!current.shown && expanded.value) {
                    expanded.value = false
                    pages.value = 1
                }
            }
        }
    }

    fun toggle() {
        if (!state.value.shown) return
        val nowOpen = !expanded.value
        expanded.value = nowOpen
        if (nowOpen) ensureVisibleFilled()
    }

    /** "Show more": the next [CompletedRows.PAGE_SIZE] rows, and the server's pages behind them. */
    fun showMore() {
        if (target.value == null) return
        pages.update { it + 1 }
        ensureVisibleFilled()
    }

    private fun ensureVisibleFilled() {
        val t = target.value ?: return
        scope.launch {
            loading.withLock {
                if (server.value == null) load(t, 1)
                var fetched = 0
                while (fetched < CompletedRows.MAX_TOP_UP_PAGES) {
                    val known = server.value ?: return@withLock
                    if (!known.hasMore || target.value != t) return@withLock
                    val want = pages.value * CompletedRows.PAGE_SIZE
                    if (visibleCount(t) >= want) return@withLock
                    load(t, known.pagesLoaded + 1)
                    if (server.value?.pagesLoaded == known.pagesLoaded) return@withLock
                    fetched++
                }
            }
        }
    }

    private suspend fun visibleCount(t: Target): Int {
        val cached = tasks.getProjectsDoneTasks(t.projectIds).first()
        val openIds = tasks.getAllOpenTasksFlat().first().mapTo(HashSet()) { it.id }
        val heldIds = held.first()
        return CompletedRows.visible(cached, t.work, openIds, heldIds).size
    }

    /** Pull to refresh: the count again from the server's first page. */
    fun refresh() {
        val t = target.value ?: return
        scope.launch { loading.withLock { load(t, 1) } }
    }

    private suspend fun load(t: Target, page: Int) {
        val result = tasks.loadProjectsDonePage(t.projectIds, page, CompletedRows.PAGE_SIZE)
        if (result !is NetworkResult.Success) return
        val hidden = t.projectIds.sumOf { hiddenDone(it) }
        val cached = tasks.getProjectsDoneTasks(t.projectIds).first()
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
    private val projectRepository: ProjectRepository? = null,
    private val standaloneProjects: StandaloneProjectsSource? = null,
) {
    fun create(scope: CoroutineScope, projectId: Flow<Long?>, held: Flow<Set<Long>>): ProjectCompletedRow {
        val treeFlow: Flow<Pair<Set<Long>, Map<Long, String>>> = if (projectRepository == null) {
            projectId.map { id -> if (id == null) emptySet<Long>() to emptyMap() else setOf(id) to emptyMap() }
        } else {
            combine(projectId, projectRepository.getAll()) { id, projects ->
                if (id == null) {
                    emptySet<Long>() to emptyMap()
                } else {
                    val ids = StandaloneProjectsRules.activeProjectTreeIds(
                        id,
                        projects.map { StandaloneProject(it.id, it.parentProjectId.takeIf { p -> p > 0 }, it.isArchived) },
                    ).toSet()
                    val names = projects.filter { it.id in ids && it.id != id }.associate { it.id to it.title }
                    ids to names
                }
            }.distinctUntilChanged()
        }
        return ProjectCompletedRow(
            scope = scope,
            tasks = tasks,
            projectId = projectId,
            enabled = preferences.showDone,
            work = workMode.stateOrOff(),
            held = held,
            hiddenDone = { id -> progress?.hiddenDoneCount(id) ?: 0 },
            projectTree = treeFlow,
            alwaysShowForIds = standaloneProjects.idsOrEmpty(),
        )
    }
}
