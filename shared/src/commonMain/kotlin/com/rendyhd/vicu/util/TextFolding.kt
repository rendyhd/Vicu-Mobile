package com.rendyhd.vicu.util

/**
 * [text] in Unicode compatibility decomposition (NFKD): "é" becomes "e" and a combining accent,
 * "ﬁ" becomes "fi". Used to fold text for finding (cross-app semantics 19.3).
 */
expect fun compatibilityDecomposed(text: String): String

/**
 * The reader's locale comparison of two titles that ignores case and accents (cross-app semantics
 * 19.1, Sort A to Z). Equal titles compare as 0, so a stable sort keeps their order.
 */
expect fun localeTitleComparator(): Comparator<String>

/** [text] folded for finding: decomposed, combining marks dropped, lower case without a locale. */
fun foldTextForFind(text: String): String {
    val decomposed = compatibilityDecomposed(text)
    val kept = StringBuilder(decomposed.length)
    for (c in decomposed) {
        when (c.category) {
            CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK -> Unit
            else -> kept.append(c)
        }
    }
    return kept.toString().lowercase()
}
