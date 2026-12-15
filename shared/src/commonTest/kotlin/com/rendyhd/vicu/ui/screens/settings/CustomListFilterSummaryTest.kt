package com.rendyhd.vicu.ui.screens.settings

import com.rendyhd.vicu.domain.model.CustomList
import com.rendyhd.vicu.domain.model.CustomListFilter
import com.rendyhd.vicu.i18n.UiText
import kotlin.test.Test
import kotlin.test.assertEquals

/** The one-line summary under a custom list in Settings says how the list is filtered. */
class CustomListFilterSummaryTest {

    /** The parts as the catalog names them: the string's name, with its arguments. No resource is read in a unit test. */
    private fun summaryOf(list: CustomList): String = filterSummaryParts(list).joinToString(" | ") { part ->
        when (part) {
            is UiText.Raw -> part.value
            is UiText.Res -> part.id.key.removePrefix("settings_filter_") +
                if (part.args.isEmpty()) "" else part.args.joinToString(",", "(", ")")
            is UiText.Plural -> part.id.key
        }
    }

    private fun summary(filter: CustomListFilter) = summaryOf(CustomList(id = "a", name = "A", filter = filter))

    @Test
    fun `a list without conditions has no summary`() {
        assertEquals("", summary(CustomListFilter()))
    }

    @Test
    fun `a window that includes overdue tasks says only the window`() {
        assertEquals("window_today", summary(CustomListFilter(dueDateFilter = "today")))
        assertEquals("window_today", summary(CustomListFilter(dueDateFilter = "today", includeOverdue = true)))
    }

    @Test
    fun `excluded overdue tasks are mentioned for the windows the switch applies to`() {
        assertEquals("window_today | excl_overdue", summary(CustomListFilter(dueDateFilter = "today", includeOverdue = false)))
        assertEquals(
            "window_this_week | excl_overdue",
            summary(CustomListFilter(dueDateFilter = "this_week", includeOverdue = false)),
        )
        assertEquals(
            "window_this_month | excl_overdue",
            summary(CustomListFilter(dueDateFilter = "this_month", includeOverdue = false)),
        )
    }

    @Test
    fun `the switch is not mentioned where it has no effect`() {
        for (window in listOf("all", "overdue", "has_due_date", "no_due_date")) {
            val expected = if (window == "all") "" else "window_$window"
            assertEquals(expected, summary(CustomListFilter(dueDateFilter = window, includeOverdue = false)), window)
        }
    }

    @Test
    fun `the overdue note sits with the window among the other conditions`() {
        val filter = CustomListFilter(
            dueDateFilter = "this_week",
            includeOverdue = false,
            projectIds = listOf(1L, 2L),
            labelIds = listOf(3L),
            includeDone = true,
        )
        assertEquals("window_this_week | excl_overdue | projects(2) | labels(1) | incl_done", summary(filter))
    }

    @Test
    fun `the summary names the collaboration and activity conditions`() {
        val list = CustomList(
            id = "a",
            name = "A",
            filter = CustomListFilter(assigned = "me", comments = "unread", sharedOnly = true, changedWithinDays = 7),
        )
        assertEquals("assigned_me | unread_comments | shared_only | changed_days(7)", summaryOf(list))
        assertEquals("changed_today", summaryOf(list.copy(filter = CustomListFilter(changedWithinDays = 1))))
        assertEquals("", summaryOf(list.copy(filter = CustomListFilter(assigned = "team", changedWithinDays = 0))))
    }

    @Test
    fun `a rule is named and one that decides done leaves out incl done`() {
        assertEquals("rule", summary(CustomListFilter(includeDone = true, rule = "done = false && priority >= 3")))
        assertEquals("rule | incl_done", summary(CustomListFilter(includeDone = true, rule = "priority >= 3")))
        assertEquals("rule", summary(CustomListFilter(rule = "priority >= 3")))
        // A rule that does not read says nothing about done.
        assertEquals("rule | incl_done", summary(CustomListFilter(includeDone = true, rule = "done =")))
        assertEquals("incl_done", summary(CustomListFilter(includeDone = true, rule = "  ")))
    }

    @Test
    fun `subprojects and categories and excluded subtasks appear in the summary`() {
        assertEquals(
            "projects(2) | incl_subprojects | categories(1) | excl_subtasks",
            summary(
                CustomListFilter(
                    projectIds = listOf(1L, 2L),
                    includeSubprojects = true,
                    categoryIds = listOf("work"),
                    excludeSubtasks = true,
                ),
            ),
        )
        assertEquals(
            "projects(1) | excl_subprojects",
            summary(
                CustomListFilter(
                    projectIds = listOf(1L),
                    projectFilterMode = "exclude",
                    includeSubprojects = true,
                ),
            ),
        )
        // includeSubprojects without projects is not mentioned.
        assertEquals("", summary(CustomListFilter(includeSubprojects = true)))
    }
}
