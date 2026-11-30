package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.auth.authTestJsonHeaders
import com.rendyhd.vicu.data.local.BehaviorPrefsStore
import com.rendyhd.vicu.data.local.dao.RelationQueue
import com.rendyhd.vicu.data.local.entity.TaskEntity
import com.rendyhd.vicu.data.repository.TaskRepositoryHarness.Companion.serviceUnavailable
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.RelationKind
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** A `subtask` relation goes through the offline queue and the write gate, Pro or not (contract 24.5). */
class TaskRepositorySubtaskRelationTest {

    private fun row(id: Long, title: String) = TaskEntity(id = id, title = title, projectId = 7, created = "2026-11-01T08:00:00Z", updated = "2026-11-01T08:00:00Z")

    private suspend fun prefs() = BehaviorPrefsStore(InMemoryPreferencesDataStore()).also { it.setProEnabled(false) }

    @Test
    fun `a subtask relation is shown on both tasks at once and queued while the server is away`() = runTest {
        val h = TaskRepositoryHarness(
            taskDao = FakeTaskDao(listOf(row(1, "Plan trip"), row(6, "Pack"))),
            behaviorPrefsStore = prefs(),
        ) { serviceUnavailable() }

        val result = h.repository.createRelation(1, 6, RelationKind.SUBTASK)

        assertIs<NetworkResult.Success<*>>(result)
        val queued = h.pendingActionDao.snapshot().single()
        assertEquals(RelationQueue.ENTITY_TYPE to RelationQueue.ADD, queued.entityType to queued.actionType)
        assertEquals(1L, queued.entityId)
        assertEquals(RelationQueue.decode(queued.payload)?.kind, RelationKind.SUBTASK)
        assertTrue(h.taskDao.entity(1)!!.relatedTasksJson.contains("\"subtask\""))
        assertTrue(h.taskDao.entity(6)!!.relatedTasksJson.contains("\"parenttask\""))

        // Taking it out again before it was sent cancels both.
        h.repository.deleteRelation(1, RelationKind.SUBTASK, 6)
        assertTrue(h.pendingActionDao.snapshot().isEmpty())
        assertTrue(!h.taskDao.entity(1)!!.relatedTasksJson.contains("\"subtask\""))
        assertTrue(!h.taskDao.entity(6)!!.relatedTasksJson.contains("\"parenttask\""))
    }

    @Test
    fun `a removal of a relation that is already gone counts as done`() = runTest {
        val h = TaskRepositoryHarness(
            taskDao = FakeTaskDao(listOf(row(1, "Plan trip"), row(6, "Pack"))),
            behaviorPrefsStore = prefs(),
        ) { respond("""{"message":"Not found","code":4002}""", HttpStatusCode.NotFound, authTestJsonHeaders) }

        assertIs<NetworkResult.Success<*>>(h.repository.deleteRelation(1, RelationKind.SUBTASK, 6))
        assertTrue(h.pendingActionDao.snapshot().isEmpty())
        assertEquals(listOf("DELETE /tasks/1/relations/subtask/6"), h.sent.map { "${it.method} ${it.path}" })
    }
}
