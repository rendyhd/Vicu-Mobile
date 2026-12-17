package com.rendyhd.vicu.ui.components.task

import com.rendyhd.vicu.ui.theme.DesignTokensFixture
import com.rendyhd.vicu.ui.theme.VicuDarkColors
import com.rendyhd.vicu.ui.theme.VicuLightColors
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The priority dot equals design-tokens-v1.json `priority` (design system 3). */
class PriorityMarkTest {
    private val priority = DesignTokensFixture.root.getValue("priority").jsonObject

    @Test
    fun `every level of the fixture is a dot`() {
        val levels = priority.getValue("levels").jsonObject
        assertEquals(setOf("1", "2", "3", "4", "5"), levels.keys)
        for ((level, entry) in levels) {
            assertEquals("dot", entry.jsonObject.getValue("mark").jsonPrimitive.content, "level $level")
            assertNotNull(VicuLightColors.priorityDot(level.toInt()), "level $level")
        }
    }

    @Test
    fun `no priority and out of range levels draw nothing`() {
        for (colors in listOf(VicuLightColors, VicuDarkColors)) {
            for (level in listOf(0, 6, -1)) assertNull(colors.priorityDot(level))
        }
    }

    @Test
    fun `the dot and the place it keeps in a row are the fixture's`() {
        val dot = priority.getValue("dot").jsonObject.mapValues { it.value.jsonPrimitive.int }
        val drawn = mapOf(
            "size" to PriorityDotSize,
            "slot" to PriorityDotSlot,
            "gap" to PriorityDotGap,
            "edge" to PriorityDotEdge,
            "rim" to PriorityDotRim,
        )
        assertEquals(dot, drawn.mapValues { it.value.value.toInt() })
    }
}
