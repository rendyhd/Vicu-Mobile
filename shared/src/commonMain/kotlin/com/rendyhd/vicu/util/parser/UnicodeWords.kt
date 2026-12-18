package com.rendyhd.vicu.util.parser

internal fun isUnicodeWordStart(ch: Char): Boolean = ch.isLetter()

internal fun isUnicodeWordChar(ch: Char): Boolean =
    ch.isLetter() ||
        ch.category == CharCategory.NON_SPACING_MARK ||
        ch.category == CharCategory.COMBINING_SPACING_MARK ||
        ch.category == CharCategory.ENCLOSING_MARK ||
        ch.category == CharCategory.DECIMAL_DIGIT_NUMBER ||
        ch.category == CharCategory.LETTER_NUMBER ||
        ch.category == CharCategory.OTHER_NUMBER ||
        ch == '_'

internal fun unicodeNameLength(token: String): Int {
    if (token.isEmpty() || !isUnicodeWordStart(token[0])) return 0
    var end = 1
    while (end < token.length) {
        val ch = token[end]
        if (!isUnicodeWordChar(ch) && ch != '-') break
        end++
    }
    return end
}
