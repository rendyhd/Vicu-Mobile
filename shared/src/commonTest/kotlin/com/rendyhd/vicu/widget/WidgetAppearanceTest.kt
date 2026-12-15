package com.rendyhd.vicu.widget

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WidgetAppearanceTest {

    private val cachedState = TaskWidgetState(
        viewType = WidgetViewType.PROJECT,
        viewId = "42",
        viewName = "Work",
        tasks = listOf(WidgetTaskItem(id = 1L, title = "Task")),
        totalCount = 1,
        lastUpdated = "2026-12-15T08:00:00Z",
    )

    @Test
    fun textSizesAreTheListNameTitleAndDateOfEachSize() {
        fun sizes(base: Int) = WidgetTextSize.entries.map { it.sp(base) }

        assertEquals(listOf(16, 18, 20), sizes(18))
        assertEquals(listOf(12, 14, 16), sizes(14))
        assertEquals(listOf(11, 11, 12), sizes(11))
    }

    @Test
    fun noTextGoesUnderTheFloorAndEverySizeKeepsItsOrder() {
        for (base in 11..24) {
            val (small, default, large) = WidgetTextSize.entries.map { it.sp(base) }
            assertTrue(small >= WidgetTextSize.MIN_SP, "small of $base")
            assertEquals(base, default)
            assertTrue(small <= default && default < large, "order of $base")
        }
    }

    @Test
    fun opacityIsOneOfTheStops() {
        assertEquals(listOf(0, 25, 50, 75, 100), WidgetAppearance.OPACITY_STOPS)
        assertEquals(0, WidgetAppearance.snapOpacity(-20))
        assertEquals(0, WidgetAppearance.snapOpacity(12))
        assertEquals(25, WidgetAppearance.snapOpacity(13))
        assertEquals(50, WidgetAppearance.snapOpacity(60))
        assertEquals(100, WidgetAppearance.snapOpacity(400))
        assertEquals(75, WidgetAppearance(opacity = 70).shownOpacity)
    }

    @Test
    fun blackAndWhiteBringTheirOwnTextTheOthersFollowThePhone() {
        assertEquals(WidgetTone.SYSTEM, WidgetBackground.APP.tone)
        assertEquals(WidgetTone.SYSTEM, WidgetBackground.NEUTRAL.tone)
        assertEquals(WidgetTone.DARK, WidgetBackground.BLACK.tone)
        assertEquals(WidgetTone.LIGHT, WidgetBackground.WHITE.tone)
    }

    @Test
    fun aWidgetSavedBeforeAppearanceKeepsItsLook() {
        val plain = Json.decodeFromString<WidgetConfig>("""{"viewType":"TODAY"}""")
        val transparent = Json.decodeFromString<WidgetConfig>("""{"viewType":"TODAY","transparentBackground":true}""")

        assertEquals(WidgetAppearance(), plain.look)
        assertEquals(WidgetAppearance(WidgetBackground.APP, opacity = 0), transparent.look)
        assertEquals(WidgetAppearance(opacity = 0), TaskWidgetState(transparentBackground = true).look)
        assertEquals(WidgetAppearance(), TaskWidgetState().look)
    }

    @Test
    fun aChosenLookReplacesTheOldSwitch() {
        val black = WidgetAppearance(WidgetBackground.BLACK, opacity = 50, textSize = WidgetTextSize.LARGE)
        val config = WidgetConfig(transparentBackground = true).withLook(black)

        assertEquals(black, config.look)
        assertEquals(false, config.transparentBackground)
        assertEquals(config, Json.decodeFromString<WidgetConfig>(Json.encodeToString(WidgetConfig.serializer(), config)))
    }

    @Test
    fun changingOnlyTheLookKeepsTheRowsOnTheWidget() {
        val black = WidgetAppearance(WidgetBackground.BLACK, opacity = 75)
        val config = WidgetConfig(cachedState.viewType, cachedState.viewId, cachedState.viewName).withLook(black)

        val state = cachedState.withConfig(config)

        assertEquals(cachedState.copy(appearance = black), state)
        assertEquals(black, state.look)
    }

    @Test
    fun withoutTheAccountTheViewGoesAndTheLookStays() {
        val black = WidgetAppearance(WidgetBackground.BLACK, opacity = 50)
        val config = WidgetConfig(
            viewType = WidgetViewType.PROJECT,
            viewId = "42",
            viewName = "Work",
            groupByProject = true,
            projectOrder = listOf(42L),
            taskOrderKey = "priority",
        )

        assertEquals(WidgetConfig().withLook(black), config.withLook(black).withoutAccount())
        // The old switch counts as a look too.
        assertEquals(WidgetAppearance(opacity = 0), config.copy(transparentBackground = true).withoutAccount().look)
        assertNull(config.withoutAccount().appearance?.takeIf { it != WidgetAppearance() })
    }
}
