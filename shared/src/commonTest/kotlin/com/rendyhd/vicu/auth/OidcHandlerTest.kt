package com.rendyhd.vicu.auth

import com.rendyhd.vicu.data.remote.api.OidcProviderDto
import com.rendyhd.vicu.util.TimeSource
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Where the OIDC sign-in redirects to, and the passkey hand-over to the browser. */
class OidcHandlerTest {

    private val server = "https://tasks.example.com"
    private val provider = OidcProviderDto(
        key = "pocketid",
        name = "Pocket ID",
        authUrl = "https://id.example.com/authorize",
        clientId = "client-1",
    )

    @Test
    fun `the web view sign-in redirects to Vikunja's own callback`() {
        val params = OidcHandler { error("no request expected") }.prepareAuthParams(provider, "$server/")

        assertEquals(OidcSignInMode.WebView, params.mode)
        assertEquals("$server/auth/openid/pocketid", params.redirectUri)
        assertTrue(params.authUrl.contains("redirect_uri=${encodeUrl(params.redirectUri)}"))
    }

    @Test
    fun `the browser sign-in redirects to the app's own scheme`() {
        val params = OidcHandler { error("no request expected") }.prepareAuthParams(provider, server, OidcSignInMode.Browser)

        assertEquals(OidcSignInMode.Browser, params.mode)
        assertEquals("com.rendyhd.vicu:/oidc-callback", params.redirectUri)
        assertTrue(params.authUrl.startsWith("https://id.example.com/authorize?client_id=client-1"))
        assertTrue(params.authUrl.contains("redirect_uri=${encodeUrl(OidcBrowserSignIn.REDIRECT_URI)}"))
        assertTrue(params.authUrl.contains("state=${params.state}"))
    }

    @Test
    fun `a passkey prompt in the web view asks for the browser instead of failing`() = runTest {
        val handler = OidcHandler { error("no request expected") }
        handler.prepareAuthParams(provider, server)

        val result = handler.handleCallbackResult(null, null, OidcBrowserSignIn.PASSKEY_UNAVAILABLE, provider, server)

        assertEquals(OidcResult.PasskeyUnavailable, result)
    }

    @Test
    fun `Vikunja exchanges a browser code with the redirect it was issued for`() = runTest {
        val bodies = mutableListOf<String>()
        val h = LoginHarness { request ->
            if (request.url.encodedPath.endsWith("/auth/openid/pocketid/callback")) {
                bodies += (request.body as TextContent).text
                respond("""{"token":"jwt-1"}""", HttpStatusCode.OK, authTestJsonHeaders)
            } else {
                respond("", HttpStatusCode.NotFound)
            }
        }
        h.baseUrlHolder.baseUrl = server
        val handler = OidcHandler { h.api }
        val params = handler.prepareAuthParams(provider, server, OidcSignInMode.Browser)

        val result = handler.handleCallbackResult("code-1", params.state, null, provider, server)

        assertEquals("jwt-1", assertIs<OidcResult.Success>(result).token)
        assertTrue(bodies.single().contains("\"redirect_url\":\"com.rendyhd.vicu:/oidc-callback\""), bodies.single())
        h.close()
    }

    @Test
    fun `the passkey guard refuses modal requests - lets autofill through and signals the app`() {
        val script = OidcBrowserSignIn.passkeyGuardScript("tellTheApp()")

        assertTrue(script.contains("tellTheApp()"))
        assertTrue(script.contains("'NotAllowedError'"))
        // Older Pocket ID versions only recognise a message that says "timed out".
        assertTrue(script.contains("timed out"))
        assertTrue(script.contains("options.mediation !== 'conditional'"))
        // Android's WebView has no WebAuthn: the page must still reach the guard.
        assertTrue(script.contains("typeof window.PublicKeyCredential !== 'function'"))
        // On the prototype: WKWebView drops properties set on a container wrapper it later replaces.
        assertTrue(script.contains("Object.getPrototypeOf(credentials)"))
    }

    @Test
    fun `forwards provider scope verbatim and preserves existing query params and rejects non-http auth URLs`() = runTest {
        val customProvider = provider.copy(
            authUrl = "https://id.example.com/authorize?tenant=acme&state=attacker&response_type=token",
            scope = "openid profile email groups",
        )
        val bodies = mutableListOf<String>()
        val h = LoginHarness { request ->
            if (request.url.encodedPath.endsWith("/auth/openid/pocketid/callback")) {
                bodies += (request.body as TextContent).text
                respond("""{"token":"jwt-1"}""", HttpStatusCode.OK, authTestJsonHeaders)
            } else {
                respond("", HttpStatusCode.NotFound)
            }
        }
        h.baseUrlHolder.baseUrl = server
        val handler = OidcHandler({ h.api })

        val params = handler.prepareAuthParams(customProvider, server)
        assertEquals(2, params.authUrl.split("?").size, "no double question mark")
        assertTrue(params.authUrl.contains("tenant=acme"))
        assertFalse(params.authUrl.contains("state=attacker"))
        assertFalse(params.authUrl.contains("response_type=token"))
        assertTrue(params.authUrl.contains("scope=openid%20profile%20email%20groups"))

        val result = handler.handleCallbackResult("code-1", params.state, null, customProvider, server)
        assertEquals("jwt-1", assertIs<OidcResult.Success>(result).token)
        assertTrue(bodies.single().contains("\"scope\":\"openid profile email groups\""), bodies.single())

        assertFailsWith<IllegalArgumentException> {
            handler.prepareAuthParams(provider.copy(authUrl = "javascript:alert(1)"), server)
        }
        assertFailsWith<IllegalArgumentException> {
            handler.prepareAuthParams(provider.copy(authUrl = "intent://scan/#Intent;end"), server)
        }
        assertFailsWith<IllegalArgumentException> {
            handler.prepareAuthParams(provider.copy(authUrl = "file:///etc/passwd"), server)
        }
        h.close()
    }

    @Test
    fun `strict redirect matching rejects prefix collisions and ignores spoofed errors without matching state`() {
        val expectedWeb = "$server/auth/openid/pocketid"
        assertTrue(OidcUrl.matchesRedirectUri("$expectedWeb?code=1", expectedWeb))
        assertTrue(OidcUrl.matchesRedirectUri("$expectedWeb/?code=1", expectedWeb))
        assertFalse(OidcUrl.matchesRedirectUri("$expectedWeb-other?code=1", expectedWeb))
        assertFalse(OidcUrl.matchesRedirectUri("https://evil.example.com/auth/openid/pocketid?code=1", expectedWeb))

        val expectedBrowser = OidcBrowserSignIn.REDIRECT_URI
        assertTrue(OidcUrl.matchesRedirectUri("$expectedBrowser?code=1&state=s1", expectedBrowser))
        assertFalse(OidcUrl.matchesRedirectUri("$expectedBrowser-other?code=1&state=s1", expectedBrowser))

        // Android browser callback (requireStateMatch = true): unsolicited error without matching state is ignored.
        assertEquals(
            OidcRedirectOutcome.Ignore,
            OidcUrl.interpretRedirect("$expectedBrowser?error=access_denied", expectedBrowser, expectedState = "s1", requireStateMatch = true),
        )
        assertEquals(
            OidcRedirectOutcome.Ignore,
            OidcUrl.interpretRedirect("$expectedBrowser?error=access_denied&state=wrong", expectedBrowser, expectedState = "s1", requireStateMatch = true),
        )
        assertEquals(
            OidcRedirectOutcome.Ignore,
            OidcUrl.interpretRedirect("$expectedBrowser?code=hijack&state=wrong", expectedBrowser, expectedState = "s1", requireStateMatch = true),
        )
        assertEquals(
            OidcRedirectOutcome.Error("access_denied", "User cancelled"),
            OidcUrl.interpretRedirect("$expectedBrowser?error=access_denied&error_description=User%20cancelled&state=s1", expectedBrowser, expectedState = "s1", requireStateMatch = true),
        )
        assertEquals(
            OidcRedirectOutcome.Code("abc", "s1"),
            OidcUrl.interpretRedirect("$expectedBrowser?code=abc&state=s1", expectedBrowser, expectedState = "s1", requireStateMatch = true),
        )
    }

    @Test
    fun `persisted pending state survives process death and expires after ten minutes`() = runTest {
        var nowMs = 1_700_000_000_000L
        val clock = object : TimeSource {
            override fun now(): Instant = Instant.fromEpochMilliseconds(nowMs)
            override fun zone(): TimeZone = TimeZone.UTC
        }
        val storage = InMemoryTokenStorage()
        val h = LoginHarness { request ->
            if (request.url.encodedPath.endsWith("/auth/openid/pocketid/callback")) {
                respond("""{"token":"jwt-recovered"}""", HttpStatusCode.OK, authTestJsonHeaders)
            } else {
                respond("", HttpStatusCode.NotFound)
            }
        }
        h.baseUrlHolder.baseUrl = server

        val beforeDeath = OidcHandler({ h.api }, tokenStorage = storage, time = clock)
        val params = beforeDeath.prepareAuthParams(provider, server, OidcSignInMode.Browser)
        beforeDeath.persistPending()

        // New handler instance simulates process death while Custom Tabs + passkey prompt were open.
        val afterDeath = OidcHandler({ h.api }, tokenStorage = storage, time = clock)
        val ok = afterDeath.handleCallbackResult("code-1", params.state, null, provider, server)
        assertEquals("jwt-recovered", assertIs<OidcResult.Success>(ok).token)
        assertEquals(null, storage.getPendingOidc(), "pending OIDC state is cleared once used")

        // An expired pending attempt is rejected.
        val expiredParams = beforeDeath.prepareAuthParams(provider, server, OidcSignInMode.Browser)
        beforeDeath.persistPending()
        nowMs += OidcUrl.PENDING_OIDC_TTL_MS + 1_000L
        val afterExpiry = OidcHandler({ h.api }, tokenStorage = storage, time = clock)
        val failed = afterExpiry.handleCallbackResult("code-2", expiredParams.state, null, provider, server)
        assertIs<OidcResult.Error>(failed)
        h.close()
    }
}
