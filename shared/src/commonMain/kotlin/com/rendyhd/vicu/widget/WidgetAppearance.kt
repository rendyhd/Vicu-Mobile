package com.rendyhd.vicu.widget

import kotlinx.serialization.Serializable

/**
 * What a home screen widget is drawn on (Android only: iOS draws the widget's container itself).
 * [APP] and [NEUTRAL] follow the phone's light or dark theme; [BLACK] and [WHITE] are the same in
 * both, and bring their own text colour with them.
 */
@Serializable
enum class WidgetBackground {
    /** The theme's tinted container: blue with the Vicu scheme, the wallpaper tint with device colours. */
    APP,

    /** The app's page colour: near white in the light theme, near black in the dark one. */
    NEUTRAL,
    BLACK,
    WHITE,
    ;

    /** Which theme's text and buttons a widget on this background takes. */
    val tone: WidgetTone
        get() = when (this) {
            APP, NEUTRAL -> WidgetTone.SYSTEM
            BLACK -> WidgetTone.DARK
            WHITE -> WidgetTone.LIGHT
        }
}

/** The theme a widget's text and buttons come from: the phone's, or always the dark or the light one. */
enum class WidgetTone { SYSTEM, DARK, LIGHT }

@Serializable
enum class WidgetTextSize {
    SMALL,
    DEFAULT,
    LARGE,
    ;

    /**
     * The size in sp of text that is [base] sp at [DEFAULT]: two smaller or two larger, except that
     * nothing goes under [MIN_SP] and the smallest text grows by one. So the list name is 16, 18 or
     * 20, a task title 12, 14 or 16, and a date 11, 11 or 12.
     */
    fun sp(base: Int): Int = when (this) {
        SMALL -> maxOf(MIN_SP, base - 2)
        DEFAULT -> base
        LARGE -> if (base <= MIN_SP) base + 1 else base + 2
    }

    companion object {
        /** The design system's floor for text (docs/design-system-v1.md). */
        const val MIN_SP = 11
    }
}

/**
 * How one widget looks: its background, how much of the wallpaper shows through it, and its text
 * size. Only the background fades with [opacity]; text and buttons stay solid.
 */
@Serializable
data class WidgetAppearance(
    val background: WidgetBackground = WidgetBackground.APP,
    val opacity: Int = OPAQUE,
    val textSize: WidgetTextSize = WidgetTextSize.DEFAULT,
) {
    /** [opacity] as a stop the settings offer, whatever was stored. */
    val shownOpacity: Int get() = snapOpacity(opacity)

    companion object {
        const val OPAQUE = 100

        /** The opacities the settings offer, in percent. */
        val OPACITY_STOPS = listOf(0, 25, 50, 75, 100)

        /** The stop nearest to [percent]. */
        fun snapOpacity(percent: Int): Int =
            OPACITY_STOPS.minBy { kotlin.math.abs(it - percent.coerceIn(0, OPAQUE)) }

        /**
         * The look of a widget saved before there was an appearance: the "Transparent background"
         * switch was the app colour's text with nothing behind it.
         */
        fun before(transparentBackground: Boolean): WidgetAppearance =
            WidgetAppearance(opacity = if (transparentBackground) 0 else OPAQUE)
    }
}
