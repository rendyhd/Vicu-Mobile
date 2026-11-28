package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.auth.authTestJson
import com.rendyhd.vicu.auth.authTestJsonHeaders
import com.rendyhd.vicu.data.remote.api.VikunjaApiService
import com.rendyhd.vicu.util.SubtaskOrder
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals

/** New subtasks go to the end of their list in the order they were made (cross-app semantics 19.1). */
class SubtaskPlacerTest {

    /** The order view of project 10, held in memory. */
    private class FakePositions(val positions: MutableMap<Long, Double>) : SubtaskPositions {
        val writes = mutableListOf<Pair<Long, Double>>()

        override suspend fun read(projectId: Long, subtaskIds: List<Long>) =
            SubtaskPositionsRead(viewId = 7, positions = positions.filterKeys { it in subtaskIds })

        override suspend fun write(viewId: Long, writes: List<SubtaskOrder.SubtaskWrite>): Boolean {
            writes.forEach {
                this.writes += it.id to it.position
                positions[it.id] = it.position
            }
            return true
        }

        override suspend fun refreshTask(taskId: Long) = true

        override suspend fun hasWaitingChanges(taskIds: Collection<Long>) = false
    }

    private val parentJson = """{"id":1,"title":"Groceries","project_id":10,"related_tasks":{"subtask":[""" +
        listOf(2, 3, 4, 5).joinToString(",") { """{"id":$it,"title":"Item $it","project_id":10}""" } + "]}}"

    private val api = VikunjaApiService(
        HttpClient(MockEngine { respond(content = parentJson, headers = authTestJsonHeaders) }) {
            install(ContentNegotiation) { json(authTestJson) }
        },
        authTestJson,
    )

    @Test
    fun severalNewSubtasksEndUpLastInTheOrderMade() = runTest {
        withContext(Dispatchers.Default) {
            // Vikunja gives each new task half of the lowest position: 4, then 5, both above the rest.
            val positions = FakePositions(mutableMapOf(2L to 65_536.0, 3L to 131_072.0, 4L to 32_768.0, 5L to 16_384.0))
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val placer = SubtaskPlacer(api, positions, orderPreferences = { null }, scope = scope)
            val placed = async(start = CoroutineStart.UNDISPATCHED) { placer.placed.take(2).toList() }

            placer.placeAtEndInBackground(parentId = 1, childId = 4)
            placer.placeAtEndInBackground(parentId = 1, childId = 5)
            withTimeout(10_000) { assertEquals(listOf(1L, 1L), placed.await()) }
            scope.cancel()

            assertEquals(listOf(4L to 196_608.0, 5L to 262_144.0), positions.writes)
            val order = SubtaskOrder.sortByPosition(listOf(2L, 3L, 4L, 5L)) { positions.positions[it] }
            assertEquals(listOf(2L, 3L, 4L, 5L), order)
        }
    }
}
