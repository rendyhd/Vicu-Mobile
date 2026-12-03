package com.rendyhd.vicu.util

import com.rendyhd.vicu.util.pro.RepeatRule
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecurrenceUtilsTest {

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

        val savedWeekly = recurrenceFromDraft(weekly.copy(catchUp = true), proOn = true)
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
        )
        val savedMonthly = recurrenceFromDraft(monthly, proOn = true)
        assertEquals(RecurrenceValue(0L, RECURRENCE_MODE_MONTHLY), savedMonthly.recurrence)
        assertEquals(RepeatRule(until = "2027-06-01", catchUp = true), savedMonthly.rule)

        // Preserves unknown synced fields when active, clears to null when empty.
        val existing = RepeatRule(count = 2, unknown = JsonObject(mapOf("future" to JsonPrimitive("keep"))))
        val kept = recurrenceFromDraft(
            RecurrenceDraft(interval = 1, unit = RecurrenceUnit.WEEKS, ends = RecurrenceEndKind.COUNT, until = today, count = 3),
            proOn = true,
            existingRule = existing,
        )
        assertEquals(existing.unknown, kept.rule?.unknown)

        val cleared = recurrenceFromDraft(
            RecurrenceDraft(interval = 1, unit = RecurrenceUnit.WEEKS, ends = RecurrenceEndKind.NEVER, until = today),
            proOn = true,
            existingRule = existing,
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
