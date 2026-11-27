package com.rendyhd.vicu.ui.components.task

import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_move_up
import com.rendyhd.vicu.resources.common_move_down
import com.rendyhd.vicu.resources.common_complete
import com.rendyhd.vicu.resources.task_action_reopen
import com.rendyhd.vicu.resources.editor_quick_due_today
import com.rendyhd.vicu.resources.editor_quick_due_tomorrow
import com.rendyhd.vicu.resources.task_priority_description_urgent
import com.rendyhd.vicu.resources.task_priority_description_do_now
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.ui.theme.VicuDarkColors
import com.rendyhd.vicu.ui.theme.VicuLightColors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a screen reader and a colour-blind user get from a task row. */
class TaskRowSemanticsTest {

    @Test
    fun `an open task can be completed and scheduled for today or tomorrow`() {
        assertEquals(
            listOf(TaskRowAction.COMPLETE, TaskRowAction.DUE_TODAY, TaskRowAction.DUE_TOMORROW),
            taskRowActions(done = false, canSchedule = true),
        )
    }

    @Test
    fun `a row that can be moved offers Move up and Move down after the others`() {
        assertEquals(
            listOf(
                TaskRowAction.COMPLETE, TaskRowAction.DUE_TODAY, TaskRowAction.DUE_TOMORROW,
                TaskRowAction.MOVE_UP, TaskRowAction.MOVE_DOWN,
            ),
            taskRowActions(done = false, canSchedule = true, canMoveUp = true, canMoveDown = true),
        )
        assertEquals(
            listOf(TaskRowAction.COMPLETE, TaskRowAction.MOVE_DOWN),
            taskRowActions(done = false, canSchedule = false, canMoveDown = true),
            "the first row of a list cannot move up",
        )
        assertEquals(Res.string.common_move_up, TaskRowAction.MOVE_UP.label)
        assertEquals(Res.string.common_move_down, TaskRowAction.MOVE_DOWN.label)
    }

    @Test
    fun `a row that cannot be moved offers no move`() {
        val actions = taskRowActions(done = false, canSchedule = true)
        assertTrue(TaskRowAction.MOVE_UP !in actions && TaskRowAction.MOVE_DOWN !in actions)
    }

    @Test
    fun `a done task can only be reopened`() {
        assertEquals(listOf(TaskRowAction.REOPEN), taskRowActions(done = true, canSchedule = true))
    }

    @Test
    fun `without a scheduler only the completion action is offered`() {
        assertEquals(listOf(TaskRowAction.COMPLETE), taskRowActions(done = false, canSchedule = false))
    }

    @Test
    fun `the action labels say what they do`() {
        assertEquals(Res.string.common_complete, TaskRowAction.COMPLETE.label)
        assertEquals(Res.string.task_action_reopen, TaskRowAction.REOPEN.label)
        assertEquals(Res.string.editor_quick_due_today, TaskRowAction.DUE_TODAY.label)
        assertEquals(Res.string.editor_quick_due_tomorrow, TaskRowAction.DUE_TOMORROW.label)
    }

    @Test
    fun `every priority that is marked is also described`() {
        for (priority in 0..7) {
            assertEquals(priorityMarkKind(priority) == null, priorityDescription(priority) == null, "priority $priority")
        }
        assertEquals(Res.string.task_priority_description_urgent, priorityDescription(4))
        assertEquals(Res.string.task_priority_description_do_now, priorityDescription(5))
    }

    @Test
    fun `priority colours are the roles - distinct between levels in both themes`() {
        for ((name, colors) in listOf("light" to VicuLightColors, "dark" to VicuDarkColors)) {
            val colours = (1..4).map { priorityMarkColor(it, colors) }
            assertEquals(4, colours.toSet().size, name)
            assertEquals(colors.priorityLow, priorityMarkColor(1, colors), name)
            assertEquals(colors.priorityUrgent, priorityMarkColor(4, colors), name)
            assertEquals(colors.priorityUrgent, priorityMarkColor(5, colors), name)
        }
        assertNull(priorityMarkColor(0, VicuLightColors))
    }

    @Test
    fun `a tapped target is at least 48 dp`() {
        assertTrue(MIN_TOUCH_TARGET >= 48.dp)
    }
}
