package com.rendyhd.vicu.ui.screens.shared

import com.rendyhd.vicu.data.repository.InMemorySyncedEntries
import com.rendyhd.vicu.data.repository.TaskOrderPreferences
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskOrder
import com.rendyhd.vicu.domain.model.TaskOrderSettings
import com.rendyhd.vicu.ui.FakeTaskRepository
import com.rendyhd.vicu.util.GatheredOrder
import com.rendyhd.vicu.util.ListSort
import com.rendyhd.vicu.util.MutableTimeSource
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.PositionUpdate
import com.rendyhd.vicu.util.ProjectOrders
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Dragging rows on the lists that gather tasks from projects, and reading the projects' positions (contract 12.7). */
@OptIn(ExperimentalCoroutinesApi::class)
class GatheredListsTest {

    private val home = Project(id = 10, title = "Home")
    private val garden = Project(id = 20, title = "Garden")
    private val today = "2026-10-07T21:59:59Z"
    private val yesterday = "2026-10-06T21:59:59Z"

    private data class State(val tasks: List<Task>, val order: GatheredOrder, val error: String? = null)

    private val byDate = GatheredOrder(ListSort.DUE_DATE, ProjectOrders.of(TaskOrderSettings(), listOf(home, garden)))

    private fun task(id: Long, position: Double, due: String = today, project: Long = 10) =
        Task(id = id, title = "T$id", projectId = project, dueDate = due, position = position)

    private class Rig(val tasks: FakeTaskRepository, val time: MutableTimeSource, val lists: GatheredLists, val state: MutableStateFlow<State>, val rows: GatheredRows<State>) {
        val ids get() = state.value.tasks.map { it.id }
    }

    /** A list showing [shown] of the [stored] tasks, whose positions the server has as stored. */
    private fun TestScope.rig(stored: List<Task>, order: GatheredOrder = byDate, shown: List<Task> = stored): Rig {
        val tasks = FakeTaskRepository()
        stored.forEach(tasks::put)
        tasks.listPositions = stored.associate { it.id to it.position }
        val time = MutableTimeSource(Instant.parse("2026-10-07T08:00:00Z"))
        val lists = GatheredLists(tasks, time = time)
        val state = MutableStateFlow(State(order.sorted(shown), order))
        val rows = lists.rows(
            scope = backgroundScope,
            state = state,
            orderOf = { it.order },
            edit = { change -> change(this.tasks)?.let { copy(tasks = it) } },
            onError = { failure -> state.value = state.value.copy(error = failure.message) },
        )
        return Rig(tasks, time, lists, state, rows)
    }

    // --- a drag ---

    @Test
    fun `a task dropped among those of its date gets its place in its project`() = runTest {
        val rig = rig(listOf(task(1, 100.0), task(2, 200.0), task(3, 300.0)))

        assertTrue(rig.rows.moved(3, 2))
        rig.rows.dropped(3)
        runCurrent()

        assertEquals(listOf(1L, 3L, 2L), rig.ids)
        assertEquals(listOf(10L to listOf(PositionUpdate(3, 150.0))), rig.tasks.appliedPositions)
    }

    @Test
    fun `a task does not pass one of another date or another project`() = runTest {
        val rig = rig(listOf(task(1, 100.0, due = yesterday), task(2, 200.0), task(3, 300.0, project = 20)))

        assertEquals(listOf(1L, 3L, 2L), rig.ids)
        assertFalse(rig.rows.moved(2, 1))
        assertFalse(rig.rows.moved(2, 3))
        assertEquals(listOf(1L, 3L, 2L), rig.ids)
    }

    @Test
    fun `rows that are not shown count for the place in the project`() = runTest {
        // 2 has the same date and lies between the two that the list (a label's, say) shows.
        val stored = listOf(task(1, 100.0), task(2, 200.0), task(3, 300.0))
        val rig = rig(stored, shown = listOf(stored[0], stored[2]))

        rig.rows.moved(1, 3)
        rig.rows.dropped(1)
        runCurrent()

        assertEquals(listOf(10L to listOf(PositionUpdate(1, 300.0 + 65_536.0))), rig.tasks.appliedPositions, "after 3, which is after 2")
    }

    @Test
    fun `at the top of its date in a manual project the task above says nothing about the place`() = runTest {
        val manual = GatheredOrder(ListSort.DUE_DATE, ProjectOrders(TaskOrderSettings(global = TaskOrder.MANUAL), titles = mapOf(10L to "Home")))
        val rig = rig(listOf(task(1, 100.0), task(2, 200.0), task(3, 300.0, due = yesterday), task(4, 400.0)), manual)
        assertEquals(listOf(3L, 1L, 2L, 4L), rig.ids)

        rig.rows.moved(2, 1)
        rig.rows.dropped(2)
        runCurrent()

        assertEquals(listOf(10L to listOf(PositionUpdate(2, 50.0))), rig.tasks.appliedPositions)
    }

    @Test
    fun `Move up and Move down store the same as a drag`() = runTest {
        val rig = rig(listOf(task(1, 100.0), task(2, 200.0)))

        assertFalse(rig.rows.step(1, -1), "already the first")
        assertTrue(rig.rows.step(1, 1))
        runCurrent()

        assertEquals(listOf(2L, 1L), rig.ids)
        assertEquals(listOf(10L to listOf(PositionUpdate(1, 200.0 + 65_536.0))), rig.tasks.appliedPositions)
    }

    @Test
    fun `a refused drop says why and has the list drawn again`() = runTest {
        val rig = rig(listOf(task(1, 100.0), task(2, 200.0)))
        rig.tasks.positionResult = NetworkResult.Error("Could not save the new order")
        var drawn = 0
        backgroundScope.launch { rig.rows.settings.collect { drawn++ } }
        runCurrent()
        assertEquals(1, drawn)

        rig.rows.moved(2, 1)
        rig.rows.dropped(2)
        runCurrent()

        assertEquals("Could not save the new order", rig.state.value.error)
        assertEquals(2, drawn)
    }

    // --- positions ---

    @Test
    fun `only projects with tasks a position tells apart are read - once while fresh`() = runTest {
        val rig = rig(listOf(task(1, 100.0), task(2, 200.0), task(3, 300.0, project = 20)))

        rig.rows.shows(rig.state.value.tasks, byDate)
        runCurrent()
        assertEquals(listOf(10L), rig.tasks.positionRefreshes, "the one task of Garden has nothing to be compared with")

        rig.rows.shows(rig.state.value.tasks.toList() + task(4, 400.0, due = yesterday), byDate)
        runCurrent()
        assertEquals(listOf(10L), rig.tasks.positionRefreshes)

        rig.time.advance(6.minutes)
        rig.rows.shows(rig.state.value.tasks.toList(), byDate)
        runCurrent()
        assertEquals(listOf(10L, 10L), rig.tasks.positionRefreshes)
    }

    @Test
    fun `a task without a known position is asked for once - and all again by hand`() = runTest {
        val rig = rig(listOf(task(1, 100.0), task(2, 200.0)))
        rig.rows.shows(rig.state.value.tasks, byDate)
        runCurrent()

        val added = rig.state.value.tasks + task(9, 0.0)
        rig.rows.shows(added, byDate)
        runCurrent()
        rig.rows.shows(added.toList(), byDate)
        runCurrent()
        assertEquals(listOf(10L, 10L), rig.tasks.positionRefreshes, "once for the list, once for the new task")

        rig.rows.readAgain()
        assertEquals(listOf(10L, 10L, 10L), rig.tasks.positionRefreshes)
    }

    @Test
    fun `without a connection the reading stops and is tried again with the next change`() = runTest {
        val stored = listOf(task(1, 100.0), task(2, 200.0), task(3, 100.0, project = 20), task(4, 200.0, project = 20))
        val rig = rig(stored)
        rig.tasks.positionRefreshResult = NetworkResult.Error("offline", offline = true)

        rig.rows.shows(rig.state.value.tasks, byDate)
        runCurrent()
        assertEquals(1, rig.tasks.positionRefreshes.size)

        rig.tasks.positionRefreshResult = NetworkResult.Success(Unit)
        rig.rows.shows(rig.state.value.tasks.toList(), byDate)
        runCurrent()
        assertEquals(3, rig.tasks.positionRefreshes.size)
    }

    @Test
    fun `the lists follow the synced task orders`() = runTest {
        val orders = TaskOrderPreferences(InMemorySyncedEntries())
        val lists = GatheredLists(FakeTaskRepository(), orders)
        orders.setProjectOrder(10, TaskOrder.TITLE)

        assertEquals(TaskOrder.TITLE, lists.settings.first().orderFor(10, emptyMap()))
    }

    @Test
    fun `row keys are read back to the task - and headers are not tasks`() {
        assertEquals(7L, taskIdOfKey(7L))
        assertEquals(7L, taskIdOfKey(taskRowKey(7)))
        assertEquals(null, taskIdOfKey("header_7"))
        assertEquals(null, taskIdOfKey("promise_7"))
    }
}
