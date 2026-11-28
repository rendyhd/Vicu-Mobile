package com.rendyhd.vicu.ui.screens.project

import androidx.lifecycle.SavedStateHandle
import com.rendyhd.vicu.data.local.BehaviorPrefsStore
import com.rendyhd.vicu.data.local.ProjectSectionPrefsStore
import com.rendyhd.vicu.data.repository.InMemorySyncedEntries
import com.rendyhd.vicu.data.repository.TaskOrderPreferences
import com.rendyhd.vicu.data.repository.InMemoryPreferencesDataStore
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.ui.FakeLabelRepository
import com.rendyhd.vicu.ui.FakeProjectRepository
import com.rendyhd.vicu.ui.FakeTaskRepository
import com.rendyhd.vicu.ui.fakeScreenRefresher
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.PositionUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import com.rendyhd.vicu.data.local.ReviewPrefsStore
import com.rendyhd.vicu.ui.screens.shared.testProjectActions
import com.rendyhd.vicu.util.AppMessages

/**
 * What the Project screen keeps and what it drops when its lists emit again: an error that is
 * waiting to be shown stays, one that only described the project's old state goes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProjectViewModelStateTest {

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun resetMain() {
        Dispatchers.resetMain()
    }

    private class Rig(projects: List<Project>) {
        val tasks = FakeTaskRepository()
        val projects = FakeProjectRepository(projects)
        val labels = FakeLabelRepository()

        fun viewModel() = ProjectViewModel(
            savedStateHandle = SavedStateHandle(mapOf("projectId" to 1L)),
            taskRepository = tasks,
            projectRepository = projects,
            labelRepository = labels,
            refresher = fakeScreenRefresher(tasks, projects, labels),
            behaviorPrefsStore = BehaviorPrefsStore(InMemoryPreferencesDataStore()),
            projectSectionPrefsStore = ProjectSectionPrefsStore(InMemoryPreferencesDataStore()),
            taskOrderPreferences = TaskOrderPreferences(InMemorySyncedEntries()),
            projectActions = testProjectActions(projects),
            reviewPrefsStore = ReviewPrefsStore(InMemoryPreferencesDataStore()),
            appMessages = AppMessages(),
        )
    }

    @Test
    fun `moving a task one place stores the position a drag to that slot would`() = runTest {
        val rig = Rig(listOf(Project(id = 1, title = "Project")))
        rig.tasks.put(Task(id = 5, title = "A", projectId = 1, position = 100.0))
        rig.tasks.put(Task(id = 6, title = "B", projectId = 1, position = 200.0))
        rig.tasks.put(Task(id = 7, title = "C", projectId = 1, position = 300.0))
        val vm = rig.viewModel()
        runCurrent()
        assertEquals(listOf(5L, 6L, 7L), vm.uiState.value.unsectionedTasks.map { it.id })

        assertTrue(vm.moveTaskBy(7, offset = -1))
        runCurrent()

        assertEquals(listOf(5L, 7L, 6L), vm.uiState.value.unsectionedTasks.map { it.id })
        assertEquals(listOf(1L to listOf(PositionUpdate(7, 150.0))), rig.tasks.appliedPositions)
        assertFalse(vm.moveTaskBy(5, offset = -1), "the first task cannot move up")
        assertFalse(vm.moveTaskBy(99, offset = 1), "a task that is not on the screen")
    }

    @Test
    fun `picked labels narrow the page and its sections, and Show all brings everything back`() = runTest {
        val rig = Rig(listOf(Project(id = 1, title = "Trip"), Project(id = 2, title = "Bookings", parentProjectId = 1)))
        val booking = Label(id = 30, title = "Booking")
        val errand = Label(id = 31, title = "Errand")
        rig.tasks.put(Task(id = 5, title = "Book flights", projectId = 1, position = 100.0, labels = listOf(booking)))
        rig.tasks.put(Task(id = 6, title = "Buy adapter", projectId = 1, position = 200.0, labels = listOf(errand)))
        rig.tasks.put(Task(id = 7, title = "Day plan", projectId = 1, position = 300.0))
        rig.tasks.put(Task(id = 8, title = "Reserve hotel", projectId = 2, position = 100.0, labels = listOf(booking)))
        val vm = rig.viewModel()
        runCurrent()
        assertEquals(listOf(30L to 2, 31L to 1), vm.uiState.value.labelChoices.map { it.label.id to it.count })

        vm.toggleLabel(errand)
        runCurrent()
        var state = vm.uiState.value
        assertEquals(listOf(6L), state.unsectionedTasks.map { it.id })
        assertTrue(state.sections.isEmpty(), "a section without such a task is not drawn")
        assertEquals(3, state.labelHidden)
        assertEquals(setOf(31L), state.pickedLabels)
        assertEquals(listOf(30L to 2, 31L to 1), state.labelChoices.map { it.label.id to it.count }, "picking does not change the counts")

        vm.toggleLabel(booking)
        runCurrent()
        state = vm.uiState.value
        assertEquals(listOf(5L, 6L), state.unsectionedTasks.map { it.id })
        assertEquals(listOf(8L), state.sections.single().tasks.map { it.id })
        assertEquals(1, state.labelHidden)

        vm.clearLabels()
        runCurrent()
        state = vm.uiState.value
        assertEquals(listOf(5L, 6L, 7L), state.unsectionedTasks.map { it.id })
        assertEquals(0, state.labelHidden)
        assertTrue(state.pickedLabels.isEmpty())
    }

    private fun Rig.abc() {
        tasks.put(Task(id = 5, title = "A", projectId = 1, position = 100.0))
        tasks.put(Task(id = 6, title = "B", projectId = 1, position = 200.0))
        tasks.put(Task(id = 7, title = "C", projectId = 1, position = 300.0))
    }

    @Test
    fun `opening the screen reads the order of its list once`() = runTest {
        val rig = Rig(listOf(Project(id = 1, title = "Project")))
        rig.abc()
        val vm = rig.viewModel()
        runCurrent()
        assertEquals(listOf(1L), rig.tasks.positionRefreshes)

        rig.tasks.put(Task(id = 8, title = "D", projectId = 1, position = 400.0))
        runCurrent()

        assertEquals(listOf(1L), rig.tasks.positionRefreshes, "a change does not read it again")
        assertEquals(4, vm.uiState.value.unsectionedTasks.size)
    }

    @Test
    fun `a task with no known position reads the list again - once however often the lists emit`() = runTest {
        val rig = Rig(listOf(Project(id = 1, title = "Project")))
        rig.abc()
        rig.viewModel()
        runCurrent()

        rig.tasks.put(Task(id = 8, title = "From another device", projectId = 1))
        runCurrent()
        rig.tasks.put(Task(id = 9, title = "Known", projectId = 1, position = 900.0))
        runCurrent()

        assertEquals(listOf(1L, 1L), rig.tasks.positionRefreshes)
    }

    @Test
    fun `a drop whose read fails puts the row back and says why`() = runTest {
        val rig = Rig(listOf(Project(id = 1, title = "Project")))
        rig.abc()
        val vm = rig.viewModel()
        runCurrent()
        rig.tasks.positionRefreshResult = NetworkResult.Error("Can't reach the server, so the task stayed where it was", offline = true)

        assertTrue(vm.onTaskMoved(7, 6))
        vm.onTaskDropped(7)
        runCurrent()

        assertTrue(rig.tasks.appliedPositions.isEmpty(), "nothing is sent")
        assertEquals(listOf(5L, 6L, 7L), vm.uiState.value.unsectionedTasks.map { it.id })
        assertEquals("Can't reach the server, so the task stayed where it was", vm.uiState.value.error?.name)
    }

    @Test
    fun `a drop whose write fails says so and shows the stored order`() = runTest {
        val rig = Rig(listOf(Project(id = 1, title = "Project")))
        rig.abc()
        val vm = rig.viewModel()
        runCurrent()
        rig.tasks.positionResult = NetworkResult.Error("Could not save the new order")

        assertTrue(vm.moveTaskBy(7, offset = -1))
        runCurrent()

        assertEquals("Could not save the new order", vm.uiState.value.error?.name)
        assertEquals(listOf(5L, 6L, 7L), vm.uiState.value.unsectionedTasks.map { it.id })
    }

    @Test
    fun `a drop is planned from what the list view states`() = runTest {
        val rig = Rig(listOf(Project(id = 1, title = "Project")))
        rig.tasks.put(Task(id = 5, title = "A", projectId = 1))
        rig.tasks.put(Task(id = 6, title = "B", projectId = 1))
        rig.tasks.put(Task(id = 7, title = "C", projectId = 1))
        rig.tasks.listPositions = mapOf(5L to 100.0, 6L to 200.0, 7L to 300.0)
        val vm = rig.viewModel()
        runCurrent()

        assertTrue(vm.moveTaskBy(7, offset = -1))
        runCurrent()

        assertEquals(listOf(1L to listOf(PositionUpdate(7, 150.0))), rig.tasks.appliedPositions)
        assertEquals(listOf(5L, 7L, 6L), vm.uiState.value.unsectionedTasks.map { it.id })
    }

    @Test
    fun `the not found message goes away when the project arrives`() = runTest {
        val rig = Rig(emptyList())
        val vm = rig.viewModel()
        runCurrent()
        assertEquals("project_screen_not_found", vm.uiState.value.error?.name)

        rig.projects.projects.value = listOf(Project(id = 1, title = "Arrived"))
        runCurrent()

        assertNull(vm.uiState.value.error)
        assertEquals("Arrived", vm.uiState.value.project?.title)
    }

    @Test
    fun `the archived message goes away when the project is restored`() = runTest {
        val rig = Rig(listOf(Project(id = 1, title = "Old", isArchived = true)))
        val vm = rig.viewModel()
        runCurrent()
        assertNotNull(vm.uiState.value.error)

        rig.projects.projects.value = listOf(Project(id = 1, title = "Old", isArchived = false))
        runCurrent()

        assertNull(vm.uiState.value.error)
    }

    @Test
    fun `an error about a failed action survives the lists emitting`() = runTest {
        val rig = Rig(listOf(Project(id = 1, title = "Project")))
        rig.tasks.put(Task(id = 5, title = "Task", projectId = 1))
        rig.tasks.completionOutcome = { NetworkResult.Error("Could not complete") }
        val vm = rig.viewModel()
        runCurrent()

        vm.toggleDone(rig.tasks.current(5)!!)
        runCurrent()
        assertEquals("Could not complete", vm.uiState.value.error?.name)

        rig.tasks.put(Task(id = 6, title = "Another", projectId = 1))
        runCurrent()

        assertEquals("Could not complete", vm.uiState.value.error?.name)
    }

    @Test
    fun `the project and its tasks follow the stored data while the spinner state is kept`() = runTest {
        val rig = Rig(listOf(Project(id = 1, title = "Before")))
        val vm = rig.viewModel()
        runCurrent()

        rig.projects.projects.value = listOf(Project(id = 1, title = "After"))
        runCurrent()

        assertEquals("After", vm.uiState.value.project?.title)
    }
}
