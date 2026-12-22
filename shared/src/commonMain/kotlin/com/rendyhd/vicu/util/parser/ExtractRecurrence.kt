package com.rendyhd.vicu.util.parser

import com.rendyhd.vicu.util.RepeatPattern
import com.rendyhd.vicu.util.RepeatPatterns
import kotlinx.datetime.isoDayNumber

/**
 * [weekday] is the region of the weekday word of "every monday". The recurrence token covers only
 * "every" while the weekday is still available as the due date: the caller either leaves it to the
 * date extractor (no other date in the input) or claims it for the recurrence (another date is
 * present). [phrase] is set when the phrase names set days; then all of it is consumed.
 */
data class RecurrenceResult(
    val recurrence: ParsedRecurrence?,
    val tokens: List<ParsedToken>,
    val weekday: IntRange? = null,
    val phrase: PatternPhrase? = null,
)

/** A phrase that names set days ("every last working day") and its region; the caller finds the due date. */
data class PatternPhrase(val pattern: RepeatPattern, val range: IntRange)

private val SHORTHAND = mapOf(
    "daily" to ParsedRecurrence(1, RecurrenceUnit.DAY),
    "weekly" to ParsedRecurrence(1, RecurrenceUnit.WEEK),
    "monthly" to ParsedRecurrence(1, RecurrenceUnit.MONTH),
    "yearly" to ParsedRecurrence(1, RecurrenceUnit.YEAR),
    "annually" to ParsedRecurrence(1, RecurrenceUnit.YEAR),
    "biweekly" to ParsedRecurrence(2, RecurrenceUnit.WEEK),
    "fortnightly" to ParsedRecurrence(2, RecurrenceUnit.WEEK),
)

private val UNIT_MAP = mapOf(
    "day" to RecurrenceUnit.DAY,
    "days" to RecurrenceUnit.DAY,
    "week" to RecurrenceUnit.WEEK,
    "weeks" to RecurrenceUnit.WEEK,
    "month" to RecurrenceUnit.MONTH,
    "months" to RecurrenceUnit.MONTH,
    "year" to RecurrenceUnit.YEAR,
    "years" to RecurrenceUnit.YEAR,
)

// --- Set days (section 5.2 and section 27), the desktop's PATTERN_PHRASES ---

private const val EVERY = """(?:^|(?<=\s))every\s+"""
private const val END = """(?=\s|$)"""
private const val OF_MONTH = """\s+of\s+(?:the|each|every)\s+month"""

/** `of the month` may follow; any other `of` ("every first monday of advent") makes it no repeat. */
private const val MAYBE_OF_MONTH = """(?:$OF_MONTH)?(?!\s+of\s)"""
private const val ORDINAL = "first|1st|second|2nd|third|3rd|fourth|4th|last"
private const val WORKING_DAY = """working\s+day|workday|weekday|business\s+day"""
private const val DAY_LIST =
    """(?:$WEEKDAY_NAMES)(?:(?:\s*,\s*(?:and\s+)?|\s+and\s+|\s*&\s*)(?:$WEEKDAY_NAMES))*"""

private val WEEKS = mapOf(
    "first" to 1, "1st" to 1, "second" to 2, "2nd" to 2, "third" to 3, "3rd" to 3, "fourth" to 4, "4th" to 4, "last" to -1,
)
private val WEEKDAY_PREFIXES = listOf("sun", "mon", "tue", "wed", "thu", "fri", "sat")
private val WEEKDAY_RE = Regex(WEEKDAY_NAMES, RegexOption.IGNORE_CASE)
private val WORKING_DAY_RE = Regex(WORKING_DAY, RegexOption.IGNORE_CASE)

private fun weekdayOfWord(word: String): Int = WEEKDAY_PREFIXES.indexOf(word.take(3).lowercase())

private fun weekdaysIn(list: String): List<Int> =
    WEEKDAY_RE.findAll(list)
        .filter { match ->
            val before = list.getOrNull(match.range.first - 1)
            val after = list.getOrNull(match.range.last + 1)
            (before == null || !isUnicodeWordChar(before)) && (after == null || !isUnicodeWordChar(after))
        }
        .map { weekdayOfWord(it.value) }
        .distinct()
        .sorted()
        .toList()

/** "first monday", "last working day", or null ("second working day" is nothing). */
private fun nthDay(ordinal: String, day: String, every: Int): RepeatPattern? {
    val week = WEEKS.getValue(ordinal.lowercase())
    if (!WORKING_DAY_RE.matches(day)) return RepeatPattern.MonthlyWeekday(every, week, weekdayOfWord(day))
    return if (week == 1 || week == -1) RepeatPattern.MonthlyWorking(every, week) else null
}

private fun MatchResult.every(): Int = groupValues[1].ifEmpty { "1" }.toInt()

private class PhraseRule(pattern: String, val read: (MatchResult) -> RepeatPattern?) {
    val regex = Regex(pattern, RegexOption.IGNORE_CASE)
}

private val PATTERN_PHRASES = listOf(
    PhraseRule("""$EVERY(?:(\d{1,2})\s+)?weeks?\s+on\s+(weekdays|$DAY_LIST)$END""") { m ->
        val days = m.groupValues[2]
        RepeatPattern.Weekly(m.every(), if (days.equals("weekdays", ignoreCase = true)) RepeatPatterns.WEEKDAYS.days else weekdaysIn(days))
    },
    PhraseRule(
        """$EVERY(?:(\d{1,2})\s+)?months?\s+on\s+the\s+(?:(last\s+day)|($ORDINAL)\s+($WEEKDAY_NAMES|$WORKING_DAY)|(\d{1,2})(?:st|nd|rd|th)?)$END""",
    ) { m ->
        val (_, lastDay, ordinal, day, date) = m.destructured
        when {
            ordinal.isNotEmpty() -> nthDay(ordinal, day, m.every())
            else -> RepeatPattern.MonthlyDate(m.every(), if (lastDay.isNotEmpty()) -1 else date.toInt())
        }
    },
    PhraseRule("""$EVERY(?:weekday|workday|working\s+day)$END""") { RepeatPatterns.WEEKDAYS },
    PhraseRule("""$EVERY($DAY_LIST)$END""") { m ->
        weekdaysIn(m.groupValues[1]).takeIf { it.size > 1 }?.let { RepeatPattern.Weekly(1, it) }
    },
    PhraseRule("""$EVERY($ORDINAL)\s+($WEEKDAY_NAMES|$WORKING_DAY)$MAYBE_OF_MONTH$END""") { m ->
        nthDay(m.groupValues[1], m.groupValues[2], 1)
    },
    PhraseRule("""$EVERY(?:(last\s+day)|(\d{1,2})(?:st|nd|rd|th))$OF_MONTH$END""") { m ->
        RepeatPattern.MonthlyDate(1, if (m.groupValues[1].isNotEmpty()) -1 else m.groupValues[2].toInt())
    },
)

private val ZH_UNIT_MAP = mapOf(
    "天" to RecurrenceUnit.DAY,
    "周" to RecurrenceUnit.WEEK,
    "星期" to RecurrenceUnit.WEEK,
    "个星期" to RecurrenceUnit.WEEK,
    "礼拜" to RecurrenceUnit.WEEK,
    "个礼拜" to RecurrenceUnit.WEEK,
    "月" to RecurrenceUnit.MONTH,
    "个月" to RecurrenceUnit.MONTH,
    "年" to RecurrenceUnit.YEAR,
)

private val ZH_PATTERN_PHRASES = listOf(
    PhraseRule("""每个?工作日""") { RepeatPatterns.WEEKDAYS },
    PhraseRule("""每(?:周|星期|礼拜)([一二三四五六日天](?:[、,，和与及](?:周|星期|礼拜)?[一二三四五六日天])+)""") { m ->
        val days = m.groupValues[1].mapNotNull { ch ->
            ZH_WEEKDAY_MAP[ch]?.isoDayNumber?.let { if (it == 7) 0 else it }
        }.distinct().sorted()
        days.takeIf { it.size > 1 }?.let { RepeatPattern.Weekly(1, it) }
    },
    PhraseRule("""每(?:(\d{1,2})个|个)?月(?:(最后一天)|(\d{1,2})[日号])""") { m ->
        val every = m.groupValues[1].ifEmpty { "1" }.toInt()
        val date = if (m.groupValues[2].isNotEmpty()) -1 else m.groupValues[3].toInt()
        RepeatPattern.MonthlyDate(every, date)
    },
)

private fun findPatternPhrase(input: String, consumed: List<IntRange>): PatternPhrase? {
    for (rule in PATTERN_PHRASES) {
        for (match in rule.regex.findAll(input)) {
            if (consumed.any { match.range.first <= it.last && match.range.last >= it.first }) continue
            // Read back from its stored form, which refuses "every 0 weeks" and "the 32nd".
            val pattern = rule.read(match)?.let { RepeatPatterns.read(RepeatPatterns.write(it)) } ?: continue
            return PatternPhrase(pattern, match.range)
        }
    }
    if (hasCjk(input)) {
        for (rule in ZH_PATTERN_PHRASES) {
            for (match in rule.regex.findAll(input)) {
                if (consumed.any { match.range.first <= it.last && match.range.last >= it.first }) continue
                val pattern = rule.read(match)?.let { RepeatPatterns.read(RepeatPatterns.write(it)) } ?: continue
                return PatternPhrase(pattern, match.range)
            }
        }
    }
    return null
}

/**
 * Extract recurrence from [input] (docs/cross-app-semantics-v1.md section 5.2). Patterns:
 * - set days: "every weekday", "every mon and thu", "every last working day", "every 2 months on the
 *   15th" (section 27); all of the phrase is consumed and returned as [RecurrenceResult.phrase];
 * - "every N unit", "every unit";
 * - "every <weekday>" (full or short name): weekly; the weekday is returned as [RecurrenceResult.weekday]
 *   so the caller can use it as the due date;
 * - shorthand "daily", "weekly", "monthly", "yearly", "annually", "biweekly", "fortnightly",
 *   only when it is the last word of what is left ("Water plants daily"), so a word that
 *   describes the rest ("weekly standup", "Daily review tomorrow") is left alone.
 */
fun extractRecurrence(
    input: String,
    consumed: MutableList<IntRange>,
): RecurrenceResult {
    val tokens = mutableListOf<ParsedToken>()

    // The set days first: "every month on the 15th" is more than "every month".
    findPatternPhrase(input, consumed)?.let { phrase ->
        val pattern = phrase.pattern
        val recurrence = ParsedRecurrence(
            interval = pattern.every,
            unit = if (pattern is RepeatPattern.Weekly) RecurrenceUnit.WEEK else RecurrenceUnit.MONTH,
            pattern = RepeatPatterns.stored(pattern),
        )
        consumed.add(phrase.range)
        tokens.add(
            ParsedToken(
                type = TokenType.RECURRENCE,
                start = phrase.range.first,
                end = phrase.range.last + 1,
                value = recurrence,
                raw = input.substring(phrase.range),
            ),
        )
        return RecurrenceResult(recurrence, tokens, phrase = phrase)
    }

    // "every N unit" or "every unit"
    val everyRe = Regex(
        """(?:^|(?<=\s))every\s+(\d+\s+)?(days?|weeks?|months?|years?)(?=\s|$)""",
        RegexOption.IGNORE_CASE,
    )
    for (match in everyRe.findAll(input)) {
        val start = match.range.first
        val end = match.range.last + 1
        if (consumed.any { start < it.last + 1 && end > it.first }) continue
        val count = match.groupValues[1].trim()
        val interval = if (count.isEmpty()) 1 else count.toIntOrNull() ?: continue
        if (interval < 1) continue
        val unit = UNIT_MAP[match.groupValues[2].lowercase()] ?: continue
        val recurrence = ParsedRecurrence(interval, unit)
        consumed.add(start until end)
        tokens.add(
            ParsedToken(
                type = TokenType.RECURRENCE,
                start = start,
                end = end,
                value = recurrence,
                raw = match.value,
            ),
        )
        return RecurrenceResult(recurrence, tokens)
    }

    // "every monday", "every mon": weekly. Only the word "every" is consumed here.
    val weekdayRe = Regex(
        """(?:^|(?<=\s))every(\s+)($WEEKDAY_NAMES)(?=\s|$|[.,!?;)](?=\s|$))""",
        RegexOption.IGNORE_CASE,
    )
    for (match in weekdayRe.findAll(input)) {
        val start = match.range.first
        val everyEnd = start + "every".length
        val weekdayStart = everyEnd + match.groupValues[1].length
        val weekdayEnd = weekdayStart + match.groupValues[2].length
        if (consumed.any { start < it.last + 1 && weekdayEnd > it.first }) continue
        val recurrence = ParsedRecurrence(1, RecurrenceUnit.WEEK)
        consumed.add(start until everyEnd)
        tokens.add(
            ParsedToken(
                type = TokenType.RECURRENCE,
                start = start,
                end = everyEnd,
                value = recurrence,
                raw = input.substring(start, everyEnd),
            ),
        )
        return RecurrenceResult(recurrence, tokens, weekday = weekdayStart until weekdayEnd)
    }

    // Shorthand: "daily", "weekly", etc. Only the last word of what is left counts.
    val shorthandRe = Regex(
        """(?:^|(?<=\s))(daily|weekly|monthly|yearly|annually|biweekly|fortnightly)(?=\s|!|$)""",
        RegexOption.IGNORE_CASE,
    )
    for (match in shorthandRe.findAll(input)) {
        val start = match.range.first
        val end = match.range.last + 1
        if (consumed.any { start < it.last + 1 && end > it.first }) continue
        if (!isLastWord(input, end, consumed)) continue
        val recurrence = SHORTHAND[match.groupValues[1].lowercase()]?.copy() ?: continue
        consumed.add(start until end)
        tokens.add(
            ParsedToken(
                type = TokenType.RECURRENCE,
                start = start,
                end = end,
                value = recurrence,
                raw = match.value,
            ),
        )
        return RecurrenceResult(recurrence, tokens)
    }

    // Chinese recurrence: 每周X (single weekday anchor), 每N天/周/个月/年, 每天/每周/每两周/每月/每年.
    // Intentionally excludes 每日 to avoid false positives in compound nouns like 每日坚果.
    if (hasCjk(input)) {
        val zhWeekdayRe = Regex("""每((?:周|星期|礼拜)[一二三四五六日天])""")
        for (match in zhWeekdayRe.findAll(input)) {
            val start = match.range.first
            val everyEnd = start + 1
            val weekdayStart = everyEnd
            val weekdayEnd = match.range.last + 1
            if (consumed.any { start < it.last + 1 && weekdayEnd > it.first }) continue
            val recurrence = ParsedRecurrence(1, RecurrenceUnit.WEEK)
            consumed.add(start until everyEnd)
            tokens.add(
                ParsedToken(
                    type = TokenType.RECURRENCE,
                    start = start,
                    end = everyEnd,
                    value = recurrence,
                    raw = input.substring(start, everyEnd),
                ),
            )
            return RecurrenceResult(recurrence, tokens, weekday = weekdayStart until weekdayEnd)
        }

        val zhEveryRe = Regex(
            """每(?:隔一(天|周|星期|礼拜|个月|月|年)|(\d+|一|二|两|三|四|五|六|七|八|九|十)(天|周|个?星期|个?礼拜|个月|年)|(天|周|星期|礼拜|个月|月|年))""",
        )
        for (match in zhEveryRe.findAll(input)) {
            val start = match.range.first
            val end = match.range.last + 1
            if (consumed.any { start < it.last + 1 && end > it.first }) continue
            val interval: Int
            val unitRaw: String
            when {
                match.groupValues[1].isNotEmpty() -> {
                    interval = 2
                    unitRaw = match.groupValues[1]
                }
                match.groupValues[2].isNotEmpty() -> {
                    interval = parseZhNumber(match.groupValues[2]) ?: continue
                    unitRaw = match.groupValues[3]
                }
                else -> {
                    interval = 1
                    unitRaw = match.groupValues[4]
                }
            }
            if (interval < 1) continue
            val unit = ZH_UNIT_MAP[unitRaw] ?: continue
            val recurrence = ParsedRecurrence(interval, unit)
            consumed.add(start until end)
            tokens.add(
                ParsedToken(
                    type = TokenType.RECURRENCE,
                    start = start,
                    end = end,
                    value = recurrence,
                    raw = match.value,
                ),
            )
            return RecurrenceResult(recurrence, tokens)
        }
    }

    return RecurrenceResult(null, tokens)
}

/**
 * True when nothing but consumed text, whitespace and a lone `!` (the today shortcut) follows
 * [end]: the word before it is the last word of the input as it is left after labels, projects and
 * priority were taken out.
 */
private fun isLastWord(input: String, end: Int, consumed: List<IntRange>): Boolean {
    val rest = StringBuilder()
    for (i in end until input.length) {
        if (consumed.none { i in it }) rest.append(input[i])
    }
    return Regex("""^\s*!?\s*$""").matches(rest)
}
