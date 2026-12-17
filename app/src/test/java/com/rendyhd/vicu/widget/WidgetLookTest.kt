package com.rendyhd.vicu.widget

import androidx.compose.ui.graphics.Color
import com.rendyhd.vicu.ui.theme.VicuDarkColorScheme
import com.rendyhd.vicu.ui.theme.VicuDarkColors
import com.rendyhd.vicu.ui.theme.VicuLightColorScheme
import com.rendyhd.vicu.ui.theme.VicuLightColors
import com.rendyhd.vicu.ui.theme.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLookTest {

    private val schemes = WidgetSchemes(light = VicuLightColorScheme, dark = VicuDarkColorScheme)

    // The app colour is Glance's own and unchanged; these are the backgrounds the app works out itself.
    private val ownBackgrounds = listOf(WidgetBackground.NEUTRAL, WidgetBackground.BLACK, WidgetBackground.WHITE)

    private fun look(background: WidgetBackground, opacity: Int = 100, textSize: WidgetTextSize = WidgetTextSize.DEFAULT): WidgetLook {
        val toned = schemes.toned(background.tone)
        val solid = widgetBackgroundColors(background, toned) { error("the app colour needs a device") }
        return WidgetLook(WidgetAppearance(background, opacity, textSize), toned, solid)
    }

    @Test
    fun `black is black with the dark theme's text in both themes and white the other way round`() {
        val black = look(WidgetBackground.BLACK)
        assertEquals(DayNight(Color.Black, Color.Black), black.solidBackground)
        assertEquals(VicuDarkColorScheme.onSurface, black.schemes.light.onSurface)
        assertEquals(VicuDarkColorScheme.onSurface, black.schemes.dark.onSurface)

        val white = look(WidgetBackground.WHITE)
        assertEquals(DayNight(Color.White, Color.White), white.solidBackground)
        assertEquals(VicuLightColorScheme.onSurface, white.schemes.light.onSurface)
        assertEquals(VicuLightColorScheme.onSurface, white.schemes.dark.onSurface)

        val neutral = look(WidgetBackground.NEUTRAL)
        assertEquals(DayNight(VicuLightColorScheme.surface, VicuDarkColorScheme.surface), neutral.solidBackground)
        assertEquals(VicuLightColorScheme.onSurface, neutral.schemes.light.onSurface)
        assertEquals(VicuDarkColorScheme.onSurface, neutral.schemes.dark.onSurface)
    }

    @Test
    fun `only the background fades with the opacity`() {
        for (opacity in WidgetAppearance.OPACITY_STOPS) {
            val look = look(WidgetBackground.BLACK, opacity)
            assertEquals(opacity / 100f, look.backgroundColors.day.alpha, 0.005f)
            assertEquals(opacity / 100f, look.backgroundColors.night.alpha, 0.005f)
            assertEquals(1f, look.solidBackground.day.alpha)
            assertEquals(1f, look.schemes.light.onSurface.alpha)
        }
    }

    @Test
    fun `status colours follow the widget's tone, not the phone's theme`() {
        val light = VicuLightColorScheme.error
        val dark = VicuDarkColorScheme.error

        assertEquals(DayNight(light, dark), look(WidgetBackground.NEUTRAL).roleColors(light, dark))
        assertEquals(DayNight(dark, dark), look(WidgetBackground.BLACK).roleColors(light, dark))
        assertEquals(DayNight(light, light), look(WidgetBackground.WHITE).roleColors(light, dark))
    }

    @Test
    fun `text and marks read on every solid background`() {
        for (background in ownBackgrounds) {
            val look = look(background)
            for (night in listOf(false, true)) {
                val on = look.solidBackground.of(night)
                val scheme = if (night) look.schemes.dark else look.schemes.light
                val where = "$background, ${if (night) "dark" else "light"} theme"

                fun text(name: String, color: Color) =
                    assertTrue("$name on $where: ${contrastRatio(color, on)}", contrastRatio(color, on) >= 4.5)
                fun mark(name: String, color: Color) =
                    assertTrue("$name on $where: ${contrastRatio(color, on)}", contrastRatio(color, on) >= 3.0)

                text("title", scheme.onSurface)
                text("date", scheme.onSurfaceVariant)
                text("overdue", look.roleColors(VicuLightColorScheme.error, VicuDarkColorScheme.error).of(night))
                mark("tick ring", scheme.outline)
                mark("+ button", scheme.primary)
                for (priority in 1..5) {
                    val colors = look.roleColors(
                        light = (VicuLightColors.priorityDot(priority) ?: VicuLightColors.priorityDotLow).rim,
                        dark = (VicuDarkColors.priorityDot(priority) ?: VicuDarkColors.priorityDotLow).rim,
                    )
                    mark("priority $priority", colors.of(night))
                }
            }
        }
    }

    @Test
    fun `text sizes come from the appearance`() {
        assertEquals(12f, look(WidgetBackground.BLACK, textSize = WidgetTextSize.SMALL).sp(14).value)
        assertEquals(14f, look(WidgetBackground.BLACK).sp(14).value)
        assertEquals(16f, look(WidgetBackground.BLACK, textSize = WidgetTextSize.LARGE).sp(14).value)
    }
}
