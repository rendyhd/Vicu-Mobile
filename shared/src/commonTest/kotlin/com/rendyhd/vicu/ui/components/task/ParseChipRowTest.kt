package com.rendyhd.vicu.ui.components.task

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.editor_pro_flagged
import com.rendyhd.vicu.resources.editor_pro_starts
import com.rendyhd.vicu.resources.entry_chip_for_person
import com.rendyhd.vicu.resources.entry_chip_requester
import com.rendyhd.vicu.resources.pro_follow_ups_bring_meta_no_one
import com.rendyhd.vicu.resources.pro_person_from
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.parser.ParserConfig
import com.rendyhd.vicu.util.parser.SyntaxMode
import com.rendyhd.vicu.util.parser.TaskParser
import com.rendyhd.vicu.util.parser.TokenType
import com.rendyhd.vicu.util.pro.Person
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ParseChipRowTest {
    private val zone = TimeZone.of("Pacific/Auckland")
    private val now = LocalDateTime.parse("2026-11-12T10:00")
    private val today = LocalDate(2026, 11, 12)
    private val fmt = DateDisplayFormat(localeTag = "en-GB", hour12 = false)
    private val proConfig = ParserConfig(enabled = true, syntaxMode = SyntaxMode.TODOIST, pro = true)
    private val people = listOf(
        Person(id = 31L, title = "Jan"),
        Person(id = 43L, title = "Priya"),
    )

    @Test
    fun `emits dismissible chips for Pro phrases including starts estimate flag person requester and check on`() {
        val parsed = TaskParser.parse(
            "\$Jan site list for \$Priya starts monday check on friday ~1h30 !flag",
            proConfig,
            reference = now,
            zone = zone,
            people = people,
        )

        val chips = parseChipItems(parsed, today, fmt)

        assertEquals(
            listOf(
                TokenType.PERSON,
                TokenType.REQUESTER,
                TokenType.CHECK_ON,
                TokenType.START,
                TokenType.ESTIMATE,
                TokenType.FLAG,
            ),
            chips.map { it.type },
        )
        assertEquals(UiText.Res(Res.string.pro_person_from, "Jan"), chips[0].label)
        assertEquals(UiText.Res(Res.string.entry_chip_requester, "Priya"), chips[1].label)
        assertEquals(UiText.Res(Res.string.pro_follow_ups_bring_meta_no_one, "Tomorrow, 13 Nov"), chips[2].label)
        assertEquals(UiText.Res(Res.string.editor_pro_starts, "Mon 16 Nov"), chips[3].label)
        assertEquals(UiText.Raw("~1h30m"), chips[4].label)
        assertEquals(UiText.Res(Res.string.editor_pro_flagged), chips[5].label)
    }

    @Test
    fun `uses For chip for a promise you made to a known person`() {
        val parsed = TaskParser.parse("for Jan: review deck", proConfig, reference = now, zone = zone, people = people)
        val chips = parseChipItems(parsed, today, fmt)
        assertEquals(listOf(ParseChipItem(TokenType.PERSON, UiText.Res(Res.string.entry_chip_for_person, "Jan"))), chips)
    }

    @Test
    fun `omits start chip when a time block holds the start`() {
        val parsed = TaskParser.parse("Write report starts monday tomorrow at 9am for 30m", proConfig, reference = now, zone = zone)
        val chips = parseChipItems(parsed, today, fmt)
        assertTrue(chips.none { it.type == TokenType.START })
        assertTrue(chips.any { it.type == TokenType.LENGTH })
    }
}
