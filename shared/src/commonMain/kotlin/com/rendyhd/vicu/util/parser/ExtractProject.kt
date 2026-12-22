package com.rendyhd.vicu.util.parser

data class ProjectResult(
    val project: String?,
    val tokens: List<ParsedToken>,
)

private val FULLWIDTH_PROJECT_PREFIX = mapOf(
    "#" to "＃",
    "+" to "＋",
)

private fun projectPrefixPattern(prefix: String): String {
    val escaped = Regex.escape(prefix)
    val fw = FULLWIDTH_PROJECT_PREFIX[prefix]
    return if (fw != null) "(?:$escaped|$fw)" else escaped
}

fun extractProject(
    input: String,
    prefix: String,
    consumed: MutableList<IntRange>,
): ProjectResult {
    val tokens = mutableListOf<ParsedToken>()
    val pat = projectPrefixPattern(prefix)

    // Quoted project: #"multi word"
    val quotedRe = Regex("""(?:^|(?<=[\s\u4E00-\u9FFF，。！？；：、（）【】「」]))${pat}(["'])(.+?)\1""")
    val quotedMatch = quotedRe.find(input)
    if (quotedMatch != null) {
        val start = quotedMatch.range.first
        val end = quotedMatch.range.last + 1
        if (!consumed.any { start < it.last + 1 && end > it.first }) {
            val project = quotedMatch.groupValues[2].trim()
            if (project.isNotEmpty()) {
                consumed.add(start until end)
                tokens.add(
                    ParsedToken(
                        type = TokenType.PROJECT,
                        start = start,
                        end = end,
                        value = project,
                        raw = quotedMatch.value,
                    ),
                )
                return ProjectResult(project, tokens)
            }
        }
    }

    // Unquoted project: #word (prefix + letter, not digit)
    val unquotedRe = Regex("""(?:^|(?<=[\s\u4E00-\u9FFF，。！？；：、（）【】「」]))${pat}(\S+)""")
    for (match in unquotedRe.findAll(input)) {
        val token = match.groupValues[1]
        val length = unicodeNameLength(token)
        if (length == 0) continue
        val start = match.range.first
        val end = start + prefix.length + length
        if (consumed.any { start < it.last + 1 && end > it.first }) continue
        val project = token.substring(0, length)
        consumed.add(start until end)
        tokens.add(
            ParsedToken(
                type = TokenType.PROJECT,
                start = start,
                end = end,
                value = project,
                raw = input.substring(start, end),
            ),
        )
        return ProjectResult(project, tokens)
    }

    return ProjectResult(null, tokens)
}
