package com.rendyhd.vicu.ui.screens.shared

import com.rendyhd.vicu.data.repository.WorkState
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.repository.ProjectDonePage
import com.rendyhd.vicu.ui.FakeTaskRepository
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.WorkMode
import com.rendyhd.vicu.util.WorkScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A project's Completed row (contract 12.6): its order, its steps of 20, its count, open and closed. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProjectCompletedRowTest {

    private val project = 7L

    /** Done task [id], completed [minute] minutes after 09:00 on 1 October 2026 (UTC). */
    private fun done(id: Long, minute: Int, projectId: Long = project, labels: List<Label> = emptyList()) = Task(
        id = id,
        title = "Done $id",
        done = true,
        doneAt = "2026-10-01T${(9 + minute / 60).toString().padStart(2, '0')}:${(minute % 60).toString().padStart(2, '0')}:00Z",
        projectId = projectId,
        labels = labels,
    )

    // ---- the rules ------------------------------------------------------------------------------

    @Test
    fun newestCompletionFirstThenTheHigherIdAndOpenTasksLeftOut() {
        val tasks = listOf(
            done(1, minute = 5),
            done(2, minute = 30),
            done(3, minute = 30),
            Task(id = 4, title = "Open", projectId = project),
            done(5, minute = 0).copy(doneAt = ""),
            done(6, minute = 10),
        )
        assertEquals(listOf(3L, 2L, 6L, 1L, 5L), CompletedRows.ordered(tasks).map { it.id })
    }

    @Test
    fun aClosedRowListsNothingAndCountsEverything() {
        val done = CompletedRows.ordered((1L..25L).map { done(it, it.toInt()) })
        val state = CompletedRows.state(done, emptySet(), expanded = false, pages = 1, server = null)
        assertTrue(state.shown)
        assertEquals(25, state.count)
        assertTrue(state.tasks.isEmpty())
        assertFalse(state.hasMore)
    }

    @Test
    fun aProjectWithoutDoneTasksStillShowsTheRowWithZero() {
        val state = CompletedRows.state(emptyList(), emptySet(), expanded = true, pages = 1, server = null)
        assertTrue(state.shown)
        assertEquals(0, state.count)
        assertTrue(state.tasks.isEmpty())
        assertFalse(state.hasMore)
    }

    @Test
    fun doneSubtasksAreRowsOfTheirOwnSoTheRowsAddUpToTheCount() {
        val parent = done(1, 1)
        val child = done(2, 2).copy(
            relatedTasks = mapOf(com.rendyhd.vicu.util.RelationKind.PARENTTASK to listOf(parent)),
        )
        val state = CompletedRows.state(CompletedRows.ordered(listOf(parent, child)), emptySet(), expanded = true, pages = 1, server = null)
        assertEquals(listOf(2L, 1L), state.tasks.map { it.id })
        assertEquals(2, state.count)
    }

    @Test
    fun anOpenRowListsTwentyAtATime() {
        val done = CompletedRows.ordered((1L..45L).map { done(it, it.toInt()) })

        val first = CompletedRows.state(done, emptySet(), expanded = true, pages = 1, server = null)
        assertEquals((45L downTo 26L).toList(), first.tasks.map { it.id })
        assertTrue(first.hasMore)

        val second = CompletedRows.state(done, emptySet(), expanded = true, pages = 2, server = null)
        assertEquals(40, second.tasks.size)
        assertTrue(second.hasMore)

        val third = CompletedRows.state(done, emptySet(), expanded = true, pages = 3, server = null)
        assertEquals(45, third.tasks.size)
        assertFalse(third.hasMore)
    }

    @Test
    fun theServerCountAddsWhatThePhoneHasNotSeen() {
        val done = CompletedRows.ordered((1L..20L).map { done(it, it.toInt()) })
        val server = CompletedServerCount(total = 25, matchingAtLoad = 20, hasMore = true, pagesLoaded = 1)
        val state = CompletedRows.state(done, emptySet(), expanded = true, pages = 1, server = server)
        assertEquals(25, state.count)
        assertEquals(20, state.tasks.size)
        assertTrue(state.hasMore, "five more are on the server")
    }

    @Test
    fun aRowStillHeldInTheOpenListIsNeitherListedNorCounted() {
        val done = CompletedRows.ordered((1L..3L).map { done(it, it.toInt()) })
        val server = CompletedServerCount(total = 3, matchingAtLoad = 3, hasMore = false, pagesLoaded = 1)
        val state = CompletedRows.state(done, setOf(3L), expanded = true, pages = 1, server = server)
        assertEquals(listOf(2L, 1L), state.tasks.map { it.id })
        assertEquals(2, state.count)
        assertFalse(state.hasMore)
    }

    @Test
    fun inWorkTheClauseIsTheModesRuleAndElsewhereItCoversTheWholeProject() {
        val work = WorkState(WorkMode.WORK, WorkScope(label = 99))
        val labelled = done(1, 1, labels = listOf(Label(id = 99, title = "work")))
        val plain = done(2, 2)
        assertEquals(1, CompletedRows.matching(listOf(labelled, plain), work))
        assertEquals(2, CompletedRows.matching(listOf(labelled, plain), WorkState(WorkMode.PERSONAL, WorkScope(label = 99))))
        assertEquals(2, CompletedRows.matching(listOf(labelled, plain), WorkState.OFF))
    }

    // ---- the holder -----------------------------------------------------------------------------

    private class Harness(scope: TestScope, enabledAtStart: Boolean = true, val hidden: Int = 0) {
        val tasks = FakeTaskRepository()
        val enabled = MutableStateFlow(enabledAtStart)
        val held = MutableStateFlow<Set<Long>>(emptySet())
        val row = ProjectCompletedRow(
            scope = scope.backgroundScope,
            tasks = tasks,
            projectId = flowOf(7L),
            enabled = enabled,
            work = flowOf(WorkState.OFF),
            held = held,
            hiddenDone = { hidden },
        )
    }

    /** The server holds [total] done tasks of the project; each page puts its 20 into the cache, newest first. */
    private fun Harness.serverWith(total: Int) {
        tasks.projectDoneResult = { _, page ->
            val ids = (total downTo 1).drop((page - 1) * CompletedRows.PAGE_SIZE).take(CompletedRows.PAGE_SIZE)
            ids.forEach { tasks.put(done(it.toLong(), it)) }
            NetworkResult.Success(ProjectDonePage(page, total = total, hasMore = page * CompletedRows.PAGE_SIZE < total))
        }
    }

    @Test
    fun offTheRowIsHiddenAndNothingIsAsked() = runTest {
        val h = Harness(this, enabledAtStart = false)
        runCurrent()
        assertFalse(h.row.state.value.shown)
        assertTrue(h.tasks.projectDonePages.isEmpty())
    }

    @Test
    fun theFirstPageIsAskedForAtOnceSoTheFoldedRowHasItsCount() = runTest {
        val h = Harness(this)
        h.serverWith(25)
        runCurrent()

        assertEquals(listOf(7L to 1), h.tasks.projectDonePages)
        val state = h.row.state.value
        assertTrue(state.shown)
        assertFalse(state.expanded)
        assertEquals(25, state.count)
    }

    @Test
    fun toggleOpensAndClosesAndShowMoreLoadsTheNextPage() = runTest {
        val h = Harness(this)
        h.serverWith(25)
        runCurrent()

        h.row.toggle()
        runCurrent()
        assertTrue(h.row.state.value.expanded)
        assertEquals((25L downTo 6L).toList(), h.row.state.value.tasks.map { it.id })
        assertTrue(h.row.state.value.hasMore)

        h.row.showMore()
        runCurrent()
        assertEquals(listOf(7L to 1, 7L to 2), h.tasks.projectDonePages)
        assertEquals(25, h.row.state.value.tasks.size)
        assertFalse(h.row.state.value.hasMore)
        assertEquals(25, h.row.state.value.count)

        h.row.toggle()
        runCurrent()
        assertFalse(h.row.state.value.expanded)
        assertTrue(h.row.state.value.tasks.isEmpty())
    }

    @Test
    fun reopeningATaskTakesItOffTheRowAndTheCount() = runTest {
        val h = Harness(this)
        h.serverWith(25)
        runCurrent()
        h.row.toggle()
        runCurrent()

        h.tasks.put(done(25, 25).copy(done = false, doneAt = ""))
        runCurrent()

        assertEquals(24, h.row.state.value.count)
        assertEquals(24L, h.row.state.value.tasks.first().id)
    }

    @Test
    fun offlineTheRowCountsWhatIsCachedAndSaysNothing() = runTest {
        val h = Harness(this)
        (1..3).forEach { h.tasks.put(done(it.toLong(), it)) }
        h.tasks.projectDoneResult = { _, _ -> NetworkResult.Error("Can't reach the server", offline = true) }
        runCurrent()

        assertEquals(3, h.row.state.value.count)
        h.row.toggle()
        runCurrent()
        assertEquals(listOf(3L, 2L, 1L), h.row.state.value.tasks.map { it.id })
        assertFalse(h.row.state.value.hasMore)
    }

    @Test
    fun hiddenTasksAreTakenOffTheServersCount() = runTest {
        val h = Harness(this, hidden = 2)
        // Two of the server's 22 done tasks are carriers; the phone caches the 20 real ones.
        h.tasks.projectDoneResult = { _, page ->
            (1..20).forEach { h.tasks.put(done(it.toLong(), it)) }
            NetworkResult.Success(ProjectDonePage(page, total = 22, hasMore = false))
        }
        runCurrent()
        assertEquals(20, h.row.state.value.count)
    }

    @Test
    fun turningTheSettingOffHidesTheRowAndOnAgainStartsFolded() = runTest {
        val h = Harness(this)
        h.serverWith(5)
        runCurrent()
        h.row.toggle()
        runCurrent()

        h.enabled.value = false
        runCurrent()
        assertFalse(h.row.state.value.shown)

        h.enabled.value = true
        runCurrent()
        assertTrue(h.row.state.value.shown)
        assertFalse(h.row.state.value.expanded)
        assertEquals(5, h.row.state.value.count)
        assertEquals(listOf(7L to 1, 7L to 1), h.tasks.projectDonePages)
    }
}
