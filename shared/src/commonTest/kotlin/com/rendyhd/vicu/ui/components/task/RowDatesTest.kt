package com.rendyhd.vicu.ui.components.task

import com.rendyhd.vicu.ui.theme.DesignTokensFixture
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplayFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A row's date phrases (contract 16.4) and where they sit (design system 4, issues rendyhd/Vicu#98 and rendyhd/Vicu-Mobile#137). */
class RowDatesTest {
    private val zone = TimeZone.of("Europe/Amsterdam")
    private val us = DateDisplayFormat("en-US", hour12 = true)
    private val oct7 = LocalDate(2026, 10, 7)

    private fun at(value: String) = LocalDateTime.parse(value).toInstant(zone).toString()

    private fun phrases(due: String?, start: String?, end: String?, today: LocalDate = oct7, completedOn: String? = null) =
        rowDatePhrases(
            due = due?.let(::at) ?: "",
            start = start?.let(::at),
            end = end?.let(::at),
            completedOn = completedOn?.let(::at),
            context = DateContext.ROW,
            today = today,
            zone = zone,
            format = us,
        )

    @Test
    fun datesStepDownWhenTheyCostTheTitleALine() {
        val vectors = DesignTokensFixture.root.getValue("rowDates").jsonObject.getValue("vectors").jsonArray
        assertTrue(vectors.size >= 5, "the fixture has the rowDates vectors")
        for (vector in vectors) {
            val item = vector.jsonObject
            assertEquals(
                item.getValue("below").jsonPrimitive.boolean,
                datesStepDown(
                    titleLinesBeside = item.getValue("titleLinesBeside").jsonPrimitive.int,
                    titleLinesAlone = item.getValue("titleLinesAlone").jsonPrimitive.int,
                ),
                item.getValue("name").jsonPrimitive.content,
            )
        }
    }

    @Test
    fun anOverdueDayIsSaidOnceByTheBlock() {
        val result = phrases("2026-10-06T23:59:59", "2026-10-06T13:00:00", "2026-10-06T13:30:00")
        assertEquals(listOf(RowDatePhrase("Yesterday, 1:00 PM–1:30 PM", RowDateKind.OVERDUE)), result)
    }

    @Test
    fun aBlockTodayWithItsDueDateIsTheBlockAlone() {
        val result = phrases("2026-10-07T23:59:59", "2026-10-07T15:00:00", "2026-10-07T15:30:00")
        assertEquals(listOf(RowDatePhrase("3:00 PM–3:30 PM", RowDateKind.BLOCK)), result)
    }

    @Test
    fun aDeadlineOnAnotherDayStaysBesideTheBlock() {
        val result = phrases("2026-10-09T23:59:59", "2026-10-07T15:00:00", "2026-10-07T15:30:00")
        assertEquals(
            listOf(RowDatePhrase("Fri", RowDateKind.QUIET), RowDatePhrase("3:00 PM–3:30 PM", RowDateKind.BLOCK)),
            result,
        )
    }

    @Test
    fun withoutABlockTheDuePhraseIsAsBefore() {
        assertEquals(listOf(RowDatePhrase("Yesterday", RowDateKind.OVERDUE)), phrases("2026-10-06T23:59:59", null, null))
        assertEquals(listOf(RowDatePhrase("Today, 7:00 PM", RowDateKind.TODAY)), phrases("2026-10-07T19:00:00", null, null))
        assertEquals(emptyList(), phrases(null, null, null))
    }

    @Test
    fun theCompletionDayTakesThePlaceOfTheDueDate() {
        val result = phrases("2026-10-06T23:59:59", null, null, completedOn = "2026-10-07T09:00:00")
        assertEquals(listOf(RowDatePhrase("Today", RowDateKind.QUIET)), result)
    }
}
