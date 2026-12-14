package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.data.local.entity.TaskEntity
import com.rendyhd.vicu.data.sync.TaskListServer
import com.rendyhd.vicu.domain.repository.ProjectDonePage
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.WorkMode
import com.rendyhd.vicu.util.WorkModeClause
import com.rendyhd.vicu.util.WorkScope
import com.rendyhd.vicu.util.WorkScopeRules
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A project's Completed row reads its done tasks a page at a time, the Logbook's way (contract 12.6). */
class TaskRepositoryProjectDoneTest {

    private val server = TaskListServer()

    private fun harness(taskDao: FakeTaskDao = FakeTaskDao()) =
        TaskRepositoryHarness(taskDao = taskDao) { request -> server.handle(this, request) }

    /** [count] done tasks of [projectId] starting at id [from], each finished a minute after the previous one. */
    private fun completed(count: Int, projectId: Long, from: Long = 1) {
        for (i in 0 until count) {
            val id = from + i
            val minute = (i % 60).toString().padStart(2, '0')
            val hour = (10 + i / 60).toString().padStart(2, '0')
            server.put(id, "Done $id", done = true, updated = "2026-10-01T$hour:$minute:00Z").projectId = projectId
        }
    }

    // ---- the filter -----------------------------------------------------------------------------

    @Test
    fun `the clause names the project alone in All`() {
        assertEquals("project = 12", TaskRepositoryImpl.projectDoneClause(12, null))
        assertEquals("project = 12", TaskRepositoryImpl.projectDoneClause(12, WorkModeClause(null, false)))
    }

    @Test
    fun `the mode's clause is added after the project`() {
        val personal = WorkScopeRules.workModeClause(WorkScope(projects = setOf(3, 4)), WorkMode.PERSONAL)
        assertEquals("project = 12 && project not in 3, 4", TaskRepositoryImpl.projectDoneClause(12, personal))
        val work = WorkScopeRules.workModeClause(WorkScope(label = 9, projects = setOf(3)), WorkMode.WORK)
        assertEquals("project = 12 && (project in 3 || labels = 9)", TaskRepositoryImpl.projectDoneClause(12, work))
    }

    @Test
    fun `a mode that shows nothing asks nothing`() {
        val empty = WorkScopeRules.workModeClause(WorkScope.NONE, WorkMode.WORK)
        assertNull(TaskRepositoryImpl.projectDoneClause(12, empty))
    }

    // ---- the page -------------------------------------------------------------------------------

    @Test
    fun `a page asks for the project's done tasks newest first and carries the total`() = runTest {
        completed(25, projectId = 8)
        completed(5, projectId = 9, from = 100)
        val h = harness()

        val result = h.repository.loadProjectDonePage(8, page = 1, pageSize = 20)

        assertEquals(NetworkResult.Success(ProjectDonePage(1, total = 25, hasMore = true)), result)
        val request = server.lists().single()
        assertEquals("done = true && project = 8", request.filter)
        assertEquals("done_at", request.param("sort_by"))
        assertEquals("desc", request.param("order_by"))
        assertEquals("20", request.param("per_page"))
        assertEquals("1", request.param("page"))
        assertEquals((25L downTo 6L).toSet(), h.taskDao.snapshot().map { it.id }.toSet())
    }

    @Test
    fun `the last page says there is no more`() = runTest {
        completed(25, projectId = 8)
        val h = harness()

        val result = h.repository.loadProjectDonePage(8, page = 2, pageSize = 20)

        assertEquals(NetworkResult.Success(ProjectDonePage(2, total = 25, hasMore = false)), result)
        assertEquals(5, h.taskDao.snapshot().size)
    }

    @Test
    fun `a project page removes nothing cached`() = runTest {
        completed(3, projectId = 8)
        // Completed elsewhere and deleted on the server, newer than the page: the Logbook's page
        // one would drop it, a narrowed page cannot tell.
        val local = FakeTaskDao(
            listOf(TaskEntity(id = 900, title = "Other project", done = true, doneAt = "2026-12-01T00:00:00Z", projectId = 9)),
        )
        val h = harness(local)

        h.repository.loadProjectDonePage(8, page = 1, pageSize = 20)

        assertNotNull(local.entity(900))
    }

    @Test
    fun `a failed page is an error`() = runTest {
        completed(3, projectId = 8)
        server.override = { respond("", HttpStatusCode.ServiceUnavailable) }
        val h = harness()

        assertIs<NetworkResult.Error>(h.repository.loadProjectDonePage(8, page = 1, pageSize = 20))
        assertTrue(h.taskDao.snapshot().isEmpty())
    }

    // ---- uncheck all ----------------------------------------------------------------------------

    @Test
    fun `uncheck all skips done subtasks of open parents and reopens eligible done tasks`() = runTest {
        server.put(1, "Open parent", done = false).projectId = 8
        server.put(2, "Done child of open", done = true, updated = "2026-10-01T10:01:00Z").apply {
            projectId = 8
            relatedTasksJson = """{"parenttask":[{"id":1,"title":"Open parent","done":false}]}"""
        }
        server.put(3, "Done parent", done = true, updated = "2026-10-01T10:02:00Z").projectId = 8
        server.put(4, "Done child of done", done = true, updated = "2026-10-01T10:03:00Z").apply {
            projectId = 8
            relatedTasksJson = """{"parenttask":[{"id":3,"title":"Done parent","done":true}]}"""
        }
        server.put(5, "Standalone done", done = true, updated = "2026-10-01T10:04:00Z").projectId = 8

        val local = FakeTaskDao(
            listOf(TaskEntity(id = 1, title = "Open parent", done = false, projectId = 8)),
        )
        val h = harness(local)

        val result = h.repository.reopenProjectDoneTasks(setOf(8L))

        assertEquals(NetworkResult.Success(3), result)
        assertTrue(server.tasks[2]!!.done, "done subtask of open parent stays done")
        assertTrue(!server.tasks[3]!!.done, "done parent reopened")
        assertTrue(!server.tasks[4]!!.done, "done subtask of done parent reopened")
        assertTrue(!server.tasks[5]!!.done, "standalone done task reopened")
    }
}
