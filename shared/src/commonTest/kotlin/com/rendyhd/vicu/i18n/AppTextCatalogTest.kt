package com.rendyhd.vicu.i18n

import com.rendyhd.vicu.ai.AiContract
import com.rendyhd.vicu.data.remote.ApiTokenPermission
import com.rendyhd.vicu.data.remote.NotApiResponse
import com.rendyhd.vicu.data.repository.RoutineCarrierWriter
import com.rendyhd.vicu.speech.SpeechModelSpec
import com.rendyhd.vicu.util.CustomListRule
import com.rendyhd.vicu.util.CustomListRule.RuleProblem
import com.rendyhd.vicu.util.CustomListRule.ValueKind
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.DateWords
import com.rendyhd.vicu.util.WeekStart
import com.rendyhd.vicu.util.pro.AgendaLine
import com.rendyhd.vicu.util.pro.People
import com.rendyhd.vicu.util.pro.PersonCounts
import com.rendyhd.vicu.util.pro.ProReason
import com.rendyhd.vicu.util.pro.ProScreens
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Text the app writes in English where it is made (a rule's words, an exception's message, a
 * sentence the logs keep) and shows from the catalog (docs/cross-app-semantics-v1.md section 28):
 * the catalog's English must be the same words, so a change to one is a change to both.
 */
class AppTextCatalogTest {
    private fun en(text: UiText): String = CatalogEnglish.render(text)

    private val us = DateDisplayFormat("en-US", hour12 = true, words = DateWords.ENGLISH)
    private val today = LocalDate(2026, 10, 6)

    @Test
    fun `every problem of a custom list's rule reads as the rule`() {
        val problems: List<RuleProblem> = RuleProblem.Plain.entries + listOf(
            RuleProblem.ExpectedOperator("done"),
            RuleProblem.UnsupportedField("percent_done"),
            RuleProblem.NeedsValue("labels", "in"),
            RuleProblem.UnknownField("prority", "priority"),
            RuleProblem.UnknownField("zzz", null),
        ) + ValueKind.entries.map { RuleProblem.BadValue("abc", it) }
        for (problem in problems) {
            assertEquals(CustomListRule.ruleProblemText(problem), en(RuleText.ruleProblem(problem)), problem.toString())
        }
    }

    @Test
    fun `a rule that does not read says why in the catalog's words`() {
        for (rule in listOf("done = ", "(done = true", "done = true &&", "&& done = true")) {
            val parsed = CustomListRule.parse(rule)
            assertTrue(parsed is CustomListRule.Parsed.Error, rule)
            assertEquals(parsed.error.message, en(RuleText.ruleProblem(parsed.error.problem)), rule)
        }
    }

    @Test
    fun `the Pro screens read as their rules`() {
        for (kind in listOf("delivered", "late", "not_yet", "renegotiated", "dropped", "taken_over")) {
            assertEquals(ProScreens.verdictLabel(kind), en(RuleText.verdictLabel(kind)))
        }
        val reasons = listOf(
            ProReason.Starts(LocalDate(2026, 10, 9)), ProReason.Starts(null), ProReason.OnHold, ProReason.Waiting,
            ProReason.After("Draft the plan", 0), ProReason.After("Draft the plan", 1), ProReason.After("Draft the plan", 3),
            ProReason.After(null, 0), ProReason.Sequence, ProReason.Theirs,
        )
        for (reason in reasons) assertEquals(ProScreens.reasonWords(reason, today, us), en(RuleText.proReason(reason, today, us)), reason.toString())
        for (count in 0..12) assertEquals(ProScreens.hiddenSummary(count), en(RuleText.hiddenSummary(count)))
        for (dir in listOf("theirs", "mine", null, "other")) {
            for (name in listOf("Jan", null)) {
                for (requester in listOf("Priya", null)) {
                    assertEquals(
                        ProScreens.promiseMeta(dir, name, requester),
                        RuleText.promiseMeta(dir, name, requester)?.let(::en),
                        "$dir $name $requester",
                    )
                }
            }
        }
        for (titles in listOf(emptyList(), listOf("Plan"), listOf(null), listOf("A", "B"), listOf("A", "B", "C"))) {
            assertEquals(ProScreens.afterValue(titles), RuleText.afterValue(titles)?.let(::en), titles.toString())
        }
        for (start in WeekStart.entries) {
            assertEquals(
                ProScreens.startChoices(today, start),
                RuleText.startChoices(today, start).map { (label, day) -> en(label) to day },
            )
        }
    }

    @Test
    fun `the 1-1 agenda's lines read as the shared agenda`() {
        val lines = listOf(AgendaLine(AgendaLine.Kind.UNCLEAR)) +
            AgendaLine.Due.entries.flatMap { due -> (0..4).map { AgendaLine(AgendaLine.Kind.THEIRS, "Send the deck", due, it) } } +
            listOf(AgendaLine(AgendaLine.Kind.MINE, "Book the room"), AgendaLine(AgendaLine.Kind.DECISION, "Pick a venue"))
        for (line in lines) assertEquals(ProScreens.agendaLineText(line), en(RuleText.agendaLine(line)), line.toString())
    }

    @Test
    fun `a person's pattern reads as the rule`() {
        for (delivered in 0..2) for (late in 0..2) for (dropped in 0..1) for (takenOver in 0..1) for (renegotiated in 0..3) for (missed in 0..3) {
            val counts = PersonCounts(delivered, late, dropped, takenOver, renegotiated, missed)
            assertEquals(People.patternText(counts), en(RuleText.personPattern(counts)), counts.toString())
        }
    }

    @Test
    fun `the app's own sentences are the catalog's`() {
        for ((english, id) in AppSentences.EXACT) assertEquals(english, en(UiText.Res(id)))
        val samples = listOf(
            RoutineCarrierWriter.KEPT_CHANGING,
            ApiTokenPermission.TOKEN_LACKS_PERMISSION,
            NotApiResponse.message(407),
            "Vikunja request failed (HTTP 500)",
            "OIDC error: access_denied",
            "OIDC token exchange failed: HTTP 400",
            "OIDC callback failed: timeout",
            "Login failed: HTTP 502",
            "Connection error: Unable to resolve host",
            "The provider answered with error 429.",
            "The model's answer did not match: missing tasks.",
            "The key was not accepted: Incorrect API key provided",
            "Tools: The model did not answer in time.",
            "Pictures: the answer was {}.",
            "json_schema: Could not reach the provider.",
            "Not found ${AiContract.message("addressVersionHint")}",
            AiContract.message("addressVersionHint"),
        )
        for (english in samples) {
            val text = assertNotNull(AppSentences.of(english), english)
            assertEquals(english, en(text))
        }
        assertTrue(AppSentences.of("Tools: The model did not answer in time.").toString().contains("Res("), "the inner sentence is the catalog's too")
        assertNull(AppSentences.of("The server's own words"))
        assertEquals(UiText.Raw("The server's own words"), AppSentences.shown("The server's own words"))
    }

    @Test
    fun `the assistant's address help and provider are the contract's`() {
        assertEquals(AiContract.message("addressHelp"), CatalogEnglish.strings.getValue("settings_assistant_address_help"))
        assertEquals(AiContract.providers.single { it.id == "other" }.name, CatalogEnglish.strings.getValue("settings_assistant_provider_other"))
    }

    @Test
    fun `a speech model keeps its own name and its note follows the catalog`() {
        for (spec in SpeechModelSpec.catalog) assertEquals(spec.label, en(spec.shownLabel), spec.id)
        assertTrue(SpeechModelSpec.catalog.any { it.shownLabel is UiText.Res }, "some labels carry the note")
    }
}
