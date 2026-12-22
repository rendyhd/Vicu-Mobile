package com.rendyhd.vicu.util.parser

import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.TimeOfDay
import com.rendyhd.vicu.util.WhenChoices
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Conservative Chinese (Simplified) date and time extraction for the quick-add parser.
 * Mirrors desktop `zh-dates.ts` and is pinned by `test-fixtures/nlp-corpus-v1.json`.
 */

internal data class ZhDatePhrase(
    val start: Int,
    val end: Int,
    val dateTime: LocalDateTime,
    val hasTime: Boolean,
    val namesDate: Boolean,
)

private enum class ZhAtomKind { DATE, TIME, RELATIVE }

private class ZhAtom(
    val kind: ZhAtomKind,
    val start: Int,
    val end: Int,
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val moment: LocalDateTime? = null,
    val movesWhenTimePassed: Boolean = false,
    val fixedTime: LocalTime? = null,
    val needsDate: Boolean = false,
)

private val CJK_RE = Regex("""[\u4E00-\u9FFF]""")

internal fun hasCjk(text: String): Boolean = CJK_RE.containsMatchIn(text)

private val ZH_DIGIT_MAP = mapOf(
    "零" to 0, "〇" to 0, "一" to 1, "二" to 2, "两" to 2, "兩" to 2,
    "三" to 3, "四" to 4, "五" to 5, "六" to 6, "七" to 7, "八" to 8,
    "九" to 9, "十" to 10, "十一" to 11, "十二" to 12,
)

internal val ZH_WEEKDAY_MAP = mapOf(
    '一' to DayOfWeek.MONDAY,
    '二' to DayOfWeek.TUESDAY,
    '三' to DayOfWeek.WEDNESDAY,
    '四' to DayOfWeek.THURSDAY,
    '五' to DayOfWeek.FRIDAY,
    '六' to DayOfWeek.SATURDAY,
    '日' to DayOfWeek.SUNDAY,
    '天' to DayOfWeek.SUNDAY,
)

private const val ZH_PERIOD_PREFIX = """(凌晨|早上|早晨|上午|中午|下午|傍晚|晚上)"""
private const val ZH_HOUR_NUM = """(?:\d{1,2}|十二|十一|十|[一二两三四五六七八九])"""
private const val ZH_CLOCK_BODY = """($ZH_HOUR_NUM)点(?:(半)|(\d{1,2})分?|(一刻)|(三刻))?"""
private const val ZH_OPT_FOLLOWING_TIME =
    """(?:\s*(?:(?:$ZH_PERIOD_PREFIX\s*)?(?:${ZH_HOUR_NUM}点(?:半|\d{1,2}分?|一刻|三刻)?|\d{1,2}:\d{2})|$ZH_PERIOD_PREFIX))?"""

// Past phrases, including any time/period directly attached to them (e.g. "昨天下午3点", "上周五早上9点").
private val ZH_PAST_RE = Regex(
    """(?:(?:昨天晚上|昨晚|昨天|前天|去年|上个?月|上(?:周|个?星期|个?礼拜)[一二三四五六日天末]?)$ZH_OPT_FOLLOWING_TIME|\d+个?(?:分钟|小时|天|周|星期|个月|月|年)[之以]?前)""",
)

// Enclosed spans whose inner dates/times must stay in the title (e.g. "找小王（明天下午3点）").
private val ENCLOSED_SPAN_RE = Regex("""\([^()]*\)|（[^（）]*）|“[^“”]*”|"[^"]*"""")

private val ZH_REL_TIME_RE = Regex("""(\d+|半|一|二|两|三|四|五|六|七|八|九|十)个?(分钟|小时)[之以]?后""")
private val ZH_REL_DATE_RE = Regex("""(\d+|一|二|两|三|四|五|六|七|八|九|十)个?(天|周|星期|个月|年)[之以]?后""")
private val ZH_DAY_RE = Regex("""(大后天|后天|明天|今天)(?:晚上)?""")
private val ZH_TONIGHT_RE = Regex("""今晚""")
private val ZH_NEXT_PERIOD_RE = Regex("""下(?:个?月|月|(?:周|个?星期|个?礼拜)(?![一二三四五六日天末]))""")
private val ZH_YMD_RE = Regex("""(?:(\d{4})年)?(\d{1,2})月(\d{1,2})[日号]""")
private val ZH_WEEKDAY_RE = Regex("""(本|这|这个|下|下个)?(?:周|星期|礼拜)([一二三四五六日天])""")

private val ZH_CLOCK_POINT_RE = Regex("""(?:$ZH_PERIOD_PREFIX\s*)?$ZH_CLOCK_BODY""")
private val ZH_CLOCK_AFTER_PREFIX_RE = Regex("""^\s*$ZH_CLOCK_BODY""")
private val ZH_EVENING_CLOCK_LOOKAHEAD_RE = Regex("""^\s*(?:\d{1,2}|十二|十一|十|[一二两三四五六七八九])(?:点|:\d{2})""")
private val ZH_PERIOD_COLON_RE = Regex("""$ZH_PERIOD_PREFIX\s*(\d{1,2}):(\d{2})""")
private val ZH_COLON_AFTER_DATE_RE = Regex("""(?<!\d)(\d{1,2}):(\d{2})(?!\d)""")
private val ZH_BARE_PERIOD_RE = Regex("""(早上|早晨|上午|中午|下午|傍晚|晚上)""")

private val ZH_TIME_AFTER_RE = Regex("""^[\s,]*(?:$ZH_PERIOD_PREFIX|${ZH_HOUR_NUM}点|\d{1,2}:\d{2})""")
private val ZH_EDGE_GAP_RE = Regex("""^[\s.,!?;:()，。！？；：（）]*$""")
private val ZH_MERGE_GAP_RE = Regex("""^[\s,，]*$""")

internal fun parseZhNumber(raw: String): Int? = raw.toIntOrNull() ?: ZH_DIGIT_MAP[raw]

private fun maskIgnoredSpans(text: String): String {
    val withoutPast = ZH_PAST_RE.replace(text) { " ".repeat(it.value.length) }
    return ENCLOSED_SPAN_RE.replace(withoutPast) { " ".repeat(it.value.length) }
}

private fun parseMinutePart(half: String, mins: String, q1: String, q3: String): Int = when {
    half.isNotEmpty() -> 30
    mins.isNotEmpty() -> mins.toIntOrNull() ?: -1
    q1.isNotEmpty() -> 15
    q3.isNotEmpty() -> 45
    else -> 0
}

private fun parseZhClockTime(period: String, hourRaw: String, minute: Int): LocalTime? {
    val h = parseZhNumber(hourRaw) ?: return null
    if (minute !in 0..59) return null
    val hour = when (period) {
        "下午", "傍晚", "晚上" -> when (h) {
            in 1..11 -> h + 12
            in 0..23 -> h
            else -> return null
        }
        "中午" -> when (h) {
            in 1..5 -> h + 12
            in 11..13 -> h
            else -> return null
        }
        "凌晨" -> when (h) {
            12 -> 0
            in 0..11 -> h
            else -> return null
        }
        "早上", "早晨", "上午" -> if (h in 0..12) h else return null
        else -> if (h in 0..23) h else return null
    }
    return LocalTime(hour, minute)
}

private fun zhPeriodDefaultTime(period: String, timesOfDay: List<TimeOfDay>): LocalTime? {
    fun byName(target: String): LocalTime? = timesOfDay.firstOrNull { it.name.equals(target, ignoreCase = true) }?.time
    return when (period) {
        "早上", "早晨", "上午" -> byName("morning") ?: LocalTime(9, 0)
        "中午" -> byName("noon") ?: LocalTime(12, 0)
        "下午" -> byName("afternoon") ?: LocalTime(15, 0)
        "晚上", "傍晚" -> WhenChoices.eveningTime(timesOfDay) ?: LocalTime(18, 0)
        else -> null
    }
}

private fun zhOverlaps(start: Int, end: Int, consumed: List<IntRange>): Boolean =
    consumed.any { start < it.last + 1 && end > it.first }

private fun collectRelativeAtoms(masked: String, options: DateOptions, today: LocalDate, atoms: MutableList<ZhAtom>) {
    for (m in ZH_REL_TIME_RE.findAll(masked)) {
        val amountRaw = m.groupValues[1]
        val unit = m.groupValues[2]
        val duration = if (amountRaw == "半") {
            if (unit != "小时") continue
            30.minutes
        } else {
            val n = parseZhNumber(amountRaw)?.takeIf { it in 1..100_000 } ?: continue
            if (unit == "小时") n.hours else n.minutes
        }
        val moment = runCatching {
            (options.reference.toInstant(options.zone) + duration).toLocalDateTime(options.zone)
        }.getOrNull() ?: continue
        atoms += ZhAtom(ZhAtomKind.RELATIVE, m.range.first, m.range.last + 1, moment = moment)
    }

    for (m in ZH_REL_DATE_RE.findAll(masked)) {
        val n = parseZhNumber(m.groupValues[1])?.takeIf { it in 1..100_000 } ?: continue
        val date = runCatching {
            when (m.groupValues[2]) {
                "天" -> today.plus(n, DateTimeUnit.DAY)
                "周", "星期" -> today.plus(n, DateTimeUnit.WEEK)
                "个月" -> today.plus(n, DateTimeUnit.MONTH)
                else -> today.plus(n, DateTimeUnit.YEAR)
            }
        }.getOrNull() ?: continue
        atoms += ZhAtom(ZhAtomKind.DATE, m.range.first, m.range.last + 1, date = date)
    }
}

private fun collectCalendarAndDayAtoms(masked: String, today: LocalDate, options: DateOptions, atoms: MutableList<ZhAtom>) {
    for (m in ZH_YMD_RE.findAll(masked)) {
        val year = m.groupValues[1].toIntOrNull()
        val month = m.groupValues[2].toIntOrNull() ?: continue
        val day = m.groupValues[3].toIntOrNull() ?: continue
        if (month !in 1..12 || day !in 1..31) continue
        val date = if (year != null) {
            runCatching { LocalDate(year, month, day) }.getOrNull()
        } else {
            val thisYear = runCatching { LocalDate(today.year, month, day) }.getOrNull()
            if (thisYear != null && thisYear < today) runCatching { LocalDate(today.year + 1, month, day) }.getOrNull()
            else thisYear
        } ?: continue
        atoms += ZhAtom(ZhAtomKind.DATE, m.range.first, m.range.last + 1, date = date)
    }

    for (m in ZH_DAY_RE.findAll(masked)) {
        val start = m.range.first
        val end = m.range.last + 1
        val word = m.groupValues[1]
        val offset = when (word) {
            "今天" -> 0
            "明天" -> 1
            "后天" -> 2
            else -> 3
        }
        val date = today.plus(offset, DateTimeUnit.DAY)
        val hasEvening = m.value.endsWith("晚上")
        if (hasEvening && ZH_EVENING_CLOCK_LOOKAHEAD_RE.containsMatchIn(masked.substring(end))) {
            atoms += ZhAtom(ZhAtomKind.DATE, start, start + word.length, date = date)
            continue
        }
        val fixedTime = if (hasEvening) zhPeriodDefaultTime("晚上", options.timesOfDay) else null
        atoms += ZhAtom(ZhAtomKind.DATE, start, end, date = date, fixedTime = fixedTime)
    }

    for (m in ZH_TONIGHT_RE.findAll(masked)) {
        val start = m.range.first
        val end = m.range.last + 1
        val clockAfter = ZH_CLOCK_AFTER_PREFIX_RE.find(masked.substring(end))
        if (clockAfter != null) {
            val minute = parseMinutePart(clockAfter.groupValues[2], clockAfter.groupValues[3], clockAfter.groupValues[4], clockAfter.groupValues[5])
            val parsed = parseZhClockTime("晚上", clockAfter.groupValues[1], minute)
            if (parsed != null) {
                atoms += ZhAtom(ZhAtomKind.DATE, start, end + clockAfter.value.length, date = today, fixedTime = parsed)
                continue
            }
        }
        val fixedTime = zhPeriodDefaultTime("晚上", options.timesOfDay)
        if (fixedTime != null) atoms += ZhAtom(ZhAtomKind.DATE, start, end, date = today, fixedTime = fixedTime)
    }

    for (m in ZH_NEXT_PERIOD_RE.findAll(masked)) {
        val date = if ('月' in m.value) {
            runCatching { today.plus(1, DateTimeUnit.MONTH) }.getOrNull() ?: continue
        } else {
            DueDates.nextWeekDay(today, options.weekStart)
        }
        atoms += ZhAtom(ZhAtomKind.DATE, m.range.first, m.range.last + 1, date = date)
    }
}

private fun collectWeekdayAtoms(
    masked: String,
    remaining: String,
    today: LocalDate,
    options: DateOptions,
    atoms: MutableList<ZhAtom>,
) {
    for (m in ZH_WEEKDAY_RE.findAll(masked)) {
        val start = m.range.first
        val end = m.range.last + 1
        val prefix = m.groupValues[1]
        val target = ZH_WEEKDAY_MAP[m.groupValues[2][0]] ?: continue

        if (prefix.isEmpty()) {
            if (end < masked.length && masked[end] == '的') continue
            val ofEvery = options.prefer?.let { start <= it.last && end > it.first } == true
            val hasTimeAfter = ZH_TIME_AFTER_RE.containsMatchIn(masked.substring(end))
            val atStart = ZH_EDGE_GAP_RE.matches(remaining.substring(0, start))
            val atEnd = ZH_EDGE_GAP_RE.matches(remaining.substring(end))
            if (!ofEvery && !hasTimeAfter && !atStart && !atEnd) continue
        }

        val isNext = prefix == "下" || prefix == "下个"
        val date = if (isNext) {
            DueDates.inNextWeek(today, target, options.weekStart)
        } else {
            today.plus((target.isoDayNumber - today.dayOfWeek.isoDayNumber + 7) % 7, DateTimeUnit.DAY)
        }
        atoms += ZhAtom(ZhAtomKind.DATE, start, end, date = date, movesWhenTimePassed = !isNext)
    }
}

private fun collectTimeAtoms(masked: String, timesOfDay: List<TimeOfDay>, atoms: MutableList<ZhAtom>) {
    for (m in ZH_CLOCK_POINT_RE.findAll(masked)) {
        val period = m.groupValues[1]
        val hourRaw = m.groupValues[2]
        val minute = parseMinutePart(m.groupValues[3], m.groupValues[4], m.groupValues[5], m.groupValues[6])
        val isArabic = hourRaw.all { it.isDigit() }
        val hasMinutePart = m.groupValues[3].isNotEmpty() || m.groupValues[4].isNotEmpty() ||
            m.groupValues[5].isNotEmpty() || m.groupValues[6].isNotEmpty()
        if (period.isEmpty() && !isArabic && !hasMinutePart) continue
        val time = parseZhClockTime(period, hourRaw, minute) ?: continue
        atoms += ZhAtom(ZhAtomKind.TIME, m.range.first, m.range.last + 1, time = time)
    }

    for (m in ZH_PERIOD_COLON_RE.findAll(masked)) {
        val minute = m.groupValues[3].toIntOrNull() ?: continue
        val time = parseZhClockTime(m.groupValues[1], m.groupValues[2], minute) ?: continue
        atoms += ZhAtom(ZhAtomKind.TIME, m.range.first, m.range.last + 1, time = time)
    }

    for (m in ZH_COLON_AFTER_DATE_RE.findAll(masked)) {
        val hour = m.groupValues[1].toIntOrNull() ?: continue
        val minute = m.groupValues[2].toIntOrNull() ?: continue
        if (hour !in 0..23 || minute !in 0..59) continue
        atoms += ZhAtom(ZhAtomKind.TIME, m.range.first, m.range.last + 1, time = LocalTime(hour, minute), needsDate = true)
    }

    for (m in ZH_BARE_PERIOD_RE.findAll(masked)) {
        val time = zhPeriodDefaultTime(m.groupValues[1], timesOfDay) ?: continue
        atoms += ZhAtom(ZhAtomKind.TIME, m.range.first, m.range.last + 1, time = time, needsDate = true)
    }
}

private fun selectNonOverlapping(atoms: List<ZhAtom>, consumed: List<IntRange>): List<ZhAtom> {
    val sorted = atoms
        .filter { !zhOverlaps(it.start, it.end, consumed) }
        .sortedWith(compareBy<ZhAtom> { it.start }.thenByDescending { it.end })
    val selected = mutableListOf<ZhAtom>()
    var lastEnd = 0
    for (atom in sorted) {
        if (atom.start >= lastEnd) {
            selected += atom
            lastEnd = atom.end
        }
    }
    return selected
}

private fun mergeZhAtoms(
    selected: List<ZhAtom>,
    working: String,
    consumed: List<IntRange>,
    reference: LocalDateTime,
    today: LocalDate,
): List<ZhDatePhrase> {
    val phrases = mutableListOf<ZhDatePhrase>()
    var i = 0
    while (i < selected.size) {
        val first = selected[i]
        val second = selected.getOrNull(i + 1)
        if (
            second != null &&
            first.kind == ZhAtomKind.DATE &&
            first.fixedTime == null &&
            second.kind == ZhAtomKind.TIME &&
            !zhOverlaps(first.end, second.start, consumed) &&
            ZH_MERGE_GAP_RE.matches(working.substring(first.end, second.start))
        ) {
            var date = first.date!!
            val time = second.time!!
            if (first.movesWhenTimePassed && date == today && time < reference.time) {
                date = date.plus(7, DateTimeUnit.DAY)
            }
            phrases += ZhDatePhrase(first.start, second.end, LocalDateTime(date, time), hasTime = true, namesDate = true)
            i += 2
            continue
        }

        when {
            first.kind == ZhAtomKind.RELATIVE -> {
                phrases += ZhDatePhrase(first.start, first.end, first.moment!!, hasTime = true, namesDate = false)
            }
            first.kind == ZhAtomKind.DATE -> {
                if (first.fixedTime != null) {
                    phrases += ZhDatePhrase(first.start, first.end, LocalDateTime(first.date!!, first.fixedTime), hasTime = true, namesDate = true)
                } else {
                    phrases += ZhDatePhrase(first.start, first.end, LocalDateTime(first.date!!, DueDates.DATE_ONLY_TIME), hasTime = false, namesDate = true)
                }
            }
            first.kind == ZhAtomKind.TIME && !first.needsDate -> {
                val time = first.time!!
                val date = if (time >= reference.time) today else today.plus(1, DateTimeUnit.DAY)
                phrases += ZhDatePhrase(first.start, first.end, LocalDateTime(date, time), hasTime = true, namesDate = false)
            }
        }
        i++
    }
    return phrases
}

internal fun extractZhDatePhrases(
    working: String,
    remaining: String,
    consumed: List<IntRange>,
    options: DateOptions,
): List<ZhDatePhrase> {
    if (!hasCjk(working)) return emptyList()

    val reference = options.reference
    val today = reference.date
    val masked = maskIgnoredSpans(working)
    val atoms = mutableListOf<ZhAtom>()

    collectRelativeAtoms(masked, options, today, atoms)
    collectCalendarAndDayAtoms(masked, today, options, atoms)
    collectWeekdayAtoms(masked, remaining, today, options, atoms)
    collectTimeAtoms(masked, options.timesOfDay, atoms)

    return mergeZhAtoms(selectNonOverlapping(atoms, consumed), working, consumed, reference, today)
}
