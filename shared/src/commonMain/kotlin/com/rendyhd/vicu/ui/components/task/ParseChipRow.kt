package com.rendyhd.vicu.ui.components.task

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.entry_chip_every_day
import com.rendyhd.vicu.resources.entry_chip_every_month
import com.rendyhd.vicu.resources.entry_chip_every_week
import com.rendyhd.vicu.resources.entry_chip_every_year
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
import org.jetbrains.compose.resources.pluralStringResource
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
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.parser.ParseResult
import com.rendyhd.vicu.util.parser.ParsedRecurrence
import com.rendyhd.vicu.util.parser.RecurrenceUnit
import com.rendyhd.vicu.util.parser.TokenType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParseChipRow(
    parseResult: ParseResult,
    isDarkTheme: Boolean,
    onDismiss: (TokenType) -> Unit,
) {
    val today = LocalClockDay.current.date
    val dateFormat = LocalDateFormat.current
    val chips = buildChipList(parseResult, today, dateFormat)
    if (chips.isEmpty()) return

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for ((type, label) in chips) {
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

private data class ChipInfo(val type: TokenType, val label: String)

@Composable
private fun buildChipList(result: ParseResult, today: LocalDate, dateFormat: DateDisplayFormat): List<ChipInfo> {
    val chips = mutableListOf<ChipInfo>()

    if (result.dueDate != null) {
        chips.add(ChipInfo(TokenType.DATE, formatDateChip(result.dueDate, result.dueDateHasTime, today, dateFormat)))
    }
    result.block?.let { block ->
        chips.add(ChipInfo(TokenType.LENGTH, DateDisplay.formatBlockRange(block.start, block.end, dateFormat)))
    }
    if (result.priority != null) {
        chips.add(ChipInfo(TokenType.PRIORITY, priorityNameText(result.priority) ?: "P${result.priority}"))
    }
    for (label in result.labels) {
        chips.add(ChipInfo(TokenType.LABEL, label))
    }
    if (result.project != null) {
        chips.add(ChipInfo(TokenType.PROJECT, result.project))
    }
    if (result.recurrence != null) {
        chips.add(ChipInfo(TokenType.RECURRENCE, formatRecurrenceChip(result.recurrence)))
    }
    return chips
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

@Composable
private fun formatRecurrenceChip(r: ParsedRecurrence): String {
    val plural = when (r.unit) {
        RecurrenceUnit.DAY -> Res.plurals.entry_chip_every_day
        RecurrenceUnit.WEEK -> Res.plurals.entry_chip_every_week
        RecurrenceUnit.MONTH -> Res.plurals.entry_chip_every_month
        RecurrenceUnit.YEAR -> Res.plurals.entry_chip_every_year
    }
    return pluralStringResource(plural, r.interval, r.interval)
}
