package com.rendyhd.vicu.util

import com.rendyhd.vicu.util.pro.RepeatRule
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.serialization.json.JsonObject

const val RECURRENCE_MODE_FROM_DUE_DATE = 0
const val RECURRENCE_MODE_MONTHLY = 1
const val RECURRENCE_MODE_FROM_COMPLETION = 2

const val RECURRENCE_DAY_SECONDS = 86_400L
const val RECURRENCE_WEEK_SECONDS = 7L * RECURRENCE_DAY_SECONDS
const val RECURRENCE_YEAR_SECONDS = 365L * RECURRENCE_DAY_SECONDS

private val LOCAL_DATE_PATTERN = Regex("""^\d{4}-\d{2}-\d{2}$""")

data class RecurrenceValue(
    val repeatAfter: Long,
    val repeatMode: Int,
    /** The set days beside the repeat (contract section 27), or null when the plain repeat says it all. */
    val pattern: RepeatPattern? = null,
) {
    val isRecurring: Boolean
        get() = repeatAfter > 0 || repeatMode == RECURRENCE_MODE_MONTHLY

    val fromCompletion: Boolean
        get() = repeatMode == RECURRENCE_MODE_FROM_COMPLETION

    companion object {
        val NONE = RecurrenceValue(
            repeatAfter = 0,
            repeatMode = RECURRENCE_MODE_FROM_DUE_DATE,
        )

        /** [pattern] as it is saved: its plain repeat, and the pattern itself when that does not say it all. */
        fun of(pattern: RepeatPattern): RecurrenceValue = RepeatPatterns.repeatOf(pattern).let {
            RecurrenceValue(it.repeatAfter, it.repeatMode, RepeatPatterns.stored(pattern))
        }
    }
}

/** What the repeat picker hands back: the repeat, and the due date when the set days move it. */
data class RecurrenceChange(val value: RecurrenceValue, val dueDate: String? = null)

/** The rows of the quick list, in its order (contract 27.6), with none before and the Custom screen after them. */
enum class RecurrencePreset {
    NONE,
    DAILY,
    WEEKDAYS,
    WEEKLY,
    MONTHLY,
    LAST_WORKING_DAY,
    YEARLY,
    CUSTOM,
}

/** The three ways a month repeat names its day. */
enum class RecurrenceMonthKind { DATE, WEEKDAY, WORKING }

// i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
enum class RecurrenceCustomUnit(val seconds: Long) {
    DAYS(RECURRENCE_DAY_SECONDS),
    WEEKS(RECURRENCE_WEEK_SECONDS),
    YEARS(RECURRENCE_YEAR_SECONDS),
}

enum class RecurrenceUnit {
    DAYS,
    WEEKS,
    MONTHS,
    YEARS,
}

enum class RecurrenceAnchor {
    DUE,
    COMPLETION,
}

enum class RecurrenceEndKind {
    NEVER,
    UNTIL,
    COUNT,
}

data class RecurrenceDraft(
    /** At least 1; [effectiveInterval] holds it to what the unit can have. */
    val interval: Int = 1,
    val unit: RecurrenceUnit = RecurrenceUnit.WEEKS,
    /** Kept while the set days rule "completion" out ([effectiveAnchor]), so switching back restores it. */
    val anchor: RecurrenceAnchor = RecurrenceAnchor.DUE,
    /** The weekdays of a week repeat, 0 Sunday to 6 Saturday; never empty. */
    val days: List<Int> = listOf(1),
    val monthKind: RecurrenceMonthKind = RecurrenceMonthKind.DATE,
    /** 1 to 31, or -1 for the last day. */
    val monthDate: Int = 1,
    /** 1 to 4, or -1 for the last one. */
    val monthWeek: Int = 1,
    val monthWeekday: Int = 1,
    /** 1 the first working day, -1 the last. */
    val monthWorking: Int = -1,
    val ends: RecurrenceEndKind = RecurrenceEndKind.NEVER,
    /** Local `YYYY-MM-DD` for [RecurrenceEndKind.UNTIL]. */
    val until: LocalDate,
    /** 1..999 occurrences left, this one included. */
    val count: Int = 5,
    val catchUp: Boolean = false,
) {
    private val severalDays: Boolean get() = unit == RecurrenceUnit.WEEKS && days.size > 1

    /** The longest interval: a pattern holds up to 99, a plain repeat up to 365. */
    val maxInterval: Int get() = if (unit == RecurrenceUnit.MONTHS || severalDays) RepeatPatterns.MAX_EVERY else 365
    val effectiveInterval: Int get() = interval.coerceIn(1, maxInterval)

    /** Repeating from the completion has no set days: not for months, nor for more than one weekday (27.6). */
    val completionAllowed: Boolean get() = unit != RecurrenceUnit.MONTHS && !severalDays
    val effectiveAnchor: RecurrenceAnchor get() = if (completionAllowed) anchor else RecurrenceAnchor.DUE

    /** The set days of a week or month draft, or null (days, years, from the completion). */
    val pattern: RepeatPattern?
        get() {
            if (effectiveAnchor == RecurrenceAnchor.COMPLETION) return null
            val every = effectiveInterval
            return when (unit) {
                RecurrenceUnit.WEEKS -> RepeatPattern.Weekly(every, days.sorted())
                RecurrenceUnit.MONTHS -> when (monthKind) {
                    RecurrenceMonthKind.DATE -> RepeatPattern.MonthlyDate(every, monthDate)
                    RecurrenceMonthKind.WEEKDAY -> RepeatPattern.MonthlyWeekday(every, monthWeek, monthWeekday)
                    RecurrenceMonthKind.WORKING -> RepeatPattern.MonthlyWorking(every, monthWorking)
                }
                else -> null
            }
        }

    /** A weekday tapped in the week's row: picked or not, but never none at all. */
    fun toggleDay(day: Int): RecurrenceDraft {
        val next = if (day in days) days - day else days + day
        return if (next.isEmpty()) this else copy(days = next)
    }

    /**
     * The first three days the draft comes to, its first day included; none from the completion, nor
     * for a repeat by days or years without a due date to count from.
     */
    fun nextDays(due: LocalDate?, today: LocalDate): List<LocalDate> {
        pattern?.let { return RepeatPatterns.days(it, due ?: today, 3) }
        if (due == null || effectiveAnchor == RecurrenceAnchor.COMPLETION) return emptyList()
        val step = effectiveInterval * if (unit == RecurrenceUnit.YEARS) 365 else 1
        return List(3) { due.plus(it * step, DateTimeUnit.DAY) }
    }
}

data class RecurrenceDraftResult(
    val recurrence: RecurrenceValue,
    val rule: RepeatRule?,
    /** The due date on the first of the set days, when the task's own is not one of them. */
    val dueDate: String? = null,
) {
    val change: RecurrenceChange get() = RecurrenceChange(recurrence, dueDate)
}

fun isRecurring(repeatAfter: Long, repeatMode: Int): Boolean =
    RecurrenceValue(repeatAfter, repeatMode).isRecurring

fun hasActiveProRepeatRule(rule: RepeatRule?): Boolean =
    rule != null && (rule.until != null || rule.count != null || rule.catchUp)

fun detectRecurrencePreset(value: RecurrenceValue): RecurrencePreset = when {
    !value.isRecurring -> RecurrencePreset.NONE
    value.repeatMode == RECURRENCE_MODE_MONTHLY && value.repeatAfter == 0L ->
        RecurrencePreset.MONTHLY
    value.repeatMode !in setOf(RECURRENCE_MODE_FROM_DUE_DATE, RECURRENCE_MODE_FROM_COMPLETION) ->
        RecurrencePreset.CUSTOM
    value.repeatAfter == RECURRENCE_DAY_SECONDS -> RecurrencePreset.DAILY
    value.repeatAfter == RECURRENCE_WEEK_SECONDS -> RecurrencePreset.WEEKLY
    value.repeatAfter == RECURRENCE_YEAR_SECONDS -> RecurrencePreset.YEARLY
    else -> RecurrencePreset.CUSTOM
}

/**
 * Active preset for the picker sheet: plain Daily/Weekly/Monthly/Yearly highlight their preset row,
 * while from-completion schedules, custom intervals, or any active Pro rule highlight Custom.
 */
fun detectPickerPreset(
    value: RecurrenceValue,
    rule: RepeatRule? = null,
    proOn: Boolean = false,
): RecurrencePreset {
    if (!value.isRecurring) return RecurrencePreset.NONE
    if (value.fromCompletion) return RecurrencePreset.CUSTOM
    if (proOn && hasActiveProRepeatRule(rule)) return RecurrencePreset.CUSTOM
    return when (val pattern = value.pattern) {
        null -> detectRecurrencePreset(value)
        RepeatPatterns.WEEKDAYS -> RecurrencePreset.WEEKDAYS
        RepeatPatterns.LAST_WORKING_DAY -> RecurrencePreset.LAST_WORKING_DAY
        else -> if (monthlyOnDate(pattern) != null) RecurrencePreset.MONTHLY else RecurrencePreset.CUSTOM
    }
}

// i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
/** Every month on the 29th, 30th or 31st: the Monthly row, with a pattern for the shorter months. */
private fun monthlyOnDate(pattern: RepeatPattern?): RepeatPattern.MonthlyDate? =
    (pattern as? RepeatPattern.MonthlyDate)?.takeIf { it.every == 1 && it.date > 0 }

/** The day of the month the Monthly row stands for: the pattern's while February holds the task on the 28th. */
fun monthlyDay(current: RecurrenceValue, due: LocalDate): Int = monthlyOnDate(current.pattern)?.date ?: due.day

/**
 * The change a row of the quick list makes for a task due at [dueDate] ("" for none) that repeats
 * as [current].
 */
fun presetChange(
    preset: RecurrencePreset,
    dueDate: String,
    current: RecurrenceValue,
    today: LocalDate,
    zone: TimeZone,
): RecurrenceChange = when (preset) {
    RecurrencePreset.WEEKDAYS -> patternChange(RepeatPatterns.WEEKDAYS, dueDate, today, zone)
    RecurrencePreset.LAST_WORKING_DAY -> patternChange(RepeatPatterns.LAST_WORKING_DAY, dueDate, today, zone)
    RecurrencePreset.MONTHLY -> {
        val due = DueDates.localDateOf(dueDate, zone)
        val kept = monthlyOnDate(current.pattern)
        when {
            // "Monthly" on the 31st stays on the 31st while February holds the task on the 28th.
            kept != null -> RecurrenceChange(RecurrenceValue.of(kept))
            due != null -> patternChange(RepeatPattern.MonthlyDate(1, due.day), dueDate, today, zone)
            else -> RecurrenceChange(recurrenceForPreset(preset))
        }
    }
    else -> RecurrenceChange(recurrenceForPreset(preset))
}

/** Picking [pattern]: its plain repeat, and the due date on its first day when it is not on one (27.3). */
private fun patternChange(pattern: RepeatPattern, dueDate: String, today: LocalDate, zone: TimeZone): RecurrenceChange =
    RecurrenceChange(RecurrenceValue.of(pattern), movedDueFor(pattern, dueDate, today, zone))

private fun movedDueFor(pattern: RepeatPattern, dueDate: String, today: LocalDate, zone: TimeZone): String? {
    val at = DateUtils.parseIsoDate(dueDate) ?: return DueDates.dateOnlyDue(RepeatPatterns.firstDay(pattern, today), zone).toString()
    val due = DueDates.localDateOf(at, zone)
    val first = RepeatPatterns.firstDay(pattern, due)
    if (first == due) return null
    return if (DueDates.isDateOnly(at, zone)) {
        DueDates.dateOnlyDue(first, zone).toString()
    } else {
        RepeatPatterns.onLocalDay(at, first, zone).toString()
    }
}

fun recurrenceForPreset(
    preset: RecurrencePreset,
    fromCompletion: Boolean = false,
): RecurrenceValue = when (preset) {
    RecurrencePreset.NONE -> RecurrenceValue.NONE
    RecurrencePreset.DAILY -> fixedRecurrence(RECURRENCE_DAY_SECONDS, fromCompletion)
    RecurrencePreset.WEEKDAYS -> RecurrenceValue.of(RepeatPatterns.WEEKDAYS)
    RecurrencePreset.WEEKLY -> fixedRecurrence(RECURRENCE_WEEK_SECONDS, fromCompletion)
    RecurrencePreset.MONTHLY -> RecurrenceValue(0, RECURRENCE_MODE_MONTHLY)
    RecurrencePreset.LAST_WORKING_DAY -> RecurrenceValue.of(RepeatPatterns.LAST_WORKING_DAY)
    RecurrencePreset.YEARLY -> fixedRecurrence(RECURRENCE_YEAR_SECONDS, fromCompletion)
    RecurrencePreset.CUSTOM -> error("A custom recurrence requires an interval and unit")
}

fun customRecurrence(
    interval: Int,
    unit: RecurrenceCustomUnit,
    fromCompletion: Boolean = false,
): RecurrenceValue {
    require(interval in 1..365) { "Recurrence interval must be between 1 and 365" }
    return fixedRecurrence(interval.toLong() * unit.seconds, fromCompletion)
}

/** One calendar month ahead of [today], clamped to the target month's last day. */
fun defaultUntilDate(today: LocalDate): LocalDate {
    val zeroBasedNext = today.month.ordinal + 1
    val targetYear = today.year + zeroBasedNext / 12
    val targetMonth = zeroBasedNext % 12 + 1
    val maxDay = daysInMonth(targetYear, targetMonth)
    return LocalDate(targetYear, targetMonth, today.day.coerceAtMost(maxDay))
}

private fun daysInMonth(year: Int, month: Int): Int = when (month) {
    1, 3, 5, 7, 8, 10, 12 -> 31
    4, 6, 9, 11 -> 30
    2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
    else -> 30
}

fun parseLocalDateOrNull(value: String?): LocalDate? =
    value?.takeIf { LOCAL_DATE_PATTERN.matches(it) }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

/** The draft of the Custom screen. The set days start on the due day, or today without one. */
fun draftFromRecurrence(
    value: RecurrenceValue,
    rule: RepeatRule? = null,
    today: LocalDate,
    due: LocalDate? = null,
): RecurrenceDraft {
    val day = due ?: today
    val weekday = RepeatPatterns.weekdayOf(day)
    val draft = RecurrenceDraft(
        anchor = if (value.fromCompletion) RecurrenceAnchor.COMPLETION else RecurrenceAnchor.DUE,
        days = listOf(weekday),
        monthDate = day.day,
        monthWeek = if (day.day > 28) -1 else (day.day + 6) / 7,
        monthWeekday = weekday,
        ends = when {
            rule?.until != null -> RecurrenceEndKind.UNTIL
            rule?.count != null -> RecurrenceEndKind.COUNT
            else -> RecurrenceEndKind.NEVER
        },
        until = parseLocalDateOrNull(rule?.until) ?: defaultUntilDate(today),
        count = (rule?.count ?: 5).coerceIn(1, 999),
        catchUp = rule?.catchUp == true,
    )
    val months = draft.copy(unit = RecurrenceUnit.MONTHS, interval = value.pattern?.every ?: 1)
    when (val pattern = value.pattern) {
        null -> Unit
        is RepeatPattern.Weekly -> return draft.copy(interval = pattern.every, days = pattern.days)
        is RepeatPattern.MonthlyDate -> return months.copy(monthDate = pattern.date)
        is RepeatPattern.MonthlyWeekday ->
            return months.copy(monthKind = RecurrenceMonthKind.WEEKDAY, monthWeek = pattern.week, monthWeekday = pattern.weekday)
        is RepeatPattern.MonthlyWorking -> return months.copy(monthKind = RecurrenceMonthKind.WORKING, monthWorking = pattern.day)
    }
    if (value.repeatMode == RECURRENCE_MODE_MONTHLY) return months
    val seconds = value.repeatAfter
    fun units(size: Long) = ((seconds + size / 2) / size).toInt().coerceIn(1, 365)
    return when {
        seconds <= 0L -> draft
        seconds % RECURRENCE_YEAR_SECONDS == 0L -> draft.copy(unit = RecurrenceUnit.YEARS, interval = units(RECURRENCE_YEAR_SECONDS))
        seconds % RECURRENCE_WEEK_SECONDS == 0L -> draft.copy(unit = RecurrenceUnit.WEEKS, interval = units(RECURRENCE_WEEK_SECONDS))
        else -> draft.copy(unit = RecurrenceUnit.DAYS, interval = units(RECURRENCE_DAY_SECONDS))
    }
}

/** What saving [draft] does to a task due at [dueDate] ("" for none). */
fun recurrenceFromDraft(
    draft: RecurrenceDraft,
    proOn: Boolean,
    existingRule: RepeatRule? = null,
    dueDate: String = "",
    today: LocalDate,
    zone: TimeZone,
): RecurrenceDraftResult {
    val pattern = draft.pattern
    val change = if (pattern != null) {
        patternChange(pattern, dueDate, today, zone)
    } else {
        val unitSeconds = when (draft.unit) {
            RecurrenceUnit.YEARS -> RECURRENCE_YEAR_SECONDS
            RecurrenceUnit.WEEKS -> RECURRENCE_WEEK_SECONDS
            else -> RECURRENCE_DAY_SECONDS
        }
        RecurrenceChange(
            fixedRecurrence(
                seconds = draft.effectiveInterval * unitSeconds,
                fromCompletion = draft.effectiveAnchor == RecurrenceAnchor.COMPLETION,
            ),
        )
    }

    if (!proOn) return RecurrenceDraftResult(change.value, existingRule, change.dueDate)

    val until = if (draft.ends == RecurrenceEndKind.UNTIL) draft.until.toString() else null
    val count = if (draft.ends == RecurrenceEndKind.COUNT) draft.count.coerceIn(1, 999) else null
    val catchUp = draft.effectiveAnchor == RecurrenceAnchor.DUE && draft.catchUp
    val unknown = existingRule?.unknown ?: JsonObject(emptyMap())
    val rule = if (until != null || count != null || catchUp) {
        RepeatRule(until = until, count = count, catchUp = catchUp, unknown = unknown)
    } else {
        null
    }
    return RecurrenceDraftResult(change.value, rule, change.dueDate)
}

fun ordinalDay(day: Int, localeTag: String): String {
    if (!localeTag.lowercase().startsWith("en")) return day.toString()
    val mod100 = day % 100
    if (mod100 in 11..13) return "${day}th"
    return when (day % 10) {
        1 -> "${day}st"
        2 -> "${day}nd"
        3 -> "${day}rd"
        else -> "${day}th"
    }
}

fun formatRecurrence(value: RecurrenceValue): String {
    if (!value.isRecurring) return ""
    // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
    if (value.repeatMode == RECURRENCE_MODE_MONTHLY) return "Every month"

    val seconds = value.repeatAfter
    val interval = when {
        seconds % RECURRENCE_YEAR_SECONDS == 0L -> {
            val years = seconds / RECURRENCE_YEAR_SECONDS
            // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
            if (years == 1L) "Every year" else "Every $years years"
        }
        seconds % RECURRENCE_WEEK_SECONDS == 0L -> {
            val weeks = seconds / RECURRENCE_WEEK_SECONDS
            // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
            if (weeks == 1L) "Every week" else "Every $weeks weeks"
        }
        seconds % RECURRENCE_DAY_SECONDS == 0L -> {
            val days = seconds / RECURRENCE_DAY_SECONDS
            // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
            if (days == 1L) "Every day" else "Every $days days"
        }
        seconds >= 3_600L && seconds % 3_600L == 0L -> {
            val hours = seconds / 3_600L
            // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
            if (hours == 1L) "Every hour" else "Every $hours hours"
        }
        // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
        else -> "Every $seconds seconds"
    }

    // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
    return if (value.fromCompletion) "$interval from completion" else interval
}

private fun fixedRecurrence(seconds: Long, fromCompletion: Boolean): RecurrenceValue =
    RecurrenceValue(
        repeatAfter = seconds,
        repeatMode = if (fromCompletion) {
            RECURRENCE_MODE_FROM_COMPLETION
        } else {
            RECURRENCE_MODE_FROM_DUE_DATE
        },
    )
