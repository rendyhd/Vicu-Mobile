package com.rendyhd.vicu.auth

import com.rendyhd.vicu.data.remote.api.OidcProviderDto
import kotlinx.serialization.Serializable

/**
 * Where the OIDC sign-in runs. [WebView] is the app's own web view with Vikunja's frontend callback
 * as redirect, caught before it loads: no setup at the provider. It cannot use passkeys (Android's
 * WebView has no WebAuthn unless the provider's domain is linked to the app; WKWebView only serves
 * domains in the app's associated domains), so a provider that signs in with a passkey, such as
 * Pocket ID, fails there ("An unknown error occurred"). [Browser] signs in in the system browser
 * (a Custom Tab, ASWebAuthenticationSession) where the user's passkeys work; it comes back on
 * [OidcBrowserSignIn.REDIRECT_URI], which has to be added once to the client at the provider.
 */
@Serializable
enum class OidcSignInMode { WebView, Browser }

/**
 * Pending OIDC sign-in state persisted across process death while the user is away in Chrome
 * Custom Tabs / a passkey manager. Expires after [OidcUrl.PENDING_OIDC_TTL_MS].
 */
@Serializable
data class PendingOidcState(
    val state: String,
    val redirectUri: String,
    val provider: OidcProviderDto,
    val serverUrl: String,
    val mode: OidcSignInMode,
    val createdAtMs: Long,
)

/** Outcome of inspecting a redirect URL against an expected OIDC callback URI. */
sealed class OidcRedirectOutcome {
    data object Ignore : OidcRedirectOutcome()
    data class Code(val code: String, val state: String?) : OidcRedirectOutcome()
    data class Error(val error: String, val description: String?) : OidcRedirectOutcome() {
        val message: String get() = description?.takeIf(String::isNotBlank) ?: error
    }
}

/**
 * Pure OIDC authorization URL builder and redirect matcher (shared by Android, iOS, and JVM tests,
 * mirroring the desktop app's `oidc-url.ts` and `loopback-callback.ts`).
 */
object OidcUrl {
    const val DEFAULT_SCOPE = "openid email profile"
    const val PENDING_OIDC_TTL_MS = 10L * 60L * 1000L

    private val MANAGED_PARAMS = setOf("client_id", "redirect_uri", "response_type", "state", "scope")

    fun effectiveScope(provider: OidcProviderDto): String =
        provider.scope.trim().ifEmpty { DEFAULT_SCOPE }

    /**
     * Builds the authorization request URL. Only `http://` and `https://` provider URLs with a
     * host are accepted; existing query parameters on `provider.authUrl` (e.g. tenant or prompt)
     * are preserved without being allowed to override the parameters Vicu sets.
     */
    fun buildAuthorizationUrl(
        provider: OidcProviderDto,
        redirectUri: String,
        state: String,
    ): String {
        val raw = provider.authUrl.trim()
        val parsed = parseUriParts(raw)
        if (parsed == null || (parsed.scheme != "https" && parsed.scheme != "http") || !parsed.hasAuthority || parsed.authority.isEmpty()) {
            throw IllegalArgumentException("Invalid authorization URL")
        }
        if (raw.any { it.isWhitespace() || it.code < 0x20 }) {
            throw IllegalArgumentException("Invalid authorization URL")
        }

        val withoutFragment = raw.substringBefore('#')
        val base = withoutFragment.substringBefore('?')
        val existingQuery = withoutFragment.substringAfter('?', "")

        val params = mutableListOf<Pair<String, String>>()
        if (existingQuery.isNotEmpty()) {
            for (pair in existingQuery.split('&')) {
                if (pair.isEmpty()) continue
                val eq = pair.indexOf('=')
                val rawKey = if (eq >= 0) pair.substring(0, eq) else pair
                val rawVal = if (eq >= 0) pair.substring(eq + 1) else ""
                val key = decodeQueryComponent(rawKey)
                if (key !in MANAGED_PARAMS) {
                    params += key to decodeQueryComponent(rawVal)
                }
            }
        }
        params += "client_id" to provider.clientId
        params += "redirect_uri" to redirectUri
        params += "response_type" to "code"
        params += "state" to state
        params += "scope" to effectiveScope(provider)

        val query = params.joinToString("&") { (k, v) -> "${encodeUrl(k)}=${encodeUrl(v)}" }
        return "$base?$query"
    }

    /**
     * True when [candidateUrl] targets the exact same scheme, normalized authority, and normalized
     * path as [expectedRedirectUri] (ignoring query, fragment, and trailing slashes, and refusing
     * longer paths or host suffixes that merely share a string prefix).
     */
    fun matchesRedirectUri(candidateUrl: String, expectedRedirectUri: String): Boolean {
        val candidate = parseUriParts(candidateUrl) ?: return false
        val expected = parseUriParts(expectedRedirectUri) ?: return false
        return candidate.scheme == expected.scheme &&
            candidate.hasAuthority == expected.hasAuthority &&
            candidate.authority == expected.authority &&
            candidate.path == expected.path
    }

    /**
     * Decides what a navigation or deep-link callback URL means for an active OIDC sign-in.
     * When [requireStateMatch] is true (the exported Android browser callback), any redirect whose
     * `state` does not match [expectedState] — including an `error=` redirect without state — is
     * ignored so another app or stale tab cannot cancel an in-progress login.
     */
    fun interpretRedirect(
        candidateUrl: String,
        expectedRedirectUri: String,
        expectedState: String? = null,
        requireStateMatch: Boolean = false,
    ): OidcRedirectOutcome {
        if (!matchesRedirectUri(candidateUrl, expectedRedirectUri)) return OidcRedirectOutcome.Ignore
        val query = parseQueryParams(candidateUrl)
        val state = query["state"]
        val error = query["error"]
        if (error != null) {
            if (requireStateMatch && expectedState != null && state != expectedState) {
                return OidcRedirectOutcome.Ignore
            }
            return OidcRedirectOutcome.Error(error, query["error_description"])
        }
        val code = query["code"]
        if (code != null) {
            if (requireStateMatch && expectedState != null && state != expectedState) {
                return OidcRedirectOutcome.Ignore
            }
            return OidcRedirectOutcome.Code(code, state)
        }
        return OidcRedirectOutcome.Ignore
    }

    private data class UriParts(
        val scheme: String,
        val hasAuthority: Boolean,
        val authority: String,
        val path: String,
    )

    private fun parseUriParts(raw: String): UriParts? {
        val withoutFragment = raw.substringBefore('#')
        val withoutQuery = withoutFragment.substringBefore('?')
        val colon = withoutQuery.indexOf(':')
        if (colon <= 0) return null
        val scheme = withoutQuery.substring(0, colon).lowercase()
        if (!scheme.first().isLetter() || !scheme.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' }) {
            return null
        }
        val rest = withoutQuery.substring(colon + 1)
        return if (rest.startsWith("//")) {
            val afterSlashes = rest.substring(2)
            val slash = afterSlashes.indexOf('/')
            val rawAuthority = if (slash >= 0) afterSlashes.substring(0, slash) else afterSlashes
            val rawPath = if (slash >= 0) afterSlashes.substring(slash) else ""
            UriParts(
                scheme = scheme,
                hasAuthority = true,
                authority = normalizeAuthority(scheme, rawAuthority),
                path = rawPath.trimEnd('/'),
            )
        } else {
            UriParts(
                scheme = scheme,
                hasAuthority = false,
                authority = "",
                path = rest.trimEnd('/'),
            )
        }
    }

    private fun normalizeAuthority(scheme: String, rawAuthority: String): String {
        val lower = rawAuthority.lowercase()
        return when {
            scheme == "http" && lower.endsWith(":80") -> lower.removeSuffix(":80")
            scheme == "https" && lower.endsWith(":443") -> lower.removeSuffix(":443")
            else -> lower
        }
    }

    private fun parseQueryParams(raw: String): Map<String, String> {
        val withoutFragment = raw.substringBefore('#')
        val query = withoutFragment.substringAfter('?', "")
        if (query.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val key = decodeQueryComponent(if (eq >= 0) pair.substring(0, eq) else pair)
            val value = decodeQueryComponent(if (eq >= 0) pair.substring(eq + 1) else "")
            if (key !in result) result[key] = value
        }
        return result
    }

    private fun decodeQueryComponent(encoded: String): String {
        val bytes = ByteArray(encoded.length * 4)
        var out = 0
        var i = 0
        while (i < encoded.length) {
            val c = encoded[i]
            when {
                c == '+' -> {
                    bytes[out++] = ' '.code.toByte()
                    i++
                }
                c == '%' && i + 2 < encoded.length -> {
                    val hi = hexValue(encoded[i + 1])
                    val lo = hexValue(encoded[i + 2])
                    if (hi >= 0 && lo >= 0) {
                        bytes[out++] = ((hi shl 4) or lo).toByte()
                        i += 3
                    } else {
                        bytes[out++] = '%'.code.toByte()
                        i++
                    }
                }
                else -> {
                    val utf8 = c.toString().encodeToByteArray()
                    utf8.copyInto(bytes, out)
                    out += utf8.size
                    i++
                }
            }
        }
        return bytes.decodeToString(0, out)
    }

    private fun hexValue(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> -1
    }
}

object OidcBrowserSignIn {
    /** RFC 8252 private-use scheme redirect, the same on Android and iOS and in every build. */
    const val SCHEME = "com.rendyhd.vicu"
    const val REDIRECT_URI = "$SCHEME:/oidc-callback"

    /** The sign-in web view's result in place of a provider error when the page asked for a passkey. */
    const val PASSKEY_UNAVAILABLE = "vicu:passkey-unavailable"

    /**
     * Runs in every page of the sign-in web view. A modal passkey request is refused at once and
     * [signal] (a JavaScript statement) tells the app, which closes the web view and offers the
     * browser. Conditional requests (passkey autofill) pass. Where the web view has no WebAuthn at
     * all (Android), the API is supplied, so the page's request reaches the guard instead of
     * failing on its own support check with an unknown error. The message says "timed out" because
     * older Pocket ID versions only recognise that wording. The methods are replaced on the
     * container's prototype, not on `navigator.credentials` itself: WKWebView hands out a new
     * wrapper for the container after garbage collection, which would not have them. Same rule as
     * the desktop app's passkey-guard.ts.
     */
    fun passkeyGuardScript(signal: String): String = """
        (() => {
          const marker = Symbol.for('vicu.passkeyGuard')
          if (window[marker]) return
          window[marker] = true
          const refuse = () => {
            $signal
            return Promise.reject(new DOMException('The operation either timed out or was not allowed: passkeys cannot be used in this window.', 'NotAllowedError'))
          }
          if (typeof window.PublicKeyCredential !== 'function') {
            const PublicKeyCredential = function PublicKeyCredential() { throw new TypeError('Illegal constructor') }
            PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable = () => Promise.resolve(false)
            PublicKeyCredential.isConditionalMediationAvailable = () => Promise.resolve(false)
            window.PublicKeyCredential = PublicKeyCredential
          }
          let credentials = navigator.credentials
          if (!credentials) {
            credentials = {}
            Object.defineProperty(navigator, 'credentials', { value: credentials, configurable: true })
          }
          const proto = Object.getPrototypeOf(credentials)
          const target = proto && proto !== Object.prototype ? proto : credentials
          const get = target.get || (() => Promise.resolve(null))
          const create = target.create || (() => Promise.resolve(null))
          target.get = function (options) { return options && options.publicKey && options.mediation !== 'conditional' ? refuse() : get.call(this, options) }
          target.create = function (options) { return options && options.publicKey ? refuse() : create.call(this, options) }
        })()
    """.trimIndent()
}
