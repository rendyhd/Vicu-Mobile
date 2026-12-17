package com.rendyhd.vicu.ui.screens.taskentry

import com.rendyhd.vicu.util.RECURRENCE_DAY_SECONDS
import com.rendyhd.vicu.util.RECURRENCE_MODE_FROM_COMPLETION
import com.rendyhd.vicu.util.RECURRENCE_MODE_MONTHLY
import com.rendyhd.vicu.util.RecurrenceValue
import com.rendyhd.vicu.util.RepeatPattern
import com.rendyhd.vicu.util.RepeatPatterns
import com.rendyhd.vicu.util.parser.ParsedRecurrence
import com.rendyhd.vicu.util.parser.RecurrenceUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskEntryRecurrenceTest {

    @Test
    fun `NLP recurrence is used while picker is untouched`() {
        assertEquals(
            RecurrenceValue(0, RECURRENCE_MODE_MONTHLY),
            resolveTaskEntryRecurrence(
                manualRecurrence = null,
                parserEnabled = true,
                parsedRecurrence = ParsedRecurrence(1, RecurrenceUnit.MONTH),
            ),
        )
    }

    @Test
    fun `set days in the text come along and one weekday stays a plain repeat`() {
        fun read(recurrence: ParsedRecurrence) = resolveTaskEntryRecurrence(null, true, recurrence)
        assertEquals(
            RecurrenceValue.of(RepeatPatterns.LAST_WORKING_DAY),
            read(ParsedRecurrence(1, RecurrenceUnit.MONTH, RepeatPatterns.LAST_WORKING_DAY)),
        )
        assertEquals(
            RecurrenceValue(7 * RECURRENCE_DAY_SECONDS, 0),
            read(ParsedRecurrence(1, RecurrenceUnit.WEEK, RepeatPattern.Weekly(1, listOf(1)))),
        )
    }

    @Test
    fun `manual recurrence overrides NLP recurrence`() {
        val manual = RecurrenceValue(RECURRENCE_DAY_SECONDS, RECURRENCE_MODE_FROM_COMPLETION)

        assertEquals(
            manual,
            resolveTaskEntryRecurrence(
                manualRecurrence = manual,
                parserEnabled = true,
                parsedRecurrence = ParsedRecurrence(2, RecurrenceUnit.WEEK),
            ),
        )
    }

    @Test
    fun `manual None explicitly clears NLP recurrence`() {
        assertEquals(
            RecurrenceValue.NONE,
            resolveTaskEntryRecurrence(
                manualRecurrence = RecurrenceValue.NONE,
                parserEnabled = true,
                parsedRecurrence = ParsedRecurrence(1, RecurrenceUnit.DAY),
            ),
        )
    }

    @Test
    fun `disabled parser does not apply parsed recurrence`() {
        assertEquals(
            RecurrenceValue.NONE,
            resolveTaskEntryRecurrence(
                manualRecurrence = null,
                parserEnabled = false,
                parsedRecurrence = ParsedRecurrence(1, RecurrenceUnit.DAY),
            ),
        )
    }
}
