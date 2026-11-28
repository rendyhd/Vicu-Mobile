package com.rendyhd.vicu.ui

import androidx.compose.runtime.Composable

/**
 * Turns on sentence capitalization for text fields inside [content] that leave capitalization
 * unspecified (Cascade's editor passes Android's default keyboard options and prefixes each block
 * with a zero-width space sentinel).
 */
@Composable
expect fun SentenceCapitalizationInput(
    enabled: Boolean = true,
    content: @Composable () -> Unit,
)
