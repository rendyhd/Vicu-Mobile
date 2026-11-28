package com.rendyhd.vicu.ui

import android.text.InputType
import android.text.TextUtils
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.platform.PlatformTextInputSession

internal const val ZWSP_SENTINEL: Char = '\u200B'
private const val SENTINEL_LOOKBACK = 256

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun SentenceCapitalizationInput(
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    val enabledState = rememberUpdatedState(enabled)
    val interceptor = remember {
        object : PlatformTextInputInterceptor {
            override suspend fun interceptStartInputMethod(
                request: PlatformTextInputMethodRequest,
                nextHandler: PlatformTextInputSession,
            ): Nothing {
                val wrappedRequest = PlatformTextInputMethodRequest { outAttributes ->
                    val baseConnection = request.createInputConnection(outAttributes)
                    if (!enabledState.value) {
                        baseConnection
                    } else {
                        applySentenceCapitalization(outAttributes, baseConnection)
                    }
                }
                nextHandler.startInputMethod(wrappedRequest)
            }
        }
    }
    InterceptPlatformTextInput(interceptor = interceptor, content = content)
}

internal fun applySentenceCapitalization(
    outAttributes: EditorInfo,
    baseConnection: InputConnection,
    evalCapsMode: (CharSequence, Int, Int) -> Int = TextUtils::getCapsMode,
): InputConnection {
    val updatedInputType = withSentenceCapitalization(outAttributes.inputType)
    if ((updatedInputType and InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) == 0) {
        return baseConnection
    }
    outAttributes.inputType = updatedInputType
    val wrapped = SentenceCapitalizationInputConnection(baseConnection, evalCapsMode)
    outAttributes.initialCapsMode = wrapped.getCursorCapsMode(updatedInputType)
    return wrapped
}

internal fun withSentenceCapitalization(inputType: Int): Int {
    if ((inputType and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return inputType
    val existingCaps = inputType and (
        InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or
            InputType.TYPE_TEXT_FLAG_CAP_WORDS or
            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        )
    if (existingCaps != 0) return inputType
    val variation = inputType and InputType.TYPE_MASK_VARIATION
    if (variation != InputType.TYPE_TEXT_VARIATION_NORMAL &&
        variation != InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE &&
        variation != InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE
    ) {
        return inputType
    }
    return inputType or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
}

internal fun resolveSentenceCapsMode(
    reqModes: Int,
    baseCapsMode: Int,
    textBeforeCursor: () -> CharSequence?,
    evalCapsMode: (CharSequence, Int, Int) -> Int = TextUtils::getCapsMode,
): Int {
    if ((reqModes and TextUtils.CAP_MODE_SENTENCES) == 0 ||
        (baseCapsMode and TextUtils.CAP_MODE_SENTENCES) != 0
    ) {
        return baseCapsMode
    }
    val before = textBeforeCursor() ?: return baseCapsMode
    if (!before.startsWith(ZWSP_SENTINEL)) return baseCapsMode
    val visible = before.subSequence(1, before.length)
    val sentinelMode = evalCapsMode(visible, visible.length, reqModes and TextUtils.CAP_MODE_SENTENCES)
    return baseCapsMode or sentinelMode
}

private class SentenceCapitalizationInputConnection(
    private val delegate: InputConnection,
    private val evalCapsMode: (CharSequence, Int, Int) -> Int,
) : InputConnectionWrapper(delegate, false) {
    override fun getCursorCapsMode(reqModes: Int): Int {
        val base = delegate.getCursorCapsMode(reqModes)
        return resolveSentenceCapsMode(
            reqModes = reqModes,
            baseCapsMode = base,
            textBeforeCursor = { delegate.getTextBeforeCursor(SENTINEL_LOOKBACK, 0) },
            evalCapsMode = evalCapsMode,
        )
    }
}
