package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task

/** The custom-list condition `blocked` (docs/cross-app-semantics-v1.md section 3.2). */
enum class BlockedCondition(val key: String) {
    HIDE("hide"),
    ONLY("only"),
    ;

    companion object {
        /** Absent, `show` or a value this version does not know: no condition. */
        fun read(value: String?): BlockedCondition? = entries.firstOrNull { it.key == value }
    }
}

/** A list's rows after Blockers first, and the rows it placed before their own turn. */
data class BlockersFirst(val tasks: List<Task>, val moved: Set<Long>)

/**
 * Blocked tasks (docs/cross-app-semantics-v1.md section 3.10), the same as the desktop's
 * `src/shared/blocked-tasks.ts`: a task is blocked by the tasks of its `blocked` relation that are
 * still open. [doneOf] is what the device's own copies say: true done, false open, null no copy;
 * without a copy the relation's own `done` decides. Pure, with or without Pro.
 */
object BlockedTasks {
    /** Whether a blocker entry is still open: the device's copy first, then the relation's `done`. */
    fun isOpenBlocker(entry: Task, doneOf: (Long) -> Boolean?): Boolean = when (doneOf(entry.id)) {
        false -> true
        true -> false
        null -> !entry.done
    }

    /** The open tasks [task] waits on; none for a done task. */
    fun openBlockers(task: Task, doneOf: (Long) -> Boolean?): List<Task> =
        if (task.done) emptyList() else task.relatedTasks[RelationKind.BLOCKED].orEmpty().filter { isOpenBlocker(it, doneOf) }

    /** How many open tasks [task] waits on: the count on its Blocked mark, 0 when it is not blocked. */
    fun count(task: Task, doneOf: (Long) -> Boolean?): Int =
        if (task.done) 0 else task.relatedTasks[RelationKind.BLOCKED].orEmpty().count { isOpenBlocker(it, doneOf) }

    fun isBlocked(task: Task, doneOf: (Long) -> Boolean?): Boolean = count(task, doneOf) > 0

    /** Whether [task] passes the `blocked` condition (section 3.2). */
    fun matches(task: Task, condition: BlockedCondition?, doneOf: (Long) -> Boolean?): Boolean = when (condition) {
        null -> true
        BlockedCondition.HIDE -> !isBlocked(task, doneOf)
        BlockedCondition.ONLY -> isBlocked(task, doneOf)
    }

    /**
     * Blockers first (section 3.6): [rows] in the list's sorted order, with each open blocker that is
     * a row moved to just above the first row it blocks, its own blockers above it. Relations that
     * form a loop among the rows are left out, so a loop keeps the list's order.
     */
    fun blockersFirst(rows: List<Task>, doneOf: (Long) -> Boolean?): BlockersFirst {
        if (rows.size < 2) return BlockersFirst(rows, emptySet())
        val byId = LinkedHashMap<Long, Task>()
        for (row in rows) if (row.id !in byId) byId[row.id] = row
        val place = HashMap<Long, Int>()
        rows.forEachIndexed { index, row -> if (row.id !in place) place[row.id] = index }

        val edges = LinkedHashMap<Long, List<Long>>()
        for (row in byId.values) {
            edges[row.id] = openBlockers(row, doneOf).map { it.id }.filter { it in byId }.distinct()
        }
        if (edges.values.all { it.isEmpty() }) return BlockersFirst(rows, emptySet())
        val loops = loopEdges(edges)
        val blockersOf = edges.mapValues { (from, targets) ->
            targets.filter { "$from>$it" !in loops }.sortedBy { place.getValue(it) }
        }

        val placed = LinkedHashSet<Long>()
        val moved = HashSet<Long>()
        // Iterative depth first, so a long chain cannot overflow the stack.
        fun placeRow(root: Long) {
            if (root in placed) return
            val visiting = HashSet<Long>()
            val stack = ArrayList<Pair<Long, Int>>()
            stack.add(root to 0)
            visiting.add(root)
            while (stack.isNotEmpty()) {
                val (id, next) = stack.last()
                val blockers = blockersOf[id].orEmpty()
                val pending = (next until blockers.size).firstOrNull { blockers[it] !in placed && blockers[it] !in visiting }
                if (pending != null) {
                    stack[stack.lastIndex] = id to pending + 1
                    val blocker = blockers[pending]
                    visiting.add(blocker)
                    stack.add(blocker to 0)
                    continue
                }
                stack.removeAt(stack.lastIndex)
                visiting.remove(id)
                placed.add(id)
                if (id != root) moved.add(id)
            }
        }
        for (row in byId.values) placeRow(row.id)
        if (moved.isEmpty()) return BlockersFirst(rows, emptySet())
        return BlockersFirst(placed.map { byId.getValue(it) }, moved)
    }

    /**
     * The edges inside a strongly connected component of the graph [edges] (from a task to the tasks
     * it waits on), and self loops, as `from>to`. Targets that are not keys are not followed.
     */
    fun loopEdges(edges: Map<Long, List<Long>>): Set<String> {
        // Iterative Tarjan; an edge inside one component is a loop edge.
        var index = 0
        val indices = HashMap<Long, Int>()
        val lowlinks = HashMap<Long, Int>()
        val onStack = HashSet<Long>()
        val stack = ArrayList<Long>()
        val component = HashMap<Long, Int>()
        var componentId = 0

        class Frame(val node: Long, var next: Int)

        for (root in edges.keys) {
            if (root in indices) continue
            val work = ArrayList<Frame>()
            work.add(Frame(root, 0))
            indices[root] = index
            lowlinks[root] = index++
            stack.add(root)
            onStack.add(root)
            while (work.isNotEmpty()) {
                val frame = work.last()
                val targets = edges[frame.node].orEmpty()
                if (frame.next < targets.size) {
                    val target = targets[frame.next++]
                    if (target !in edges) continue
                    if (target !in indices) {
                        indices[target] = index
                        lowlinks[target] = index++
                        stack.add(target)
                        onStack.add(target)
                        work.add(Frame(target, 0))
                    } else if (target in onStack) {
                        lowlinks[frame.node] = minOf(lowlinks.getValue(frame.node), indices.getValue(target))
                    }
                    continue
                }
                work.removeAt(work.lastIndex)
                if (work.isNotEmpty()) {
                    val parent = work.last().node
                    lowlinks[parent] = minOf(lowlinks.getValue(parent), lowlinks.getValue(frame.node))
                }
                if (lowlinks[frame.node] == indices[frame.node]) {
                    var member: Long
                    do {
                        member = stack.removeAt(stack.lastIndex)
                        onStack.remove(member)
                        component[member] = componentId
                    } while (member != frame.node)
                    componentId++
                }
            }
        }
        val loopEdges = HashSet<String>()
        for ((from, targets) in edges) {
            for (to in targets) {
                if (to in edges && component[from] == component[to]) loopEdges.add("$from>$to")
            }
        }
        return loopEdges
    }
}
