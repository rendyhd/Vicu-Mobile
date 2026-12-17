package com.rendyhd.vicu.ui.components.task

import com.rendyhd.vicu.ui.theme.DesignTokensFixture
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateDisplayFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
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

    private val fixture = DesignTokensFixture.root.getValue("rowDates").jsonObject

    @Test
    fun theClusterStandsOnTheLastTitleLineOrTheNextOne() {
        val vectors = fixture.getValue("vectors").jsonArray
        val gap = fixture.getValue("gap").jsonPrimitive.int
        assertTrue(vectors.size >= 20, "the fixture has the rowDates vectors")
        for (vector in vectors) {
            val item = vector.jsonObject
            fun number(name: String) = item.getValue(name).jsonPrimitive.int
            val forms = item.getValue("phrases").jsonArray.map { phrase ->
                RowDateForm.entries.single { it.token == phrase.jsonPrimitive.content }
            }
            val place = clusterPlace(
                maxLines = number("maxLines"),
                lines = number("lines"),
                last = number("last"),
                line = number("line"),
                cluster = number("cluster"),
                gap = gap,
                short = isShortCluster(forms),
            )
            assertEquals(item.getValue("place").jsonPrimitive.content, place.token, item.getValue("name").jsonPrimitive.content)
        }
    }

    @Test
    fun theSpaceBeforeTheClusterIsTheFixtures() {
        assertEquals(fixture.getValue("gap").jsonPrimitive.int, RowClusterGap.value.toInt())
    }

    @Test
    fun theFormOfADuePhrasePerContext() {
        val contexts = mapOf(
            "row" to DateContext.ROW,
            "row.inToday" to DateContext.ROW_IN_TODAY,
            "row.inDayGroup" to DateContext.ROW_IN_DAY_GROUP,
            "logbook.group" to DateContext.LOGBOOK_GROUP,
            "logbook.time" to DateContext.LOGBOOK_TIME,
        )
        val vectors = fixture.getValue("forms").jsonArray
        assertTrue(vectors.size >= 18, "the fixture has the rowDates forms")
        for (vector in vectors) {
            val item = vector.jsonObject
            val context = contexts.getValue(item.getValue("context").jsonPrimitive.content)
            val days = item.getValue("days").jsonPrimitive.int
            val hasTime = item.getValue("hasTime").jsonPrimitive.boolean
            assertEquals(item.getValue("form").jsonPrimitive.contentOrNull, rowDateForm(context, days, hasTime)?.token, vector.toString())
            // The form is about the text a row really shows: nothing to say means no text.
            val date = oct7.plus(days, DateTimeUnit.DAY).atTime(if (hasTime) LocalTime(15, 0) else LocalTime(23, 59, 59))
            val text = DateDisplay.format(context, date, oct7, dateOnly = !hasTime, fmt = us)
            assertEquals(text.isEmpty(), rowDateForm(context, days, hasTime) == null, vector.toString())
        }
    }

    @Test
    fun anOverdueDayIsSaidOnceByTheBlock() {
        val result = phrases("2026-10-06T23:59:59", "2026-10-06T13:00:00", "2026-10-06T13:30:00")
        assertEquals(listOf(RowDatePhrase("Yesterday, 1:00 PM–1:30 PM", RowDateKind.OVERDUE, RowDateForm.BLOCK)), result)
    }

    @Test
    fun aBlockTodayWithItsDueDateIsTheBlockAlone() {
        val result = phrases("2026-10-07T23:59:59", "2026-10-07T15:00:00", "2026-10-07T15:30:00")
        assertEquals(listOf(RowDatePhrase("3:00 PM–3:30 PM", RowDateKind.BLOCK, RowDateForm.BLOCK)), result)
    }

    @Test
    fun aDeadlineOnAnotherDayStaysBesideTheBlock() {
        val result = phrases("2026-10-09T23:59:59", "2026-10-07T15:00:00", "2026-10-07T15:30:00")
        assertEquals(
            listOf(
                RowDatePhrase("Fri", RowDateKind.QUIET, RowDateForm.DAY),
                RowDatePhrase("3:00 PM–3:30 PM", RowDateKind.BLOCK, RowDateForm.BLOCK),
            ),
            result,
        )
    }

    @Test
    fun withoutABlockTheDuePhraseIsAsBefore() {
        assertEquals(listOf(RowDatePhrase("Yesterday", RowDateKind.OVERDUE, RowDateForm.DAY)), phrases("2026-10-06T23:59:59", null, null))
        assertEquals(listOf(RowDatePhrase("Today, 7:00 PM", RowDateKind.TODAY, RowDateForm.DAY_AND_TIME)), phrases("2026-10-07T19:00:00", null, null))
        assertEquals(emptyList(), phrases(null, null, null))
    }

    @Test
    fun theCompletionDayTakesThePlaceOfTheDueDate() {
        val result = phrases("2026-10-06T23:59:59", null, null, completedOn = "2026-10-07T09:00:00")
        assertEquals(listOf(RowDatePhrase("Today", RowDateKind.QUIET, RowDateForm.DAY)), result)
    }
}
