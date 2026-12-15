package com.rendyhd.vicu.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.color.ColorProviders
import androidx.glance.material3.ColorProviders as glanceColorProviders
import androidx.glance.unit.ColorProvider
import com.rendyhd.vicu.data.local.ThemePrefsStore
import com.rendyhd.vicu.ui.theme.VicuDarkColorScheme
import com.rendyhd.vicu.ui.theme.VicuLightColorScheme
import kotlinx.coroutines.flow.first
import org.koin.core.context.GlobalContext

/**
 * The widgets' colours: the Vicu scheme, or the wallpaper scheme when Settings has device colours on
 * (Android 12 and later), the same choice as `VicuTheme`.
 *
 * Both are resolved here, in the app, and handed to Glance as fixed day and night values. Glance's
 * default theme instead points at the system palette through resources that the launcher resolves
 * when it draws the widget, which left the widgets on the wallpaper colours after the app moved to
 * the Vicu scheme, and on some launchers produced secondary text, checkbox outlines and a + glyph
 * with no contrast against the widget background.
 */
internal fun widgetSchemes(context: Context, useDeviceColors: Boolean): WidgetSchemes =
    if (useDeviceColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        WidgetSchemes(light = dynamicLightColorScheme(context), dark = dynamicDarkColorScheme(context))
    } else {
        WidgetSchemes(light = VicuLightColorScheme, dark = VicuDarkColorScheme)
    }

/** The light and dark schemes of [widgetSchemes]; a routine widget also works its routines' colours out from them. */
internal data class WidgetSchemes(val light: ColorScheme, val dark: ColorScheme) {
    fun toColorProviders(): ColorProviders = glanceColorProviders(light = light, dark = dark)

    /** The schemes a widget of [tone] uses: a black widget is dark in the light theme too, a white one light in the dark. */
    fun toned(tone: WidgetTone): WidgetSchemes = when (tone) {
        WidgetTone.SYSTEM -> this
        WidgetTone.DARK -> WidgetSchemes(light = dark, dark = dark)
        WidgetTone.LIGHT -> WidgetSchemes(light = light, dark = light)
    }
}

/** A colour in the light theme and in the dark theme. */
internal data class DayNight(val day: Color, val night: Color) {
    fun of(night: Boolean): Color = if (night) this.night else day

    fun toProvider(): ColorProvider = DayNightColorProvider(day = day, night = night)
}

/**
 * The colour behind a widget before its opacity. [appColour] is Glance's own widget background
 * (the tinted container), asked for only when the widget uses it.
 */
internal fun widgetBackgroundColors(
    background: WidgetBackground,
    schemes: WidgetSchemes,
    appColour: () -> DayNight,
): DayNight = when (background) {
    WidgetBackground.APP -> appColour()
    WidgetBackground.NEUTRAL -> DayNight(day = schemes.light.surface, night = schemes.dark.surface)
    WidgetBackground.BLACK -> DayNight(Color.Black, Color.Black)
    WidgetBackground.WHITE -> DayNight(Color.White, Color.White)
}

/** The provider's colour in the light and in the dark theme, whichever the phone is in now. */
internal fun ColorProvider.dayNight(context: Context): DayNight {
    fun inTheme(night: Boolean): Color {
        val configuration = Configuration(context.resources.configuration)
        val mode = if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        configuration.uiMode = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or mode
        return getColor(context.createConfigurationContext(configuration))
    }
    return DayNight(day = inTheme(night = false), night = inTheme(night = true))
}

/**
 * Everything a widget needs to draw itself as its [appearance] says: the colours of its text and
 * buttons, its background and its text sizes.
 */
internal class WidgetLook(
    val appearance: WidgetAppearance,
    /** The schemes the text and buttons come from, already [WidgetSchemes.toned]. */
    val schemes: WidgetSchemes,
    /** The background at full opacity. */
    val solidBackground: DayNight,
) {
    val colors: ColorProviders = schemes.toColorProviders()

    /** The background as drawn: [solidBackground] at the appearance's opacity. */
    val backgroundColors: DayNight = (appearance.opacity.coerceIn(0, WidgetAppearance.OPAQUE) / 100f).let { alpha ->
        DayNight(day = solidBackground.day.copy(alpha = alpha), night = solidBackground.night.copy(alpha = alpha))
    }

    val background: ColorProvider = backgroundColors.toProvider()

    /** Text that is [base] sp at the default size. */
    fun sp(base: Int): TextUnit = appearance.textSize.sp(base).sp

    /** A colour that is not in the scheme (overdue, a priority), in this widget's tone. */
    fun role(light: Color, dark: Color): ColorProvider = roleColors(light, dark).toProvider()

    fun roleColors(light: Color, dark: Color): DayNight = when (appearance.background.tone) {
        WidgetTone.SYSTEM -> DayNight(day = light, night = dark)
        WidgetTone.DARK -> DayNight(day = dark, night = dark)
        WidgetTone.LIGHT -> DayNight(day = light, night = light)
    }
}

internal fun widgetLook(context: Context, schemes: WidgetSchemes, appearance: WidgetAppearance): WidgetLook {
    val toned = schemes.toned(appearance.background.tone)
    val solid = widgetBackgroundColors(appearance.background, toned) {
        toned.toColorProviders().widgetBackground.dayNight(context)
    }
    return WidgetLook(appearance, toned, solid)
}

/** The look of the widget being drawn. */
internal val LocalWidgetLook = staticCompositionLocalOf<WidgetLook> {
    error("No widget look provided")
}

/** The Glance colours of [loadWidgetSchemes]. */
internal suspend fun loadWidgetColors(context: Context): ColorProviders = loadWidgetSchemes(context).toColorProviders()

/** [widgetSchemes] for the current device-colours setting; the Vicu scheme when the setting cannot be read. */
internal suspend fun loadWidgetSchemes(context: Context): WidgetSchemes {
    val useDeviceColors = runCatching {
        GlobalContext.get().get<ThemePrefsStore>().useDeviceColors.first()
    }.getOrDefault(false)
    return widgetSchemes(context, useDeviceColors)
}
