package com.rendyhd.vicu.ui.components.picker

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.picker_repeat_and_days
import com.rendyhd.vicu.resources.picker_repeat_chip_every_months_the
import com.rendyhd.vicu.resources.picker_repeat_chip_every_weeks_on
import com.rendyhd.vicu.resources.picker_repeat_chip_first
import com.rendyhd.vicu.resources.picker_repeat_chip_fourth
import com.rendyhd.vicu.resources.picker_repeat_chip_last
import com.rendyhd.vicu.resources.picker_repeat_chip_last_day
import com.rendyhd.vicu.resources.picker_repeat_chip_second
import com.rendyhd.vicu.resources.picker_repeat_chip_third
import com.rendyhd.vicu.resources.picker_repeat_first_working_day
import com.rendyhd.vicu.resources.picker_repeat_last_working_day
import com.rendyhd.vicu.resources.picker_repeat_monthly
import com.rendyhd.vicu.resources.picker_repeat_on_date
import com.rendyhd.vicu.resources.picker_repeat_on_first
import com.rendyhd.vicu.resources.picker_repeat_on_first_working
import com.rendyhd.vicu.resources.picker_repeat_on_fourth
import com.rendyhd.vicu.resources.picker_repeat_on_last
import com.rendyhd.vicu.resources.picker_repeat_on_last_day
import com.rendyhd.vicu.resources.picker_repeat_on_last_working
import com.rendyhd.vicu.resources.picker_repeat_on_second
import com.rendyhd.vicu.resources.picker_repeat_on_third
import com.rendyhd.vicu.resources.picker_repeat_on_weekdays
import com.rendyhd.vicu.resources.picker_repeat_summary_every_month_the
import com.rendyhd.vicu.resources.picker_repeat_summary_every_months_the
import com.rendyhd.vicu.resources.picker_repeat_summary_every_week_on
import com.rendyhd.vicu.resources.picker_repeat_summary_every_weekday
import com.rendyhd.vicu.resources.picker_repeat_summary_every_weeks_on
import com.rendyhd.vicu.resources.picker_repeat_weekdays
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.RepeatPattern
import com.rendyhd.vicu.util.RepeatPatterns
import com.rendyhd.vicu.util.ordinalDay
import kotlinx.datetime.LocalDate

// A repeat pattern in words (docs/cross-app-semantics-v1.md section 27.5), from the catalog: the
// sentence of the picker's summary and the short name on a chip. The desktop has the same in
// `src/renderer/lib/pattern-words.ts`.

/** A day that falls on [weekday] (0 Sunday to 6 Saturday): 4 October 2026 is a Sunday. */
private fun dayOn(weekday: Int) = LocalDate(2026, 10, 4 + weekday)

internal fun weekdayLong(weekday: Int, format: DateDisplayFormat): String = DateDisplay.formatWeekdayLong(dayOn(weekday), format)

internal fun weekdayShort(weekday: Int, format: DateDisplayFormat): String = DateDisplay.formatWeekdayShort(dayOn(weekday), format)

/** The days of a weekly pattern: "Monday and Thursday", "Mon, Wed and Fri", "weekdays". */
private fun daysInSentence(days: List<Int>, format: DateDisplayFormat): UiText {
    if (RepeatPatterns.isWorkingWeek(days)) return UiText.Res(Res.string.picker_repeat_on_weekdays)
    val names = RepeatPatterns.mondayFirst(days).map { if (days.size > 2) weekdayShort(it, format) else weekdayLong(it, format) }
    if (names.size == 1) return UiText.Raw(names[0])
    return UiText.Res(Res.string.picker_repeat_and_days, names.dropLast(1).joinToString(", "), names.last())
}

/** The day of a monthly pattern with its article: "the last working day", "the 15th". */
private fun dayInSentence(pattern: RepeatPattern.Monthly, format: DateDisplayFormat): UiText = when (pattern) {
    is RepeatPattern.MonthlyWorking ->
        UiText.Res(if (pattern.day == 1) Res.string.picker_repeat_on_first_working else Res.string.picker_repeat_on_last_working)
    is RepeatPattern.MonthlyWeekday -> UiText.Res(
        when (pattern.week) {
            1 -> Res.string.picker_repeat_on_first
            2 -> Res.string.picker_repeat_on_second
            3 -> Res.string.picker_repeat_on_third
            4 -> Res.string.picker_repeat_on_fourth
            else -> Res.string.picker_repeat_on_last
        },
        weekdayLong(pattern.weekday, format),
    )
    is RepeatPattern.MonthlyDate -> if (pattern.date == -1) {
        UiText.Res(Res.string.picker_repeat_on_last_day)
    } else {
        UiText.Res(Res.string.picker_repeat_on_date, ordinalDay(pattern.date, format.localeTag))
    }
}

/** When [pattern] repeats, as part of a sentence: "every 2 months on the last working day". */
internal fun patternSentence(pattern: RepeatPattern, format: DateDisplayFormat): UiText = when (pattern) {
    is RepeatPattern.Weekly -> when {
        pattern.every == 1 && RepeatPatterns.isWorkingWeek(pattern.days) -> UiText.Res(Res.string.picker_repeat_summary_every_weekday)
        pattern.every == 1 -> UiText.Res(Res.string.picker_repeat_summary_every_week_on, daysInSentence(pattern.days, format))
        else -> UiText.Res(Res.string.picker_repeat_summary_every_weeks_on, pattern.every, daysInSentence(pattern.days, format))
    }
    is RepeatPattern.Monthly -> if (pattern.every == 1) {
        UiText.Res(Res.string.picker_repeat_summary_every_month_the, dayInSentence(pattern, format))
    } else {
        UiText.Res(Res.string.picker_repeat_summary_every_months_the, pattern.every, dayInSentence(pattern, format))
    }
}

/**
 * The short name of [pattern] on a chip or a row: "Weekdays", "Mon, Thu", "First Monday", "Monthly";
 * the sentence for a longer interval ("Every 2 months on the 15th").
 */
internal fun patternLabel(pattern: RepeatPattern, format: DateDisplayFormat): UiText = when (pattern) {
    is RepeatPattern.Weekly -> when {
        pattern.every > 1 -> UiText.Res(Res.string.picker_repeat_chip_every_weeks_on, pattern.every, daysInSentence(pattern.days, format))
        RepeatPatterns.isWorkingWeek(pattern.days) -> UiText.Res(Res.string.picker_repeat_weekdays)
        else -> UiText.Raw(RepeatPatterns.mondayFirst(pattern.days).joinToString(", ") { weekdayShort(it, format) })
    }
    is RepeatPattern.Monthly -> when {
        pattern.every > 1 -> UiText.Res(Res.string.picker_repeat_chip_every_months_the, pattern.every, dayInSentence(pattern, format))
        pattern is RepeatPattern.MonthlyWorking ->
            UiText.Res(if (pattern.day == 1) Res.string.picker_repeat_first_working_day else Res.string.picker_repeat_last_working_day)
        pattern is RepeatPattern.MonthlyWeekday -> UiText.Res(
            when (pattern.week) {
                1 -> Res.string.picker_repeat_chip_first
                2 -> Res.string.picker_repeat_chip_second
                3 -> Res.string.picker_repeat_chip_third
                4 -> Res.string.picker_repeat_chip_fourth
                else -> Res.string.picker_repeat_chip_last
            },
            weekdayLong(pattern.weekday, format),
        )
        else -> UiText.Res(
            if ((pattern as RepeatPattern.MonthlyDate).date == -1) Res.string.picker_repeat_chip_last_day else Res.string.picker_repeat_monthly,
        )
    }
}
