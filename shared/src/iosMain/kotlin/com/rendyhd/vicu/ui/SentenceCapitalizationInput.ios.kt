package com.rendyhd.vicu.ui

import androidx.compose.runtime.Composable

@Composable
actual fun SentenceCapitalizationInput(
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    content()
}
