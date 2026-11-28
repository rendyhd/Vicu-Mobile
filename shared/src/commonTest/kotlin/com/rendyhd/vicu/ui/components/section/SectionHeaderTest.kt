package com.rendyhd.vicu.ui.components.section

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.section_collapsed
import com.rendyhd.vicu.resources.section_description
import com.rendyhd.vicu.resources.section_expanded
import com.rendyhd.vicu.domain.model.Task
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a screen reader hears for a section header, and what a header counts. */
class SectionHeaderTest {

    private fun task(id: Long, done: Boolean = false) = Task(id = id, title = "T$id", done = done)

    @Test
    fun `a header is announced by its name and the open tasks it holds`() {
        assertEquals(UiText.Plural(Res.plurals.section_description, 4, listOf("Work", 4)), sectionDescription("Work", 4))
        assertEquals(UiText.Plural(Res.plurals.section_description, 1, listOf("Work", 1)), sectionDescription("Work", 1))
    }

    @Test
    fun `an empty or uncounted header is announced by its name alone`() {
        assertEquals(UiText.Raw("Work"), sectionDescription("Work", 0))
        assertEquals(UiText.Raw("Completed"), sectionDescription("Completed", null))
    }

    @Test
    fun `the state is expanded or collapsed`() {
        assertEquals(UiText.Res(Res.string.section_expanded), sectionStateDescription(true))
        assertEquals(UiText.Res(Res.string.section_collapsed), sectionStateDescription(false))
    }

    @Test
    fun `the count is the open tasks and drops when one is completed`() {
        val group = listOf(task(1), task(2), task(3))
        assertEquals(3, openCount(group))
        // A row completed on this screen stays in the list for a moment; it no longer counts.
        assertEquals(2, openCount(group, completedIds = setOf(2L)))
        assertEquals(2, openCount(listOf(task(1), task(2), task(3, done = true))))
    }

    @Test
    fun `a group of one task gets no header - however many of its tasks are finished`() {
        assertFalse(showsGroupHeader(0))
        assertFalse(showsGroupHeader(1))
        assertTrue(showsGroupHeader(2))
        // The size includes finished tasks, so completing one of two never removes the header.
        val group = listOf(task(1), task(2))
        assertTrue(showsGroupHeader(group.size))
        assertEquals(1, openCount(group, completedIds = setOf(1L)))
    }
}
