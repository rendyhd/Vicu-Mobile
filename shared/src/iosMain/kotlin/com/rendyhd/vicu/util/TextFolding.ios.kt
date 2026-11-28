package com.rendyhd.vicu.util

import kotlinx.cinterop.BetaInteropApi
import platform.Foundation.NSOrderedAscending
import platform.Foundation.NSOrderedDescending
import platform.Foundation.NSString
import platform.Foundation.create
import platform.Foundation.decomposedStringWithCompatibilityMapping
import platform.Foundation.localizedCompare

@OptIn(BetaInteropApi::class)
actual fun compatibilityDecomposed(text: String): String =
    NSString.create(string = text).decomposedStringWithCompatibilityMapping

@OptIn(BetaInteropApi::class)
actual fun localeTitleComparator(): Comparator<String> = Comparator { a, b ->
    // Folded first (accents and case gone), then compared in the reader's locale.
    when (NSString.create(string = foldTextForFind(a)).localizedCompare(foldTextForFind(b))) {
        NSOrderedAscending -> -1
        NSOrderedDescending -> 1
        else -> 0
    }
}
