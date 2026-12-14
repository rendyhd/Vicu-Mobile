package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task

/**
 * Hide a subtask from the top level when one of its parents is present in the
 * same result or is completed. Active parents omitted by a search/date filter
 * still allow a contextual child-only match; completing a parent never promotes
 * unfinished children into unrelated root tasks.
 *
 * A view that applies its own conditions (Tag, custom lists) filters first and calls this on
 * what is left with [hideChildrenOfCompletedParents] false: a subtask that matches then shows
 * whenever its parent is not among the matches, whether the parent is open or completed.
 */
fun List<Task>.withoutNestedSubtasks(hideChildrenOfCompletedParents: Boolean = true): List<Task> {
    val visibleIds = mapTo(HashSet(size)) { it.id }
    return filter { task ->
        task.relatedTasks[RelationKind.PARENTTASK]
            .orEmpty()
            .none { parent -> parent.id in visibleIds || (hideChildrenOfCompletedParents && parent.done) }
    }
}

/**
 * Drops completed subtasks that belong to an uncompleted parent (or ancestor), for a project's
 * Completed row and its "Uncheck all" action (contract 12.6, 25.4).
 *
 * Checks live [openTaskIds] (and any [heldParentIds] still kept in the open list after completion
 * on the current screen) before falling back to the `done` flag on each `parenttask` relation
 * snapshot, so completing or reopening a parent takes effect immediately without waiting for
 * cached child rows to refresh. A done subtask whose ancestors are all completed (and not held)
 * stays in the result.
 */
fun List<Task>.withoutSubtasksOfOpenParents(
    openTaskIds: Set<Long> = emptySet(),
    heldParentIds: Set<Long> = emptySet(),
): List<Task> {
    if (isEmpty()) return this
    val byId = associateBy { it.id }

    fun hasOpenAncestor(task: Task, visited: MutableSet<Long>): Boolean {
        for (parent in task.relatedTasks[RelationKind.PARENTTASK].orEmpty()) {
            if (parent.id == 0L) continue
            if (parent.id in openTaskIds || parent.id in heldParentIds) return true
            val cached = byId[parent.id]
            if (cached != null) {
                if (!cached.done) return true
                if (visited.add(cached.id) && hasOpenAncestor(cached, visited)) return true
            } else if (!parent.done) {
                return true
            }
        }
        return false
    }

    return filterNot { task -> hasOpenAncestor(task, mutableSetOf(task.id)) }
}

/** All descendants in depth-first order, with each child before its own descendants. */
fun Task.descendantsDepthFirst(): List<Task> {
    val result = mutableListOf<Task>()
    val visited = mutableSetOf(id)

    fun visit(parent: Task) {
        parent.relatedTasks[RelationKind.SUBTASK].orEmpty().forEach { child ->
            if (!visited.add(child.id)) return@forEach
            result += child
            visit(child)
        }
    }

    visit(this)
    return result
}

fun Task.unfinishedDescendants(): List<Task> = descendantsDepthFirst().filterNot { it.done }

fun Task.subtaskProgress(): Pair<Int, Int> {
    val descendants = descendantsDepthFirst()
    return descendants.count { it.done } to descendants.size
}
