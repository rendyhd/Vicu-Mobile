package com.rendyhd.vicu.i18n

import com.rendyhd.vicu.domain.model.TaskReminder
import com.rendyhd.vicu.location.LocationTrigger
import com.rendyhd.vicu.util.AgendaItem
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.DateWords
import com.rendyhd.vicu.util.EventRepeat
import com.rendyhd.vicu.util.Guided
import com.rendyhd.vicu.util.GuidedWorld
import com.rendyhd.vicu.util.IcsImport
import com.rendyhd.vicu.util.IcsImportPreview
import com.rendyhd.vicu.util.PlanEvent
import com.rendyhd.vicu.util.PlanSource
import com.rendyhd.vicu.util.ProjectHealth
import com.rendyhd.vicu.util.ProjectProgress
import com.rendyhd.vicu.util.RECURRENCE_DAY_SECONDS
import com.rendyhd.vicu.util.RECURRENCE_MODE_FROM_COMPLETION
import com.rendyhd.vicu.util.RECURRENCE_MODE_FROM_DUE_DATE
import com.rendyhd.vicu.util.RECURRENCE_MODE_MONTHLY
import com.rendyhd.vicu.util.RECURRENCE_WEEK_SECONDS
import com.rendyhd.vicu.util.RECURRENCE_YEAR_SECONDS
import com.rendyhd.vicu.util.RecurrenceValue
import com.rendyhd.vicu.util.ReminderFormat
import com.rendyhd.vicu.util.TodayRoutines
import com.rendyhd.vicu.util.formatRecurrence
import com.rendyhd.vicu.util.readRepoFile
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Text the pure rules of `util/` write (docs/cross-app-semantics-v1.md section 28): the app writes
 * it from the catalog ([RuleText]), and the catalog's English must be the rule's English, which
 * the vectors pin. The vectors themselves are written from the catalog in their own fixture tests
 * (`GuidedFixtureTest`, `PlanEventsFixtureTest`, `RoutineTrendFixtureTest`,
 * `TodayRoutinesFixtureTest`); this covers the rest, a range of counts each.
 */
class RuleTextCatalogTest {
    private fun en(text: UiText): String = CatalogEnglish.render(text)

    private val us = DateDisplayFormat("en-US", hour12 = true, words = DateWords.ENGLISH)

    @Test
    fun `the date words are the contract's`() {
        val english = DateWords.ENGLISH
        val expected = listOf(english.today, english.yesterday, english.tomorrow) + RuleText.DAYS_AGO_COUNTS.map { english.daysAgo(it) }
        assertEquals(expected, RuleText.dateWords().map(::en))
    }

    @Test
    fun `how long ago reads as the rule`() {
        for (days in -1..2000) assertEquals(Guided.ago(days), en(RuleText.ago(days)), "$days days")
        for (days in listOf(0, 3, 20, 100, 800)) assertEquals("Added ${Guided.ago(days)}", en(RuleText.added(days)))
    }

    @Test
    fun `a health line reads as the rule`() {
        for (open in listOf(0, 1, 7)) for (untouched in listOf(0, 1, 4)) for (overdue in listOf(0, 1, 2))
            for (scheduled in listOf(true, false)) for (last in listOf(null, 0, 1, 6, 40, 900)) {
                val health = ProjectHealth(open, untouched, overdue, scheduled, last, emptyList(), null)
                assertEquals(Guided.healthLine(health), en(RuleText.healthLine(health)), "$health")
            }
    }

    /** The rows of a table in the contract whose first column is an id in backticks: id to the second column. */
    private fun contractTable(heading: String): Map<String, String> {
        val doc = readRepoFile("docs/cross-app-semantics-v1.md")
        val section = doc.substringAfter("\n$heading\n").substringBefore("\n### ")
        return Regex("""^\| `([a-z]+)` \| ([^|]+?) \|""", RegexOption.MULTILINE).findAll(section)
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    @Test
    fun `the weekly review's step titles are the contract's`() {
        val table = contractTable("### 14.7 Weekly review")
        assertEquals(listOf("inbox", "mind", "done", "overdue", "upcoming", "review", "waiting"), table.keys.toList())
        for ((id, title) in table) assertEquals(title, en(RuleText.weeklyStepTitle(id, "")), id)
        val world = GuidedWorld(emptyList(), emptyList(), null, LocalDate(2026, 10, 27), TimeZone.UTC, true, 14, true)
        for (step in Guided.weeklySteps(world)) assertEquals(step.title, en(RuleText.weeklyStepTitle(step.id, "")), step.id)
    }

    @Test
    fun `Ask's agenda reads as the contract`() {
        val table = contractTable("### 14.8 Ask's agenda")
        assertEquals(listOf("inbox", "overdue", "review", "weekly"), table.keys.toList())
        for ((id, title) in table) assertEquals(title, en(RuleText.agendaTitle(AgendaItem(id, "", null, null))), id)
        for (n in 1..40) {
            val item = AgendaItem(Guided.STEP_INBOX, "Sort the Inbox", 50, "$n waiting over a week", waiting = n)
            assertEquals(item.detail, RuleText.agendaDetail(item)?.let(::en))
        }
        assertEquals(null, RuleText.agendaDetail(AgendaItem(Guided.STEP_INBOX, "Sort the Inbox", 3, null)))
        assertEquals("Not done yet", en(RuleText.agendaDetail(AgendaItem(Guided.AGENDA_WEEKLY, "Weekly review", null, "Not done yet"))!!))
        for (days in listOf(7, 9, 30, 400)) {
            val item = AgendaItem(Guided.AGENDA_WEEKLY, "Weekly review", null, "Last done ${Guided.ago(days)}", lastDoneDays = days)
            assertEquals(item.detail, en(RuleText.agendaDetail(item)!!))
        }
    }

    @Test
    fun `Ask's starters are the fixture's`() {
        val starters = Json.parseToJsonElement(readRepoFile("test-fixtures/ai-tools-v1.json")).jsonObject
            .getValue("ask").jsonObject.getValue("starters").jsonObject
        assertEquals(setOf("today", "upcoming", "inbox", "project", "other"), starters.keys)
        for ((kind, texts) in starters) {
            assertEquals(texts.jsonArray.map { it.jsonPrimitive.content }, RuleText.starters(kind).map(::en), kind)
        }
    }

    @Test
    fun `an Event's repeat reads as the rule beyond the vectors`() {
        val repeats = listOf(
            EventRepeat.Daily(2), EventRepeat.Daily(21), EventRepeat.Weekly(3, listOf(0, 6)), EventRepeat.Weekly(1, listOf(5)),
            EventRepeat.MonthlyDate(1, 22), EventRepeat.MonthlyDate(4, 3), EventRepeat.MonthlyWeekday(1, 3, 4),
            EventRepeat.MonthlyWeekday(2, -1, 0), EventRepeat.Yearly(1), EventRepeat.Yearly(5), EventRepeat.None,
        )
        for (repeat in repeats) assertEquals(com.rendyhd.vicu.util.PlanEvents.repeatText(repeat), en(RuleText.eventRepeat(repeat, us)), "$repeat")
    }

    @Test
    fun `a task's repeat reads as the rule`() {
        val values = buildList {
            for (mode in listOf(RECURRENCE_MODE_FROM_DUE_DATE, RECURRENCE_MODE_FROM_COMPLETION)) {
                for (n in listOf(1L, 2L, 30L)) {
                    add(RecurrenceValue(n * RECURRENCE_YEAR_SECONDS, mode))
                    add(RecurrenceValue(n * RECURRENCE_WEEK_SECONDS, mode))
                    add(RecurrenceValue(n * RECURRENCE_DAY_SECONDS, mode))
                    add(RecurrenceValue(n * 3_600L, mode))
                }
                add(RecurrenceValue(90L, mode))
            }
            add(RecurrenceValue(0, RECURRENCE_MODE_MONTHLY))
            add(RecurrenceValue(0, RECURRENCE_MODE_FROM_DUE_DATE))
        }
        for (value in values) assertEquals(formatRecurrence(value), en(RuleText.recurrence(value)), "$value")
    }

    @Test
    fun `the routines line on Today reads as the rule`() {
        for (count in 1..12) for (later in listOf(true, false)) {
            val english = if (later) "$count later today" else "Show $count more"
            assertEquals(english, en(RuleText.todayRoutinesLine(TodayRoutines.Line(count, later))))
        }
    }

    @Test
    fun `an import's summary reads as the rule`() {
        fun event(repeat: EventRepeat) = PlanEvent("x", LocalDate(2026, 11, 10), null, 0, repeat)
        for (repeating in 0..3) for (single in 0..3) {
            val preview = IcsImportPreview(List(repeating) { event(EventRepeat.Daily(1)) } + List(single) { event(EventRepeat.None) })
            assertEquals(IcsImport.summary(preview), en(RuleText.icsSummary(preview)), "$repeating and $single")
        }
    }

    @Test
    fun `the Plan drawer's lists read as the rule`() {
        assertEquals(PlanSource.lists("Today").map { it.second }, RuleText.planSourceLists("Today").map { en(it.second) })
    }

    @Test
    fun `a reminder reads as the rule`() {
        val seconds = listOf(0L, -60L, -300L, -900L, -3_600L, -5_400L, -7_200L, -86_400L, -172_800L, 30L, 1_800L, 3_600L, 86_400L)
        for (to in listOf("", "due_date", "start_date", "end_date", "custom_date")) for (s in seconds) {
            val reminder = TaskReminder(relativePeriod = s, relativeTo = to)
            assertEquals(ReminderFormat.format(reminder, us), en(RuleText.reminder(reminder, us)), "$s from '$to'")
        }
        val two = listOf(TaskReminder(relativePeriod = 0, relativeTo = "start_date"), TaskReminder(relativePeriod = -60, relativeTo = ""))
        assertEquals(ReminderFormat.summary(two, us), en(RuleText.reminderSummary(two, us)!!))
        assertEquals(ReminderFormat.summary(two.take(1), us), en(RuleText.reminderSummary(two.take(1), us)!!))
        val home = RuleText.location(LocationTrigger.ARRIVE, "Home")
        assertEquals(ReminderFormat.summary(two, us, "Arrive: Home"), en(RuleText.reminderSummary(two, us, home)!!))
        assertEquals("Arrive: Home", en(RuleText.reminderSummary(emptyList(), us, home)!!))
        assertEquals(null, RuleText.reminderSummary(emptyList(), us))
    }

    @Test
    fun `a location reminder and a project's ring read as before`() {
        assertEquals("Arrive: Home", en(RuleText.location(LocationTrigger.ARRIVE, "Home")))
        assertEquals("Leave: Work", en(RuleText.location(LocationTrigger.LEAVE, "Work")))
        for ((done, total) in listOf(0L to 1L, 1L to 1L, 3L to 12L)) {
            val progress = ProjectProgress(done, total)
            assertEquals(progress.label, en(RuleText.projectProgress(progress)))
        }
    }
}
