package com.rendyhd.vicu.i18n

import com.rendyhd.vicu.ai.AiContract
import com.rendyhd.vicu.data.remote.ApiTokenPermission
import com.rendyhd.vicu.data.repository.RoutineCarrierWriter
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.sentence_connection_error
import com.rendyhd.vicu.resources.sentence_empty_token
import com.rendyhd.vicu.resources.sentence_empty_token_short
import com.rendyhd.vicu.resources.sentence_invalid_login
import com.rendyhd.vicu.resources.sentence_llm_declined
import com.rendyhd.vicu.resources.sentence_llm_ended_early
import com.rendyhd.vicu.resources.sentence_llm_error_status
import com.rendyhd.vicu.resources.sentence_llm_mismatch
import com.rendyhd.vicu.resources.sentence_llm_picture_gone
import com.rendyhd.vicu.resources.sentence_llm_provider_error
import com.rendyhd.vicu.resources.sentence_llm_refused_request
import com.rendyhd.vicu.resources.sentence_llm_set_up_first
import com.rendyhd.vicu.resources.sentence_llm_timeout
import com.rendyhd.vicu.resources.sentence_llm_unreachable
import com.rendyhd.vicu.resources.sentence_llm_unreadable
import com.rendyhd.vicu.resources.sentence_llm_with_version_hint
import com.rendyhd.vicu.resources.sentence_login_failed
import com.rendyhd.vicu.resources.sentence_not_api_response
import com.rendyhd.vicu.resources.sentence_oidc_callback_failed
import com.rendyhd.vicu.resources.sentence_oidc_error
import com.rendyhd.vicu.resources.sentence_oidc_exchange_failed
import com.rendyhd.vicu.resources.sentence_oidc_no_code
import com.rendyhd.vicu.resources.sentence_oidc_state_mismatch
import com.rendyhd.vicu.resources.sentence_routine_kept_changing
import com.rendyhd.vicu.resources.sentence_token_cannot_follow
import com.rendyhd.vicu.resources.sentence_token_lacks_permission
import com.rendyhd.vicu.resources.sentence_token_lacks_route_permission
import com.rendyhd.vicu.resources.sentence_vikunja_failed
import org.jetbrains.compose.resources.StringResource
import com.rendyhd.vicu.resources.sentence_llm_choose_provider
import com.rendyhd.vicu.resources.sentence_llm_key_refused
import com.rendyhd.vicu.resources.sentence_llm_mode_problem
import com.rendyhd.vicu.resources.sentence_llm_no_tool_call
import com.rendyhd.vicu.resources.sentence_llm_pictures_problem
import com.rendyhd.vicu.resources.sentence_llm_tools_problem
import com.rendyhd.vicu.resources.sentence_llm_version_hint
import com.rendyhd.vicu.resources.sentence_routine_archive_not_deleted
import com.rendyhd.vicu.resources.sentence_routine_bad_reminder
import com.rendyhd.vicu.resources.sentence_routine_day_on_server
import com.rendyhd.vicu.resources.sentence_routine_history_not_uploaded
import com.rendyhd.vicu.resources.sentence_routine_needs_name
import com.rendyhd.vicu.resources.sentence_routine_needs_time
import com.rendyhd.vicu.resources.sentence_routine_not_archived
import com.rendyhd.vicu.resources.sentence_routine_too_large
import com.rendyhd.vicu.resources.sentence_routine_too_many_times

/**
 * Sentences the app writes in English where they are made, because the same text is logged,
 * compared by a rule or a test, or carried in an exception's message (contract 28.3): the token
 * refusals, an answer that was not Vikunja's, the sign-in failures, the assistant's failures. A
 * screen that shows such a message reads it through [shown], which finds the sentence and gives it
 * in the language shown; anything else (the server's own words) stays as it came.
 *
 * Every English sentence here equals its catalog string (`AppSentencesTest`), so a change to one
 * is a change to both.
 */
object AppSentences {
    /** [message] in the language shown when it is one of the app's own sentences, else as it came. */
    fun shown(message: String): UiText = of(message) ?: UiText.Raw(message)

    /** [message] as a catalog string, or null when it is not one of the app's own sentences. */
    fun of(message: String): UiText? {
        EXACT[message]?.let { return UiText.Res(it) }
        hint?.let { hint ->
            if (message == hint) return UiText.Res(Res.string.sentence_llm_version_hint)
            if (message.endsWith(" $hint")) return UiText.Res(Res.string.sentence_llm_with_version_hint, shown(message.removeSuffix(" $hint")))
        }
        for ((pattern, id) in PATTERNS) {
            val match = pattern.matchEntire(message) ?: continue
            // A part that is itself one of these sentences ("Tools: The model did not answer in time.") is shown the same way.
            return UiText.Res(id, match.groupValues.drop(1).map { part -> of(part) ?: part })
        }
        return null
    }

    private val hint: String? by lazy { runCatching { AiContract.message("addressVersionHint") }.getOrNull() }

    // i18n-ignore-start: the English the app writes, matched to show the catalog's sentence instead
    internal val EXACT: Map<String, StringResource> by lazy {
        mapOf(
            RoutineCarrierWriter.KEPT_CHANGING to Res.string.sentence_routine_kept_changing,
            "The routine's archived history could not be deleted. Connect to your server and try again." to Res.string.sentence_routine_archive_not_deleted,
            "Could not upload routine history" to Res.string.sentence_routine_history_not_uploaded,
            "That day's history is stored on your server. Connect to it and try again." to Res.string.sentence_routine_day_on_server,
            "Older routine history could not be archived and stays in the routine for now." to Res.string.sentence_routine_not_archived,
            "The routine's history is too large to save. Connect to your server so it can be archived." to Res.string.sentence_routine_too_large,
            "Give the routine a name" to Res.string.sentence_routine_needs_name,
            "Add at least one time" to Res.string.sentence_routine_needs_time,
            "Reminder time is invalid" to Res.string.sentence_routine_bad_reminder,
            ApiTokenPermission.TOKEN_LACKS_PERMISSION to Res.string.sentence_token_lacks_permission,
            ApiTokenPermission.TOKEN_LACKS_ROUTE_PERMISSION to Res.string.sentence_token_lacks_route_permission,
            ApiTokenPermission.TOKEN_CANNOT_FOLLOW to Res.string.sentence_token_cannot_follow,
            "No authorization code received" to Res.string.sentence_oidc_no_code,
            "OIDC state mismatch — possible CSRF attack" to Res.string.sentence_oidc_state_mismatch,
            "Empty token received from server" to Res.string.sentence_empty_token,
            "Empty token received" to Res.string.sentence_empty_token_short,
            "Invalid username or password" to Res.string.sentence_invalid_login,
            "The answer ended early." to Res.string.sentence_llm_ended_early,
            "Set up the assistant first." to Res.string.sentence_llm_set_up_first,
            "The picture is gone." to Res.string.sentence_llm_picture_gone,
            "The provider refused the request." to Res.string.sentence_llm_refused_request,
            "The model did not answer in time." to Res.string.sentence_llm_timeout,
            "Could not reach the provider." to Res.string.sentence_llm_unreachable,
            "The answer could not be read." to Res.string.sentence_llm_unreadable,
            "The model declined to answer." to Res.string.sentence_llm_declined,
            "The provider reported an error." to Res.string.sentence_llm_provider_error,
            "Choose a provider and its address first." to Res.string.sentence_llm_choose_provider,
            "The model did not call the test tool." to Res.string.sentence_llm_no_tool_call,
        )
    }

    /** Sentences with a part filled in; each group is a placeholder of the string, in order. */
    internal val PATTERNS: List<Pair<Regex, StringResource>> by lazy {
        listOf(
            Regex("""The answer did not come from your Vikunja server \(HTTP (\d+)\)\. A sign-in page of the network, a firewall or a proxy is probably in the way\.""") to
                Res.string.sentence_not_api_response,
            Regex("""Vikunja request failed \(HTTP (\d+)\)""") to Res.string.sentence_vikunja_failed,
            Regex("""OIDC error: (.+)""") to Res.string.sentence_oidc_error,
            Regex("""OIDC token exchange failed: HTTP (\d+)""") to Res.string.sentence_oidc_exchange_failed,
            Regex("""OIDC callback failed: ([\s\S]*)""") to Res.string.sentence_oidc_callback_failed,
            Regex("""Login failed: HTTP (\d+)""") to Res.string.sentence_login_failed,
            Regex("""Connection error: ([\s\S]*)""") to Res.string.sentence_connection_error,
            Regex("""The provider answered with error (\d+)\.""") to Res.string.sentence_llm_error_status,
            Regex("""The model's answer did not match: ([\s\S]*)\.""") to Res.string.sentence_llm_mismatch,
            Regex("""The key was not accepted: ([\s\S]*)""") to Res.string.sentence_llm_key_refused,
            Regex("""A routine has at most (\d+) times""") to Res.string.sentence_routine_too_many_times,
            Regex("""Tools: ([\s\S]*)""") to Res.string.sentence_llm_tools_problem,
            Regex("""Pictures: ([\s\S]*)""") to Res.string.sentence_llm_pictures_problem,
            Regex("""(json_schema|prompt): ([\s\S]*)""") to Res.string.sentence_llm_mode_problem,
        )
    }
    // i18n-ignore-end
}
