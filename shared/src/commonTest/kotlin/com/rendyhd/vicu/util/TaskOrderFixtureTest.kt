package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.SyncedPrefKeys
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskOrder
import com.rendyhd.vicu.domain.model.TaskOrderSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The `taskOrder` vectors of test-fixtures/cross-app-semantics-v1.json (contract section 12), and
 * the `syncedPrefs.read` vectors of the task order keys. The desktop runs the same file.
 */
class TaskOrderFixtureTest {

    @Serializable
    private data class FixtureTask(
        val id: Long,
        val title: String,
        val due: String? = null,
        val priority: Int,
        val position: Double = 0.0,
        val created: String? = null,
    ) {
        fun task() = Task(id = id, title = title, dueDate = due.orEmpty(), priority = priority, position = position, created = created.orEmpty())
    }

    @Serializable
    private data class SortVector(val order: String, val expect: List<Long>)

    @Serializable
    private data class ResolveVector(val name: String, val entries: JsonObject, val expect: Map<String, String>)

    @Serializable
    private data class Resolve(val parents: Map<String, Long>, val vectors: List<ResolveVector>)

    @Serializable
    private data class DragVector(val order: String, val groups: List<List<Long>>)

    @Serializable
    private data class DropVector(val name: String, val order: String, val move: Long, val over: Long, val expect: List<Long>?)

    @Serializable
    private data class Block(
        val tasks: List<FixtureTask>,
        val sort: List<SortVector>,
        val resolve: Resolve,
        val drag: List<DragVector>,
        val drop: List<DropVector>,
    )

    @Serializable
    private data class ReadVector(val name: String, val entries: JsonObject, val key: String, val expect: JsonElement)

    private val json = Json { ignoreUnknownKeys = true }

    private val root: JsonObject by lazy { json.parseToJsonElement(CrossAppFixture.readTestFixture("cross-app-semantics-v1.json")).jsonObject }
    private val block: Block by lazy { json.decodeFromJsonElement(Block.serializer(), root.getValue("taskOrder")) }

    private fun orderOf(key: String) = TaskOrder.fromKey(key) ?: TaskOrder.DEFAULT

    @Test
    fun `each order sorts the tasks the same way as the desktop`() {
        val tasks = block.tasks.map { it.task() }
        for (v in block.sort) {
            assertEquals(v.expect, sortProjectTasks(tasks.shuffled(kotlin.random.Random(v.order.hashCode())), orderOf(v.order)).map { it.id }, v.order)
            assertEquals(v.expect, sortProjectTasks(tasks.reversed(), orderOf(v.order)).map { it.id }, "${v.order}, from another start")
        }
    }

    @Test
    fun `a project uses its own order - else its nearest parent's - else the global one`() {
        val parentOf = block.resolve.parents.mapKeys { it.key.toLong() }
        for (v in block.resolve.vectors) {
            val settings = TaskOrderSettings.fromEntries(v.entries)
            for ((project, expected) in v.expect) {
                assertEquals(expected, settings.orderFor(project.toLong(), parentOf).key, "${v.name}: project $project")
            }
        }
    }

    @Test
    fun `rows trade places with the ones the order cannot tell apart`() {
        for (v in block.drag) {
            val order = orderOf(v.order)
            val shown = sortProjectTasks(block.tasks.map { it.task() }, order)
            val groupOf = v.groups.flatMap { group -> group.map { it to group } }.toMap()
            for (task in shown) {
                val partners = shown.filter { it.id != task.id && canTradePlaces(task, it, order) }.map { it.id }
                assertEquals(groupOf[task.id].orEmpty() - task.id, partners, "${v.order}: ${task.id}")
            }
            val draggable = moveOptions(shown, order).filterValues { it.any }.keys
            assertEquals(groupOf.keys, draggable, "${v.order}: the rows that can be dragged")
        }
    }

    @Test
    fun `a drop leaves the list in the order the desktop gives it`() {
        for (v in block.drop) {
            val order = orderOf(v.order)
            val shown = sortProjectTasks(block.tasks.map { it.task() }, order)
            val dropped = moveTaskInList(shown, v.move, v.over, order)?.let { moved ->
                val positions = planDrop(moved, v.move, order)!!.updates.associate { it.id to it.position }
                sortProjectTasks(moved.map { it.copy(position = positions[it.id] ?: it.position) }, order).map { it.id }
            }
            assertEquals(v.expect, dropped, v.name)
        }
    }

    @Test
    fun `the global order reads as the default when absent - null or unknown`() {
        val reads = root.getValue("syncedPrefs").jsonObject.getValue("read").let { json.decodeFromJsonElement(kotlinx.serialization.builtins.ListSerializer(ReadVector.serializer()), it) }
        for (v in reads.filter { it.key == SyncedPrefKeys.TASK_ORDER }) {
            assertEquals(v.expect.jsonPrimitive.content, TaskOrderSettings.fromEntries(v.entries).global.key, v.name)
        }
    }
}
