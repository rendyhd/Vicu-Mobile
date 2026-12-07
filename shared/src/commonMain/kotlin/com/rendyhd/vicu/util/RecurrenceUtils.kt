package com.rendyhd.vicu.util

import com.rendyhd.vicu.util.pro.RepeatRule
import kotlinx.datetime.LocalDate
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
    }
}

enum class RecurrencePreset {
    NONE,
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
    CUSTOM,
}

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
    /** 1..365; preserved even while [unit] is [RecurrenceUnit.MONTHS] so switching back restores it. */
    val interval: Int = 1,
    val unit: RecurrenceUnit = RecurrenceUnit.WEEKS,
    /** Preserved even while [unit] is [RecurrenceUnit.MONTHS] so switching back restores it. */
    val anchor: RecurrenceAnchor = RecurrenceAnchor.DUE,
    val ends: RecurrenceEndKind = RecurrenceEndKind.NEVER,
    /** Local `YYYY-MM-DD` for [RecurrenceEndKind.UNTIL]. */
    val until: LocalDate,
    /** 1..999 occurrences left, this one included. */
    val count: Int = 5,
    val catchUp: Boolean = false,
) {
    val isMonthly: Boolean get() = unit == RecurrenceUnit.MONTHS
    val effectiveInterval: Int get() = if (isMonthly) 1 else interval.coerceIn(1, 365)
    val effectiveAnchor: RecurrenceAnchor get() = if (isMonthly) RecurrenceAnchor.DUE else anchor
}

data class RecurrenceDraftResult(
    val recurrence: RecurrenceValue,
    val rule: RepeatRule?,
)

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
    return detectRecurrencePreset(value)
}

fun recurrenceForPreset(
    preset: RecurrencePreset,
    fromCompletion: Boolean = false,
): RecurrenceValue = when (preset) {
    RecurrencePreset.NONE -> RecurrenceValue.NONE
    RecurrencePreset.DAILY -> fixedRecurrence(RECURRENCE_DAY_SECONDS, fromCompletion)
    RecurrencePreset.WEEKLY -> fixedRecurrence(RECURRENCE_WEEK_SECONDS, fromCompletion)
    RecurrencePreset.MONTHLY -> RecurrenceValue(0, RECURRENCE_MODE_MONTHLY)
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

fun draftFromRecurrence(
    value: RecurrenceValue,
    rule: RepeatRule? = null,
    today: LocalDate,
): RecurrenceDraft {
    val ends = when {
        rule?.until != null -> RecurrenceEndKind.UNTIL
        rule?.count != null -> RecurrenceEndKind.COUNT
        else -> RecurrenceEndKind.NEVER
    }
    val until = parseLocalDateOrNull(rule?.until) ?: defaultUntilDate(today)
    val count = (rule?.count ?: 5).coerceIn(1, 999)
    val catchUp = rule?.catchUp == true

    if (value.repeatMode == RECURRENCE_MODE_MONTHLY) {
        return RecurrenceDraft(
            interval = 1,
            unit = RecurrenceUnit.MONTHS,
            anchor = RecurrenceAnchor.DUE,
            ends = ends,
            until = until,
            count = count,
            catchUp = catchUp,
        )
    }
    if (value.repeatAfter <= 0L) {
        return RecurrenceDraft(
            interval = 1,
            unit = RecurrenceUnit.WEEKS,
            anchor = RecurrenceAnchor.DUE,
            ends = ends,
            until = until,
            count = count,
            catchUp = catchUp,
        )
    }

    val anchor = if (value.fromCompletion) RecurrenceAnchor.COMPLETION else RecurrenceAnchor.DUE
    return when {
        value.repeatAfter >= RECURRENCE_YEAR_SECONDS && value.repeatAfter % RECURRENCE_YEAR_SECONDS == 0L ->
            RecurrenceDraft(
                interval = (value.repeatAfter / RECURRENCE_YEAR_SECONDS).toInt().coerceIn(1, 365),
                unit = RecurrenceUnit.YEARS,
                anchor = anchor,
                ends = ends,
                until = until,
                count = count,
                catchUp = catchUp,
            )
        value.repeatAfter >= RECURRENCE_WEEK_SECONDS && value.repeatAfter % RECURRENCE_WEEK_SECONDS == 0L ->
            RecurrenceDraft(
                interval = (value.repeatAfter / RECURRENCE_WEEK_SECONDS).toInt().coerceIn(1, 365),
                unit = RecurrenceUnit.WEEKS,
                anchor = anchor,
                ends = ends,
                until = until,
                count = count,
                catchUp = catchUp,
            )
        else ->
            RecurrenceDraft(
                interval = ((value.repeatAfter + RECURRENCE_DAY_SECONDS / 2) / RECURRENCE_DAY_SECONDS)
                    .toInt()
                    .coerceIn(1, 365),
                unit = RecurrenceUnit.DAYS,
                anchor = anchor,
                ends = ends,
                until = until,
                count = count,
                catchUp = catchUp,
            )
    }
}

fun recurrenceFromDraft(
    draft: RecurrenceDraft,
    proOn: Boolean,
    existingRule: RepeatRule? = null,
): RecurrenceDraftResult {
    val recurrence = if (draft.isMonthly) {
        RecurrenceValue(0L, RECURRENCE_MODE_MONTHLY)
    } else {
        val unitSeconds = when (draft.unit) {
            RecurrenceUnit.DAYS -> RECURRENCE_DAY_SECONDS
            RecurrenceUnit.WEEKS -> RECURRENCE_WEEK_SECONDS
            RecurrenceUnit.YEARS -> RECURRENCE_YEAR_SECONDS
            RecurrenceUnit.MONTHS -> 0L
        }
        fixedRecurrence(
            seconds = draft.effectiveInterval.toLong() * unitSeconds,
            fromCompletion = draft.effectiveAnchor == RecurrenceAnchor.COMPLETION,
        )
    }

    if (!proOn) return RecurrenceDraftResult(recurrence, existingRule)

    val until = if (draft.ends == RecurrenceEndKind.UNTIL) draft.until.toString() else null
    val count = if (draft.ends == RecurrenceEndKind.COUNT) draft.count.coerceIn(1, 999) else null
    val catchUp = draft.effectiveAnchor == RecurrenceAnchor.DUE && draft.catchUp
    val unknown = existingRule?.unknown ?: JsonObject(emptyMap())
    val rule = if (until != null || count != null || catchUp) {
        RepeatRule(until = until, count = count, catchUp = catchUp, unknown = unknown)
    } else {
        null
    }
    return RecurrenceDraftResult(recurrence, rule)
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
    if (value.repeatMode == RECURRENCE_MODE_MONTHLY) return "Every month"

    val seconds = value.repeatAfter
    val interval = when {
        seconds % RECURRENCE_YEAR_SECONDS == 0L -> {
            val years = seconds / RECURRENCE_YEAR_SECONDS
            if (years == 1L) "Every year" else "Every $years years"
        }
        seconds % RECURRENCE_WEEK_SECONDS == 0L -> {
            val weeks = seconds / RECURRENCE_WEEK_SECONDS
            if (weeks == 1L) "Every week" else "Every $weeks weeks"
        }
        seconds % RECURRENCE_DAY_SECONDS == 0L -> {
            val days = seconds / RECURRENCE_DAY_SECONDS
            if (days == 1L) "Every day" else "Every $days days"
        }
        seconds >= 3_600L && seconds % 3_600L == 0L -> {
            val hours = seconds / 3_600L
            if (hours == 1L) "Every hour" else "Every $hours hours"
        }
        else -> "Every $seconds seconds"
    }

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
