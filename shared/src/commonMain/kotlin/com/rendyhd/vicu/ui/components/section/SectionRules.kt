package com.rendyhd.vicu.ui.components.section

import com.rendyhd.vicu.domain.model.Task

// Small rules of the grouped lists (Today, Upcoming, Anytime, Tag, Flagged): what a header counts
// and when a group gets one. The same rules as the desktop `lib/list-sections.ts`.

/**
 * The tasks of a group that are still open: the number a header shows, so it drops as soon as one
 * is completed. [completedIds] are rows kept on screen after completing them (`CompletionHold`).
 */
fun openCount(tasks: List<Task>, completedIds: Set<Long> = emptySet()): Int =
    tasks.count { !it.done && it.id !in completedIds }

/**
 * Every non-empty project group gets a header, including a group of one task. [size] is the
 * number of tasks in the group, finished ones included, so completing a task never makes its
 * header vanish under the finger.
 */
fun showsGroupHeader(size: Int): Boolean = size > 0

/** The project a row names on its meta line when listed without a project header (e.g. a project's Completed list). */
data class ProjectMeta(val title: String, val hexColor: String)
