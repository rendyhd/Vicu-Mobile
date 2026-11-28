package com.rendyhd.vicu.util

import com.rendyhd.vicu.i18n.UiText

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
        /** What a person reads: [text] when the app words it, else [message] as it came. */
        val shown: UiText get() = text ?: UiText.Raw(message)
    }
    data object Loading : NetworkResult<Nothing>()
}
