package com.rendyhd.vicu.auth

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.rendyhd.vicu.R

/**
 * OIDC sign-in in the system browser, for a provider that signs in with a passkey (the in-app
 * WebView has no WebAuthn). Opens the authorization URL in a Custom Tab where the browser offers
 * one (a plain browser otherwise), and waits for the redirect to [OidcBrowserSignIn.REDIRECT_URI],
 * which [OidcRedirectActivity] hands back here. Returns the same extras as [OidcLoginActivity].
 *
 * Coming back without a redirect (Back from the browser) counts as cancelled. `singleTask`, so the
 * redirect reaches this instance and clears the browser above it.
 */
class OidcBrowserActivity : ComponentActivity() {

    private var browserOpened = false
    private var leftForBrowser = false
    private var expectedState: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        browserOpened = savedInstanceState?.getBoolean(KEY_OPENED) ?: false
        leftForBrowser = savedInstanceState?.getBoolean(KEY_LEFT_FOR_BROWSER) ?: false
        expectedState = savedInstanceState?.getString(KEY_EXPECTED_STATE)
            ?: intent.getStringExtra(OidcLoginActivity.EXTRA_EXPECTED_STATE)
        if (expectedState != null) activeExpectedState = expectedState
        if (handleRedirect(intent)) return
        if (browserOpened) return

        val authUrl = intent.getStringExtra(OidcLoginActivity.EXTRA_AUTH_URL)
        if (authUrl == null) {
            finishWith(Activity.RESULT_CANCELED, Intent())
            return
        }
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            // The Custom Tabs protocol without the library: a session extra, even an empty one, asks
            // a browser that supports it for a Custom Tab.
            .putExtras(Bundle().apply { putBinder(EXTRA_CUSTOM_TABS_SESSION, null) })
        try {
            startActivity(view)
            browserOpened = true
        } catch (_: ActivityNotFoundException) {
            finishWith(Activity.RESULT_CANCELED, Intent().putExtra(OidcLoginActivity.EXTRA_ERROR, getString(R.string.oidc_no_browser)))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleRedirect(intent)
    }

    override fun onStop() {
        super.onStop()
        if (browserOpened) leftForBrowser = true
    }

    override fun onResume() {
        super.onResume()
        // Back here without the redirect: the user left the browser.
        if (leftForBrowser && !isFinishing) {
            finishWith(Activity.RESULT_CANCELED, Intent().putExtra(OidcLoginActivity.EXTRA_ERROR, "Cancelled"))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_OPENED, browserOpened)
        outState.putBoolean(KEY_LEFT_FOR_BROWSER, leftForBrowser)
        outState.putString(KEY_EXPECTED_STATE, expectedState)
    }

    override fun onDestroy() {
        if (isFinishing && activeExpectedState == expectedState) {
            activeExpectedState = null
        }
        super.onDestroy()
    }

    /** True when [intent] carried a valid redirect for this login, which then ends the activity. */
    private fun handleRedirect(intent: Intent?): Boolean {
        val uri = intent?.data ?: return false
        return when (
            val outcome = OidcUrl.interpretRedirect(
                candidateUrl = uri.toString(),
                expectedRedirectUri = OidcBrowserSignIn.REDIRECT_URI,
                expectedState = expectedState,
                requireStateMatch = true,
            )
        ) {
            OidcRedirectOutcome.Ignore -> false
            is OidcRedirectOutcome.Error -> {
                finishWith(Activity.RESULT_CANCELED, Intent().putExtra(OidcLoginActivity.EXTRA_ERROR, outcome.message))
                true
            }
            is OidcRedirectOutcome.Code -> {
                val result = Intent()
                    .putExtra(OidcLoginActivity.EXTRA_CODE, outcome.code)
                    .putExtra(OidcLoginActivity.EXTRA_STATE, outcome.state)
                finishWith(Activity.RESULT_OK, result)
                true
            }
        }
    }

    private fun finishWith(resultCode: Int, data: Intent) {
        if (activeExpectedState == expectedState) activeExpectedState = null
        setResult(resultCode, data)
        finish()
    }

    internal companion object {
        const val KEY_OPENED = "browser_opened"
        const val KEY_LEFT_FOR_BROWSER = "left_for_browser"
        const val KEY_EXPECTED_STATE = "expected_state"
        const val EXTRA_CUSTOM_TABS_SESSION = "android.support.customtabs.extra.SESSION"

        @Volatile
        private var activeExpectedState: String? = null

        /**
         * True when [uri] matches [OidcBrowserSignIn.REDIRECT_URI] and (while a browser login is
         * live in this process) carries the active `state`. Keeps an unsolicited or spoofed
         * `com.rendyhd.vicu:/oidc-callback?error=...` intent from dismissing Chrome Custom Tabs
         * and cancelling an in-progress passkey sign-in.
         */
        fun shouldForwardRedirect(uri: Uri?): Boolean {
            val raw = uri?.toString() ?: return false
            val state = activeExpectedState
            return if (state != null) {
                OidcUrl.interpretRedirect(
                    candidateUrl = raw,
                    expectedRedirectUri = OidcBrowserSignIn.REDIRECT_URI,
                    expectedState = state,
                    requireStateMatch = true,
                ) !is OidcRedirectOutcome.Ignore
            } else {
                OidcUrl.interpretRedirect(
                    candidateUrl = raw,
                    expectedRedirectUri = OidcBrowserSignIn.REDIRECT_URI,
                ) !is OidcRedirectOutcome.Ignore
            }
        }
    }
}

/**
 * Receives the browser's redirect to [OidcBrowserSignIn.REDIRECT_URI] and hands it to the waiting
 * [OidcBrowserActivity]; the only exported part of the browser sign-in. Anything can open this
 * address, so unsolicited redirects without the active `state` are ignored here without closing
 * the browser above [OidcBrowserActivity].
 */
class OidcRedirectActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (OidcBrowserActivity.shouldForwardRedirect(intent?.data)) {
            startActivity(
                Intent(this, OidcBrowserActivity::class.java)
                    .setData(intent?.data)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        }
        finish()
    }
}
