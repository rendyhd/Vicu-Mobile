package com.rendyhd.vicu.util

import kotlinx.serialization.SerialName
import com.rendyhd.vicu.domain.model.ListSortKey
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
    private data class GatheredTask(
        val id: Long,
        val project: Long,
        val title: String,
        val due: String? = null,
        val priority: Int,
        val position: Double = 0.0,
        val created: String,
    ) {
        fun task() = Task(id = id, title = title, projectId = project, dueDate = due.orEmpty(), priority = priority, position = position, created = created)
    }

    @Serializable
    private data class GatheredProject(val id: Long, val title: String, val order: String)

    @Serializable
    private data class GatheredKey(@SerialName("sort_by") val sortBy: String, @SerialName("order_by") val orderBy: String)

    @Serializable
    private data class GatheredList(val name: String, val sort: List<GatheredKey>, val expect: List<Long>, val groups: List<List<Long>>)

    @Serializable
    private data class GatheredDropped(val listed: List<Long>, val writes: Map<Long, Double>)

    @Serializable
    private data class GatheredDrop(
        val name: String,
        val sort: List<GatheredKey>,
        val shown: List<Long>? = null,
        val move: Long,
        val over: Long,
        val expect: GatheredDropped?,
    )

    @Serializable
    private data class Gathered(
        val projects: List<GatheredProject>,
        val tasks: List<GatheredTask>,
        val lists: List<GatheredList>,
        val drops: List<GatheredDrop>,
    ) {
        fun order(sort: List<GatheredKey>) = GatheredOrder(
            ListSort(sort.map { ListSortKey(it.sortBy, it.orderBy) }),
            ProjectOrders(
                settings = TaskOrderSettings(projectOverrides = projects.associate { it.id to TaskOrder.fromKey(it.order)!! }),
                titles = projects.associate { it.id to it.title },
            ),
        )
    }

    @Serializable
    private data class Block(
        val gathered: Gathered,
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

    // --- lists that gather tasks from projects (section 12.7) ---

    @Test
    fun `a gathered list is in its own order - then its projects'`() {
        val tasks = block.gathered.tasks.map { it.task() }
        for (v in block.gathered.lists) {
            val order = block.gathered.order(v.sort)
            assertEquals(v.expect, order.sorted(tasks.shuffled(kotlin.random.Random(v.name.hashCode()))).map { it.id }, v.name)
            assertEquals(v.expect, order.sorted(tasks.reversed()).map { it.id }, "${v.name}, from another start")
        }
    }

    @Test
    fun `rows of a gathered list trade places as their project lets them`() {
        for (v in block.gathered.lists) {
            val order = block.gathered.order(v.sort)
            val shown = order.sorted(block.gathered.tasks.map { it.task() })
            val groupOf = v.groups.flatMap { group -> group.map { it to group } }.toMap()
            for (task in shown) {
                val partners = shown.filter { it.id != task.id && order.canTrade(task, it) }.map { it.id }
                assertEquals(groupOf[task.id].orEmpty() - task.id, partners, "${v.name}: ${task.id}")
            }
            val draggable = shown.filterIndexed { i, task -> order.movesOf(task, shown.getOrNull(i - 1), shown.getOrNull(i + 1)).any }
            assertEquals(groupOf.keys, draggable.mapTo(HashSet()) { it.id }, "${v.name}: the rows that can be dragged")
        }
    }

    @Test
    fun `a drop in a gathered list is a drop in the project`() {
        for (v in block.gathered.drops) {
            val order = block.gathered.order(v.sort)
            val tasks = block.gathered.tasks.map { it.task() }
            val shown = order.sorted(tasks.filter { v.shown == null || it.id in v.shown })
            val dropped = moveTaskInList(shown, v.move, v.over, order::canTrade)?.let { moved ->
                val task = moved.first { it.id == v.move }
                val plan = planDropInProject(
                    project = tasks.filter { it.projectId == task.projectId },
                    displayed = moved.filter { it.id == v.move || order.canTrade(task, it) },
                    taskId = v.move,
                    order = order.dropOrder(task.projectId),
                )!!
                val writes = plan.updates.associate { it.id to it.position }
                GatheredDropped(order.sorted(shown.map { it.copy(position = writes[it.id] ?: it.position) }).map { it.id }, writes)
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
