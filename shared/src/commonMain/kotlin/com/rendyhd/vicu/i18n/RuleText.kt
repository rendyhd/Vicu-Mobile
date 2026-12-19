package com.rendyhd.vicu.i18n

import com.rendyhd.vicu.location.PlaceReminder
import com.rendyhd.vicu.location.LocationReminder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.rendyhd.vicu.domain.model.TaskReminder
import com.rendyhd.vicu.location.LocationTrigger
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.ask_starter_inbox_1
import com.rendyhd.vicu.resources.ask_starter_inbox_2
import com.rendyhd.vicu.resources.ask_starter_other_1
import com.rendyhd.vicu.resources.ask_starter_other_2
import com.rendyhd.vicu.resources.ask_starter_project_1
import com.rendyhd.vicu.resources.ask_starter_project_2
import com.rendyhd.vicu.resources.ask_starter_today_1
import com.rendyhd.vicu.resources.ask_starter_today_2
import com.rendyhd.vicu.resources.ask_starter_upcoming_1
import com.rendyhd.vicu.resources.ask_starter_upcoming_2
import com.rendyhd.vicu.resources.common_list_join
import com.rendyhd.vicu.resources.custom_list_rule_missing_close
import com.rendyhd.vicu.resources.custom_list_rule_ends_after_join
import com.rendyhd.vicu.resources.custom_list_rule_close_without_open
import com.rendyhd.vicu.resources.custom_list_rule_empty_group
import com.rendyhd.vicu.resources.custom_list_rule_group_ends_after_join
import com.rendyhd.vicu.resources.custom_list_rule_expected_join
import com.rendyhd.vicu.resources.custom_list_rule_starts_with_join
import com.rendyhd.vicu.resources.custom_list_rule_two_joins
import com.rendyhd.vicu.resources.custom_list_rule_expected_field
import com.rendyhd.vicu.resources.custom_list_rule_missing_quote
import com.rendyhd.vicu.resources.custom_list_rule_too_many_groups
import com.rendyhd.vicu.resources.custom_list_rule_too_long
import com.rendyhd.vicu.resources.custom_list_rule_too_many_business_days
import com.rendyhd.vicu.resources.custom_list_rule_like_fields
import com.rendyhd.vicu.resources.custom_list_rule_creator_operators
import com.rendyhd.vicu.resources.custom_list_rule_expected_operator
import com.rendyhd.vicu.resources.custom_list_rule_unsupported_field
import com.rendyhd.vicu.resources.custom_list_rule_needs_value
import com.rendyhd.vicu.resources.custom_list_rule_unknown_field
import com.rendyhd.vicu.resources.custom_list_rule_unknown_field_near
import com.rendyhd.vicu.resources.custom_list_rule_not_bool
import com.rendyhd.vicu.resources.custom_list_rule_not_whole
import com.rendyhd.vicu.resources.custom_list_rule_not_number
import com.rendyhd.vicu.resources.custom_list_rule_not_date
import com.rendyhd.vicu.resources.custom_list_rule_not_value
import com.rendyhd.vicu.resources.common_parts
import com.rendyhd.vicu.resources.date_word_days_ago
import com.rendyhd.vicu.resources.date_word_today
import com.rendyhd.vicu.resources.date_word_tomorrow
import com.rendyhd.vicu.resources.date_word_yesterday
import com.rendyhd.vicu.resources.entry_place_arrive
import com.rendyhd.vicu.resources.entry_place_leave
import com.rendyhd.vicu.resources.guided_added
import com.rendyhd.vicu.resources.guided_agenda_waiting
import com.rendyhd.vicu.resources.guided_agenda_weekly
import com.rendyhd.vicu.resources.guided_ago_days
import com.rendyhd.vicu.resources.guided_ago_months
import com.rendyhd.vicu.resources.guided_ago_today
import com.rendyhd.vicu.resources.guided_ago_weeks
import com.rendyhd.vicu.resources.guided_ago_years
import com.rendyhd.vicu.resources.guided_ago_yesterday
import com.rendyhd.vicu.resources.guided_health_last_done
import com.rendyhd.vicu.resources.guided_health_no_open
import com.rendyhd.vicu.resources.guided_health_nothing_scheduled
import com.rendyhd.vicu.resources.guided_health_open
import com.rendyhd.vicu.resources.guided_health_overdue
import com.rendyhd.vicu.resources.guided_health_untouched
import com.rendyhd.vicu.resources.guided_last_done
import com.rendyhd.vicu.resources.guided_not_done_yet
import com.rendyhd.vicu.resources.guided_review_title
import com.rendyhd.vicu.resources.guided_step_title_done
import com.rendyhd.vicu.resources.guided_step_title_mind
import com.rendyhd.vicu.resources.guided_step_title_overdue
import com.rendyhd.vicu.resources.guided_step_title_upcoming
import com.rendyhd.vicu.resources.guided_title_inbox
import com.rendyhd.vicu.resources.guided_title_overdue
import com.rendyhd.vicu.resources.guided_title_waiting
import com.rendyhd.vicu.resources.picker_repeat_on_date
import com.rendyhd.vicu.resources.picker_repeat_on_first
import com.rendyhd.vicu.resources.picker_repeat_on_fourth
import com.rendyhd.vicu.resources.picker_repeat_on_last
import com.rendyhd.vicu.resources.picker_repeat_on_second
import com.rendyhd.vicu.resources.picker_repeat_on_third
import com.rendyhd.vicu.resources.plan_day_inbox
import com.rendyhd.vicu.resources.plan_day_list_next_seven
import com.rendyhd.vicu.resources.plan_day_list_no_date
import com.rendyhd.vicu.resources.plan_event_repeat_daily
import com.rendyhd.vicu.resources.plan_event_repeat_daily_every
import com.rendyhd.vicu.resources.plan_event_repeat_monthly
import com.rendyhd.vicu.resources.plan_event_repeat_monthly_every
import com.rendyhd.vicu.resources.plan_event_repeat_none
import com.rendyhd.vicu.resources.plan_event_repeat_weekdays
import com.rendyhd.vicu.resources.plan_event_repeat_weekly
import com.rendyhd.vicu.resources.plan_event_repeat_weekly_every
import com.rendyhd.vicu.resources.plan_event_repeat_yearly
import com.rendyhd.vicu.resources.plan_event_repeat_yearly_every
import com.rendyhd.vicu.resources.plan_event_repeat_yearly_on
import com.rendyhd.vicu.resources.plan_import_summary_both
import com.rendyhd.vicu.resources.plan_import_summary_none
import com.rendyhd.vicu.resources.plan_import_summary_repeating
import com.rendyhd.vicu.resources.plan_import_summary_single
import com.rendyhd.vicu.resources.project_progress_label
import com.rendyhd.vicu.resources.recurrence_label_every_day
import com.rendyhd.vicu.resources.recurrence_label_every_days
import com.rendyhd.vicu.resources.recurrence_label_every_hour
import com.rendyhd.vicu.resources.recurrence_label_every_hours
import com.rendyhd.vicu.resources.recurrence_label_every_month
import com.rendyhd.vicu.resources.recurrence_label_every_seconds
import com.rendyhd.vicu.resources.recurrence_label_every_week
import com.rendyhd.vicu.resources.recurrence_label_every_weeks
import com.rendyhd.vicu.resources.recurrence_label_every_year
import com.rendyhd.vicu.resources.recurrence_label_every_years
import com.rendyhd.vicu.resources.recurrence_label_from_completion
import com.rendyhd.vicu.resources.reminder_label_after_due
import com.rendyhd.vicu.resources.reminder_label_after_end
import com.rendyhd.vicu.resources.reminder_label_after_named
import com.rendyhd.vicu.resources.reminder_label_after_start
import com.rendyhd.vicu.resources.reminder_label_at_due
import com.rendyhd.vicu.resources.reminder_label_at_end
import com.rendyhd.vicu.resources.reminder_label_at_named
import com.rendyhd.vicu.resources.reminder_label_at_start
import com.rendyhd.vicu.resources.reminder_label_before_due
import com.rendyhd.vicu.resources.reminder_label_before_end
import com.rendyhd.vicu.resources.reminder_label_before_named
import com.rendyhd.vicu.resources.reminder_label_before_start
import com.rendyhd.vicu.resources.reminder_label_count
import com.rendyhd.vicu.resources.reminder_label_days
import com.rendyhd.vicu.resources.reminder_label_hours
import com.rendyhd.vicu.resources.reminder_label_minutes
import com.rendyhd.vicu.resources.reminder_label_seconds
import com.rendyhd.vicu.resources.routines_trend_done_times
import com.rendyhd.vicu.resources.routines_trend_in_a_row
import com.rendyhd.vicu.resources.routines_trend_no_history
import com.rendyhd.vicu.resources.routines_trend_not_done
import com.rendyhd.vicu.resources.routines_trend_of_expected
import com.rendyhd.vicu.resources.today_routines_later
import com.rendyhd.vicu.resources.today_routines_show_more
import com.rendyhd.vicu.ui.components.picker.weekdayLong
import com.rendyhd.vicu.util.AgendaItem
import com.rendyhd.vicu.util.WeekStart
import com.rendyhd.vicu.util.pro.AgendaLine
import com.rendyhd.vicu.util.pro.PersonCounts
import com.rendyhd.vicu.util.pro.ProReason
import com.rendyhd.vicu.util.pro.ProScreens
import com.rendyhd.vicu.util.CustomListRule
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.DateUtils
import com.rendyhd.vicu.util.DateWords
import com.rendyhd.vicu.util.EventRepeat
import com.rendyhd.vicu.util.Guided
import com.rendyhd.vicu.util.IcsImportPreview
import com.rendyhd.vicu.util.PlanEvents
import com.rendyhd.vicu.util.PlanSource
import com.rendyhd.vicu.util.ProjectHealth
import com.rendyhd.vicu.util.ProjectProgress
import com.rendyhd.vicu.util.RECURRENCE_DAY_SECONDS
import com.rendyhd.vicu.util.RECURRENCE_MODE_MONTHLY
import com.rendyhd.vicu.util.RECURRENCE_WEEK_SECONDS
import com.rendyhd.vicu.util.RECURRENCE_YEAR_SECONDS
import com.rendyhd.vicu.util.RecurrenceValue
import com.rendyhd.vicu.util.RepeatChoice
import com.rendyhd.vicu.util.ReminderFormat
import com.rendyhd.vicu.util.RoutineTrend
import com.rendyhd.vicu.util.TodayRoutines
import com.rendyhd.vicu.util.ordinalDay
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.resources.pro_after_value_many
import com.rendyhd.vicu.resources.pro_after_value_one
import com.rendyhd.vicu.resources.pro_after_value_untitled
import com.rendyhd.vicu.resources.pro_agenda_decision
import com.rendyhd.vicu.resources.pro_agenda_due_today
import com.rendyhd.vicu.resources.pro_agenda_mine
import com.rendyhd.vicu.resources.pro_agenda_missed
import com.rendyhd.vicu.resources.pro_agenda_overdue
import com.rendyhd.vicu.resources.pro_agenda_unclear
import com.rendyhd.vicu.resources.pro_hidden_summary
import com.rendyhd.vicu.resources.pro_pattern_asked
import com.rendyhd.vicu.resources.pro_pattern_asked_and_missed
import com.rendyhd.vicu.resources.pro_pattern_dropped
import com.rendyhd.vicu.resources.pro_pattern_kept
import com.rendyhd.vicu.resources.pro_pattern_kept_with
import com.rendyhd.vicu.resources.pro_pattern_late
import com.rendyhd.vicu.resources.pro_pattern_missed
import com.rendyhd.vicu.resources.pro_pattern_none
import com.rendyhd.vicu.resources.pro_pattern_taken_over
import com.rendyhd.vicu.resources.pro_promise_for
import com.rendyhd.vicu.resources.pro_promise_from
import com.rendyhd.vicu.resources.pro_promise_from_for
import com.rendyhd.vicu.resources.pro_promise_yours
import com.rendyhd.vicu.resources.pro_promise_yours_for
import com.rendyhd.vicu.resources.pro_reason_after
import com.rendyhd.vicu.resources.pro_reason_after_more
import com.rendyhd.vicu.resources.pro_reason_after_unknown
import com.rendyhd.vicu.resources.pro_reason_on_hold
import com.rendyhd.vicu.resources.pro_reason_sequence
import com.rendyhd.vicu.resources.pro_reason_starts
import com.rendyhd.vicu.resources.pro_reason_starts_later
import com.rendyhd.vicu.resources.pro_reason_theirs
import com.rendyhd.vicu.resources.pro_reason_waiting
import com.rendyhd.vicu.resources.pro_someone
import com.rendyhd.vicu.resources.pro_start_next_week
import com.rendyhd.vicu.resources.pro_start_tomorrow
import com.rendyhd.vicu.resources.pro_start_two_weeks
import com.rendyhd.vicu.resources.pro_times
import com.rendyhd.vicu.resources.pro_times_once
import com.rendyhd.vicu.resources.pro_times_twice
import com.rendyhd.vicu.resources.pro_verdict_label_delivered
import com.rendyhd.vicu.resources.pro_verdict_label_dropped
import com.rendyhd.vicu.resources.pro_verdict_label_late
import com.rendyhd.vicu.resources.pro_verdict_label_not_yet
import com.rendyhd.vicu.resources.pro_verdict_label_renegotiated
import com.rendyhd.vicu.resources.pro_verdict_label_taken_over

/** "Arrive: Home" or "Leave: Work" in the language shown ([com.rendyhd.vicu.location.label] is the English). */
fun LocationReminder.labelText(): UiText = RuleText.location(trigger, placeName)

fun PlaceReminder.labelText(): UiText = RuleText.location(trigger, placeName)

/** Parts of one line side by side with a dot between ("7 open · 1 overdue"), as the language writes them. */
fun parts(items: List<UiText>): UiText = items.reduce { line, next -> UiText.Res(Res.string.common_parts, line, next) }

/** Names of a list ("Monday, Wednesday"): `common_list_join` between each two. */
fun namesList(names: List<String>): UiText =
    names.map<String, UiText> { UiText.Raw(it) }.reduce { list, next -> UiText.Res(Res.string.common_list_join, list, next) }

/** The date words of `DateDisplay` (contract 8.2) in the language shown; read again when it changes. */
@Composable
fun rememberDateWords(): DateWords {
    val today = stringResource(Res.string.date_word_today)
    val yesterday = stringResource(Res.string.date_word_yesterday)
    val tomorrow = stringResource(Res.string.date_word_tomorrow)
    val ago = RuleText.DAYS_AGO_COUNTS.map { pluralStringResource(Res.plurals.date_word_days_ago, it, it) }
    return remember(today, yesterday, tomorrow, ago) { DateWords(today, yesterday, tomorrow, ago) }
}

/** [rememberDateWords] outside a composable: for the app's start and a language change. */
suspend fun loadDateWords(): DateWords = DateWords(
    today = getString(Res.string.date_word_today),
    yesterday = getString(Res.string.date_word_yesterday),
    tomorrow = getString(Res.string.date_word_tomorrow),
    daysAgoTexts = RuleText.DAYS_AGO_COUNTS.map { getPluralString(Res.plurals.date_word_days_ago, it, it) },
)

/**
 * Text that the pure rules of `util/` write, in the language shown (docs/cross-app-semantics-v1.md
 * section 28): each rule keeps its English, pinned by the vectors, and gives the parts; this writes
 * the sentence from the catalog. `RuleTextCatalogTest` keeps the catalog's English equal to the
 * rules' English.
 */
object RuleText {
    /** The counts "{n} days ago" is written for on a row: 2 to 6. */
    val DAYS_AGO_COUNTS: List<Int> = (2..6).toList()

    /** The date words of [UiText] form, for the catalog test. */
    internal fun dateWords(): List<UiText> = listOf(
        UiText.Res(Res.string.date_word_today),
        UiText.Res(Res.string.date_word_yesterday),
        UiText.Res(Res.string.date_word_tomorrow),
    ) + DAYS_AGO_COUNTS.map { UiText.Plural(Res.plurals.date_word_days_ago, it) }

    // --- Guided organizing (section 14) -------------------------------------------------------

    /** How long ago (14.6), the same steps as [Guided.ago]. */
    fun ago(days: Int): UiText = when {
        days <= 0 -> UiText.Res(Res.string.guided_ago_today)
        days == 1 -> UiText.Res(Res.string.guided_ago_yesterday)
        days < 14 -> UiText.Plural(Res.plurals.guided_ago_days, days)
        days < 60 -> UiText.Plural(Res.plurals.guided_ago_weeks, days / 7)
        days < 730 -> UiText.Plural(Res.plurals.guided_ago_months, days / 30)
        else -> UiText.Plural(Res.plurals.guided_ago_years, days / 365)
    }

    /** "Added 3 weeks ago" on a card ([Guided.added]); [days] since the task was made. */
    fun added(days: Int): UiText = UiText.Res(Res.string.guided_added, ago(days))

    /** A project's health line (14.5), the parts of [Guided.healthLine]. */
    fun healthLine(health: ProjectHealth): UiText = parts(
        buildList {
            add(
                if (health.open == 0) UiText.Res(Res.string.guided_health_no_open) else UiText.Plural(Res.plurals.guided_health_open, health.open),
            )
            if (health.untouched > 0) {
                add(UiText.Plural(Res.plurals.guided_health_untouched, health.untouched, listOf(health.untouched, Guided.REVIEW_UNTOUCHED_DAYS)))
            }
            if (health.overdue > 0) add(UiText.Plural(Res.plurals.guided_health_overdue, health.overdue))
            if (health.open > 0 && !health.scheduled) add(UiText.Res(Res.string.guided_health_nothing_scheduled))
            health.lastDoneDays?.let { add(UiText.Res(Res.string.guided_health_last_done, ago(it))) }
        },
    )

    /** The title of a weekly review step (14.7) by its id; an id this version does not know shows [fallback]. */
    fun weeklyStepTitle(id: String, fallback: String): UiText = when (id) {
        Guided.STEP_INBOX -> UiText.Res(Res.string.guided_title_inbox)
        Guided.STEP_MIND -> UiText.Res(Res.string.guided_step_title_mind)
        Guided.STEP_DONE -> UiText.Res(Res.string.guided_step_title_done)
        Guided.STEP_OVERDUE -> UiText.Res(Res.string.guided_step_title_overdue)
        Guided.STEP_UPCOMING -> UiText.Res(Res.string.guided_step_title_upcoming)
        Guided.STEP_REVIEW -> UiText.Res(Res.string.guided_review_title)
        Guided.STEP_WAITING -> UiText.Res(Res.string.guided_title_waiting)
        else -> UiText.Raw(fallback)
    }

    /** The title of an item of Ask's agenda (14.8). */
    fun agendaTitle(item: AgendaItem): UiText = when (item.id) {
        Guided.STEP_INBOX -> UiText.Res(Res.string.guided_title_inbox)
        Guided.STEP_OVERDUE -> UiText.Res(Res.string.guided_title_overdue)
        Guided.STEP_REVIEW -> UiText.Res(Res.string.guided_review_title)
        Guided.AGENDA_WEEKLY -> UiText.Res(Res.string.guided_agenda_weekly)
        else -> UiText.Raw(item.title)
    }

    /** The line under an agenda item, or null. */
    fun agendaDetail(item: AgendaItem): UiText? = when (item.id) {
        Guided.STEP_INBOX -> item.waiting.takeIf { it > 0 }?.let { UiText.Plural(Res.plurals.guided_agenda_waiting, it) }
        Guided.AGENDA_WEEKLY -> weeklyLastDone(item.lastDoneDays)
        else -> item.detail?.let { UiText.Raw(it) }
    }

    /** "Last done 9 days ago", or "Not done yet" when the weekly review was never done. */
    fun weeklyLastDone(days: Int?): UiText =
        if (days == null) UiText.Res(Res.string.guided_not_done_yet) else UiText.Res(Res.string.guided_last_done, ago(days))

    // --- Ask's starters (assistant contract 5.7) -----------------------------------------------

    /** The starters of a list kind (`today`, `upcoming`, `inbox`, `project`, `other`); shown and sent as read. */
    fun starters(kind: String): List<UiText> = when (kind) {
        "today" -> listOf(Res.string.ask_starter_today_1, Res.string.ask_starter_today_2)
        "upcoming" -> listOf(Res.string.ask_starter_upcoming_1, Res.string.ask_starter_upcoming_2)
        "inbox" -> listOf(Res.string.ask_starter_inbox_1, Res.string.ask_starter_inbox_2)
        "project" -> listOf(Res.string.ask_starter_project_1, Res.string.ask_starter_project_2)
        else -> listOf(Res.string.ask_starter_other_1, Res.string.ask_starter_other_2)
    }.map { UiText.Res(it) }

    // --- An Event's repeat (section 20.5) ------------------------------------------------------

    /** "the 10th", "the second Tuesday": the day of a monthly repeat with its article. */
    private fun monthlyDay(repeat: EventRepeat, fmt: DateDisplayFormat): UiText = when (repeat) {
        is EventRepeat.MonthlyDate -> UiText.Res(Res.string.picker_repeat_on_date, ordinalDay(repeat.date, fmt.localeTag))
        is EventRepeat.MonthlyWeekday -> UiText.Res(
            when (repeat.week) {
                1 -> Res.string.picker_repeat_on_first
                2 -> Res.string.picker_repeat_on_second
                3 -> Res.string.picker_repeat_on_third
                4 -> Res.string.picker_repeat_on_fourth
                else -> Res.string.picker_repeat_on_last
            },
            weekdayLong(repeat.weekday, fmt),
        )
        else -> UiText.Raw("")
    }

    /** How a rule reads ([PlanEvents.repeatText]); weekday names in the region's words. */
    fun eventRepeat(repeat: EventRepeat, fmt: DateDisplayFormat): UiText = when (repeat) {
        EventRepeat.None -> UiText.Res(Res.string.plan_event_repeat_none)
        is EventRepeat.Daily ->
            if (repeat.every == 1) UiText.Res(Res.string.plan_event_repeat_daily) else UiText.Plural(Res.plurals.plan_event_repeat_daily_every, repeat.every)
        is EventRepeat.Weekly -> {
            if (repeat.every == 1 && repeat.days == PlanEvents.WEEKDAY_SET) {
                UiText.Res(Res.string.plan_event_repeat_weekdays)
            } else {
                // Named Monday first, the way the weeks count.
                val names = namesList(repeat.days.sortedBy { (it + 6) % 7 }.map { weekdayLong(it, fmt) })
                if (repeat.every == 1) {
                    UiText.Res(Res.string.plan_event_repeat_weekly, names)
                } else {
                    UiText.Plural(Res.plurals.plan_event_repeat_weekly_every, repeat.every, listOf(repeat.every, names))
                }
            }
        }
        is EventRepeat.MonthlyDate, is EventRepeat.MonthlyWeekday -> {
            val every = if (repeat is EventRepeat.MonthlyDate) repeat.every else (repeat as EventRepeat.MonthlyWeekday).every
            if (every == 1) {
                UiText.Res(Res.string.plan_event_repeat_monthly, monthlyDay(repeat, fmt))
            } else {
                UiText.Plural(Res.plurals.plan_event_repeat_monthly_every, every, listOf(every, monthlyDay(repeat, fmt)))
            }
        }
        is EventRepeat.Yearly ->
            if (repeat.every == 1) UiText.Res(Res.string.plan_event_repeat_yearly) else UiText.Plural(Res.plurals.plan_event_repeat_yearly_every, repeat.every)
    }

    /** A repeat choice offered for an Event starting on [day] ([PlanEvents.repeatChoices]). */
    fun eventRepeatChoice(choice: RepeatChoice, day: LocalDate, fmt: DateDisplayFormat): UiText =
        if (choice.repeat is EventRepeat.Yearly && (choice.repeat as EventRepeat.Yearly).every == 1) {
            UiText.Res(Res.string.plan_event_repeat_yearly_on, DateDisplay.formatMonthDayLong(day, fmt))
        } else {
            eventRepeat(choice.repeat, fmt)
        }

    // --- A task's repeat ([com.rendyhd.vicu.util.formatRecurrence]) ---------------------------

    /** "Every 3 days", "Every week from completion"; nothing for a task that does not repeat. */
    fun recurrence(value: RecurrenceValue): UiText {
        if (!value.isRecurring) return UiText.Raw("")
        if (value.repeatMode == RECURRENCE_MODE_MONTHLY) return UiText.Res(Res.string.recurrence_label_every_month)
        val seconds = value.repeatAfter
        fun of(n: Long, one: org.jetbrains.compose.resources.StringResource, many: org.jetbrains.compose.resources.PluralStringResource): UiText =
            if (n == 1L) UiText.Res(one) else UiText.Plural(many, n.toInt())
        val interval = when {
            seconds % RECURRENCE_YEAR_SECONDS == 0L ->
                of(seconds / RECURRENCE_YEAR_SECONDS, Res.string.recurrence_label_every_year, Res.plurals.recurrence_label_every_years)
            seconds % RECURRENCE_WEEK_SECONDS == 0L ->
                of(seconds / RECURRENCE_WEEK_SECONDS, Res.string.recurrence_label_every_week, Res.plurals.recurrence_label_every_weeks)
            seconds % RECURRENCE_DAY_SECONDS == 0L ->
                of(seconds / RECURRENCE_DAY_SECONDS, Res.string.recurrence_label_every_day, Res.plurals.recurrence_label_every_days)
            seconds >= 3_600L && seconds % 3_600L == 0L ->
                of(seconds / 3_600L, Res.string.recurrence_label_every_hour, Res.plurals.recurrence_label_every_hours)
            else -> UiText.Plural(Res.plurals.recurrence_label_every_seconds, seconds.toInt())
        }
        return if (value.fromCompletion) UiText.Res(Res.string.recurrence_label_from_completion, interval) else interval
    }

    // --- Routines --------------------------------------------------------------------------------

    /** A routine's history line (6.11), the parts of [RoutineTrend.summary]. */
    fun trendSummary(trend: RoutineTrend): UiText {
        val last = trend.window
        val days = RoutineTrend.WINDOW_DAYS
        return if (!trend.scheduled) {
            when {
                !trend.everDone -> UiText.Res(Res.string.routines_trend_no_history)
                last.done == 0 -> UiText.Plural(Res.plurals.routines_trend_not_done, days)
                else -> UiText.Plural(Res.plurals.routines_trend_done_times, last.done, listOf(last.done, days))
            }
        } else if (last.done == 0 && last.expected == 0) {
            UiText.Res(Res.string.routines_trend_no_history)
        } else {
            val run = trend.streak ?: 0
            val window = UiText.Plural(Res.plurals.routines_trend_of_expected, days, listOf(last.done, last.expected, days))
            if (run >= 2) parts(listOf(UiText.Plural(Res.plurals.routines_trend_in_a_row, run), window)) else window
        }
    }

    /** The line that folds the routines on Today (6.10), the parts of [TodayRoutines.Plan.lineText]. */
    fun todayRoutinesLine(line: TodayRoutines.Line): UiText =
        UiText.Plural(if (line.later) Res.plurals.today_routines_later else Res.plurals.today_routines_show_more, line.count)

    // --- Plan ------------------------------------------------------------------------------------

    /** "3 repeating events and 12 single events" ([com.rendyhd.vicu.util.IcsImport.summary]). */
    fun icsSummary(preview: IcsImportPreview): UiText {
        val single = UiText.Plural(Res.plurals.plan_import_summary_single, preview.single)
        val repeating = UiText.Plural(Res.plurals.plan_import_summary_repeating, preview.repeating)
        return when {
            preview.events.isEmpty() -> UiText.Res(Res.string.plan_import_summary_none)
            preview.repeating == 0 -> single
            preview.single == 0 -> repeating
            else -> UiText.Res(Res.string.plan_import_summary_both, repeating, single)
        }
    }

    /** The four lists of the Plan drawer's menu ([PlanSource.lists]); [dayLabel] names the first. */
    fun planSourceLists(dayLabel: String): List<Pair<PlanSource, UiText>> = listOf(
        PlanSource.Day to UiText.Raw(dayLabel),
        PlanSource.Inbox to UiText.Res(Res.string.plan_day_inbox),
        PlanSource.NextSeven to UiText.Res(Res.string.plan_day_list_next_seven),
        PlanSource.NoDate to UiText.Res(Res.string.plan_day_list_no_date),
    )

    // --- Reminders ([ReminderFormat]) -----------------------------------------------------------

    private fun duration(seconds: Long): UiText = when {
        seconds % 86_400 == 0L -> UiText.Plural(Res.plurals.reminder_label_days, (seconds / 86_400).toInt())
        seconds % 3_600 == 0L -> UiText.Plural(Res.plurals.reminder_label_hours, (seconds / 3_600).toInt())
        seconds % 60 == 0L -> UiText.Plural(Res.plurals.reminder_label_minutes, (seconds / 60).toInt())
        else -> UiText.Plural(Res.plurals.reminder_label_seconds, seconds.toInt())
    }

    /** A relative reminder: [seconds] from the date [relativeTo] names (blank is the due date). */
    fun reminderRelative(seconds: Long, relativeTo: String): UiText {
        val name = relativeTo.trim()
        val key = name.lowercase()
        if (seconds == 0L) {
            return when (key) {
                "", "due_date" -> UiText.Res(Res.string.reminder_label_at_due)
                "start_date" -> UiText.Res(Res.string.reminder_label_at_start)
                "end_date" -> UiText.Res(Res.string.reminder_label_at_end)
                else -> UiText.Res(Res.string.reminder_label_at_named, name)
            }
        }
        val length = duration(kotlin.math.abs(seconds))
        val before = seconds < 0
        return when (key) {
            "", "due_date" -> UiText.Res(if (before) Res.string.reminder_label_before_due else Res.string.reminder_label_after_due, length)
            "start_date" -> UiText.Res(if (before) Res.string.reminder_label_before_start else Res.string.reminder_label_after_start, length)
            "end_date" -> UiText.Res(if (before) Res.string.reminder_label_before_end else Res.string.reminder_label_after_end, length)
            else -> UiText.Res(if (before) Res.string.reminder_label_before_named else Res.string.reminder_label_after_named, length, name)
        }
    }

    /** A reminder's label ([ReminderFormat.format]): its absolute time, or what a relative one counts from. */
    fun reminder(reminder: TaskReminder, fmt: DateDisplayFormat): UiText {
        if (!reminder.isRelative && reminder.reminder.isNotBlank() && !DateUtils.isNullDate(reminder.reminder)) {
            return UiText.Raw(ReminderFormat.formatAbsolute(reminder.reminder, fmt))
        }
        return reminderRelative(reminder.relativePeriod, reminder.relativeTo)
    }

    /**
     * A row's reminder summary ([ReminderFormat.summary]): the single reminder's label, or "N
     * reminders"; [location] is the task's location reminder, counted as one more. Null for none.
     */
    fun reminderSummary(reminders: List<TaskReminder>, fmt: DateDisplayFormat, location: UiText? = null): UiText? {
        val count = reminders.size + (if (location != null) 1 else 0)
        return when (count) {
            0 -> null
            1 -> location ?: reminder(reminders.first(), fmt)
            else -> UiText.Plural(Res.plurals.reminder_label_count, count)
        }
    }

    /** "Arrive: Home" or "Leave: Work" (contract 11.7). */
    fun location(trigger: LocationTrigger, placeName: String): UiText = when (trigger) {
        LocationTrigger.ARRIVE -> UiText.Res(Res.string.entry_place_arrive, placeName)
        LocationTrigger.LEAVE -> UiText.Res(Res.string.entry_place_leave, placeName)
    }

    /** What a screen reader says for a project's ring ([ProjectProgress.label]). */
    fun projectProgress(progress: ProjectProgress): UiText = UiText.Res(Res.string.project_progress_label, progress.done, progress.total)

    // --- A custom list's rule (3.5) -------------------------------------------------------------

    /** Why a rule does not read ([CustomListRule.ruleProblemText] is the English). */
    fun ruleProblem(problem: CustomListRule.RuleProblem): UiText = when (problem) {
        CustomListRule.RuleProblem.Plain.MISSING_CLOSE -> UiText.Res(Res.string.custom_list_rule_missing_close)
        CustomListRule.RuleProblem.Plain.ENDS_AFTER_JOIN -> UiText.Res(Res.string.custom_list_rule_ends_after_join)
        CustomListRule.RuleProblem.Plain.CLOSE_WITHOUT_OPEN -> UiText.Res(Res.string.custom_list_rule_close_without_open)
        CustomListRule.RuleProblem.Plain.EMPTY_GROUP -> UiText.Res(Res.string.custom_list_rule_empty_group)
        CustomListRule.RuleProblem.Plain.GROUP_ENDS_AFTER_JOIN -> UiText.Res(Res.string.custom_list_rule_group_ends_after_join)
        CustomListRule.RuleProblem.Plain.EXPECTED_JOIN -> UiText.Res(Res.string.custom_list_rule_expected_join)
        CustomListRule.RuleProblem.Plain.STARTS_WITH_JOIN -> UiText.Res(Res.string.custom_list_rule_starts_with_join)
        CustomListRule.RuleProblem.Plain.TWO_JOINS -> UiText.Res(Res.string.custom_list_rule_two_joins)
        CustomListRule.RuleProblem.Plain.EXPECTED_FIELD -> UiText.Res(Res.string.custom_list_rule_expected_field)
        CustomListRule.RuleProblem.Plain.MISSING_QUOTE -> UiText.Res(Res.string.custom_list_rule_missing_quote)
        CustomListRule.RuleProblem.Plain.TOO_MANY_GROUPS -> UiText.Res(Res.string.custom_list_rule_too_many_groups)
        CustomListRule.RuleProblem.Plain.TOO_LONG -> UiText.Res(Res.string.custom_list_rule_too_long)
        CustomListRule.RuleProblem.Plain.TOO_MANY_BUSINESS_DAYS -> UiText.Res(Res.string.custom_list_rule_too_many_business_days)
        CustomListRule.RuleProblem.Plain.LIKE_FIELDS -> UiText.Res(Res.string.custom_list_rule_like_fields)
        CustomListRule.RuleProblem.Plain.CREATOR_OPERATORS -> UiText.Res(Res.string.custom_list_rule_creator_operators)
        is CustomListRule.RuleProblem.ExpectedOperator -> UiText.Res(Res.string.custom_list_rule_expected_operator, problem.field)
        is CustomListRule.RuleProblem.UnsupportedField -> UiText.Res(Res.string.custom_list_rule_unsupported_field, problem.field)
        is CustomListRule.RuleProblem.NeedsValue -> UiText.Res(Res.string.custom_list_rule_needs_value, "${problem.field} ${problem.op}")
        is CustomListRule.RuleProblem.UnknownField -> problem.near
            ?.let { UiText.Res(Res.string.custom_list_rule_unknown_field_near, problem.field, it) }
            ?: UiText.Res(Res.string.custom_list_rule_unknown_field, problem.field)
        is CustomListRule.RuleProblem.BadValue -> UiText.Res(
            when (problem.what) {
                CustomListRule.ValueKind.BOOL -> Res.string.custom_list_rule_not_bool
                CustomListRule.ValueKind.WHOLE -> Res.string.custom_list_rule_not_whole
                CustomListRule.ValueKind.NUMBER -> Res.string.custom_list_rule_not_number
                CustomListRule.ValueKind.DATE -> Res.string.custom_list_rule_not_date
                CustomListRule.ValueKind.VALUE -> Res.string.custom_list_rule_not_value
            },
            problem.value,
        )
    }

    // --- Pro (contract 21) ----------------------------------------------------------------------

    /** A verdict button's name ([ProScreens.verdictLabel] is the English); an unknown kind as it is. */
    fun verdictLabel(kind: String): UiText = when (kind) {
        "delivered" -> UiText.Res(Res.string.pro_verdict_label_delivered)
        "late" -> UiText.Res(Res.string.pro_verdict_label_late)
        "not_yet" -> UiText.Res(Res.string.pro_verdict_label_not_yet)
        "renegotiated" -> UiText.Res(Res.string.pro_verdict_label_renegotiated)
        "dropped" -> UiText.Res(Res.string.pro_verdict_label_dropped)
        "taken_over" -> UiText.Res(Res.string.pro_verdict_label_taken_over)
        else -> UiText.Raw(kind)
    }

    /** A row's reason ([ProScreens.reasonWords] is the English). */
    fun proReason(reason: ProReason, today: LocalDate, fmt: DateDisplayFormat): UiText = when (reason) {
        is ProReason.Starts -> reason.day?.let { UiText.Res(Res.string.pro_reason_starts, DateDisplay.formatWeekdayDate(it, today, fmt)) }
            ?: UiText.Res(Res.string.pro_reason_starts_later)
        ProReason.OnHold -> UiText.Res(Res.string.pro_reason_on_hold)
        ProReason.Waiting -> UiText.Res(Res.string.pro_reason_waiting)
        is ProReason.After -> when {
            reason.title == null -> UiText.Res(Res.string.pro_reason_after_unknown)
            reason.more > 0 -> UiText.Plural(Res.plurals.pro_reason_after_more, reason.more, listOf(reason.title, reason.more))
            else -> UiText.Res(Res.string.pro_reason_after, reason.title)
        }
        ProReason.Sequence -> UiText.Res(Res.string.pro_reason_sequence)
        ProReason.Theirs -> UiText.Res(Res.string.pro_reason_theirs)
    }

    /** The line under an Available list ([ProScreens.hiddenSummary]). */
    fun hiddenSummary(count: Int): UiText = UiText.Plural(Res.plurals.pro_hidden_summary, count)

    /**
     * Who a promise is from and who it was made to ([ProScreens.promiseMeta]); a promise of theirs
     * without a known [name] is from "Someone".
     */
    fun promiseMeta(dir: String?, name: String?, requester: String? = null): UiText? = when (dir) {
        "theirs" -> {
            val who: Any = name ?: UiText.Res(Res.string.pro_someone)
            if (requester != null) UiText.Res(Res.string.pro_promise_from_for, who, requester) else UiText.Res(Res.string.pro_promise_from, who)
        }
        "mine" -> when {
            name != null -> UiText.Res(Res.string.pro_promise_for, name)
            requester != null -> UiText.Res(Res.string.pro_promise_yours_for, requester)
            else -> UiText.Res(Res.string.pro_promise_yours)
        }
        else -> null
    }

    /** The editor's After value ([ProScreens.afterValue]). */
    fun afterValue(blockerTitles: List<String?>): UiText? = when (blockerTitles.size) {
        0 -> null
        1 -> blockerTitles[0]?.takeIf { it.isNotBlank() }?.let { UiText.Res(Res.string.pro_after_value_one, it) }
            ?: UiText.Res(Res.string.pro_after_value_untitled)
        else -> UiText.Plural(Res.plurals.pro_after_value_many, blockerTitles.size)
    }

    /** The Start sheet's quick choices ([ProScreens.startChoices]). */
    fun startChoices(today: LocalDate, weekStart: WeekStart = WeekStart.DEFAULT): List<Pair<UiText, LocalDate>> =
        listOf(
            UiText.Res(Res.string.pro_start_tomorrow),
            UiText.Res(Res.string.pro_start_next_week),
            UiText.Res(Res.string.pro_start_two_weeks),
        ).zip(ProScreens.startDays(today, weekStart))

    /** A line of the 1:1 agenda as the page shows it ([ProScreens.agendaLineText] is the English). */
    fun agendaLine(line: AgendaLine): UiText = when (line.kind) {
        AgendaLine.Kind.UNCLEAR -> UiText.Res(Res.string.pro_agenda_unclear)
        AgendaLine.Kind.THEIRS -> {
            val noted = when (line.due) {
                AgendaLine.Due.OVERDUE -> UiText.Res(Res.string.pro_agenda_overdue, line.title)
                AgendaLine.Due.TODAY -> UiText.Res(Res.string.pro_agenda_due_today, line.title)
                AgendaLine.Due.NONE -> UiText.Raw(line.title)
            }
            if (line.misses > 0) UiText.Plural(Res.plurals.pro_agenda_missed, line.misses, listOf(noted, line.misses)) else noted
        }
        AgendaLine.Kind.MINE -> UiText.Res(Res.string.pro_agenda_mine, line.title)
        AgendaLine.Kind.DECISION -> UiText.Res(Res.string.pro_agenda_decision, line.title)
    }

    private fun times(n: Int): UiText = when (n) {
        1 -> UiText.Res(Res.string.pro_times_once)
        2 -> UiText.Res(Res.string.pro_times_twice)
        else -> UiText.Plural(Res.plurals.pro_times, n)
    }

    /** A person's last 90 days ([com.rendyhd.vicu.util.pro.People.patternText] is the English). */
    fun personPattern(counts: PersonCounts): UiText {
        val closed = counts.delivered + counts.late + counts.dropped + counts.takenOver
        val first = if (closed == 0) {
            UiText.Res(Res.string.pro_pattern_none)
        } else {
            val extra = buildList {
                if (counts.late != 0) add(UiText.Plural(Res.plurals.pro_pattern_late, counts.late))
                if (counts.dropped != 0) add(UiText.Plural(Res.plurals.pro_pattern_dropped, counts.dropped))
                if (counts.takenOver != 0) add(UiText.Plural(Res.plurals.pro_pattern_taken_over, counts.takenOver))
            }
            if (extra.isEmpty()) {
                UiText.Res(Res.string.pro_pattern_kept, counts.delivered, closed)
            } else {
                UiText.Res(Res.string.pro_pattern_kept_with, counts.delivered, closed, extra.reduce<UiText, UiText> { a, b -> UiText.Res(Res.string.common_list_join, a, b) })
            }
        }
        val second = when {
            counts.renegotiated != 0 && counts.missed != 0 ->
                UiText.Res(Res.string.pro_pattern_asked_and_missed, times(counts.renegotiated), times(counts.missed))
            counts.renegotiated != 0 -> UiText.Res(Res.string.pro_pattern_asked, times(counts.renegotiated))
            counts.missed != 0 -> UiText.Res(Res.string.pro_pattern_missed, times(counts.missed))
            else -> null
        }
        return if (second == null) first else sentences(listOf(first, second))
    }
}
