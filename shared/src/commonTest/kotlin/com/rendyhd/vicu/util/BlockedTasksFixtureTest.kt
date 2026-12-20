package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.CustomListWire
import com.rendyhd.vicu.domain.model.CustomListWireFilter
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.toDomain
import com.rendyhd.vicu.domain.model.toWire
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The `blockedTasks` vectors of test-fixtures/cross-app-semantics-v1.json (contract section 3.10,
 * the `blocked` condition of 3.2 and Blockers first of 3.6); the desktop runs the same vectors.
 */
class BlockedTasksFixtureTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val block: JsonObject by lazy {
        json.parseToJsonElement(CrossAppFixture.readTestFixture("cross-app-semantics-v1.json")).jsonObject.getValue("blockedTasks").jsonObject
    }

    private val tasks: List<Task> by lazy {
        block.getValue("tasks").jsonArray.map { element ->
            val entry = element.jsonObject
            val blocked = entry["blocked"]?.jsonArray?.map { relation ->
                val r = relation.jsonObject
                Task(id = r.getValue("id").jsonPrimitive.long, title = "", done = r["done"]?.jsonPrimitive?.booleanOrNull == true)
            }
            Task(
                id = entry.getValue("id").jsonPrimitive.long,
                title = entry.getValue("title").jsonPrimitive.content,
                done = entry.getValue("done").jsonPrimitive.booleanOrNull == true,
                projectId = 20,
                relatedTasks = if (blocked != null) mapOf(RelationKind.BLOCKED to blocked) else emptyMap(),
            )
        }
    }

    private val byId by lazy { tasks.associateBy { it.id } }
    private val doneOf: (Long) -> Boolean? = { id -> byId[id]?.done }

    private fun ids(element: kotlinx.serialization.json.JsonElement?): List<Long> =
        element?.jsonArray?.map { it.jsonPrimitive.long }.orEmpty()

    @Test
    fun counts() {
        val vectors = block.getValue("counts").jsonArray
        assertTrue(vectors.isNotEmpty())
        for (element in vectors) {
            val vector = element.jsonObject
            val task = byId.getValue(vector.getValue("id").jsonPrimitive.long)
            val expect = vector.getValue("expect").jsonPrimitive.content.toInt()
            assertEquals(expect, BlockedTasks.count(task, doneOf), vector.getValue("name").jsonPrimitive.content)
            assertEquals(expect, BlockedTasks.openBlockers(task, doneOf).size, vector.getValue("name").jsonPrimitive.content)
            assertEquals(expect > 0, BlockedTasks.isBlocked(task, doneOf))
        }
    }

    @Test
    fun conditions() {
        val vectors = block.getValue("conditions").jsonArray
        assertTrue(vectors.isNotEmpty())
        val today = LocalDate(2026, 12, 20)
        for (element in vectors) {
            val vector = element.jsonObject
            val name = vector.getValue("name").jsonPrimitive.content
            val wire = json.decodeFromJsonElement(CustomListWireFilter.serializer(), vector.getValue("filter"))
            // Through the wire and back, so the synced field is what the evaluator reads.
            val filter = CustomListWire(id = "v", name = name, filter = wire).toDomain().toWire().toDomain().filter
            // The device's copies are the tasks the list is given; the context adds nothing.
            val shown = CustomListFilterBuilder.applyClientSideFilters(tasks, filter, today, TimeZone.UTC)
            assertEquals(ids(vector["expect"]), shown.map { it.id }, name)
            // The same through the context alone, as the list screen passes the phone's copies.
            val context = CustomListContext(taskDone = tasks.associate { it.id to it.done })
            assertEquals(
                ids(vector["expect"]),
                tasks.filter { CustomListFilterBuilder.matches(it, filter, today, TimeZone.UTC, context) }.map { it.id },
                "$name, one task at a time",
            )
        }
    }

    @Test
    fun order() {
        val vectors = block.getValue("order").jsonArray
        assertTrue(vectors.isNotEmpty())
        for (element in vectors) {
            val vector = element.jsonObject
            val name = vector.getValue("name").jsonPrimitive.content
            val rows = ids(vector["rows"]).map { byId.getValue(it) }
            val arranged = BlockedTasks.blockersFirst(rows, doneOf)
            assertEquals(ids(vector["expect"]), arranged.tasks.map { it.id }, name)
            assertEquals(ids(vector["moved"]).toSet(), arranged.moved, "$name, moved")
        }
    }

    @Test
    fun theKeysSurviveTheWireAndAnUnknownValueIsKept() {
        val wire = json.decodeFromString(
            CustomListWireFilter.serializer(),
            """{"due_date_filter":"all","blocked":"sometimes","blockers_first":true}""",
        )
        val domain = CustomListWire(id = "l", name = "L", filter = wire).toDomain().filter
        assertEquals("sometimes", domain.blocked)
        assertEquals(null, domain.blockedCondition)
        assertTrue(domain.blockersFirst)
        val back = CustomListWire(id = "l", name = "L", filter = wire).toDomain().toWire().filter
        assertEquals("sometimes", back.blocked)
        assertEquals(true, back.blockersFirst)

        // Off and absent are not written.
        val plain = CustomListWire(id = "l", name = "L", filter = CustomListWireFilter()).toDomain().toWire()
        val text = json.encodeToString(CustomListWire.serializer(), plain)
        assertFalse("blockers_first" in text, text)
        assertFalse("\"blocked\"" in text, text)
    }

    @Test
    fun theListAppliesBlockersFirstAfterItsSortAndAMovedRowCannotBeDragged() {
        val filter = CustomListWire(
            id = "l",
            name = "L",
            filter = json.decodeFromString(CustomListWireFilter.serializer(), """{"due_date_filter":"all","sort_by":"title","order_by":"asc","blockers_first":true}"""),
        ).toDomain().filter
        val rows = listOf(1L, 2L, 6L).map { byId.getValue(it) }
        val arranged = CustomListFilterBuilder.arrangedTasks(rows, filter, LocalDate(2026, 12, 20), TimeZone.UTC, setOf(20L))
        // By title: Build workbench, Get permit, Pour concrete floor; then each blocker above what it blocks.
        assertEquals(listOf(6L, 2L, 1L), arranged.tasks.map { it.id })
        assertEquals(setOf(2L, 6L), arranged.moved)

        val order = GatheredOrder(ListSort.of(filter), moved = arranged.moved)
        assertFalse(order.canTrade(byId.getValue(2L), byId.getValue(1L)))
        assertFalse(order.canTrade(byId.getValue(1L), byId.getValue(2L)))

        val off = filter.copy(blockersFirst = false)
        val plain = CustomListFilterBuilder.arrangedTasks(rows, off, LocalDate(2026, 12, 20), TimeZone.UTC, setOf(20L))
        assertEquals(listOf(1L, 6L, 2L), plain.tasks.map { it.id })
        assertTrue(plain.moved.isEmpty())
    }
}
