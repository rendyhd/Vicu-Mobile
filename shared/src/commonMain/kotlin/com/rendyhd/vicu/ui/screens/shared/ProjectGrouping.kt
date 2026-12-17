package com.rendyhd.vicu.ui.screens.shared

import com.rendyhd.vicu.util.GatheredOrder
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.list_group_no_project
import com.rendyhd.vicu.resources.nav_inbox

/** A per-project group of tasks for the Today/Upcoming grouped views (its header is not collapsible). */
data class TaskProjectGroup(
    val projectId: Long,
    val title: UiText,
    val hexColor: String,
    val tasks: List<Task>,
)

/** A project group's title: the project's own, or the words for the Inbox and for a task without one. */
internal fun projectGroupTitle(project: Project?, isInbox: Boolean): UiText = when {
    isInbox -> UiText.Res(Res.string.nav_inbox)
    project != null -> UiText.Raw(project.title)
    else -> UiText.Res(Res.string.list_group_no_project)
}

/** Groups in order of their titles; the Inbox and "No project" by their English words, as before. */
internal fun TaskProjectGroup.sortKey(): String = when (title) {
    is UiText.Raw -> title.value.lowercase()
    else -> if (title == UiText.Res(Res.string.nav_inbox)) "inbox" else "no project"
}

/** The groups with the first one whose rows [change] changes, or null when it changes none. */
internal fun List<TaskProjectGroup>.editRows(change: (List<Task>) -> List<Task>?): List<TaskProjectGroup>? {
    forEachIndexed { index, group ->
        change(group.tasks)?.let { rows -> return toMutableList().also { it[index] = group.copy(tasks = rows) } }
    }
    return null
}

/**
 * Groups tasks by project (one section per project), in each group by [order]: the list's own keys
 * (the due date on Today), then the project's order (contract 12.7). Inbox tasks fall into an
 * "Inbox" group; groups are ordered by title. Used by Today, a label's list and Flagged so they
 * convey project the way Anytime does.
 */
fun buildTaskProjectGroups(
    tasks: List<Task>,
    projects: List<Project>,
    inboxId: Long?,
    order: GatheredOrder,
): List<TaskProjectGroup> {
    val projectsById = projects.associateBy { it.id }
    return tasks
        .filter { it.projectId in projectsById }
        .groupBy { it.projectId }
        .map { (projectId, groupTasks) ->
            val project = projectsById[projectId]
            TaskProjectGroup(
                projectId = projectId,
                title = projectGroupTitle(project, isInbox = inboxId != null && projectId == inboxId),
                hexColor = project?.hexColor.orEmpty(),
                tasks = order.sorted(groupTasks),
            )
        }
        .sortedBy { it.sortKey() }
}
