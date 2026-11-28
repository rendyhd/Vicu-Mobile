package com.rendyhd.vicu.util

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

actual fun compatibilityDecomposed(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKD)

actual fun localeTitleComparator(): Comparator<String> {
    // PRIMARY: base letters only, so case and accents are ignored. A Collator is not thread safe.
    val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
    return Comparator { a, b -> synchronized(collator) { collator.compare(a, b) } }
}
