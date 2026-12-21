package com.rendyhd.vicu.auth

import com.rendyhd.vicu.data.remote.api.OidcCallbackDto
import com.rendyhd.vicu.data.remote.api.OidcProviderDto
import com.rendyhd.vicu.data.remote.api.VikunjaApiService
import com.rendyhd.vicu.data.remote.api.VikunjaProblemDto
import com.rendyhd.vicu.util.SystemTimeSource
import com.rendyhd.vicu.util.TimeSource
import kotlin.concurrent.Volatile

sealed class OidcResult {
    data class Success(val token: String, val refreshToken: String? = null) : OidcResult()
    data class NeedsTOTP(val message: String? = null) : OidcResult()
    data class Error(val message: String) : OidcResult()

    /** The page asked for a passkey, which the sign-in web view cannot use: sign in in the browser. */
    data object PasskeyUnavailable : OidcResult()
}

class OidcHandler(
    private val apiServiceProvider: () -> VikunjaApiService,
    private val tokenStorage: TokenStorage? = null,
    private val time: TimeSource = SystemTimeSource,
) {
    /** Keeps trailing-lambda callers `OidcHandler { api }` unambiguous alongside defaulted args. */
    constructor(apiServiceProvider: () -> VikunjaApiService) : this(
        apiServiceProvider = apiServiceProvider,
        tokenStorage = null,
        time = SystemTimeSource,
    )
    @Volatile
    private var pending: PendingOidcState? = null

    data class AuthParams(
        val authUrl: String,
        val redirectUri: String,
        val state: String,
        val mode: OidcSignInMode = OidcSignInMode.WebView,
    )

    fun prepareAuthParams(
        provider: OidcProviderDto,
        vikunjaUrl: String,
        mode: OidcSignInMode = OidcSignInMode.WebView,
    ): AuthParams {
        val redirectUri = when (mode) {
            OidcSignInMode.WebView -> vikunjaCallback(vikunjaUrl, provider)
            OidcSignInMode.Browser -> OidcBrowserSignIn.REDIRECT_URI
        }
        val state = generateStateValue()
        val authUrl = OidcUrl.buildAuthorizationUrl(provider, redirectUri, state)
        pending = PendingOidcState(
            state = state,
            redirectUri = redirectUri,
            provider = provider,
            serverUrl = vikunjaUrl,
            mode = mode,
            createdAtMs = time.now().toEpochMilliseconds(),
        )
        return AuthParams(authUrl, redirectUri, state, mode)
    }

    /** Persists the current in-flight OIDC attempt so Android process death does not drop `state`. */
    suspend fun persistPending() {
        tokenStorage?.storePendingOidc(pending)
    }

    /** Returns the active in-flight OIDC attempt (from memory, or restored from storage if fresh). */
    suspend fun peekPending(): PendingOidcState? {
        val now = time.now().toEpochMilliseconds()
        val current = pending
        if (current != null && now - current.createdAtMs <= OidcUrl.PENDING_OIDC_TTL_MS) {
            return current
        }
        val stored = tokenStorage?.getPendingOidc() ?: return null
        if (now - stored.createdAtMs > OidcUrl.PENDING_OIDC_TTL_MS) {
            tokenStorage.storePendingOidc(null)
            return null
        }
        pending = stored
        return stored
    }

    private suspend fun clearPending() {
        pending = null
        tokenStorage?.storePendingOidc(null)
    }

    private fun vikunjaCallback(vikunjaUrl: String, provider: OidcProviderDto): String =
        "${vikunjaUrl.trimEnd('/')}/auth/openid/${provider.key}"

    suspend fun handleCallbackResult(
        code: String?,
        returnedState: String?,
        error: String?,
        provider: OidcProviderDto,
        vikunjaUrl: String,
        totpPasscode: String? = null,
    ): OidcResult {
        return try {
            if (error == OidcBrowserSignIn.PASSKEY_UNAVAILABLE) {
                clearPending()
                return OidcResult.PasskeyUnavailable
            }
            if (error != null) {
                clearPending()
                // i18n-ignore: kept English for logs and classifiers; shown through AppSentences in the language shown
                return OidcResult.Error("OIDC error: $error")
            }

            if (code.isNullOrBlank()) {
                clearPending()
                // i18n-ignore: kept English for logs and classifiers; shown through AppSentences in the language shown
                return OidcResult.Error("No authorization code received")
            }

            val activePending = peekPending()
            clearPending()

            val expectedState = activePending?.state
            if (expectedState == null || returnedState != expectedState) {
                // i18n-ignore: kept English for logs and classifiers; shown through AppSentences in the language shown
                return OidcResult.Error("OIDC state mismatch — possible CSRF attack")
            }

            val redirectUri = activePending.redirectUri
            val callbackDto = OidcCallbackDto(
                code = code,
                redirectUrl = redirectUri,
                scope = OidcUrl.effectiveScope(provider),
                totpPasscode = totpPasscode.orEmpty(),
            )

            val response = apiServiceProvider().exchangeOidcToken(provider.key, callbackDto)
            if (response.notApiResponse) {
                return OidcResult.Error(com.rendyhd.vicu.data.remote.NotApiResponse.message(response.code()))
            }
            if (!response.isSuccessful) {
                oidcTotpChallenge(response.problem)?.let { return it }
                return OidcResult.Error(
                    response.problem?.detail
                        // i18n-ignore: kept English for logs and classifiers; shown through AppSentences in the language shown
                        ?: "OIDC token exchange failed: HTTP ${response.code()}",
                )
            }
            val tokenResponse = response.body()
            if (tokenResponse == null || tokenResponse.token.isBlank()) {
                // i18n-ignore: kept English for logs and classifiers; shown through AppSentences in the language shown
                OidcResult.Error("Empty token received from server")
            } else {
                val refreshToken = RefreshCookieExtractor.extractRefreshToken(response)
                OidcResult.Success(tokenResponse.token, refreshToken)
            }
        } catch (e: Exception) {
            clearPending()
            // i18n-ignore: kept English for logs and classifiers; shown through AppSentences in the language shown
            OidcResult.Error("OIDC callback failed: ${e.message}")
        }
    }
}

internal fun oidcTotpChallenge(problem: VikunjaProblemDto?): OidcResult.NeedsTOTP? {
    if (!isTotpProblemCode(problem?.code)) return null
    return OidcResult.NeedsTOTP(problem?.detail?.takeIf(String::isNotBlank))
}

private const val HEX = "0123456789ABCDEF"
private const val UNRESERVED_MARKS = "_-!.~'()*"

/**
 * Percent-encodes [value] like Android's `Uri.encode`: letters, digits and `_-!.~'()*` stay as
 * they are. Common code, so both platforms build the same authorization URL and host tests can
 * run it (`Uri` is a stub there).
 */
fun encodeUrl(value: String): String = buildString {
    for (byte in value.encodeToByteArray()) {
        val b = byte.toInt() and 0xFF
        val c = b.toChar()
        if (b < 0x80 && (c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c in UNRESERVED_MARKS)) {
            append(c)
        } else {
            append('%').append(HEX[b shr 4]).append(HEX[b and 0x0F])
        }
    }
}

expect fun generateStateValue(): String
