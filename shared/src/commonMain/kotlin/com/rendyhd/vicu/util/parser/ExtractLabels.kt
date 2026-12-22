package com.rendyhd.vicu.util.parser

data class LabelResult(
    val labels: List<String>,
    val tokens: List<ParsedToken>,
)

private val FULLWIDTH_LABEL_PREFIX = mapOf(
    "@" to "＠",
    "*" to "＊",
)

private fun labelPrefixPattern(prefix: String): String {
    val escaped = Regex.escape(prefix)
    val fw = FULLWIDTH_LABEL_PREFIX[prefix]
    return if (fw != null) "(?:$escaped|$fw)" else escaped
}

fun extractLabels(
    input: String,
    prefix: String,
    consumed: MutableList<IntRange>,
): LabelResult {
    val labels = mutableListOf<String>()
    val tokens = mutableListOf<ParsedToken>()

    val pat = labelPrefixPattern(prefix)

    // Quoted labels: @"multi word label" or @'multi word label'
    val quotedRe = Regex("""(?:^|(?<=[\s\u4E00-\u9FFF，。！？；：、（）【】「」]))${pat}(["'])(.+?)\1""")
    for (match in quotedRe.findAll(input)) {
        val label = match.groupValues[2].trim()
        if (label.isNotEmpty()) {
            val start = match.range.first
            val end = match.range.last + 1
            labels.add(label)
            consumed.add(start until end)
            tokens.add(
                ParsedToken(
                    type = TokenType.LABEL,
                    start = start,
                    end = end,
                    value = label,
                    raw = match.value,
                ),
            )
        }
    }

    // Unquoted labels: @word (must start after whitespace, CJK, Chinese punctuation, or start of string)
    val unquotedRe = Regex("""(?:^|(?<=[\s\u4E00-\u9FFF，。！？；：、（）【】「」]))${pat}(\S+)""")
    for (match in unquotedRe.findAll(input)) {
        val token = match.groupValues[1]
        val length = unicodeNameLength(token)
        if (length == 0) continue
        val start = match.range.first
        val end = start + prefix.length + length
        if (consumed.any { start < it.last + 1 && end > it.first }) continue
        val label = token.substring(0, length)
        labels.add(label)
        consumed.add(start until end)
        tokens.add(
            ParsedToken(
                type = TokenType.LABEL,
                start = start,
                end = end,
                value = label,
                raw = input.substring(start, end),
            ),
        )
    }

    return LabelResult(labels, tokens)
}
