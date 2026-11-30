package com.rendyhd.vicu.ui

import android.text.InputType
import android.text.TextUtils
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SentenceCapitalizationInputTest {

    @Test
    fun withSentenceCapitalization_addsFlagToCascadeDefaultTextInput() {
        val cascadeInputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_FLAG_AUTO_CORRECT

        val updated = withSentenceCapitalization(cascadeInputType)

        assertEquals(cascadeInputType or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, updated)
    }

    @Test
    fun withSentenceCapitalization_preservesExplicitCapitalizationModes() {
        val chars = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        val words = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        val sentences = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES

        assertEquals(chars, withSentenceCapitalization(chars))
        assertEquals(words, withSentenceCapitalization(words))
        assertEquals(sentences, withSentenceCapitalization(sentences))
    }

    @Test
    fun withSentenceCapitalization_skipsNonProseAndNonTextInputs() {
        val number = InputType.TYPE_CLASS_NUMBER
        val uri = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        val email = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        val password = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD

        assertEquals(number, withSentenceCapitalization(number))
        assertEquals(uri, withSentenceCapitalization(uri))
        assertEquals(email, withSentenceCapitalization(email))
        assertEquals(password, withSentenceCapitalization(password))
    }

    @Test
    fun resolveSentenceCapsMode_capitalizesEmptyBlockAfterZwspSentinel() {
        val mode = resolveSentenceCapsMode(
            reqModes = TextUtils.CAP_MODE_SENTENCES,
            baseCapsMode = 0,
            textBeforeCursor = { ZWSP_SENTINEL.toString() },
            evalCapsMode = ::sentenceCapsEvaluator,
        )

        assertEquals(TextUtils.CAP_MODE_SENTENCES, mode)
    }

    @Test
    fun resolveSentenceCapsMode_capitalizesAfterLeadingSpacesOrQuoteFollowingSentinel() {
        for (prefix in listOf("$ZWSP_SENTINEL  ", "$ZWSP_SENTINEL\"", "$ZWSP_SENTINEL(\"")) {
            val mode = resolveSentenceCapsMode(
                reqModes = TextUtils.CAP_MODE_SENTENCES,
                baseCapsMode = 0,
                textBeforeCursor = { prefix },
                evalCapsMode = ::sentenceCapsEvaluator,
            )
            assertEquals("Expected sentence caps for '$prefix'", TextUtils.CAP_MODE_SENTENCES, mode)
        }
    }

    @Test
    fun resolveSentenceCapsMode_doesNotCapitalizeMidWordOrMidSentence() {
        for (prefix in listOf("${ZWSP_SENTINEL}Hello", "${ZWSP_SENTINEL}Hello ")) {
            val mode = resolveSentenceCapsMode(
                reqModes = TextUtils.CAP_MODE_SENTENCES,
                baseCapsMode = 0,
                textBeforeCursor = { prefix },
                evalCapsMode = ::sentenceCapsEvaluator,
            )
            assertEquals("Expected no caps for '$prefix'", 0, mode)
        }
    }

    @Test
    fun resolveSentenceCapsMode_shortCircuitsWhenBaseAlreadyRequestsSentenceCaps() {
        var queriedBefore = false
        val mode = resolveSentenceCapsMode(
            reqModes = TextUtils.CAP_MODE_SENTENCES,
            baseCapsMode = TextUtils.CAP_MODE_SENTENCES,
            textBeforeCursor = {
                queriedBefore = true
                "${ZWSP_SENTINEL}Hello. "
            },
            evalCapsMode = ::sentenceCapsEvaluator,
        )

        assertEquals(TextUtils.CAP_MODE_SENTENCES, mode)
        assertFalse(queriedBefore)
    }

    @Test
    fun resolveSentenceCapsMode_ignoresTextWithoutLeadingSentinel() {
        val mode = resolveSentenceCapsMode(
            reqModes = TextUtils.CAP_MODE_SENTENCES,
            baseCapsMode = 0,
            textBeforeCursor = { "already mid-paragraph" },
            evalCapsMode = ::sentenceCapsEvaluator,
        )

        assertEquals(0, mode)
    }

    @Test
    fun applySentenceCapitalization_setsInputTypeAndInitialCapsMode() {
        val editorInfo = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        val base = fakeInputConnection(before = ZWSP_SENTINEL.toString(), baseCaps = 0)

        val wrapped = applySentenceCapitalization(editorInfo, base, ::sentenceCapsEvaluator)

        assertTrue((editorInfo.inputType and InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) != 0)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, editorInfo.initialCapsMode)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, wrapped.getCursorCapsMode(TextUtils.CAP_MODE_SENTENCES))
    }

    @Test
    fun applySentenceCapitalization_passesThroughNonTextFields() {
        val editorInfo = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val base = fakeInputConnection(before = "", baseCaps = 0)

        val result = applySentenceCapitalization(editorInfo, base, ::sentenceCapsEvaluator)

        assertSame(base, result)
        assertEquals(InputType.TYPE_CLASS_NUMBER, editorInfo.inputType)
    }

    private fun fakeInputConnection(
        before: CharSequence,
        baseCaps: Int,
    ): InputConnection = Proxy.newProxyInstance(
        InputConnection::class.java.classLoader,
        arrayOf(InputConnection::class.java),
    ) { _, method, _ ->
        when (method.name) {
            "getTextBeforeCursor" -> before
            "getCursorCapsMode" -> baseCaps
            else -> null
        }
    } as InputConnection

    private fun sentenceCapsEvaluator(text: CharSequence, off: Int, reqModes: Int): Int {
        if ((reqModes and TextUtils.CAP_MODE_SENTENCES) == 0) return 0
        var i = off
        while (i > 0) {
            val c = text[i - 1]
            if (c != '"' && c != '\'' && Character.getType(c) != Character.START_PUNCTUATION.toInt()) break
            i--
        }
        var j = i
        while (j > 0 && (text[j - 1] == ' ' || text[j - 1] == '\t')) j--
        if (j == 0 || text[j - 1] == '\n') return TextUtils.CAP_MODE_SENTENCES
        if (i == j) return 0
        while (j > 0) {
            val c = text[j - 1]
            if (c != '"' && c != '\'' && Character.getType(c) != Character.END_PUNCTUATION.toInt()) break
            j--
        }
        if (j > 0 && text[j - 1] in charArrayOf('.', '?', '!')) return TextUtils.CAP_MODE_SENTENCES
        return 0
    }
}
