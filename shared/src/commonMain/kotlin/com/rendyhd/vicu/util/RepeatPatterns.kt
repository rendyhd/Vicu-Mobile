package com.rendyhd.vicu.util

import com.rendyhd.vicu.data.remote.api.MergePatches
import com.rendyhd.vicu.domain.model.Task
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/**
 * The set days a task repeats on, which Vikunja cannot hold (docs/cross-app-semantics-v1.md section
 // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
 * 27): every weekday, the first Monday, the last working day, the 31st. Weekdays are 0 (Sunday) to
 * 6 (Saturday).
 */
sealed interface RepeatPattern {
    /** Every how many weeks or months, 1 to [RepeatPatterns.MAX_EVERY]. */
    val every: Int

    /** On these weekdays, sorted, every [every] weeks; weeks start on Monday. */
    data class Weekly(override val every: Int, val days: List<Int>) : RepeatPattern

    sealed interface Monthly : RepeatPattern

    /** On this date, or the last day (-1); a month without the date uses its last day. */
    data class MonthlyDate(override val every: Int, val date: Int) : Monthly

    /** On the nth weekday of the month (1 to 4), or the last one (-1). */
    data class MonthlyWeekday(override val every: Int, val week: Int, val weekday: Int) : Monthly

    /** On the month's first (1) or last (-1) day from Monday to Friday. */
    data class MonthlyWorking(override val every: Int, val day: Int) : Monthly
}

/** Vikunja's own repeat fields, and whether they do all of the pattern by themselves. */
data class PatternRepeat(val repeatAfter: Long, val repeatMode: Int, val plain: Boolean)

/**
 * Repeat patterns (contract section 27), the same rules as the desktop's `src/shared/repeat-pattern.ts`:
 * keep them in step. The pattern is the synced preference `repeat_pattern.<taskId>`; the task keeps a
 * plain Vikunja repeat beside it, and the pattern applies only while that repeat is there. Completing
 * sends the next dates instead of `{ "done": true }`. Both apps run the `repeatPatterns` vectors.
 */
object RepeatPatterns {
    const val KEY_PREFIX = "repeat_pattern."

    /** The longest interval a pattern holds. */
    const val MAX_EVERY = 99

    private const val DAY = 86_400L
    private val WORKING_DAYS = listOf(1, 2, 3, 4, 5)

    val WEEKDAYS = RepeatPattern.Weekly(1, WORKING_DAYS)
    val LAST_WORKING_DAY = RepeatPattern.MonthlyWorking(1, -1)

    fun keyOf(taskId: Long): String = "$KEY_PREFIX$taskId"

    private val KEY = Regex("""repeat_pattern\.(-?[1-9]\d*)""")

    // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
    /** The task a `repeat_pattern.<taskId>` key names (a negative id: a task not on the server yet), or null. */
    fun taskIdOf(key: String): Long? = KEY.matchEntire(key)?.groupValues?.get(1)?.toLongOrNull()

    // --- Stored value ----------------------------------------------------------------------------

    private fun JsonElement?.whole(): Int? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull

    /** The pattern [value] holds, or null when it is not one this version reads (it is then ignored and kept). */
    fun read(value: JsonElement?): RepeatPattern? {
        val v = value as? JsonObject ?: return null
        val every = if ("every" in v) v["every"].whole() ?: return null else 1
        if (every !in 1..MAX_EVERY) return null
        return when ((v["kind"] as? JsonPrimitive)?.takeIf { it.isString }?.content) {
            "weekly" -> {
                val days = (v["days"] as? JsonArray)?.map { it.whole() ?: return null } ?: return null
                if (days.isEmpty() || days.any { it !in 0..6 }) null else RepeatPattern.Weekly(every, days.distinct().sorted())
            }
            "monthly-date" -> v["date"].whole()?.takeIf { it == -1 || it in 1..31 }?.let { RepeatPattern.MonthlyDate(every, it) }
            "monthly-weekday" -> {
                val week = v["week"].whole()?.takeIf { it == -1 || it in 1..4 } ?: return null
                val weekday = v["weekday"].whole()?.takeIf { it in 0..6 } ?: return null
                RepeatPattern.MonthlyWeekday(every, week, weekday)
            }
            "monthly-working" -> v["day"].whole()?.takeIf { it == 1 || it == -1 }?.let { RepeatPattern.MonthlyWorking(every, it) }
            else -> null
        }
    }

    /** The value to store: every field of its kind. */
    fun write(pattern: RepeatPattern): JsonObject = buildJsonObject {
        when (pattern) {
            is RepeatPattern.Weekly -> {
                put("kind", "weekly")
                put("every", pattern.every)
                put("days", JsonArray(pattern.days.map(::JsonPrimitive)))
            }
            is RepeatPattern.MonthlyDate -> {
                put("kind", "monthly-date")
                put("every", pattern.every)
                put("date", pattern.date)
            }
            is RepeatPattern.MonthlyWeekday -> {
                put("kind", "monthly-weekday")
                put("every", pattern.every)
                put("week", pattern.week)
                put("weekday", pattern.weekday)
            }
            is RepeatPattern.MonthlyWorking -> {
                put("kind", "monthly-working")
                put("every", pattern.every)
                put("day", pattern.day)
            }
        }
    }

    /** [pattern] with another interval. */
    fun withEvery(pattern: RepeatPattern, every: Int): RepeatPattern = when (pattern) {
        is RepeatPattern.Weekly -> pattern.copy(every = every)
        is RepeatPattern.MonthlyDate -> pattern.copy(every = every)
        is RepeatPattern.MonthlyWeekday -> pattern.copy(every = every)
        is RepeatPattern.MonthlyWorking -> pattern.copy(every = every)
    }

    /** Monday to Friday, whatever the interval. */
    fun isWorkingWeek(days: Collection<Int>): Boolean = days.size == 5 && days.containsAll(WORKING_DAYS)

    // --- Vikunja's own repeat --------------------------------------------------------------------

    /** The plain repeat the task holds beside the pattern (section 27.2). */
    fun repeatOf(pattern: RepeatPattern): PatternRepeat {
        if (pattern is RepeatPattern.Weekly) {
            val plain = pattern.days.size == 1
            return PatternRepeat(if (plain || pattern.every > 1) pattern.every * 7 * DAY else DAY, 0, plain)
        }
        val plain = pattern is RepeatPattern.MonthlyDate && pattern.every == 1 && pattern.date in 1..28
        return if (pattern.every == 1) PatternRepeat(0, 1, plain) else PatternRepeat(pattern.every * 30 * DAY, 0, plain)
    }

    /** What is stored for the pattern: nothing when Vikunja does it by itself. */
    fun stored(pattern: RepeatPattern): RepeatPattern? = pattern.takeUnless { repeatOf(it).plain }

    /** Whether the pattern counts beside this repeat: it is exactly the one the pattern goes with. */
    fun applies(pattern: RepeatPattern?, repeatAfter: Long, repeatMode: Int): Boolean {
        val repeat = repeatOf(pattern ?: return false)
        return repeatAfter == repeat.repeatAfter && repeatMode == repeat.repeatMode
    }

    /** [pattern] when it applies to [task], else null. */
    fun of(pattern: RepeatPattern?, task: Task): RepeatPattern? =
        pattern?.takeIf { applies(it, task.repeatAfter, task.repeatMode) }

    // --- Days ------------------------------------------------------------------------------------

    /** 0 Sunday to 6 Saturday. */
    fun weekdayOf(day: LocalDate): Int = day.dayOfWeek.isoDayNumber % 7

    /** The pattern's one day in a month; [month] counts from 0 and on past 11. */
    private fun dayOfMonth(pattern: RepeatPattern.Monthly, year: Int, month: Int): LocalDate {
        val first = LocalDate(year + month / 12, month % 12 + 1, 1)
        val last = first.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
        fun search(fromEnd: Boolean, fits: (LocalDate) -> Boolean): LocalDate {
            var day = if (fromEnd) last else first
            while (!fits(day)) day = day.plus(if (fromEnd) -1 else 1, DateTimeUnit.DAY)
            return day
        }
        return when (pattern) {
            is RepeatPattern.MonthlyDate ->
                if (pattern.date == -1 || pattern.date > last.day) last else LocalDate(first.year, first.month, pattern.date)
            is RepeatPattern.MonthlyWorking -> search(pattern.day == -1) { it.dayOfWeek.isoDayNumber <= 5 }
            is RepeatPattern.MonthlyWeekday -> {
                val day = search(pattern.week == -1) { weekdayOf(it) == pattern.weekday }
                if (pattern.week > 1) day.plus(7 * (pattern.week - 1), DateTimeUnit.DAY) else day
            }
        }
    }

    /** The next day of the pattern after [day], its weeks or months counted from [day]'s own (section 27.3). */
    fun nextDay(pattern: RepeatPattern, day: LocalDate): LocalDate = when (pattern) {
        is RepeatPattern.Weekly -> {
            // A schedule's weeks start on Monday, whatever the account's week start.
            val monday = DueDates.startOfWeek(day)
            var next = day.plus(1, DateTimeUnit.DAY)
            while (monday.daysUntil(DueDates.startOfWeek(next)) / 7 % pattern.every != 0 || weekdayOf(next) !in pattern.days) {
                next = next.plus(1, DateTimeUnit.DAY)
            }
            next
        }
        is RepeatPattern.Monthly -> {
            val month = day.month.number - 1
            dayOfMonth(pattern, day.year, month).takeIf { it > day } ?: dayOfMonth(pattern, day.year, month + pattern.every)
        }
    }

    /** The first day of the pattern on or after [from], the interval left out of account. */
    fun firstDay(pattern: RepeatPattern, from: LocalDate): LocalDate =
        nextDay(withEvery(pattern, 1), from.minus(1, DateTimeUnit.DAY))

    /** The first [count] days from [from] on. */
    fun days(pattern: RepeatPattern, from: LocalDate, count: Int): List<LocalDate> =
        generateSequence(firstDay(pattern, from)) { nextDay(pattern, it) }.take(count).toList()

    // --- Dates -----------------------------------------------------------------------------------

    /** [at] on another local day at the same wall-clock time. */
    fun onLocalDay(at: Instant, day: LocalDate, zone: TimeZone): Instant {
        val time = at.toLocalDateTime(zone)
        return LocalDateTime(day, LocalTime(time.hour, time.minute, time.second)).toInstant(zone)
    }

    /** The due date a completion at [now] leads to (section 27.4). */
    fun nextDue(pattern: RepeatPattern, due: Instant, now: Instant, zone: TimeZone): Instant {
        val dateOnly = DueDates.isDateOnly(due, zone)
        fun step(from: Instant): Instant {
            val day = nextDay(pattern, DueDates.localDateOf(from, zone))
            return if (dateOnly) DueDates.dateOnlyDue(day, zone) else onLocalDay(from, day, zone)
        }
        var next = step(due)
        if (pattern is RepeatPattern.Weekly) while (next <= now) next = step(next)
        return next
    }

    /**
     * The fields that put a task's dates on [next]: the due date, and the start, the end and reminders
     * at a moment moved by the same number of days. Reminders are left out when all of them count from
     * one of the dates, because the server moves those.
     */
    fun movedDates(task: Task, due: Instant, next: Instant, zone: TimeZone): JsonObject = buildJsonObject {
        val days = DueDates.localDateOf(due, zone).daysUntil(DueDates.localDateOf(next, zone))
        fun moved(value: String): String? = DateUtils.parseIsoDate(value)?.let {
            onLocalDay(it, DueDates.localDateOf(it, zone).plus(days, DateTimeUnit.DAY), zone).toString()
        }
        put("due_date", next.toString())
        moved(task.startDate)?.let { put("start_date", it) }
        moved(task.endDate)?.let { put("end_date", it) }
        val reminders = task.reminders.map { reminder ->
            if (reminder.relativeTo.isNotBlank()) reminder else moved(reminder.reminder)?.let { reminder.copy(reminder = it) } ?: reminder
        }
        if (reminders != task.reminders) put("reminders", JsonArray(reminders.map(MergePatches::reminder)))
    }

    /**
     * What completing [task] sends instead of `{ "done": true }`, or null when it is completed as always:
     * no pattern that applies, or no due date to count from.
     */
    fun completion(task: Task, pattern: RepeatPattern?, now: Instant, zone: TimeZone): JsonObject? {
        val applying = of(pattern, task) ?: return null
        val due = DateUtils.parseIsoDate(task.dueDate) ?: return null
        return movedDates(task, due, nextDue(applying, due, now, zone), zone)
    }

    // --- Words -----------------------------------------------------------------------------------

    private val DAY_NAMES = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

    /** Monday first, Sunday last. */
    fun mondayFirst(days: Collection<Int>): List<Int> = days.sortedBy { (it + 6) % 7 }

    private fun ordinalWord(n: Int): String = when (n) {
        1 -> "first"
        2 -> "second"
        3 -> "third"
        4 -> "fourth"
        else -> "last"
    }

    /** The pattern in plain English (section 27.5), for the assistant; the screens use the catalog. */
    fun text(pattern: RepeatPattern): String {
        val unit = if (pattern is RepeatPattern.Weekly) "week" else "month"
        val every = if (pattern.every == 1) "every $unit" else "every ${pattern.every} ${unit}s"
        return when (pattern) {
            is RepeatPattern.Weekly -> {
                // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
                if (isWorkingWeek(pattern.days)) return if (pattern.every == 1) "every weekday" else "$every on weekdays"
                val names = mondayFirst(pattern.days).map { if (pattern.days.size > 2) DAY_NAMES[it].take(3) else DAY_NAMES[it] }
                "$every on " + if (names.size == 1) names[0] else "${names.dropLast(1).joinToString(", ")} and ${names.last()}"
            }
            // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
            is RepeatPattern.MonthlyDate -> "$every on the ${if (pattern.date == -1) "last day" else PlanEvents.ordinal(pattern.date)}"
            // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
            is RepeatPattern.MonthlyWeekday -> "$every on the ${ordinalWord(pattern.week)} ${DAY_NAMES[pattern.weekday]}"
            // i18n-ignore: the rule's English, pinned by the fixture; screens show the catalog text (RuleText)
            is RepeatPattern.MonthlyWorking -> "$every on the ${ordinalWord(pattern.day)} working day"
        }
    }
}
