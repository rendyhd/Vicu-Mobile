package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.CustomListFilter
import com.rendyhd.vicu.domain.model.ListSortKey
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskOrder
import com.rendyhd.vicu.domain.model.TaskOrderSettings
import kotlin.time.Instant

/** What a list that gathers tasks from projects sorts by itself, as the keys of a custom list. */
data class ListSort(val keys: List<ListSortKey>) {
    companion object {
        /** Anytime, a label's list, Flagged: the projects decide everything. */
        val NONE = ListSort(emptyList())

        /** Today (each of its sections) and Upcoming (each day). */
        val DUE_DATE = ListSort(listOf(ListSortKey("due_date", "asc")))

        fun of(filter: CustomListFilter) = ListSort(listOf(ListSortKey(filter.sortBy, filter.orderBy)) + filter.thenBy)
    }
}

/** The order each project uses and the title it is listed by. */
data class ProjectOrders(
    val settings: TaskOrderSettings = TaskOrderSettings(),
    val parentOf: Map<Long, Long> = emptyMap(),
    val titles: Map<Long, String> = emptyMap(),
) {
    /** The order [projectId] uses: its own, a parent's, or the global one (contract 12.3). */
    fun orderOf(projectId: Long): TaskOrder = settings.orderFor(projectId, parentOf)

    companion object {
        fun of(settings: TaskOrderSettings, projects: List<Project>) = ProjectOrders(
            settings = settings,
            parentOf = projects.associate { it.id to it.parentProjectId },
            titles = projects.associate { it.id to it.title },
        )
    }
}

/**
 * The order of a list that gathers tasks from projects (docs/cross-app-semantics-v1.md, section
 * 12.7): the list's own keys ([sort]), then the project, then that project's own order. Two rows
 * trade places when nothing but the project's order tells them apart and it leaves the place to the
 * user, so a drag here is a drag in the project. The desktop has the same rules in
 * `src/shared/gathered-order.ts`; both run the `taskOrder.gathered` vectors.
 */
data class GatheredOrder(
    val sort: ListSort = ListSort.NONE,
    val projects: ProjectOrders = ProjectOrders(),
    /** Rows Blockers first placed above the row they block (section 3.6): they trade places with none. */
    val moved: Set<Long> = emptySet(),
) {
    /** `position` as a key only means something within a project, so the keys after it are not used. */
    private val ownKeys: List<ListSortKey> = sort.keys.takeWhile { it.sortBy != POSITION }

    private val positionKey: ListSortKey? = sort.keys.getOrNull(ownKeys.size)

    private val byPositionDescending: Boolean = positionKey?.orderBy.equals("desc", ignoreCase = true)

    private val ownComparator: Comparator<Task>? = CustomListFilterBuilder.comparatorOf(ownKeys)

    fun sorted(tasks: List<Task>): List<Task> = tasks.sortedWith(comparator())

    /** The comparison for one sort: it reads each date and each project's order once. */
    private fun comparator(): Comparator<Task> {
        val instants = rememberedInstants()
        val own = CustomListFilterBuilder.comparatorOf(ownKeys, instants)
        val titles = projects.titles.mapValues { it.value.lowercase() }
        val within = HashMap<Long, Comparator<Task>>()
        return Comparator { a, b ->
            val byOwn = own?.compare(a, b) ?: 0
            if (byOwn != 0) return@Comparator byOwn
            if (a.projectId != b.projectId) {
                val byTitle = titles[a.projectId].orEmpty().compareTo(titles[b.projectId].orEmpty())
                return@Comparator if (byTitle != 0) byTitle else a.projectId.compareTo(b.projectId)
            }
            val inProject = within.getOrPut(a.projectId) { taskComparator(dropOrder(a.projectId), instants) }.compare(a, b)
            if (byPositionDescending) -inProject else inProject
        }
    }

    /** Two tasks of one project that the list's own keys do not tell apart. */
    private fun tieInProject(a: Task, b: Task): Boolean =
        a.projectId == b.projectId && (ownComparator?.compare(a, b) ?: 0) == 0

    /** Whether the rows [a] and [b] can trade places by hand. A done task has no place in its project's list. */
    fun canTrade(a: Task, b: Task): Boolean =
        !byPositionDescending && !a.done && !b.done && a.id !in moved && b.id !in moved &&
            tieInProject(a, b) && canTradePlaces(a, b, dropOrder(a.projectId))

    /** The order a drop in [projectId]'s own list is planned by ([planDropInProject]). */
    fun dropOrder(projectId: Long): TaskOrder =
        if (positionKey != null) TaskOrder.MANUAL else projects.orderOf(projectId)

    /** The one-step moves of [task] between the rows [above] and [below] it (null: none, or not a task). */
    fun movesOf(task: Task, above: Task?, below: Task?): MoveOptions = MoveOptions(
        up = above != null && canTrade(task, above),
        down = below != null && canTrade(task, below),
    )

    /**
     * The projects of [rows] (in this order) that have rows only their position tells apart: the
     * ones whose positions have to be known.
     */
    fun projectsByPosition(rows: List<Task>): Set<Long> {
        val ids = HashSet<Long>()
        for (i in 1 until rows.size) {
            val a = rows[i - 1]
            val b = rows[i]
            if (b.projectId in ids || a.done || b.done || !tieInProject(a, b)) continue
            val inProject = taskComparator(dropOrder(b.projectId))
            if (inProject.compare(a.copy(id = 0, position = 0.0), b.copy(id = 0, position = 0.0)) == 0) ids += b.projectId
        }
        return ids
    }

    private companion object {
        const val POSITION = "position"
    }
}

/** [DateUtils.parseIsoDate], reading each text once: a sort compares every date many times. */
internal fun rememberedInstants(): (String) -> Instant? {
    val known = HashMap<String, Instant?>()
    return { text -> if (text in known) known[text] else DateUtils.parseIsoDate(text).also { known[text] = it } }
}
