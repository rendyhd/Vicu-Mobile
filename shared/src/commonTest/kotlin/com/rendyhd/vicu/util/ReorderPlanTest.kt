package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Where a dragged task gets its position, and when the others have to be renumbered (desktop's planMove). */
class ReorderPlanTest {

    private fun task(id: Long, position: Double, due: String = "") =
        Task(id = id, title = "T$id", position = position, dueDate = due)

    private val step = POSITION_STEP

    @Test
    fun `a drop between two tasks lands in the middle and moves nothing else`() {
        // task 2 was dragged between 1 and 3
        val reordered = listOf(task(1, 100.0), task(2, 0.0), task(3, 300.0))

        val plan = planDrop(reordered, taskId = 2)!!

        assertEquals(200.0, plan.moved.position)
        assertEquals(2L, plan.moved.id)
        assertTrue(plan.renumbered.isEmpty())
        assertEquals(listOf(plan.moved), plan.updates)
    }

    @Test
    fun `a drop at the top takes half of the first position`() {
        val plan = planDrop(listOf(task(2, 0.0), task(1, 400.0), task(3, 800.0)), taskId = 2)!!

        assertEquals(200.0, plan.moved.position)
        assertTrue(plan.renumbered.isEmpty())
    }

    @Test
    fun `a drop at the end of tied tasks needs no renumbering`() {
        val plan = planDrop(listOf(task(1, 0.0), task(3, 0.0), task(2, 0.0)), taskId = 2)!!

        assertEquals(step, plan.moved.position)
        assertTrue(plan.renumbered.isEmpty())
    }

    @Test
    fun `a drop at the end goes one step past the last task`() {
        val plan = planDrop(listOf(task(1, 100.0), task(3, 300.0), task(2, 0.0)), taskId = 2)!!

        assertEquals(300.0 + step, plan.moved.position)
        assertTrue(plan.renumbered.isEmpty())
    }

    @Test
    fun `dated neighbours do not anchor a drop`() {
        val dated = task(9, 5_000_000.0, due = "2026-10-08T21:59:59Z")
        // dated rows come first; the dragged task is the first undated one
        val plan = planDrop(listOf(dated, task(2, 0.0), task(1, 400.0)), taskId = 2)!!

        assertEquals(200.0, plan.moved.position, "half of the first undated position, not of the dated row's")
    }

    @Test
    fun `a dated row below does not anchor a drop`() {
        val dated = task(9, 5.0, due = "2026-10-08T21:59:59Z")
        val plan = planDrop(listOf(task(1, 400.0), task(2, 0.0), dated), taskId = 2)!!

        assertEquals(400.0 + step, plan.moved.position, "the end of the undated rows, not the middle of 400 and 5")
    }

    // --- in the project's own list, when the rows on screen are only some of it (contract 12.7) ---

    private val project = listOf(task(1, 100.0), task(2, 200.0), task(3, 300.0), task(4, 400.0), task(5, 500.0))

    private fun rows(vararg ids: Long) = ids.map { id -> task(id, 0.0) }

    @Test
    fun `from further down it goes directly before the row below it`() {
        assertEquals(listOf(PositionUpdate(5, 250.0)), planDropInProject(project, rows(1, 5, 3), taskId = 5)!!.updates)
    }

    @Test
    fun `from further up it goes directly after the row above it`() {
        assertEquals(listOf(PositionUpdate(1, 350.0)), planDropInProject(project, rows(3, 1, 5), taskId = 1)!!.updates)
    }

    @Test
    fun `a task that already lies between the two keeps its position`() {
        assertEquals(listOf(PositionUpdate(3, 300.0)), planDropInProject(project, rows(1, 3, 5), taskId = 3)!!.updates)
    }

    @Test
    fun `a row the project's list does not hold says nothing about the place`() {
        // 9 was completed on another device after the list was drawn.
        assertEquals(listOf(PositionUpdate(4, 50.0)), planDropInProject(project, rows(9, 4, 1), taskId = 4)!!.updates)
        assertNull(planDropInProject(project, rows(1, 9), taskId = 9))
    }

    @Test
    fun `without room every task of the project that counts is spread - also the ones not shown`() {
        val tied = listOf(task(1, 0.0), task(2, 0.0), task(3, 0.0), task(4, 7.0, due = "2026-10-08T21:59:59Z"))

        val plan = planDropInProject(tied, rows(3, 1), taskId = 3)!!

        assertEquals(listOf(PositionUpdate(1, 2 * step), PositionUpdate(2, 3 * step), PositionUpdate(3, step)), plan.updates)
    }

    @Test
    fun `tasks that share a position are spread apart in their new order`() {
        // Every task moved into a project has position 0: the middle of two zeros tells them apart not at all.
        val reordered = listOf(task(1, 0.0), task(2, 0.0), task(3, 0.0))

        val plan = planDrop(reordered, taskId = 2)!!

        assertEquals(2 * step, plan.moved.position)
        assertEquals(listOf(1L to step, 3L to 3 * step), plan.renumbered.map { it.id to it.position })
        assertEquals(plan.renumbered + plan.moved, plan.updates, "the others first, the dragged task last")
    }

    @Test
    fun `renumbering only lists the tasks whose position changes`() {
        val reordered = listOf(task(1, step), task(2, 0.0), task(3, 0.5), task(4, 3 * step))

        val plan = planDrop(reordered, taskId = 2)!!

        // 3 and 4 have no room between task 1 and 3: 2 -> 2 steps, 3 -> 3 steps, 4 -> 4 steps
        assertEquals(2 * step, plan.moved.position)
        assertEquals(listOf(3L to 3 * step, 4L to 4 * step), plan.renumbered.map { it.id to it.position })
    }

    @Test
    fun `renumbering skips dated tasks`() {
        val dated = task(9, 7.0, due = "2026-10-08T21:59:59Z")
        val plan = planDrop(listOf(dated, task(1, 0.0), task(2, 0.0)), taskId = 1)!!

        assertEquals(step, plan.moved.position)
        assertEquals(listOf(2L to 2 * step), plan.renumbered.map { it.id to it.position })
    }

    @Test
    fun `only the tasks with the same due date anchor a dated drop`() {
        val due = "2026-10-08T21:59:59Z"
        val earlier = task(9, 900.0, due = "2026-10-01T21:59:59Z")
        val undated = task(8, 10.0)

        val top = planDrop(listOf(earlier, task(2, 0.0, due), task(1, 400.0, due), undated), taskId = 2)!!
        val end = planDrop(listOf(earlier, task(1, 400.0, due), task(2, 0.0, due), undated), taskId = 2)!!

        assertEquals(listOf(PositionUpdate(2, 200.0)), top.updates)
        assertEquals(listOf(PositionUpdate(2, 400.0 + step)), end.updates)
    }

    @Test
    fun `renumbering tasks with the same due date leaves the others alone`() {
        val due = "2026-10-08T21:59:59Z"
        val plan = planDrop(listOf(task(9, 0.0, "2026-10-01T21:59:59Z"), task(2, 0.0, due), task(1, 0.0, due), task(8, 0.0)), taskId = 2)!!

        assertEquals(listOf(PositionUpdate(1, 2 * step), PositionUpdate(2, step)), plan.updates)
    }

    @Test
    fun `nothing is dropped in a sorted order - nor a task that is not listed`() {
        assertNull(planDrop(listOf(task(1, 1.0), task(2, 2.0)), taskId = 1, order = TaskOrder.PRIORITY))
        assertNull(planDrop(listOf(task(1, 1.0)), taskId = 99))
    }

    @Test
    fun `a lone task gets the first slot`() {
        val plan = planDrop(listOf(task(1, 0.0)), taskId = 1)!!

        assertEquals(step, plan.moved.position)
    }

    // --- the same plan for anything with a position (the drawer's projects) ---

    private fun item(id: Long, position: Double) = PositionedId(id, position)

    @Test
    fun `any ordered items get the same plan as tasks`() {
        val plan = planDropAmong(listOf(item(1, 100.0), item(2, 0.0), item(3, 300.0)), movedId = 2)!!

        assertEquals(PositionUpdate(2, 200.0), plan.moved)
        assertTrue(plan.renumbered.isEmpty())
    }

    @Test
    fun `items at the top and at the end follow the same rules`() {
        assertEquals(200.0, planDropAmong(listOf(item(2, 0.0), item(1, 400.0)), movedId = 2)!!.moved.position)
        assertEquals(300.0 + step, planDropAmong(listOf(item(1, 300.0), item(2, 0.0)), movedId = 2)!!.moved.position)
    }

    @Test
    fun `items that share a position are spread apart`() {
        val plan = planDropAmong(listOf(item(1, 0.0), item(2, 0.0), item(3, 0.0)), movedId = 2)!!

        assertEquals(2 * step, plan.moved.position)
        assertEquals(listOf(1L to step, 3L to 3 * step), plan.renumbered.map { it.id to it.position })
    }

    @Test
    fun `items less than a gap apart are renumbered too`() {
        val plan = planDropAmong(listOf(item(1, 1.0), item(2, 0.0), item(3, 1.5)), movedId = 2)!!

        assertEquals(2 * step, plan.moved.position)
        assertEquals(listOf(1L to step, 3L to 3 * step), plan.renumbered.map { it.id to it.position })
    }

    @Test
    fun `an item that is not in the list cannot be dropped`() {
        assertNull(planDropAmong(listOf(item(1, 1.0)), movedId = 99))
        assertNull(planDropAmong(emptyList(), movedId = 1))
    }
}
