package com.rendyhd.vicu.ui.components.task

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.editor_pro_flagged
import com.rendyhd.vicu.resources.editor_pro_starts
import com.rendyhd.vicu.resources.entry_chip_every_day
import com.rendyhd.vicu.resources.entry_chip_every_month
import com.rendyhd.vicu.resources.entry_chip_every_week
import com.rendyhd.vicu.resources.entry_chip_every_year
import com.rendyhd.vicu.resources.entry_chip_for_person
import com.rendyhd.vicu.resources.entry_chip_remove_block
import com.rendyhd.vicu.resources.entry_chip_remove_check_on
import com.rendyhd.vicu.resources.entry_chip_remove_date
import com.rendyhd.vicu.resources.entry_chip_remove_estimate
import com.rendyhd.vicu.resources.entry_chip_remove_flag
import com.rendyhd.vicu.resources.entry_chip_remove_label
import com.rendyhd.vicu.resources.entry_chip_remove_person
import com.rendyhd.vicu.resources.entry_chip_remove_place
import com.rendyhd.vicu.resources.entry_chip_remove_priority
import com.rendyhd.vicu.resources.entry_chip_remove_project
import com.rendyhd.vicu.resources.entry_chip_remove_repeat
import com.rendyhd.vicu.resources.entry_chip_remove_request
import com.rendyhd.vicu.resources.entry_chip_remove_start
import com.rendyhd.vicu.resources.entry_chip_requester
import com.rendyhd.vicu.resources.pro_capture_for_new
import com.rendyhd.vicu.resources.pro_capture_from_new
import com.rendyhd.vicu.resources.pro_follow_ups_bring_meta_no_one
import com.rendyhd.vicu.resources.pro_person_from
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.ui.components.picker.patternLabel
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.RepeatPatterns
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.parser.ParseResult
import com.rendyhd.vicu.util.parser.ParsedRecurrence
import com.rendyhd.vicu.util.parser.RecurrenceUnit
import com.rendyhd.vicu.util.parser.TokenType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParseChipRow(
    parseResult: ParseResult,
    isDarkTheme: Boolean,
    onDismiss: (TokenType) -> Unit,
) {
    val today = LocalClockDay.current.date
    val dateFormat = LocalDateFormat.current
    val chips = parseChipItems(parseResult, today, dateFormat)
    if (chips.isEmpty()) return

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (chip in chips) {
            val type = chip.type
            val label = chip.label.text()
            val chipColor = tokenChipColor(type, isDarkTheme)
            InputChip(
                selected = false,
                onClick = { onDismiss(type) },
                label = { Text(label, maxLines = 1) },
                trailingIcon = {
                    Icon(
                        Icons.Default.Close,
                        // The chip is the button; the icon only says what pressing it removes.
                        contentDescription = chipDismissDescription(type, label).text(),
                        modifier = Modifier.size(14.dp),
                    )
                },
                colors = InputChipDefaults.inputChipColors(
                    labelColor = chipColor,
                    trailingIconColor = chipColor,
                ),
                border = InputChipDefaults.inputChipBorder(
                    enabled = true,
                    selected = false,
                    borderColor = chipColor.copy(alpha = 0.5f),
                ),
            )
        }
    }
}

internal data class ParseChipItem(val type: TokenType, val label: UiText)

/**
 * Pure chip list for a [ParseResult]: standard tokens first, then Pro's phrases (contract 5.5)
 * so every highlighted token in the task detail title editor has a dismissible chip.
 */
internal fun parseChipItems(result: ParseResult, today: LocalDate, dateFormat: DateDisplayFormat): List<ParseChipItem> {
    val chips = mutableListOf<ParseChipItem>()

    if (result.dueDate != null) {
        chips.add(ParseChipItem(TokenType.DATE, UiText.Raw(formatDateChip(result.dueDate, result.dueDateHasTime, today, dateFormat))))
    }
    result.block?.let { block ->
        chips.add(ParseChipItem(TokenType.LENGTH, UiText.Raw(DateDisplay.formatBlockRange(block.start, block.end, dateFormat))))
    }
    if (result.priority != null) {
        val priorityText = com.rendyhd.vicu.ui.screens.taskentry.entryPriorityName(result.priority) ?: UiText.Raw("P${result.priority}")
        chips.add(ParseChipItem(TokenType.PRIORITY, priorityText))
    }
    for (label in result.labels) {
        chips.add(ParseChipItem(TokenType.LABEL, UiText.Raw(label)))
    }
    if (result.project != null) {
        chips.add(ParseChipItem(TokenType.PROJECT, UiText.Raw(result.project)))
    }
    if (result.recurrence != null) {
        chips.add(ParseChipItem(TokenType.RECURRENCE, recurrenceChipText(result.recurrence, dateFormat)))
    }
    // Pro's phrases (cross-app semantics 5.5).
    result.person?.let { person ->
        val token = result.tokens.firstOrNull { it.type == TokenType.PERSON }
        val name = person.name
            ?: token?.raw
                ?.replace(Regex("^for\\s+", RegexOption.IGNORE_CASE), "")
                ?.removeSuffix(":")
                ?.removePrefix("$")
                ?.removeSurrounding("\"")
                ?.trim()
                .orEmpty()
        if (name.isNotEmpty()) {
            val res = when {
                person.id == null && person.mine -> Res.string.pro_capture_for_new
                person.id == null -> Res.string.pro_capture_from_new
                person.mine -> Res.string.entry_chip_for_person
                else -> Res.string.pro_person_from
            }
            chips.add(ParseChipItem(TokenType.PERSON, UiText.Res(res, name)))
        }
    }
    result.requester?.let { requester ->
        val token = result.tokens.firstOrNull { it.type == TokenType.REQUESTER }
        val name = requester.name
            ?: token?.raw
                ?.replace(Regex("^for\\s+", RegexOption.IGNORE_CASE), "")
                ?.removePrefix("$")
                ?.removeSurrounding("\"")
                ?.trim()
                .orEmpty()
        if (name.isNotEmpty()) {
            chips.add(ParseChipItem(TokenType.REQUESTER, UiText.Res(Res.string.entry_chip_requester, name)))
        }
    }
    result.checkOn?.let { checkDay ->
        val formatted = formatDateChip(LocalDateTime(checkDay, LocalTime(0, 0)), false, today, dateFormat)
        chips.add(ParseChipItem(TokenType.CHECK_ON, UiText.Res(Res.string.pro_follow_ups_bring_meta_no_one, formatted)))
    }
    val start = result.start
    if (start != null && result.block == null) {
        val hasTime = start.hour != 0 || start.minute != 0
        val formatted = formatDateChip(start, hasTime, today, dateFormat)
        chips.add(ParseChipItem(TokenType.START, UiText.Res(Res.string.editor_pro_starts, formatted)))
    }
    result.estimate?.let { minutes ->
        val hours = minutes / 60
        val rem = minutes % 60
        val label = buildString {
            append('~')
            if (hours > 0) append("${hours}h")
            if (rem > 0) append("${rem}m")
        }
        chips.add(ParseChipItem(TokenType.ESTIMATE, UiText.Raw(label)))
    }
    if (result.flag) {
        chips.add(ParseChipItem(TokenType.FLAG, UiText.Res(Res.string.editor_pro_flagged)))
    }
    return chips
}

private fun recurrenceChipText(r: ParsedRecurrence, dateFormat: DateDisplayFormat): UiText {
    r.pattern?.let(RepeatPatterns::stored)?.let { return patternLabel(it, dateFormat) }
    val plural = when (r.unit) {
        RecurrenceUnit.DAY -> Res.plurals.entry_chip_every_day
        RecurrenceUnit.WEEK -> Res.plurals.entry_chip_every_week
        RecurrenceUnit.MONTH -> Res.plurals.entry_chip_every_month
        RecurrenceUnit.YEAR -> Res.plurals.entry_chip_every_year
    }
    return UiText.Plural(plural, r.interval)
}

/** What a screen reader says for the close icon of a chip: it names what is removed. */
internal fun chipDismissDescription(type: TokenType, label: String): UiText = when (type) {
    TokenType.DATE -> UiText.Res(Res.string.entry_chip_remove_date)
    TokenType.LENGTH -> UiText.Res(Res.string.entry_chip_remove_block)
    TokenType.PRIORITY -> UiText.Res(Res.string.entry_chip_remove_priority)
    TokenType.LABEL -> UiText.Res(Res.string.entry_chip_remove_label, label)
    TokenType.PROJECT -> UiText.Res(Res.string.entry_chip_remove_project, label)
    TokenType.RECURRENCE -> UiText.Res(Res.string.entry_chip_remove_repeat)
    TokenType.PLACE -> UiText.Res(Res.string.entry_chip_remove_place)
    TokenType.PERSON, TokenType.REQUESTER -> UiText.Res(Res.string.entry_chip_remove_person)
    TokenType.CHECK_ON -> UiText.Res(Res.string.entry_chip_remove_check_on)
    TokenType.START -> UiText.Res(Res.string.entry_chip_remove_start)
    TokenType.ESTIMATE -> UiText.Res(Res.string.entry_chip_remove_estimate)
    TokenType.FLAG -> UiText.Res(Res.string.entry_chip_remove_flag)
    TokenType.REQUEST -> UiText.Res(Res.string.entry_chip_remove_request)
}

/**
 * The date as every date chip phrases it ("Sat 10 Oct, 15:00", "Sat, Oct 10, 3:00 PM": the chip
 * context of docs/cross-app-semantics-v1.md section 8), with the time of day only when the text
 * named one (date-only values show no time).
 */
internal fun formatDateChip(date: LocalDateTime, hasTime: Boolean, today: LocalDate, dateFormat: DateDisplayFormat): String =
    DateDisplay.format(DateContext.CHIP, date, today, dateOnly = !hasTime, fmt = dateFormat)
