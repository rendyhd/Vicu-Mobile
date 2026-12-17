package com.rendyhd.vicu.worker

import com.rendyhd.vicu.auth.authTestJsonHeaders
import com.rendyhd.vicu.data.local.BehaviorPrefsStore
import com.rendyhd.vicu.data.repository.CompletedRepeats
import com.rendyhd.vicu.data.repository.FakePendingActionDao
import com.rendyhd.vicu.data.repository.FakeTaskDao
import com.rendyhd.vicu.data.repository.InMemoryPreferencesDataStore
import com.rendyhd.vicu.data.repository.InMemorySyncedEntries
import com.rendyhd.vicu.data.repository.TaskRepositoryHarness
import com.rendyhd.vicu.data.repository.cachedTaskEntity
import com.rendyhd.vicu.util.MutableTimeSource
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.RepeatPattern
import com.rendyhd.vicu.util.RepeatPatterns
import com.rendyhd.vicu.util.pro.ProLayer
import com.rendyhd.vicu.util.pro.ProPrefs
import com.rendyhd.vicu.util.pro.RepeatRule
import com.rendyhd.vicu.worker.SyncEngineHarness.Companion.emptyPage
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Pro's repeat rules when a task is completed on the phone (cross-app semantics 21.13): an end by
 * count or by date and skipping missed dates, sent at once or from the queue, and Undo. One small
 * server that repeats tasks the way Vikunja does stands behind the repository and the sync engine.
 */
class RepeatRuleCompletionTest {

    private val now = Instant.parse("2026-12-16T12:00:00Z")

    /** What the server does with the next PATCH requests; after the list runs out it answers. */
    private enum class Patch { ANSWER, LOSE_ANSWER, FAIL, REFUSE }

    private inner class Rig(
        due: String,
        repeatAfter: Long = 86_400,
        repeatMode: Int = 0,
        rule: RepeatRule? = null,
        pattern: RepeatPattern? = null,
    ) {
        var task = JsonObject(
            mapOf(
                "id" to JsonPrimitive(42),
                "title" to JsonPrimitive("Take pills"),
                "project_id" to JsonPrimitive(7),
                "done" to JsonPrimitive(false),
                "due_date" to JsonPrimitive(due),
                "repeat_after" to JsonPrimitive(repeatAfter),
                "repeat_mode" to JsonPrimitive(repeatMode),
            ),
        )
        var online = true
        val script = mutableListOf<Patch>()
        val patches = mutableListOf<String>()

        val synced = InMemorySyncedEntries(
            buildMap {
                rule?.let { put(ProPrefs.repeatRuleKey(42), it.toJson()) }
                pattern?.let { put(RepeatPatterns.keyOf(42), RepeatPatterns.write(it)) }
            },
        )
        val behavior = BehaviorPrefsStore(InMemoryPreferencesDataStore())
        val clock = MutableTimeSource(now)
        val taskDao = FakeTaskDao(
            listOf(
                cachedTaskEntity(id = 42, dueDate = due)
                    .copy(done = false, relatedTasksJson = "{}", repeatAfter = repeatAfter, repeatMode = repeatMode),
            ),
        )
        private val queue = FakePendingActionDao()
        private val completed = CompletedRepeats()

        private val app = TaskRepositoryHarness(
            taskDao = taskDao,
            pendingActionDao = queue,
            behaviorPrefsStore = behavior,
            synced = synced,
            completedRepeats = completed,
            time = clock,
        ) { serve(it) }
        private val sync = SyncEngineHarness(
            taskDao = taskDao,
            pendingActionDao = queue,
            behaviorPrefsStore = behavior,
            synced = synced,
            completedRepeats = completed,
            time = clock,
        ) { serve(it) }
        val repository get() = app.repository

        suspend fun proOn(): Rig = apply { behavior.setProEnabled(true) }
        suspend fun sync() = sync.engine.performSync()
        suspend fun queued() = queue.snapshot()
        suspend fun rule(): RepeatRule? = ProPrefs.readRepeatRule(synced.entries.first()[ProPrefs.repeatRuleKey(42)])
        suspend fun pattern(): RepeatPattern? = RepeatPatterns.read(synced.entries.first()[RepeatPatterns.keyOf(42)])
        fun due(): String = task.getValue("due_date").jsonPrimitive.content
        fun done(): Boolean = task.getValue("done").jsonPrimitive.boolean

        private fun MockRequestHandleScope.serve(request: HttpRequestData): HttpResponseData {
            if (!online) return respond("", HttpStatusCode.ServiceUnavailable)
            if (request.url.encodedPath == "/tasks" && request.url.parameters["q"] == null) {
                // The refresh after the replay: a task missing from its listing would leave the phone.
                val page = """{"items":[$task],"total":1,"page":1,"per_page":100,"total_pages":1}"""
                return respond(page, HttpStatusCode.OK, authTestJsonHeaders)
            }
            if (request.url.encodedPath != "/tasks/42") return emptyPage()
            if (request.method == HttpMethod.Patch) {
                val body = (request.body as TextContent).text
                when (if (script.isEmpty()) Patch.ANSWER else script.removeAt(0)) {
                    Patch.FAIL -> return respond("", HttpStatusCode.ServiceUnavailable)
                    Patch.REFUSE -> return respond("""{"title":"Forbidden"}""", HttpStatusCode.Forbidden, authTestJsonHeaders)
                    Patch.LOSE_ANSWER -> {
                        change(body)
                        return respond("", HttpStatusCode.ServiceUnavailable)
                    }
                    Patch.ANSWER -> change(body)
                }
            }
            return respond(task.toString(), HttpStatusCode.OK, authTestJsonHeaders)
        }

        /** A merge patch, and Vikunja's own repeat: from the repeat the task held before the change. */
        private fun change(body: String) {
            patches += body
            val old = task
            task = JsonObject(old + Json.parseToJsonElement(body).jsonObject)
            if (old.getValue("done").jsonPrimitive.boolean || !done()) return
            val after = old.getValue("repeat_after").jsonPrimitive.long
            val next = when {
                old.getValue("repeat_mode").jsonPrimitive.int == 1 -> nextMonth(due())
                after > 0L -> (Instant.parse(due()) + after.seconds).toString()
                else -> return
            }
            task = JsonObject(task + mapOf("done" to JsonPrimitive(false), "due_date" to JsonPrimitive(next)))
        }

        private fun nextMonth(due: String): String {
            val month = due.substring(5, 7).toInt()
            return if (month == 12) "${due.take(4).toInt() + 1}-01${due.drop(7)}" else due.take(5) + (month + 1).toString().padStart(2, '0') + due.drop(7)
        }
    }

    private val today = "2026-12-16T23:59:59Z"
    private val tomorrow = "2026-12-17T23:59:59Z"
    private val off = """{"repeat_after":0,"repeat_mode":0}"""
    private val done = """{"done":true}"""

    // --- Sent at once ---

    @Test
    fun `a completion lowers the count`() = runTest {
        val rig = Rig(today, rule = RepeatRule(count = 3)).proOn()

        assertIs<NetworkResult.Success<*>>(rig.repository.setDone(42, true))

        assertEquals(listOf(done), rig.patches)
        assertEquals(RepeatRule(count = 2), rig.rule())
        assertEquals(tomorrow, rig.taskDao.entity(42)!!.dueDate)
    }

    @Test
    fun `the last of N times turns the repeat off and completes the task`() = runTest {
        val rig = Rig(today, rule = RepeatRule(count = 1)).proOn()

        rig.repository.setDone(42, true)

        assertEquals(listOf(off, done), rig.patches)
        assertNull(rig.rule())
        val stored = rig.taskDao.entity(42)!!
        assertTrue(stored.done)
        assertEquals(today, stored.dueDate)
        assertEquals(0L, stored.repeatAfter)
    }

    @Test
    fun `a repeat ends when the next day is after its last one`() = runTest {
        val goesOn = Rig(today, rule = RepeatRule(until = "2026-12-17")).proOn()
        goesOn.repository.setDone(42, true)
        assertEquals(listOf(done), goesOn.patches)
        assertEquals(RepeatRule(until = "2026-12-17"), goesOn.rule())

        goesOn.repository.setDone(42, true)

        assertEquals(listOf(done, off, done), goesOn.patches)
        assertTrue(goesOn.done())
        assertNull(goesOn.rule())
    }

    @Test
    fun `missed dates are skipped`() = runTest {
        val rig = Rig("2026-12-10T23:59:59Z", rule = RepeatRule(catchUp = true)).proOn()

        rig.repository.setDone(42, true)

        assertEquals(listOf(done, """{"due_date":"$today"}"""), rig.patches)
        assertEquals(today, rig.taskDao.entity(42)!!.dueDate)
        assertEquals(RepeatRule(catchUp = true), rig.rule())
    }

    @Test
    fun `skipping missed dates that cannot be sent waits in the queue`() = runTest {
        val rig = Rig("2026-12-10T23:59:59Z", rule = RepeatRule(count = 5, catchUp = true)).proOn()
        rig.script += listOf(Patch.ANSWER, Patch.FAIL)

        rig.repository.setDone(42, true)

        assertEquals(listOf("""{"due_date":"$today"}"""), rig.queued().map { it.payload })
        assertEquals(today, rig.taskDao.entity(42)!!.dueDate)

        rig.sync()

        assertEquals(today, rig.due())
        assertEquals(RepeatRule(count = 4, catchUp = true), rig.rule())
        assertTrue(rig.queued().isEmpty())
    }

    @Test
    fun `without Pro or its availability layer the rule is left alone`() = runTest {
        val rig = Rig(today, rule = RepeatRule(count = 1))
        rig.repository.setDone(42, true)
        rig.proOn().behavior.setProLayer(ProLayer.AVAILABILITY, false)
        rig.repository.setDone(42, true)

        assertEquals(listOf(done, done), rig.patches)
        assertEquals(RepeatRule(count = 1), rig.rule())
    }

    @Test
    fun `an occurrence completed elsewhere leaves the count alone`() = runTest {
        val rig = Rig(today, rule = RepeatRule(count = 3)).proOn()
        rig.task = JsonObject(rig.task + ("due_date" to JsonPrimitive(tomorrow)))

        rig.repository.setDone(42, true)

        assertTrue(rig.patches.isEmpty())
        assertEquals(RepeatRule(count = 3), rig.rule())
    }

    @Test
    fun `a completion the server refuses gives the repeat back`() = runTest {
        val rig = Rig(today, rule = RepeatRule(count = 1)).proOn()
        rig.script += listOf(Patch.ANSWER, Patch.REFUSE)

        assertIs<NetworkResult.Error>(rig.repository.setDone(42, true))

        assertEquals(listOf(off, """{"repeat_after":86400,"repeat_mode":0}"""), rig.patches)
        assertEquals(RepeatRule(count = 1), rig.rule())
        assertFalse(rig.taskDao.entity(42)!!.done)
    }

    // --- Set days (section 27) ---

    @Test
    fun `a task on set days lowers the count with its next dates`() = runTest {
        val rig = Rig("2026-12-18T23:59:59Z", rule = RepeatRule(count = 2), pattern = RepeatPatterns.WEEKDAYS).proOn()

        rig.repository.setDone(42, true)

        assertEquals(listOf("""{"due_date":"2026-12-21T23:59:59Z"}"""), rig.patches)
        assertEquals(RepeatRule(count = 1), rig.rule())
        assertEquals(RepeatPatterns.WEEKDAYS, rig.pattern())
    }

    @Test
    fun `set days end by their own next day and go with the rule`() = runTest {
        // A plain daily repeat would go on to Saturday the 19th; the next weekday is the 21st.
        val rig = Rig("2026-12-18T23:59:59Z", rule = RepeatRule(until = "2026-12-20"), pattern = RepeatPatterns.WEEKDAYS).proOn()

        rig.repository.setDone(42, true)

        assertEquals(listOf(off, done), rig.patches)
        assertTrue(rig.done())
        assertNull(rig.rule())
        assertNull(rig.pattern())

        rig.repository.setDone(42, false)

        assertEquals("""{"done":false,"repeat_after":86400,"repeat_mode":0}""", rig.patches.last())
        assertEquals(RepeatRule(until = "2026-12-20"), rig.rule())
        assertEquals(RepeatPatterns.WEEKDAYS, rig.pattern())
    }

    @Test
    fun `missed months on set days are skipped`() = runTest {
        val rig = Rig(
            "2026-09-30T23:59:59Z",
            repeatAfter = 0,
            repeatMode = 1,
            rule = RepeatRule(catchUp = true),
            pattern = RepeatPatterns.LAST_WORKING_DAY,
        ).proOn()

        rig.repository.setDone(42, true)

        assertEquals(listOf("""{"due_date":"2026-10-30T23:59:59Z"}""", """{"due_date":"2026-12-31T23:59:59Z"}"""), rig.patches)
    }

    // --- Undo ---

    @Test
    fun `undo puts the count and the dates back`() = runTest {
        val rig = Rig("2026-12-10T23:59:59Z", rule = RepeatRule(count = 3, catchUp = true)).proOn()
        rig.repository.setDone(42, true)

        rig.repository.setDone(42, false)

        assertEquals("2026-12-10T23:59:59Z", rig.due())
        assertEquals(RepeatRule(count = 3, catchUp = true), rig.rule())
    }

    @Test
    fun `undo of the last completion brings the repeat back`() = runTest {
        val rig = Rig(today, rule = RepeatRule(count = 1)).proOn()
        rig.repository.setDone(42, true)

        rig.repository.setDone(42, false)

        assertFalse(rig.done())
        assertEquals(86_400L, rig.task.getValue("repeat_after").jsonPrimitive.long)
        assertEquals(86_400L, rig.taskDao.entity(42)!!.repeatAfter)
        assertEquals(RepeatRule(count = 1), rig.rule())
    }

    @Test
    fun `undo offline of the last completion is queued with the repeat`() = runTest {
        val rig = Rig(today, rule = RepeatRule(count = 1)).proOn()
        rig.repository.setDone(42, true)
        rig.online = false

        rig.repository.setDone(42, false)

        assertEquals(86_400L, rig.taskDao.entity(42)!!.repeatAfter)
        assertEquals(RepeatRule(count = 1), rig.rule())
        rig.online = true
        rig.sync()
        assertFalse(rig.done())
        assertEquals(86_400L, rig.task.getValue("repeat_after").jsonPrimitive.long)
    }

    @Test
    fun `undo leaves a rule chosen since alone`() = runTest {
        val rig = Rig(today, rule = RepeatRule(count = 3)).proOn()
        rig.repository.setDone(42, true)
        rig.synced.set(ProPrefs.repeatRuleKey(42), RepeatRule(count = 9).toJson())

        rig.repository.setDone(42, false)

        assertEquals(RepeatRule(count = 9), rig.rule())
    }

    // --- From the queue ---

    @Test
    fun `an offline completion lowers the count once and only when it is sent`() = runTest {
        val rig = Rig(today, rule = RepeatRule(count = 3)).proOn()
        rig.online = false
        rig.repository.setDone(42, true)
        rig.sync()
        assertEquals(RepeatRule(count = 3), rig.rule())

        rig.online = true
        rig.sync()
        rig.sync()

        assertEquals(listOf(done), rig.patches)
        assertEquals(RepeatRule(count = 2), rig.rule())
        assertTrue(rig.queued().isEmpty())
    }

    @Test
    fun `an offline completion undone before it is sent keeps the count`() = runTest {
        val rig = Rig(today, rule = RepeatRule(count = 3)).proOn()
        rig.online = false
        rig.repository.setDone(42, true)
        rig.repository.setDone(42, false)

        rig.online = true
        rig.sync()

        assertEquals(today, rig.due())
        assertEquals(RepeatRule(count = 3), rig.rule())
    }

    @Test
    fun `a completion from a notification or widget ends the repeat when it is sent`() = runTest {
        val rig = Rig(today, rule = RepeatRule(count = 1)).proOn()
        rig.repository.setDoneInBackground(42, true)
        assertTrue(rig.patches.isEmpty())

        rig.sync()

        assertEquals(listOf(off, done), rig.patches)
        assertTrue(rig.done())
        assertNull(rig.rule())
    }

    @Test
    fun `undo after the queue was sent puts everything back`() = runTest {
        val moved = Rig(today, rule = RepeatRule(count = 3)).proOn()
        moved.repository.setDoneInBackground(42, true)
        moved.sync()
        moved.repository.setDone(42, false)
        assertEquals(today, moved.due())
        assertEquals(RepeatRule(count = 3), moved.rule())

        val ended = Rig(today, rule = RepeatRule(count = 1)).proOn()
        ended.repository.setDoneInBackground(42, true)
        ended.sync()
        ended.repository.setDone(42, false)
        assertFalse(ended.done())
        assertEquals(86_400L, ended.task.getValue("repeat_after").jsonPrimitive.long)
        assertEquals(RepeatRule(count = 1), ended.rule())
    }

    @Test
    fun `missed dates are skipped when the queue is sent`() = runTest {
        val rig = Rig("2026-12-10T23:59:59Z", rule = RepeatRule(catchUp = true)).proOn()
        rig.repository.setDoneInBackground(42, true)
        rig.script += listOf(Patch.ANSWER, Patch.FAIL)

        rig.sync()
        rig.sync()

        assertEquals(listOf(done, """{"due_date":"$today"}"""), rig.patches)
        assertEquals(today, rig.due())
        assertTrue(rig.queued().isEmpty())
    }

    @Test
    fun `a completion whose answer was lost lowers the count once`() = runTest {
        // Sent at once, the answer lost.
        val direct = Rig("2026-12-10T23:59:59Z", rule = RepeatRule(count = 3, catchUp = true)).proOn()
        direct.script += Patch.LOSE_ANSWER
        direct.repository.setDone(42, true)
        assertEquals(RepeatRule(count = 3, catchUp = true), direct.rule())
        direct.sync()
        assertEquals(listOf(done, """{"due_date":"$today"}"""), direct.patches)
        assertEquals(RepeatRule(count = 2, catchUp = true), direct.rule())

        // Sent from the queue, the answer lost.
        val queued = Rig(today, rule = RepeatRule(count = 3)).proOn()
        queued.repository.setDoneInBackground(42, true)
        queued.script += Patch.LOSE_ANSWER
        queued.sync()
        queued.sync()
        assertEquals(listOf(done), queued.patches)
        assertEquals(RepeatRule(count = 2), queued.rule())
        assertTrue(queued.queued().isEmpty())
    }

    @Test
    fun `the last completion cut off half way is finished by the queue`() = runTest {
        for (cut in listOf(Patch.FAIL, Patch.LOSE_ANSWER)) {
            val rig = Rig(today, rule = RepeatRule(count = 1)).proOn()
            rig.script += listOf(Patch.ANSWER, cut)
            rig.repository.setDone(42, true)
            assertEquals(1, rig.queued().size, "$cut")

            rig.sync()

            assertEquals(listOf(off, done), rig.patches, "$cut")
            assertTrue(rig.done(), "$cut")
            assertNull(rig.rule(), "$cut")

            rig.repository.setDone(42, false)

            assertFalse(rig.done(), "$cut")
            assertEquals(86_400L, rig.task.getValue("repeat_after").jsonPrimitive.long, "$cut")
            assertEquals(RepeatRule(count = 1), rig.rule(), "$cut")
        }
    }

    @Test
    fun `undo of a last completion cut off half way gives the repeat back`() = runTest {
        val rig = Rig(today, rule = RepeatRule(count = 1)).proOn()
        rig.script += listOf(Patch.ANSWER, Patch.FAIL)
        rig.repository.setDone(42, true)

        rig.repository.setDone(42, false)
        rig.sync()

        assertFalse(rig.done())
        assertEquals(86_400L, rig.task.getValue("repeat_after").jsonPrimitive.long)
        assertEquals(RepeatRule(count = 1), rig.rule())
    }
}
