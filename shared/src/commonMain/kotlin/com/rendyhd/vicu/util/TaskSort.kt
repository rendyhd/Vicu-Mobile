package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskOrder
import kotlin.time.Instant

/**
 * Sorts a project's task list in [order], by the rules both apps share
 * (docs/cross-app-semantics-v1.md, section 12.2): due and created dates compared as instants,
 * titles lowercased, and every order ending with the position and then the task id, so equal rows
 * land in the same place on every device. The default ([TaskOrder.DUE_DATE_FIRST]) is the desktop's
 * order: dated tasks first by due date, then the undated ones in manual order.
 */
fun sortProjectTasks(tasks: List<Task>, order: TaskOrder = TaskOrder.DEFAULT): List<Task> =
    tasks.sortedWith(taskComparator(order, rememberedInstants()))

/** The comparator behind [sortProjectTasks]; [instantOf] reads a date, as [rememberedInstants] for a whole list. */
fun taskComparator(order: TaskOrder, instantOf: (String) -> Instant? = DateUtils::parseIsoDate): Comparator<Task> {
    // Earlier first, two undated rows equal and after every dated one.
    val byDue = compareBy<Task, Instant?>(nullsLast()) { dueOf(it, instantOf) }
    val createdKnownFirst = compareBy<Task> { instantOf(it.created) == null }
    return when (order) {
        TaskOrder.DUE_DATE_FIRST -> byDue.then(manual)
        TaskOrder.DUE_DATE_THEN_PRIORITY -> byDue.then(byPriority).then(manual)
        TaskOrder.MANUAL -> manual
        TaskOrder.PRIORITY -> byPriority.then(byDue).then(manual)
        TaskOrder.TITLE -> compareBy<Task> { it.title.lowercase() }.then(manual)
        TaskOrder.NEWEST -> createdKnownFirst.thenByDescending { instantOf(it.created) }.then(manual)
        TaskOrder.OLDEST -> createdKnownFirst.thenBy { instantOf(it.created) }.then(manual)
    }
}

private val NULL_DATE: Instant = Instant.parse("0001-01-01T00:00:00Z")

/** The due date as an instant, or null for no due date (blank, the null date, unreadable). */
private fun dueOf(t: Task, instantOf: (String) -> Instant? = DateUtils::parseIsoDate): Instant? =
    instantOf(t.dueDate)?.takeIf { it > NULL_DATE }

/** True when [t] has a due date (section 12.2): what puts it among the dated rows. */
internal fun isDatedTask(t: Task): Boolean = dueOf(t) != null

/** True when the due date does not tell [a] and [b] apart: the same instant, or none on both. */
internal fun haveSameDue(a: Task, b: Task): Boolean = dueOf(a) == dueOf(b)

/** Vikunja priorities run 0 (unset) to 5 (do now): the highest first. */
private val byPriority: Comparator<Task> = compareByDescending { it.priority }

/** The manual order: the position in the project's list view, then the id. */
private val manual: Comparator<Task> = compareBy<Task> { it.position }.thenBy { it.id }
