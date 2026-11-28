package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task

/**
 * Making an existing task a subtask of another, and taking it out again
 * (docs/cross-app-semantics-v1.md section 24). A line-for-line port of the desktop's
 * `src/shared/subtask-attach.ts`; both run the `subtaskAttach` vectors of the contract fixture
 * (`SubtaskAttachFixtureTest`).
 */
object SubtaskAttach {
    /** What the rules need to know about the tasks: each task's parents and its project. */
    interface World {
        /** The ids of the task's parents (its `parenttask` relations); empty when it has none. */
        fun parentsOf(id: Long): List<Long>

        /** The task's project, or null when the task is not known. */
        fun projectOf(id: Long): Long?
    }

    enum class Refusal(val wire: String) { SELF("self"), ALREADY("already"), CYCLE("cycle") }

    /** What planning one task gives: the [Plan] to send or the [Refused] reason. */
    sealed interface Outcome

    /** What attaching one task to a parent sends, in this order: add, then remove, then move. */
    data class Plan(
        val task: Long,
        /** The parent to add (the parent's `subtask` relation), or null when it is a parent already. */
        val add: Long?,
        /** The other parents the task leaves. */
        val remove: List<Long>,
        /** The project the task moves to, or null when it stays where it is. */
        val project: Long?,
    ) : Outcome

    data class Refused(val task: Long, val refusal: Refusal) : Outcome

    data class ManyPlan(
        val plans: List<Plan>,
        /** Selected tasks that go along with a selected task above them, and keep their parent. */
        val kept: List<Long>,
        val refused: List<Refused>,
    )

    /** What Undo sends after a plan went through: the plan the other way round (24.1). */
    data class UndoPlan(
        val task: Long,
        /** The relation to delete again, or null when the parent was there already. */
        val remove: Long?,
        /** The parents to add back. */
        val add: List<Long>,
        /** The project to move back to, or null. */
        val project: Long?,
    )

    /** A task the picker may offer (24.3); [hidden] is worked out by the caller (section 10). */
    data class Candidate(
        val id: Long,
        val title: String,
        val project: Long,
        val done: Boolean = false,
        val hidden: Boolean = false,
    )

    /** Whether [ancestor] is [id] or above it, walking the parents; a loop in the data ends the walk. */
    fun isAtOrAbove(world: World, ancestor: Long, id: Long): Boolean {
        val seen = HashSet<Long>()
        val queue = ArrayDeque(listOf(id))
        while (queue.isNotEmpty()) {
            val next = queue.removeFirst()
            if (next == ancestor) return true
            if (!seen.add(next)) continue
            queue.addAll(world.parentsOf(next))
        }
        return false
    }

    /** Why [task] cannot go under [parent], or null when it can (24.1). */
    fun attachRefusal(world: World, task: Long, parent: Long): Refusal? {
        if (task == parent) return Refusal.SELF
        val parents = world.parentsOf(task)
        if (parents.size == 1 && parents[0] == parent) return Refusal.ALREADY
        // The parent is below the task: putting the task under it would make a loop.
        if (isAtOrAbove(world, task, parent)) return Refusal.CYCLE
        return null
    }

    /** What attaching [task] to [parent] sends, or the refusal (24.1). */
    fun planAttach(world: World, task: Long, parent: Long): Outcome {
        attachRefusal(world, task, parent)?.let { return Refused(task, it) }
        val parents = world.parentsOf(task)
        val from = world.projectOf(task)
        val to = world.projectOf(parent)
        return Plan(
            task = task,
            add = if (parent in parents) null else parent,
            remove = parents.filter { it != parent }.distinct(),
            project = if (to != null && from != null && to != from) to else null,
        )
    }

    /** Several selected tasks under one parent (24.2), in the order given. */
    fun planAttachMany(world: World, tasks: List<Long>, parent: Long): ManyPlan {
        val selected = tasks.distinct()
        val plans = mutableListOf<Plan>()
        val kept = mutableListOf<Long>()
        val refused = mutableListOf<Refused>()
        for (task in selected) {
            // A task below another selected task goes along with it.
            if (selected.any { other -> other != task && isAtOrAbove(world, other, task) }) {
                kept += task
                continue
            }
            when (val outcome = planAttach(world, task, parent)) {
                is Plan -> plans += outcome
                is Refused -> refused += outcome
            }
        }
        return ManyPlan(plans, kept, refused)
    }

    fun undoAttach(plan: Plan, fromProject: Long?): UndoPlan = UndoPlan(
        task = plan.task,
        remove = plan.add,
        add = plan.remove.toList(),
        project = if (plan.project != null && fromProject != null) fromProject else null,
    )

    /**
     * The tasks offered as a parent of [attaching], in order: the first task's project first, then
     * the rest as listed. A blank [search] offers only tasks of the first task's project.
     */
    fun <T> parentCandidates(
        world: World,
        tasks: List<T>,
        attaching: List<Long>,
        writable: Set<Long>,
        search: String,
        limit: Int? = null,
        candidate: (T) -> Candidate,
    ): List<T> {
        val words = search.trim().lowercase()
        val home = attaching.firstOrNull()?.let(world::projectOf)
        val offered = tasks.filter { item ->
            val task = candidate(item)
            if (task.done || task.hidden || task.project !in writable) return@filter false
            // Not one of the tasks being attached, and not below one of them.
            if (attaching.any { id -> isAtOrAbove(world, id, task.id) }) return@filter false
            // Already the only parent of every task being attached: nothing would change.
            if (attaching.all { id -> attachRefusal(world, id, task.id) == Refusal.ALREADY }) return@filter false
            if (words.isEmpty()) task.project == home else task.title.lowercase().contains(words)
        }
        return homeFirst(offered, home, limit, candidate)
    }

    /**
     * The tasks offered by "Add existing task" under [parent] (24.3): open, not hidden, in a
     * writable project, and able to go under the parent by 24.1; the parent's project first.
     */
    fun <T> childCandidates(
        world: World,
        tasks: List<T>,
        parent: Long,
        writable: Set<Long>,
        search: String,
        limit: Int? = null,
        candidate: (T) -> Candidate,
    ): List<T> {
        val words = search.trim().lowercase()
        val home = world.projectOf(parent)
        val offered = tasks.filter { item ->
            val task = candidate(item)
            if (task.done || task.hidden || task.project !in writable) return@filter false
            if (attachRefusal(world, task.id, parent) != null) return@filter false
            if (words.isEmpty()) task.project == home else task.title.lowercase().contains(words)
        }
        return homeFirst(offered, home, limit, candidate)
    }

    private fun <T> homeFirst(offered: List<T>, home: Long?, limit: Int?, candidate: (T) -> Candidate): List<T> {
        val (inHome, elsewhere) = offered.partition { candidate(it).project == home }
        val ordered = inHome + elsewhere
        return if (limit == null) ordered else ordered.take(limit)
    }

    /** A world over plain maps, for the vectors and for callers that build one from a task list. */
    fun world(parents: Map<Long, List<Long>>, projects: Map<Long, Long>): World = object : World {
        override fun parentsOf(id: Long): List<Long> = parents[id].orEmpty()
        override fun projectOf(id: Long): Long? = projects[id]
    }

    /**
     * A world from tasks as the app holds them: the project, and the relations from both sides (a
     * task's `parenttask` and a parent's `subtask`), so a relation listed on one side only counts.
     */
    fun worldOf(tasks: List<Task>): World {
        val parents = LinkedHashMap<Long, LinkedHashSet<Long>>()
        val projects = HashMap<Long, Long>()
        fun link(child: Long, parent: Long) {
            parents.getOrPut(child) { LinkedHashSet() }.add(parent)
        }
        for (task in tasks) {
            projects[task.id] = task.projectId
            task.relatedTasks[RelationKind.PARENTTASK].orEmpty().forEach { link(task.id, it.id) }
            task.relatedTasks[RelationKind.SUBTASK].orEmpty().forEach { link(it.id, task.id) }
        }
        return world(parents.mapValues { it.value.toList() }, projects)
    }

    /** The parent a task is listed under, when it has one. */
    fun parentIdOf(task: Task): Long? = task.relatedTasks[RelationKind.PARENTTASK]?.firstOrNull()?.id
}
