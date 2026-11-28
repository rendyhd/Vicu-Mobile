package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.repository.ProjectRepository
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.sentences
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.refused_undo_move
import com.rendyhd.vicu.resources.task_attach_already
import com.rendyhd.vicu.resources.task_attach_failed
import com.rendyhd.vicu.resources.task_attach_loop
import com.rendyhd.vicu.resources.task_attach_moved
import com.rendyhd.vicu.resources.task_attach_moved_to_project
import com.rendyhd.vicu.resources.task_attach_not_moved
import com.rendyhd.vicu.resources.task_attach_remove_failed
import com.rendyhd.vicu.resources.task_attach_removed
import com.rendyhd.vicu.resources.task_attach_undo
import com.rendyhd.vicu.util.AppMessages
import com.rendyhd.vicu.util.Collaboration
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.Permission
import com.rendyhd.vicu.util.RelationKind
import com.rendyhd.vicu.util.SubtaskAttach
import com.rendyhd.vicu.util.postIfRefused
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** A task the parent picker offers, with its project's name when that differs from the first task's. */
data class ParentChoice(val task: Task, val otherProject: String?)

/**
 * Making an existing task a subtask of another, and taking it out again (cross-app semantics 24;
 * the desktop's `use-subtask-attach.ts`). The rules are [SubtaskAttach]; each relation change is a
 * `subtask` relation on the parent through the repository's offline queue and write gate (24.5),
 * and a project move is the ordinary task update. Every change is said on the app-wide snackbar
 * with Undo, which sends the plan the other way round.
 */
class SubtaskAttacher(
    private val tasks: TaskRepository,
    private val projects: ProjectRepository,
    private val appMessages: AppMessages,
    private val appScope: CoroutineScope,
) {
    /** The world the rules walk: every task the device holds, open and done. */
    private suspend fun world(): SubtaskAttach.World = SubtaskAttach.worldOf(tasks.getAllTasksFlat().first())

    private fun writable(projects: List<Project>): Set<Long> = projects
        .filter { Collaboration.effectivePermission(it.maxPermission.takeIf { p -> p >= 0 }, it.isArchived) >= Permission.WRITE }
        .mapTo(HashSet()) { it.id }

    /**
     * The tasks offered as the parent of [attaching] for [search] (24.3): with nothing typed the
     * first task's project, else every project with that one first.
     */
    suspend fun parentChoices(attaching: List<Long>, search: String, limit: Int = PICKER_LIMIT): List<ParentChoice> {
        if (attaching.isEmpty()) return emptyList()
        val all = projects.getAll().first()
        val world = world()
        val home = world.projectOf(attaching.first())
        val titles = all.associate { it.id to it.title }
        // The open tasks: hidden tasks never reach these lists (the cache marks them).
        val open = tasks.getAllOpenTasksFlat().first()
        return SubtaskAttach.parentCandidates(world, open, attaching, writable(all), search, limit) {
            SubtaskAttach.Candidate(it.id, it.title, it.projectId, it.done)
        }.map { ParentChoice(it, if (it.projectId != home) titles[it.projectId] else null) }
    }

    /** Puts [taskIds] under [parentId], in that order (24.1, 24.2), and says what happened, with Undo. */
    suspend fun attach(taskIds: List<Long>, parentId: Long): SubtaskAttach.ManyPlan {
        val world = world()
        val plan = SubtaskAttach.planAttachMany(world, taskIds, parentId)
        val parent = tasks.getByIds(setOf(parentId)).firstOrNull()
        val parentTitle = parent?.title.orEmpty()
        val moved = plan.plans.size + plan.kept.size
        val refused = plan.refused.size
        if (moved == 0) {
            refusedMessage(plan.refused, parentTitle)?.let(appMessages::post)
            return plan
        }
        val undo = mutableListOf<SubtaskAttach.UndoPlan>()
        for (step in plan.plans) {
            val result = send(step)
            if (result is NetworkResult.Error) {
                appMessages.postIfRefused(result, Res.string.task_attach_failed)
                // What went through before the failure stays; Undo is offered for it.
                if (undo.isNotEmpty()) offerUndo(plan.copy(plans = plan.plans.take(undo.size), kept = emptyList()), undo, parent)
                return plan
            }
            undo += SubtaskAttach.undoAttach(step, world.projectOf(step.task))
        }
        offerUndo(plan, undo, parent)
        return plan
    }

    /** [attach] on the app's scope, for a screen that may close before it is done. */
    fun attachInBackground(taskIds: List<Long>, parentId: Long) {
        appScope.launch { attach(taskIds, parentId) }
    }

    /** [detach] on the app's scope, for a screen that may close before it is done. */
    fun detachInBackground(taskId: Long, parentId: Long) {
        appScope.launch { detach(taskId, parentId) }
    }

    /** "Remove from parent" (24.4): the task stays in its project with its own subtasks. */
    suspend fun detach(taskId: Long, parentId: Long): NetworkResult<Unit> {
        val result = tasks.deleteRelation(parentId, RelationKind.SUBTASK, taskId)
        if (appMessages.postIfRefused(result, Res.string.task_attach_remove_failed)) return result
        val title = tasks.getByIds(setOf(taskId)).firstOrNull()?.title.orEmpty()
        appMessages.post(UiText.Res(Res.string.task_attach_removed, title), UiText.Res(Res.string.task_attach_undo)) {
            appScope.launch {
                val undone = tasks.createRelation(parentId, taskId, RelationKind.SUBTASK)
                appMessages.postIfRefused(undone, Res.string.refused_undo_move)
            }
        }
        return result
    }

    /** One plan in the contract's order: add the new parent, then leave the old ones, then move. */
    private suspend fun send(plan: SubtaskAttach.Plan): NetworkResult<Unit> {
        plan.add?.let { parent ->
            tasks.createRelation(parent, plan.task, RelationKind.SUBTASK).errorOrNull()?.let { return it }
        }
        for (old in plan.remove) {
            tasks.deleteRelation(old, RelationKind.SUBTASK, plan.task).errorOrNull()?.let { return it }
        }
        plan.project?.let { project ->
            tasks.moveToProject(plan.task, project).errorOrNull()?.let { return it }
        }
        return NetworkResult.Success(Unit)
    }

    /** Undo the other way round: the new relation goes, the old parents come back, then the project. */
    private suspend fun sendUndo(undo: SubtaskAttach.UndoPlan): NetworkResult<Unit> {
        undo.remove?.let { parent ->
            tasks.deleteRelation(parent, RelationKind.SUBTASK, undo.task).errorOrNull()?.let { return it }
        }
        for (old in undo.add) {
            tasks.createRelation(old, undo.task, RelationKind.SUBTASK).errorOrNull()?.let { return it }
        }
        undo.project?.let { project ->
            tasks.moveToProject(undo.task, project).errorOrNull()?.let { return it }
        }
        return NetworkResult.Success(Unit)
    }

    private suspend fun offerUndo(plan: SubtaskAttach.ManyPlan, undo: List<SubtaskAttach.UndoPlan>, parent: Task?) {
        val count = plan.plans.size + plan.kept.size
        val parentTitle = parent?.title.orEmpty()
        val projectTitle = parent?.let { p -> projects.getAll().first().firstOrNull { it.id == p.projectId }?.title }
        val intoProject = plan.plans.any { it.project != null }
        val moved = if (intoProject && projectTitle != null) {
            UiText.Plural(Res.plurals.task_attach_moved_to_project, count, listOf(count, parentTitle, projectTitle))
        } else {
            UiText.Plural(Res.plurals.task_attach_moved, count, listOf(count, parentTitle))
        }
        val refused = plan.refused.size
        // Sentences of their own: translated sentences are never joined into one.
        val message = if (refused > 0) sentences(listOf(moved, UiText.Plural(Res.plurals.task_attach_not_moved, refused))) else moved
        appMessages.post(message, UiText.Res(Res.string.task_attach_undo)) {
            appScope.launch {
                for (step in undo) {
                    if (appMessages.postIfRefused(sendUndo(step), Res.string.refused_undo_move)) return@launch
                }
            }
        }
    }

    /** Why nothing moved: the one refusal in words, or how many could not go there. */
    private fun refusedMessage(refused: List<SubtaskAttach.Refused>, parentTitle: String): UiText? {
        val only = refused.singleOrNull()
        return when {
            only?.refusal == SubtaskAttach.Refusal.ALREADY -> UiText.Res(Res.string.task_attach_already, parentTitle)
            only?.refusal == SubtaskAttach.Refusal.CYCLE -> UiText.Res(Res.string.task_attach_loop)
            refused.isNotEmpty() -> UiText.Plural(Res.plurals.task_attach_not_moved, refused.size)
            else -> null
        }
    }

    private fun NetworkResult<*>.errorOrNull(): NetworkResult.Error? = this as? NetworkResult.Error

    private companion object {
        /** How many tasks the picker lists at most. */
        const val PICKER_LIMIT = 50
    }
}
