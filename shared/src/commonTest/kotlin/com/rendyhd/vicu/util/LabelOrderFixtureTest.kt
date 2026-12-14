package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.LabelOrder
import com.rendyhd.vicu.domain.model.LabelOrderSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The `labelOrder` vectors of test-fixtures/cross-app-semantics-v1.json (contract section 26).
 * The desktop runs the same file.
 */
class LabelOrderFixtureTest {

    @Serializable
    private data class FixtureLabel(
        val id: Long,
        val title: String,
        val created: String? = null,
    ) {
        fun label() = Label(id = id, title = title, created = created.orEmpty())
    }

    @Serializable
    private data class SortVector(
        val name: String,
        val order: String,
        val manual: JsonArray? = null,
        val expect: List<Long>,
    )

    @Serializable
    private data class ReadOrderVector(val name: String, val value: JsonElement, val expect: String)

    @Serializable
    private data class ReadManualVector(val name: String, val value: JsonElement, val expect: List<Long>)

    @Serializable
    private data class WritableVector(val key: String, val value: JsonElement, val expect: Boolean)

    @Serializable
    private data class DragVector(val order: String, val expect: Boolean)

    @Serializable
    private data class Block(
        val labels: List<FixtureLabel>,
        val sort: List<SortVector>,
        val readOrder: List<ReadOrderVector>,
        val readManual: List<ReadManualVector>,
        val writable: List<WritableVector>,
        val drag: List<DragVector>,
    )

    private val json = Json { ignoreUnknownKeys = true }

    private val block: Block by lazy {
        val root = json.parseToJsonElement(CrossAppFixture.readTestFixture("cross-app-semantics-v1.json")).jsonObject
        json.decodeFromJsonElement(Block.serializer(), root.getValue("labelOrder"))
    }

    @Test
    fun `each order sorts the labels identically from any input order`() {
        val labels = block.labels.map { it.label() }
        for (v in block.sort) {
            val order = LabelOrder.parse(v.order)
            val manual = LabelOrderSettings.readManualIds(v.manual)
            assertEquals(v.expect, LabelOrderSettings.sortLabels(labels, order, manual).map { it.id }, v.name)
            assertEquals(v.expect, LabelOrderSettings.sortLabels(labels.reversed(), order, manual).map { it.id }, "${v.name} (reversed)")
        }
    }

    @Test
    fun `reads label_order values with fallback to title`() {
        for (v in block.readOrder) {
            assertEquals(v.expect, LabelOrderSettings.readOrder(v.value).key, v.name)
        }
    }

    @Test
    fun `reads label_order manual arrays sanitizing duplicates and invalid entries`() {
        for (v in block.readManual) {
            assertEquals(v.expect, LabelOrderSettings.readManualIds(v.value), v.name)
        }
    }

    @Test
    fun `validates writable synced pref values`() {
        for (v in block.writable) {
            assertEquals(v.expect, LabelOrderSettings.isWritablePref(v.key, v.value), "${v.key}=${v.value}")
        }
    }

    @Test
    fun `only allows dragging in manual order`() {
        for (v in block.drag) {
            assertEquals(v.expect, LabelOrder.parse(v.order).canReorder, v.order)
        }
    }
}
