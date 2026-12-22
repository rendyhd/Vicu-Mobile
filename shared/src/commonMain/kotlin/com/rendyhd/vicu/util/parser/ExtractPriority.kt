package com.rendyhd.vicu.util.parser

data class PriorityResult(
    val priority: Int?,
    val tokens: List<ParsedToken>,
)

private val WORD_PRIORITIES = mapOf(
    "urgent" to 4,
    "critical" to 4,
    "high" to 3,
    "medium" to 2,
    "med" to 2,
    "low" to 1,
    "紧急" to 4,
    "高" to 3,
    "中" to 2,
    "低" to 1,
)

// Todoist inverts: p1 = highest urgency → Vikunja 4
private val TODOIST_MAP = mapOf(1 to 4, 2 to 3, 3 to 2, 4 to 1)

fun extractPriority(
    input: String,
    mode: SyntaxMode,
    consumed: MutableList<IntRange>,
): PriorityResult {
    val tokens = mutableListOf<ParsedToken>()

    // Word-based priority: !urgent/!high/!med/!low and Chinese !紧急/!高/!中/!低 (both modes, half or full-width !)
    val wordRe = Regex(
        """(?:^|(?<=[\s\u4E00-\u9FFF，。！？；：、（）【】「」]))[!！](?:(urgent|critical|high|medium|med|low)(?=\s|$)|(紧急|高|中|低)(?=[\s.,!?;:()，。！？；：、（）#@＃＠*+＊＋]|$))""",
        RegexOption.IGNORE_CASE,
    )
    for (match in wordRe.findAll(input)) {
        val start = match.range.first
        val end = match.range.last + 1
        if (consumed.any { start < it.last + 1 && end > it.first }) continue
        val word = match.groupValues[1].ifEmpty { match.groupValues[2] }.lowercase()
        val priority = WORD_PRIORITIES[word] ?: continue
        consumed.add(start until end)
        tokens.add(
            ParsedToken(
                type = TokenType.PRIORITY,
                start = start,
                end = end,
                value = priority,
                raw = match.value,
            ),
        )
        return PriorityResult(priority, tokens)
    }

    if (mode == SyntaxMode.TODOIST) {
        // Todoist: p1-p4 with word boundary, in any case (a keyboard capitalizes the first word)
        val re = Regex("""(?:^|(?<=\s))p([1-4])(?=\s|$)""", RegexOption.IGNORE_CASE)
        for (match in re.findAll(input)) {
            val start = match.range.first
            val end = match.range.last + 1
            if (consumed.any { start < it.last + 1 && end > it.first }) continue
            val num = match.groupValues[1].toInt()
            val priority = TODOIST_MAP[num] ?: continue
            consumed.add(start until end)
            tokens.add(
                ParsedToken(
                    type = TokenType.PRIORITY,
                    start = start,
                    end = end,
                    value = priority,
                    raw = match.value,
                ),
            )
            return PriorityResult(priority, tokens)
        }
    } else {
        // Vikunja: !1-!4 (half or full-width !) with boundary
        val re = Regex("""(?:^|(?<=[\s\u4E00-\u9FFF，。！？；：、（）【】「」]))[!！]([1-4])(?=[\s.,!?;:()，。！？；：、（）#@＃＠*+＊＋]|$)""")
        for (match in re.findAll(input)) {
            val start = match.range.first
            val end = match.range.last + 1
            if (consumed.any { start < it.last + 1 && end > it.first }) continue
            val priority = match.groupValues[1].toInt()
            consumed.add(start until end)
            tokens.add(
                ParsedToken(
                    type = TokenType.PRIORITY,
                    start = start,
                    end = end,
                    value = priority,
                    raw = match.value,
                ),
            )
            return PriorityResult(priority, tokens)
        }
    }

    return PriorityResult(null, tokens)
}
