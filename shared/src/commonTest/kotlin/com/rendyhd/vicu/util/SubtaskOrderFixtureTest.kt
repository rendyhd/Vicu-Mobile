package com.rendyhd.vicu.util

import com.rendyhd.vicu.util.SubtaskOrder.DoneItem
import com.rendyhd.vicu.util.SubtaskOrder.FindItem
import com.rendyhd.vicu.util.SubtaskOrder.OrderViewCandidate
import com.rendyhd.vicu.util.SubtaskOrder.ShownSubtask
import com.rendyhd.vicu.util.SubtaskOrder.SubtaskOrderPlan
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Runs every `subtaskOrder` vector group of `test-fixtures/cross-app-semantics-v1.json` (contract section 19). */
class SubtaskOrderFixtureTest {
    private val root: JsonObject = Json.parseToJsonElement(CrossAppFixture.readTestFixture("cross-app-semantics-v1.json"))
        .jsonObject.getValue("subtaskOrder").jsonObject

    private fun group(name: String): List<JsonObject> =
        root.getValue(name).jsonArray.map { it.jsonObject }.also { assertTrue(it.isNotEmpty(), "no $name vectors") }

    private val JsonObject.name: String get() = getValue("name").jsonPrimitive.content

    private fun JsonElement?.positionOrNull(): Double? = (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.doubleOrNull

    private fun JsonElement?.isTrue(): Boolean = (this as? JsonPrimitive)?.booleanOrNull == true

    private fun ids(element: JsonElement): List<Long> = element.jsonArray.map { it.jsonPrimitive.long }

    private fun shown(element: JsonElement): List<ShownSubtask> = element.jsonArray.map { it.jsonObject }.map {
        ShownSubtask(
            id = it.getValue("id").jsonPrimitive.long,
            position = it["position"].positionOrNull(),
            elsewhere = it["elsewhere"].isTrue(),
            title = (it["title"] as? JsonPrimitive)?.content.orEmpty(),
            done = it["done"].isTrue(),
        )
    }

    private fun assertPlan(expect: JsonObject, actual: SubtaskOrderPlan?, name: String) {
        requireNotNull(actual) { "$name: no plan" }
        assertEquals(ids(expect.getValue("order")), actual.order, "$name: order")
        val writes = expect.getValue("writes").jsonArray.map { it.jsonObject }.map {
            it.getValue("id").jsonPrimitive.long to it.getValue("position").jsonPrimitive.doubleOrNull
        }
        assertEquals(writes, actual.writes.map { it.id to it.position }, "$name: writes")
        assertEquals(expect["clearLegacy"].isTrue(), actual.clearLegacy, "$name: clearLegacy")
    }

    @Test
    fun theOrderViewVectorsHold() {
        for (vector in group("orderView")) {
            val views = vector.getValue("views").jsonArray.map { it.jsonObject }.map {
                OrderViewCandidate(
                    id = it.getValue("id").jsonPrimitive.long,
                    viewKind = it.getValue("view_kind").jsonPrimitive.content,
                    position = it["position"].positionOrNull() ?: 0.0,
                )
            }
            assertEquals(vector.getValue("expect").jsonPrimitive.longOrNull, SubtaskOrder.orderViewOf(views), vector.name)
        }
    }

    @Test
    fun theSortVectorsHold() {
        for (vector in group("sort")) {
            val subtasks = vector.getValue("subtasks").jsonArray.map { it.jsonObject }.map {
                it.getValue("id").jsonPrimitive.long to it["position"].positionOrNull()
            }
            val sorted = SubtaskOrder.orderSubtasks(subtasks, { it.second }, vector["legacy"]) { it.first }
            assertEquals(ids(vector.getValue("expect")), sorted.map { it.first }, vector.name)
        }
    }

    @Test
    fun theVersionOneVectorsHold() {
        for (vector in group("legacy")) {
            val order = SubtaskOrder.readSubtaskOrder(vector["order"])
            assertEquals(ids(vector.getValue("expect")), SubtaskOrder.sortSubtasks(ids(vector.getValue("ids")), order) { it }, vector.name)
        }
    }

    @Test
    fun theMoveVectorsHold() {
        for (vector in group("move")) {
            val plan = SubtaskOrder.planSubtaskMove(
                shown(vector.getValue("list")),
                vector.getValue("id").jsonPrimitive.long,
                vector.getValue("to").jsonPrimitive.long.toInt(),
                vector["legacy"].isTrue(),
            )
            val expect = vector.getValue("expect")
            if (expect is JsonNull) assertNull(plan, vector.name) else assertPlan(expect.jsonObject, plan, vector.name)
        }
    }

    @Test
    fun theSortAToZVectorsHold() {
        for (vector in group("sortAZ")) {
            val plan = SubtaskOrder.planSortAZ(shown(vector.getValue("list")), SubtaskOrder.titleCompare(), vector["legacy"].isTrue())
            assertPlan(vector.getValue("expect").jsonObject, plan, vector.name)
        }
    }

    @Test
    fun theDoneToTheEndVectorsHold() {
        for (vector in group("doneToEnd")) {
            val plan = SubtaskOrder.planDoneToEnd(shown(vector.getValue("list")), vector["legacy"].isTrue())
            assertPlan(vector.getValue("expect").jsonObject, plan, vector.name)
        }
    }

    @Test
    fun theDoneVectorsHold() {
        for (vector in group("done")) {
            val items = vector.getValue("items").jsonArray.map { it.jsonObject }.map {
                DoneItem(it.getValue("id").jsonPrimitive.long, it["done"].isTrue())
            }
            val held = (vector["held"] as? JsonArray)?.let(::ids).orEmpty().toSet()
            val layout = SubtaskOrder.doneLayout(items, vector["setting"], held)
            val expect = vector.getValue("expect").jsonObject
            assertEquals(ids(expect.getValue("main")), layout.main, "${vector.name}: main")
            assertEquals(ids(expect.getValue("rest")), layout.rest, "${vector.name}: rest")
        }
    }

    @Test
    fun theFindVectorsHold() {
        for (vector in group("find")) {
            val subtasks = vector.getValue("subtasks").jsonArray.map { it.jsonObject }.map {
                FindItem(
                    id = it.getValue("id").jsonPrimitive.long,
                    title = it.getValue("title").jsonPrimitive.content,
                    done = it["done"].isTrue(),
                )
            }
            val found = SubtaskOrder.findSubtasks(subtasks, vector.getValue("text").jsonPrimitive.content)
            assertEquals(ids(vector.getValue("expect")), found, vector.name)
        }
    }

    @Test
    fun aDoneSettingThatIsNotAStringActsAsTheDefault() {
        assertNull(SubtaskOrder.readSubtaskDone(JsonPrimitive(true)))
        assertNull(SubtaskOrder.readSubtaskDone(JsonNull))
        assertEquals(SubtaskOrder.SubtaskDoneSetting.HIDE, SubtaskOrder.readSubtaskDone(JsonPrimitive("hide")))
    }

    @Test
    fun movedIdStaysInsideTheList() {
        assertEquals(listOf(2L, 1L, 3L), SubtaskOrder.movedId(listOf(1L, 2L, 3L), 1L, 1))
        assertNull(SubtaskOrder.movedId(listOf(1L, 2L, 3L), 1L, -1))
    }
}
