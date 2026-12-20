package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task

/**
 * Adding and listing a task's relations in the editor (docs/cross-app-semantics-v1.md section
 * 3.10, "Editing"), the same as the desktop's `src/shared/relation-picking.ts`.
 */
object RelationPicking {
    /** The kinds the add sheet offers, in its order; Blocked by is the first and the default. */
    val KINDS: List<String> = listOf(
        RelationKind.BLOCKED,
        RelationKind.BLOCKING,
        RelationKind.RELATED,
        RelationKind.PRECEDES,
        RelationKind.FOLLOWS,
        RelationKind.DUPLICATEOF,
        RelationKind.DUPLICATES,
    )

    /** The order the editor lists a task's relations in, by kind. */
    val SHOWN: List<String> = KINDS + listOf(RelationKind.PARENTTASK, RelationKind.COPIEDFROM, RelationKind.COPIEDTO)

    /** Why a task cannot be picked for a kind. */
    enum class Refusal {
        /** It is the task itself. */
        SELF,

        /** The task already has this relation to it. */
        ALREADY,

        /** It would wait on the task and block it at once (or the other way round). */
        LOOP,
    }

    /** Why [candidateId] cannot get a [kind] relation from [task], or null when it can. */
    fun refusal(task: Task, candidateId: Long, kind: String): Refusal? {
        if (candidateId == task.id) return Refusal.SELF
        if (task.relatedTasks[kind].orEmpty().any { it.id == candidateId }) return Refusal.ALREADY
        val opposite = when (kind) {
            RelationKind.BLOCKED -> RelationKind.BLOCKING
            RelationKind.BLOCKING -> RelationKind.BLOCKED
            else -> null
        }
        if (opposite != null && task.relatedTasks[opposite].orEmpty().any { it.id == candidateId }) return Refusal.LOOP
        return null
    }

    /** A relation as it is written: [taskId] gets [kind] to [otherId]. */
    data class Write(val taskId: Long, val kind: String, val otherId: Long)

    /**
     * How a [kind] relation from [taskId] to [otherId] is written. Blocking is written as Blocked by
     * on the other task, which the server answers with the same pair, so it takes the way a Blocked by
     * relation takes (queued offline).
     */
    fun write(taskId: Long, kind: String, otherId: Long): Write =
        if (kind == RelationKind.BLOCKING) Write(otherId, RelationKind.BLOCKED, taskId) else Write(taskId, kind, otherId)

    /** The editor's groups: [relations] by kind in [SHOWN] order (a kind the app does not know last), none empty. */
    fun groups(relations: Map<String, List<Task>>, leaveOut: Set<String> = emptySet()): List<Pair<String, List<Task>>> {
        val known = SHOWN.mapNotNull { kind -> relations[kind]?.takeIf { it.isNotEmpty() }?.let { kind to it } }
        val other = relations.filterKeys { it !in SHOWN && it != RelationKind.SUBTASK }.filterValues { it.isNotEmpty() }.toList().sortedBy { it.first }
        return (known + other).filter { it.first !in leaveOut }
    }
}
