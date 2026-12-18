package com.rendyhd.vicu.util

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.AppSentences

sealed class NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>()
    /**
     * [code] is the HTTP status when there was a response; [offline] means there was none (no
     * connection, DNS or TLS failure, timeout), so showing it as an error on every screen would only nag.
     */
    data class Error(
        val message: String,
        val code: Int? = null,
        val offline: Boolean = false,
        /**
         * The same in the catalog, for an error the app words itself ("Can't reach the server");
         * null when [message] is the server's own or not in the catalog. [message] stays English
         * for logs and tests; a screen shows [shown].
         */
        val text: UiText? = null,
    ) : NetworkResult<Nothing>() {
        /**
         * What a person reads: [text] when the app words it, else [message] in the language shown
         * when it is one of the app's own sentences ([AppSentences]), else as it came.
         */
        val shown: UiText get() = text ?: AppSentences.shown(message)
    }
    data object Loading : NetworkResult<Nothing>()
}

/**
 * The failure [e] as a result: its own message as it came, or, when it has none, [english] for the
 * logs and tests, shown as [text] in the language shown.
 */
fun failureOf(e: Throwable, english: String, text: UiText): NetworkResult.Error =
    e.message?.let { NetworkResult.Error(it) } ?: NetworkResult.Error(english, text = text)
