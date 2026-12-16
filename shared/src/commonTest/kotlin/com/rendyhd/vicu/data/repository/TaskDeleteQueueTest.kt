package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.auth.authTestJsonHeaders
import com.rendyhd.vicu.data.local.entity.TaskEntity
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.worker.SyncEngineHarness
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A delete is stored in the queue before the row goes and the sync sends it, so nobody waits for the
 * server (Vicu-Mobile#140: a server that accepts the connection and never answers held the editor
 * for 10 s per task) and nothing that answers late brings the task back.
 */
class TaskDeleteQueueTest {

    @Test
    fun `a delete sends nothing itself and is in the queue when it returns`() = runTest {
        val rig = TaskWriteRig()
        // Never released: a request from the delete would hang this test.
        rig.hold = CompletableDeferred()

        assertIs<NetworkResult.Success<*>>(rig.tasks.repository.delete(42))

        assertTrue(rig.sent.isEmpty())
        assertNull(rig.taskDao.entity(42))
        assertEquals(listOf("delete" to "pending"), rig.queued().map { it.actionType to it.status })
        assertEquals(listOf(42L), rig.pendingActionDao.getTaskIdsWithPendingActions(), "a refresh leaves the task alone")

        rig.hold = null
        assertTrue(rig.sync.engine.performSync())
        assertTrue(42L !in rig.server.rows)
        assertTrue(rig.queued().isEmpty())
        rig.sync.close()
    }

    @Test
    fun `a parent and its subtasks are queued together - subtasks first`() = runTest {
        val rig = TaskWriteRig()
        rig.hold = CompletableDeferred()
        rig.taskDao.upsert(TaskEntity(id = 2, title = "a", projectId = 7))
        rig.taskDao.upsert(TaskEntity(id = 3, title = "b", projectId = 7))
        rig.taskDao.upsert(
            checkNotNull(rig.taskDao.entity(42)).copy(
                relatedTasksJson = """{"subtask":[{"id":2,"title":"a"},{"id":3,"title":"b"}]}""",
            ),
        )

        rig.tasks.repository.delete(42, deleteSubtasks = true)

        assertTrue(rig.sent.isEmpty())
        assertEquals(listOf(3L, 2L, 42L), rig.queued().map { it.entityId })
        assertTrue(listOf(2L, 3L, 42L).all { rig.taskDao.entity(it) == null })
        rig.sync.close()
    }

    @Test
    fun `a save that is answered after the delete does not bring the task back`() = runTest {
        val rig = TaskWriteRig()
        val release = CompletableDeferred<Unit>()
        rig.hold = release
        withContext(Dispatchers.Default) {
            val save = async { rig.tasks.repository.update(rig.current().copy(title = "B")) }
            rig.arrived.await()
            rig.tasks.repository.delete(42)
            rig.hold = null
            release.complete(Unit)
            save.await()
        }

        assertNull(rig.taskDao.entity(42))
        assertEquals(listOf("delete"), rig.queued().map { it.actionType })
        assertTrue(rig.sync.engine.performSync())
        assertTrue(42L !in rig.server.rows)
        rig.sync.close()
    }

    @Test
    fun `a save that fails after the delete does not replace the delete`() = runTest {
        val rig = TaskWriteRig()
        val release = CompletableDeferred<Unit>()
        rig.hold = release
        withContext(Dispatchers.Default) {
            val save = async { rig.tasks.repository.update(rig.current().copy(title = "B")) }
            rig.arrived.await()
            rig.tasks.repository.delete(42)
            rig.down = true
            rig.hold = null
            release.complete(Unit)
            save.await()
        }

        assertNull(rig.taskDao.entity(42))
        assertEquals(listOf("delete"), rig.queued().map { it.actionType }, "the delete is still what waits")
        rig.down = false
        assertTrue(rig.sync.engine.performSync())
        assertTrue(42L !in rig.server.rows)
        rig.sync.close()
    }

    @Test
    fun `a completion that fails after the delete leaves the task deleted`() = runTest {
        val rig = TaskWriteRig()
        val release = CompletableDeferred<Unit>()
        rig.hold = release
        withContext(Dispatchers.Default) {
            val done = async { rig.tasks.repository.setDone(42, true) }
            rig.arrived.await()
            rig.tasks.repository.delete(42)
            rig.down = true
            rig.hold = null
            release.complete(Unit)
            done.await()
        }

        assertNull(rig.taskDao.entity(42))
        assertEquals(listOf("delete"), rig.queued().map { it.actionType })
        rig.sync.close()
    }

    @Test
    fun `a queued edit being replayed when the task is deleted does not bring it back`() = runTest {
        val rig = TaskWriteRig()
        rig.down = true
        rig.tasks.repository.update(rig.current().copy(title = "B"))
        rig.down = false
        val release = CompletableDeferred<Unit>()
        rig.hold = release
        withContext(Dispatchers.Default) {
            val run = async { rig.sync.engine.performSync() }
            // The failed attempt above did not wait, so this is the replay.
            rig.arrived.await()
            rig.tasks.repository.delete(42)
            rig.hold = null
            release.complete(Unit)
            assertTrue(run.await())
        }

        assertNull(rig.taskDao.entity(42))
        assertTrue(42L !in rig.server.rows, "the same run sent the delete")
        assertTrue(rig.queued().isEmpty())
        rig.sync.close()
    }

    @Test
    fun `a task deleted elsewhere is simply gone`() = runTest {
        val server = FakeTaskServer()
        val sync = SyncEngineHarness(taskDao = FakeTaskDao(listOf(TaskEntity(id = 42, title = "Original", projectId = 7)))) { request ->
            if (request.url.encodedPath.endsWith("/tasks/42")) {
                val body = """{"status":404,"title":"Not Found","code":4002,"detail":"This task does not exist"}"""
                respond(body, HttpStatusCode.NotFound, authTestJsonHeaders)
            } else {
                server.handle(this, request)
            }
        }
        val tasks = TaskRepositoryHarness(taskDao = sync.taskDao, pendingActionDao = sync.pendingActionDao) { server.handle(this, it) }

        assertIs<NetworkResult.Success<*>>(tasks.repository.delete(42))
        assertTrue(sync.engine.performSync())

        assertTrue(sync.pendingActionDao.snapshot().isEmpty(), "nothing to retry or discard")
        assertNull(sync.taskDao.entity(42))
        sync.close()
    }

    @Test
    fun `a refused delete is a failed change and discarding it brings the task back`() = runTest {
        val server = FakeTaskServer().apply { seed(42, "Original", "", done = false, projectId = 7) }
        val sync = SyncEngineHarness(taskDao = FakeTaskDao(listOf(TaskEntity(id = 42, title = "Original", projectId = 7)))) { request ->
            if (request.method.value == "DELETE") {
                respond("""{"status":403,"detail":"no"}""", HttpStatusCode.Forbidden, authTestJsonHeaders)
            } else {
                server.handle(this, request)
            }
        }
        val tasks = TaskRepositoryHarness(taskDao = sync.taskDao, pendingActionDao = sync.pendingActionDao) { server.handle(this, it) }

        tasks.repository.delete(42)
        sync.engine.performSync()
        assertEquals(listOf("delete" to "failed"), sync.pendingActionDao.snapshot().map { it.actionType to it.status })
        assertNull(sync.taskDao.entity(42))

        // What Discard does (SyncStateViewModel.discardFailed).
        sync.pendingActionDao.deleteFailed()
        sync.cursorStore.requestFullReconcile()
        sync.engine.performSync()
        assertNotNull(sync.taskDao.entity(42))
        sync.close()
    }
}
