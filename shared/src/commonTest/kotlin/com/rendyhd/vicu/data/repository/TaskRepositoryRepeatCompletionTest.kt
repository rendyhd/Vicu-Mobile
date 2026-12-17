package com.rendyhd.vicu.data.repository

import kotlin.time.Instant
import com.rendyhd.vicu.util.RepeatPatterns
import com.rendyhd.vicu.util.MutableTimeSource
import com.rendyhd.vicu.data.repository.TaskRepositoryHarness.Companion.jsonOk
import com.rendyhd.vicu.data.repository.TaskRepositoryHarness.Companion.serviceUnavailable
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.RepeatCompletion
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * A repeating task completed on two devices is moved on once (cross-app semantics 7.5): before
 * the completion of a task the phone holds as repeating is sent, the task is read, and when
 * another device completed this occurrence already nothing is sent.
 */
class TaskRepositoryRepeatCompletionTest {

    private val due = "2026-11-13T22:59:59Z"
    private val repeating = cachedTaskEntity(id = 42, dueDate = due)
        .copy(done = false, relatedTasksJson = "{}", repeatAfter = 86_400)

    private fun serverTask(dueDate: String, done: Boolean = false) =
        """{"id":42,"title":"Take pills","project_id":7,"done":$done,"repeat_after":86400,"due_date":"$dueDate"}"""

    @Test
    fun `the same occurrence on the server is completed`() = runTest {
        val h = TaskRepositoryHarness(taskDao = FakeTaskDao(listOf(repeating))) { request ->
            if (request.method == HttpMethod.Get) jsonOk(serverTask(due)) else jsonOk(serverTask("2026-11-14T22:59:59Z"))
        }

        val result = h.repository.setDone(42, true)

        assertIs<NetworkResult.Success<*>>(result)
        assertEquals(listOf("GET /tasks/42", "PATCH /tasks/42"), h.sent.map { "${it.method} ${it.path}" })
        assertEquals(JsonObject(mapOf("done" to JsonPrimitive(true))), h.patches().single().bodyJson)
        assertEquals("2026-11-14T22:59:59Z", h.taskDao.entity(42)!!.dueDate)
    }

    @Test
    fun `an occurrence completed elsewhere is not completed again`() = runTest {
        val h = TaskRepositoryHarness(taskDao = FakeTaskDao(listOf(repeating))) { request ->
            if (request.method == HttpMethod.Get) jsonOk(serverTask("2026-11-14T22:59:59Z")) else error("Nothing may be sent")
        }

        val result = h.repository.toggleDone(h.mapper.run { repeating.toDomain() })

        assertIs<NetworkResult.Success<*>>(result, "a skip is not an error")
        assertTrue(h.patches().isEmpty())
        val stored = h.taskDao.entity(42)!!
        assertFalse(stored.done)
        assertEquals("2026-11-14T22:59:59Z", stored.dueDate, "the server's task is shown")
        assertTrue(h.pendingActionDao.snapshot().isEmpty())
        assertEquals(listOf(42L), h.hooks.scheduled)
    }

    @Test
    fun `a task done on the server is not sent again`() = runTest {
        val h = TaskRepositoryHarness(taskDao = FakeTaskDao(listOf(repeating))) { request ->
            if (request.method == HttpMethod.Get) jsonOk(serverTask(due, done = true)) else error("Nothing may be sent")
        }

        h.repository.setDone(42, true)

        assertTrue(h.patches().isEmpty())
        assertTrue(h.taskDao.entity(42)!!.done)
    }

    @Test
    fun `offline the completion is queued with its completed due`() = runTest {
        val h = TaskRepositoryHarness(taskDao = FakeTaskDao(listOf(repeating))) { serviceUnavailable() }

        h.repository.setDone(42, true)

        val queued = h.pendingActionDao.snapshot().single()
        assertEquals("toggle_done", queued.actionType)
        assertEquals(
            JsonObject(mapOf("done" to JsonPrimitive(true), RepeatCompletion.COMPLETED_DUE_KEY to JsonPrimitive(due))),
            Json.parseToJsonElement(queued.payload),
        )
        assertTrue(h.taskDao.entity(42)!!.done)
    }

    @Test
    fun `a completion from a notification keeps its completed due for the sync`() = runTest {
        val h = TaskRepositoryHarness(taskDao = FakeTaskDao(listOf(repeating))) { error("Nothing is sent from it") }

        h.repository.setDoneInBackground(42, true)

        val queued = h.pendingActionDao.snapshot().single()
        assertEquals(
            JsonObject(mapOf("done" to JsonPrimitive(true), RepeatCompletion.COMPLETED_DUE_KEY to JsonPrimitive(due))),
            Json.parseToJsonElement(queued.payload),
        )
    }

    @Test
    fun `a task that does not repeat is completed without the read`() = runTest {
        val plain = repeating.copy(repeatAfter = 0)
        val h = TaskRepositoryHarness(taskDao = FakeTaskDao(listOf(plain))) {
            jsonOk("""{"id":42,"title":"Once","project_id":7,"done":true}""")
        }

        h.repository.setDone(42, true)

        assertEquals(listOf("PATCH /tasks/42"), h.sent.map { "${it.method} ${it.path}" })
    }

    @Test
    fun `reopening a repeating task needs no read`() = runTest {
        val done = repeating.copy(done = true, doneAt = "2026-11-13T08:00:00Z")
        val h = TaskRepositoryHarness(taskDao = FakeTaskDao(listOf(done))) { jsonOk(serverTask(due)) }

        h.repository.setDone(42, false)

        assertEquals(listOf("PATCH /tasks/42"), h.sent.map { "${it.method} ${it.path}" })
    }

    // --- Set days (section 27.4) ---

    private val lastWorkingDay = repeating.copy(dueDate = "2026-12-31T23:59:59Z", repeatAfter = 0, repeatMode = 1)
    private val patterns = InMemorySyncedEntries(
        mapOf(RepeatPatterns.keyOf(42) to RepeatPatterns.write(RepeatPatterns.LAST_WORKING_DAY)),
    )
    private val clock = MutableTimeSource(Instant.parse("2026-12-31T16:00:00Z"))

    private fun monthly(dueDate: String, more: String = "") =
        """{"id":42,"title":"Expenses","project_id":7,"done":false,"repeat_after":0,"repeat_mode":1,"due_date":"$dueDate"$more}"""

    @Test
    fun `a task on set days gets its next dates instead of the completion`() = runTest {
        val h = TaskRepositoryHarness(taskDao = FakeTaskDao(listOf(lastWorkingDay)), synced = patterns, time = clock) { request ->
            if (request.method == HttpMethod.Get) {
                jsonOk(monthly("2026-12-31T23:59:59Z", ""","start_date":"2026-12-31T09:00:00Z""""))
            } else {
                jsonOk(monthly("2027-01-29T23:59:59Z"))
            }
        }

        assertIs<NetworkResult.Success<*>>(h.repository.setDone(42, true))

        assertEquals(
            JsonObject(mapOf("due_date" to JsonPrimitive("2027-01-29T23:59:59Z"), "start_date" to JsonPrimitive("2027-01-29T09:00:00Z"))),
            h.patches().single().bodyJson,
        )
        val stored = h.taskDao.entity(42)!!
        assertFalse(stored.done)
        assertEquals("2027-01-29T23:59:59Z", stored.dueDate)
    }

    @Test
    fun `undo puts a task on set days back`() = runTest {
        var due = "2026-12-31T23:59:59Z"
        val h = TaskRepositoryHarness(taskDao = FakeTaskDao(listOf(lastWorkingDay)), synced = patterns, time = clock) { request ->
            if (request.method == HttpMethod.Patch) due = if (due.startsWith("2026")) "2027-01-29T23:59:59Z" else "2026-12-31T23:59:59Z"
            jsonOk(monthly(due))
        }
        h.repository.setDone(42, true)

        h.repository.setDone(42, false)

        assertEquals(JsonObject(mapOf("due_date" to JsonPrimitive("2026-12-31T23:59:59Z"))), h.patches().last().bodyJson)
    }

    @Test
    fun `a repeat changed elsewhere leaves the pattern unused`() = runTest {
        val h = TaskRepositoryHarness(taskDao = FakeTaskDao(listOf(lastWorkingDay)), synced = patterns, time = clock) {
            jsonOk("""{"id":42,"title":"Expenses","project_id":7,"done":false,"repeat_after":604800,"due_date":"2026-12-31T23:59:59Z"}""")
        }

        h.repository.setDone(42, true)

        assertEquals(JsonObject(mapOf("done" to JsonPrimitive(true))), h.patches().single().bodyJson)
    }

    @Test
    fun `an occurrence on set days completed elsewhere is not completed again`() = runTest {
        val h = TaskRepositoryHarness(taskDao = FakeTaskDao(listOf(lastWorkingDay)), synced = patterns, time = clock) { request ->
            if (request.method == HttpMethod.Get) jsonOk(monthly("2027-01-29T23:59:59Z")) else error("Nothing may be sent")
        }

        h.repository.setDone(42, true)

        assertEquals("2027-01-29T23:59:59Z", h.taskDao.entity(42)!!.dueDate)
    }
}
