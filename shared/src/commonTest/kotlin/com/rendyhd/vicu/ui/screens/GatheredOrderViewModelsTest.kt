package com.rendyhd.vicu.ui.screens

import androidx.lifecycle.SavedStateHandle
import com.rendyhd.vicu.auth.AuthManager
import com.rendyhd.vicu.auth.FakeNetworkMonitor
import com.rendyhd.vicu.auth.InMemoryTokenStorage
import com.rendyhd.vicu.auth.RecordingAuthHooks
import com.rendyhd.vicu.domain.model.CustomList
import com.rendyhd.vicu.domain.model.CustomListFilter
import com.rendyhd.vicu.domain.model.CustomListSyncStatus
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.repository.CustomListRepository
import com.rendyhd.vicu.ui.FakeLabelRepository
import com.rendyhd.vicu.ui.FakeProjectRepository
import com.rendyhd.vicu.ui.FakeTaskRepository
import com.rendyhd.vicu.ui.fakeScreenRefresher
import com.rendyhd.vicu.ui.screens.anytime.AnytimeRow
import com.rendyhd.vicu.ui.screens.anytime.AnytimeViewModel
import com.rendyhd.vicu.ui.screens.customlist.CustomListViewModel
import com.rendyhd.vicu.ui.screens.shared.GatheredRows
import com.rendyhd.vicu.ui.screens.shared.TaskProjectGroup
import com.rendyhd.vicu.ui.screens.tag.TagViewModel
import com.rendyhd.vicu.ui.screens.upcoming.UpcomingViewModel
import com.rendyhd.vicu.util.DayClock
import com.rendyhd.vicu.util.PositionUpdate
import com.rendyhd.vicu.util.SchedulerTimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * The screens that gather tasks from projects show them in the order of their project, and a drag
 * there is a drag in the project (contract 12.7). Today is in TodayViewModelOverdueTest.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GatheredOrderViewModelsTest {

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun resetMain() {
        Dispatchers.resetMain()
    }

    private val errands = Label(id = 7, title = "errands")
    private val projectList = listOf(Project(id = 10, title = "Home"), Project(id = 11, title = "Garden"))
    private val tomorrow = "2026-10-08T23:59:59Z"
    private val later = "2026-10-09T23:59:59Z"

    private val tasks = FakeTaskRepository()
    private val projects = FakeProjectRepository(projectList)
    private val labels = FakeLabelRepository(listOf(errands))
    private val scope = CoroutineScope(SupervisorJob())
    private val auth = AuthManager(
        platformAuthHooks = RecordingAuthHooks(),
        tokenStorage = InMemoryTokenStorage(),
        apiServiceProvider = { error("no network in this test") },
        appScope = scope,
        networkMonitor = FakeNetworkMonitor(),
    )

    private fun task(id: Long, due: String = tomorrow, project: Long = 10) =
        Task(id = id, title = "T$id", projectId = project, dueDate = due, labels = listOf(errands))

    /** Two tasks of one date whose positions only the server's list view states, and one of another date. */
    private fun store() {
        val stored = listOf(task(1), task(2), task(3, due = later), task(4, project = 11))
        stored.forEach(tasks::put)
        tasks.upcomingTasks.value = stored
        tasks.listPositions = mapOf(1L to 300.0, 2L to 100.0, 3L to 50.0, 4L to 10.0)
    }

    private fun List<TaskProjectGroup>.ids() = flatMap { it.tasks }.map { it.id }

    private fun TestScope.dayClock() =
        DayClock(backgroundScope, SchedulerTimeSource(testScheduler, Instant.parse("2026-10-07T08:00:00Z"), TimeZone.UTC))

    /** Moves 1 above 2, the one it may trade places with, and asks for the two it may not. */
    private fun TestScope.dragFirstUp(rows: GatheredRows<*>) {
        assertFalse(rows.moved(1, 3), "of another date")
        assertFalse(rows.moved(1, 4), "of another project")
        assertTrue(rows.moved(1, 2))
        rows.dropped(1)
        runCurrent()
        assertEquals(listOf(10L to listOf(PositionUpdate(1, 50.0))), tasks.appliedPositions)
    }

    @Test
    fun `Upcoming reads the positions of the project and stores a drag there`() = runTest {
        store()
        val vm = UpcomingViewModel(tasks, projects, labels, fakeScreenRefresher(tasks, projects, labels), dayClock = dayClock())
        runCurrent()
        assertEquals(listOf(10L), tasks.positionRefreshes)
        // The positions arrive in the stored rows, which the Upcoming query then reads again.
        tasks.upcomingTasks.value = listOf(1L, 2L, 3L, 4L).map { tasks.current(it)!! }
        runCurrent()
        assertEquals(listOf(4L, 2L, 1L, 3L), vm.uiState.value.days.flatMap { it.groups }.ids())

        dragFirstUp(vm.rows)

        assertEquals(listOf(4L, 1L, 2L, 3L), vm.uiState.value.days.flatMap { it.groups }.ids())
        scope.cancel()
    }

    @Test
    fun `Anytime lists each project as its own screen does`() = runTest {
        store()
        val vm = AnytimeViewModel(tasks, projects, labels, auth, fakeScreenRefresher(tasks, projects, labels))
        runCurrent()
        val shown = { vm.uiState.value.rows.mapNotNull { (it as? AnytimeRow.TaskRow)?.task?.id }.filter { it != 4L } }
        assertEquals(listOf(2L, 1L, 3L), shown())

        dragFirstUp(vm.rows)

        assertEquals(listOf(1L, 2L, 3L), shown())
        scope.cancel()
    }

    @Test
    fun `a label lists the tasks by project and then as the project does`() = runTest {
        store()
        val vm = TagViewModel(
            savedStateHandle = SavedStateHandle(mapOf("labelId" to errands.id)),
            taskRepository = tasks,
            projectRepository = projects,
            labelRepository = labels,
            refresher = fakeScreenRefresher(tasks, projects, labels),
        )
        runCurrent()
        assertEquals(listOf(4L, 2L, 1L, 3L), vm.uiState.value.groups.ids())

        dragFirstUp(vm.rows)

        assertEquals(listOf(4L, 1L, 2L, 3L), vm.uiState.value.groups.ids())
        scope.cancel()
    }

    private class OneList(filter: CustomListFilter) : CustomListRepository {
        override val lists = MutableStateFlow(listOf(CustomList(id = "list-1", name = "List", filter = filter)))
        override val syncStatus = MutableStateFlow<CustomListSyncStatus>(CustomListSyncStatus.Idle)
        override suspend fun upsert(customList: CustomList) = Unit
        override suspend fun delete(id: String) = Unit
        override suspend fun reorder(fromIndex: Int, toIndex: Int) = Unit
        override suspend fun clearLocal() = Unit
        override suspend fun sync(): CustomListSyncStatus = CustomListSyncStatus.Idle
    }

    @Test
    fun `a custom list sorted by due date does the same for tasks with one due date`() = runTest {
        store()
        val vm = CustomListViewModel(
            savedStateHandle = SavedStateHandle(mapOf("listId" to "list-1")),
            taskRepository = tasks,
            projectRepository = projects,
            labelRepository = labels,
            customListRepository = OneList(CustomListFilter(sortBy = "due_date", orderBy = "asc")),
            authManager = auth,
            dayClock = dayClock(),
            refresher = fakeScreenRefresher(tasks, projects, labels),
        )
        runCurrent()
        assertEquals(listOf(4L, 2L, 1L, 3L), vm.uiState.value.tasks.map { it.id })

        dragFirstUp(vm.rows)

        assertEquals(listOf(4L, 1L, 2L, 3L), vm.uiState.value.tasks.map { it.id })
        scope.cancel()
    }
}
