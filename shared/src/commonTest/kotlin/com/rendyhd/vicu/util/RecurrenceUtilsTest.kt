package com.rendyhd.vicu.util

import com.rendyhd.vicu.util.pro.RepeatRule
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecurrenceUtilsTest {
    private val zone = TimeZone.of("Europe/Amsterdam")
    private val wednesday = LocalDate(2026, 12, 16)
    private val thursday31 = LocalDate(2026, 12, 31)

    private fun dueOn(day: LocalDate): String = DueDates.dateOnlyDue(day, zone).toString()
    private fun draft(due: LocalDate? = thursday31) = draftFromRecurrence(RecurrenceValue.NONE, null, wednesday, due)

    @Test
    fun `a new custom repeat opens on the due day`() {
        val onDue = draft()
        assertEquals(RecurrenceUnit.WEEKS, onDue.unit)
        assertEquals(listOf(4), onDue.days)
        assertEquals(31, onDue.monthDate)
        assertEquals(-1, onDue.monthWeek)
        assertEquals(4, onDue.monthWeekday)
        val onToday = draft(null)
        assertEquals(listOf(3), onToday.days)
        assertEquals(16, onToday.monthDate)
        assertEquals(3, onToday.monthWeek)
    }

    @Test
    fun `a stored pattern is read back into the draft and saved the same`() {
        for (pattern in listOf(
            RepeatPattern.Weekly(1, listOf(1, 4)),
            RepeatPattern.Weekly(2, listOf(1, 2, 3, 4, 5)),
            RepeatPattern.MonthlyDate(1, -1),
            RepeatPattern.MonthlyDate(2, 15),
            RepeatPattern.MonthlyWeekday(1, 1, 1),
            RepeatPatterns.LAST_WORKING_DAY,
        )) {
            val value = RecurrenceValue.of(pattern)
            val read = draftFromRecurrence(value, null, wednesday, thursday31)
            assertEquals(value, recurrenceFromDraft(read, false, null, dueOn(thursday31), wednesday, zone).recurrence, "$pattern")
        }
    }

    @Test
    fun `one weekday stays a plain repeat and moves the due date to it`() {
        val saved = recurrenceFromDraft(draft().copy(days = listOf(1)), false, null, dueOn(thursday31), wednesday, zone)
        assertEquals(RecurrenceValue(RECURRENCE_WEEK_SECONDS, RECURRENCE_MODE_FROM_DUE_DATE), saved.recurrence)
        assertEquals(dueOn(LocalDate(2027, 1, 4)), saved.dueDate)
        // Without a due date the first of the days from today becomes it.
        val undated = recurrenceFromDraft(draft().copy(days = listOf(1, 5)), false, null, "", wednesday, zone)
        assertEquals(dueOn(LocalDate(2026, 12, 18)), undated.dueDate)
    }

    @Test
    fun `the quick list gives the repeat its days and the moved due date`() {
        val none = RecurrenceValue.NONE
        fun change(preset: RecurrencePreset, due: String, current: RecurrenceValue = none) = presetChange(preset, due, current, wednesday, zone)
        val plainMonthly = RecurrenceValue(0, RECURRENCE_MODE_MONTHLY)
        assertEquals(RecurrenceChange(RecurrenceValue.of(RepeatPatterns.WEEKDAYS)), change(RecurrencePreset.WEEKDAYS, dueOn(thursday31)))
        assertEquals(
            RecurrenceChange(RecurrenceValue.of(RepeatPatterns.LAST_WORKING_DAY), dueOn(thursday31)),
            change(RecurrencePreset.LAST_WORKING_DAY, dueOn(LocalDate(2026, 12, 1))),
        )
        assertEquals(RecurrenceChange(plainMonthly), change(RecurrencePreset.MONTHLY, dueOn(LocalDate(2026, 12, 1))))
        val on31 = RecurrenceValue.of(RepeatPattern.MonthlyDate(1, 31))
        assertEquals(RecurrenceChange(on31), change(RecurrencePreset.MONTHLY, dueOn(thursday31)))
        // On the 28th for February only: the 31st stays.
        assertEquals(RecurrenceChange(on31), change(RecurrencePreset.MONTHLY, dueOn(LocalDate(2027, 2, 28)), on31))
        assertEquals(31, monthlyDay(on31, LocalDate(2027, 2, 28)))
    }

    @Test
    fun `the picker marks the row the pattern is`() {
        fun preset(pattern: RepeatPattern) = detectPickerPreset(RecurrenceValue.of(pattern))
        assertEquals(RecurrencePreset.WEEKDAYS, preset(RepeatPatterns.WEEKDAYS))
        assertEquals(RecurrencePreset.LAST_WORKING_DAY, preset(RepeatPatterns.LAST_WORKING_DAY))
        assertEquals(RecurrencePreset.MONTHLY, preset(RepeatPattern.MonthlyDate(1, 31)))
        assertEquals(RecurrencePreset.CUSTOM, preset(RepeatPattern.MonthlyDate(1, -1)))
    }

    @Test
    fun `completion is offered only where there are no set days`() {
        val completion = draft().copy(anchor = RecurrenceAnchor.COMPLETION)
        assertEquals(RecurrenceAnchor.COMPLETION, completion.effectiveAnchor)
        assertEquals(RecurrenceAnchor.DUE, completion.copy(days = listOf(1, 4)).effectiveAnchor)
        assertEquals(RecurrenceAnchor.DUE, completion.copy(unit = RecurrenceUnit.MONTHS).effectiveAnchor)
    }

    @Test
    fun `the next dates follow the draft`() {
        val lastWorking = draft().copy(unit = RecurrenceUnit.MONTHS, monthKind = RecurrenceMonthKind.WORKING)
        assertEquals(listOf(thursday31, LocalDate(2027, 1, 29), LocalDate(2027, 2, 26)), lastWorking.nextDays(thursday31, wednesday))
        assertEquals(
            listOf(thursday31, LocalDate(2027, 1, 3), LocalDate(2027, 1, 6)),
            draft().copy(unit = RecurrenceUnit.DAYS, interval = 3).nextDays(thursday31, wednesday),
        )
        assertEquals(emptyList(), draft().copy(anchor = RecurrenceAnchor.COMPLETION).nextDays(thursday31, wednesday))
        assertEquals(emptyList(), draft().copy(unit = RecurrenceUnit.DAYS).nextDays(null, wednesday))
    }

    @Test
    fun `one weekday at least stays picked`() {
        assertEquals(listOf(4), draft().toggleDay(4).days)
        assertEquals(setOf(1, 4), draft().toggleDay(1).days.toSet())
    }

    @Test
    fun `none and calendar monthly have distinct recurring state`() {
        assertFalse(RecurrenceValue.NONE.isRecurring)
        assertTrue(RecurrenceValue(0, RECURRENCE_MODE_MONTHLY).isRecurring)
        assertEquals(
            RecurrencePreset.MONTHLY,
            detectRecurrencePreset(RecurrenceValue(0, RECURRENCE_MODE_MONTHLY)),
        )
    }

    @Test
    fun `preset values map to Vikunja fields`() {
        assertEquals(
            RecurrenceValue(RECURRENCE_DAY_SECONDS, RECURRENCE_MODE_FROM_DUE_DATE),
            recurrenceForPreset(RecurrencePreset.DAILY),
        )
        assertEquals(
            RecurrenceValue(RECURRENCE_WEEK_SECONDS, RECURRENCE_MODE_FROM_COMPLETION),
            recurrenceForPreset(RecurrencePreset.WEEKLY, fromCompletion = true),
        )
        assertEquals(
            RecurrenceValue(0, RECURRENCE_MODE_MONTHLY),
            recurrenceForPreset(RecurrencePreset.MONTHLY, fromCompletion = true),
        )
        assertEquals(
            RecurrenceValue(RECURRENCE_YEAR_SECONDS, RECURRENCE_MODE_FROM_DUE_DATE),
            recurrenceForPreset(RecurrencePreset.YEARLY),
        )
    }

    @Test
    fun `completion mode still detects fixed presets`() {
        assertEquals(
            RecurrencePreset.DAILY,
            detectRecurrencePreset(
                RecurrenceValue(RECURRENCE_DAY_SECONDS, RECURRENCE_MODE_FROM_COMPLETION),
            ),
        )
    }

    @Test
    fun `picker preset highlights Custom when from completion or Pro rule is active`() {
        val weekly = RecurrenceValue(RECURRENCE_WEEK_SECONDS, RECURRENCE_MODE_FROM_DUE_DATE)
        val weeklyCompletion = RecurrenceValue(RECURRENCE_WEEK_SECONDS, RECURRENCE_MODE_FROM_COMPLETION)
        assertEquals(RecurrencePreset.WEEKLY, detectPickerPreset(weekly, null, proOn = true))
        assertEquals(RecurrencePreset.CUSTOM, detectPickerPreset(weeklyCompletion, null, proOn = false))
        assertEquals(RecurrencePreset.WEEKLY, detectPickerPreset(weekly, RepeatRule(count = 4), proOn = false))
        assertEquals(RecurrencePreset.CUSTOM, detectPickerPreset(weekly, RepeatRule(count = 4), proOn = true))
        assertEquals(RecurrencePreset.CUSTOM, detectPickerPreset(weekly, RepeatRule(catchUp = true), proOn = true))
        assertEquals(RecurrencePreset.NONE, detectPickerPreset(RecurrenceValue.NONE, RepeatRule(count = 4), proOn = true))
    }

    @Test
    fun `unsupported server interval remains custom`() {
        assertEquals(
            RecurrencePreset.CUSTOM,
            detectRecurrencePreset(RecurrenceValue(90_061L, RECURRENCE_MODE_FROM_DUE_DATE)),
        )
    }

    @Test
    fun `custom recurrence validates and converts day week and year intervals`() {
        assertEquals(
            RecurrenceValue(3 * RECURRENCE_DAY_SECONDS, RECURRENCE_MODE_FROM_DUE_DATE),
            customRecurrence(3, RecurrenceCustomUnit.DAYS),
        )
        assertEquals(
            RecurrenceValue(2 * RECURRENCE_WEEK_SECONDS, RECURRENCE_MODE_FROM_COMPLETION),
            customRecurrence(2, RecurrenceCustomUnit.WEEKS, fromCompletion = true),
        )
        assertEquals(
            RecurrenceValue(2 * RECURRENCE_YEAR_SECONDS, RECURRENCE_MODE_FROM_DUE_DATE),
            customRecurrence(2, RecurrenceCustomUnit.YEARS),
        )
        assertFailsWith<IllegalArgumentException> {
            customRecurrence(0, RecurrenceCustomUnit.DAYS)
        }
        assertFailsWith<IllegalArgumentException> {
            customRecurrence(366, RecurrenceCustomUnit.WEEKS)
        }
    }

    @Test
    fun `draft conversion round-trips and normalizes monthly and completion rules`() {
        val today = LocalDate(2026, 12, 1)
        val weekly = draftFromRecurrence(
            RecurrenceValue(2 * RECURRENCE_WEEK_SECONDS, RECURRENCE_MODE_FROM_COMPLETION),
            RepeatRule(count = 4),
            today,
        )
        assertEquals(RecurrenceUnit.WEEKS, weekly.unit)
        assertEquals(2, weekly.interval)
        assertEquals(RecurrenceAnchor.COMPLETION, weekly.anchor)
        assertEquals(RecurrenceEndKind.COUNT, weekly.ends)
        assertEquals(4, weekly.count)

        val savedWeekly = recurrenceFromDraft(weekly.copy(catchUp = true), proOn = true, today = today, zone = zone)
        assertEquals(RecurrenceValue(2 * RECURRENCE_WEEK_SECONDS, RECURRENCE_MODE_FROM_COMPLETION), savedWeekly.recurrence)
        // Catch up is stripped in completion mode.
        assertEquals(RepeatRule(count = 4, catchUp = false), savedWeekly.rule)

        val monthly = RecurrenceDraft(
            interval = 3,
            unit = RecurrenceUnit.MONTHS,
            anchor = RecurrenceAnchor.COMPLETION,
            ends = RecurrenceEndKind.UNTIL,
            until = LocalDate(2027, 6, 1),
            catchUp = true,
            monthDate = 15,
        )
        val savedMonthly = recurrenceFromDraft(monthly, proOn = true, today = today, zone = zone)
        // Vikunja repeats monthly by one month only: the plain repeat beside it is 90 days.
        assertEquals(
            RecurrenceValue(90 * RECURRENCE_DAY_SECONDS, RECURRENCE_MODE_FROM_DUE_DATE, RepeatPattern.MonthlyDate(3, 15)),
            savedMonthly.recurrence,
        )
        assertEquals(RepeatRule(until = "2027-06-01", catchUp = true), savedMonthly.rule)

        // Preserves unknown synced fields when active, clears to null when empty.
        val existing = RepeatRule(count = 2, unknown = JsonObject(mapOf("future" to JsonPrimitive("keep"))))
        val kept = recurrenceFromDraft(
            RecurrenceDraft(interval = 1, unit = RecurrenceUnit.WEEKS, ends = RecurrenceEndKind.COUNT, until = today, count = 3),
            proOn = true,
            existingRule = existing,
            today = today,
            zone = zone,
        )
        assertEquals(existing.unknown, kept.rule?.unknown)

        val cleared = recurrenceFromDraft(
            RecurrenceDraft(interval = 1, unit = RecurrenceUnit.WEEKS, ends = RecurrenceEndKind.NEVER, until = today),
            proOn = true,
            existingRule = existing,
            today = today,
            zone = zone,
        )
        assertNull(cleared.rule)
    }

    @Test
    fun `defaultUntilDate clamps shorter target months and ordinalDay formats English ordinals`() {
        assertEquals(LocalDate(2026, 2, 28), defaultUntilDate(LocalDate(2026, 1, 31)))
        assertEquals(LocalDate(2027, 1, 15), defaultUntilDate(LocalDate(2026, 12, 15)))
        assertEquals("1st", ordinalDay(1, "en-US"))
        assertEquals("2nd", ordinalDay(2, "en-GB"))
        assertEquals("3rd", ordinalDay(3, "en-US"))
        assertEquals("11th", ordinalDay(11, "en-US"))
        assertEquals("21st", ordinalDay(21, "en-US"))
        assertEquals("1", ordinalDay(1, "nl-NL"))
    }

    @Test
    fun `formatting never guesses fixed day intervals are months`() {
        assertEquals("Every 30 weeks", formatRecurrence(RecurrenceValue(30 * RECURRENCE_WEEK_SECONDS, 0)))
        assertEquals("Every 60 days", formatRecurrence(RecurrenceValue(60 * RECURRENCE_DAY_SECONDS, 0)))
        assertEquals("Every month", formatRecurrence(RecurrenceValue(0, RECURRENCE_MODE_MONTHLY)))
    }

    @Test
    fun `completion mode is explicit in the label`() {
        assertEquals(
            "Every 2 weeks from completion",
            formatRecurrence(
                RecurrenceValue(2 * RECURRENCE_WEEK_SECONDS, RECURRENCE_MODE_FROM_COMPLETION),
            ),
        )
    }
}
