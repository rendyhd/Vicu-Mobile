package com.rendyhd.vicu.ui.components.task

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.theme.LocalVicuColors
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.DateUtils
import com.rendyhd.vicu.util.TimeBlocks
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** How a date phrase on a row is coloured (design-system sections 1 and 4). */
internal enum class RowDateKind { OVERDUE, TODAY, QUIET, BLOCK }

/** One date phrase of a row: the due phrase, the day it was completed, or the time block. */
@Immutable
internal data class RowDatePhrase(val text: String, val kind: RowDateKind)

/**
 * Whether a row's date phrases step down to the start of its meta line (design-system section 4,
 * vectors `rowDates` in design-tokens-v1.json): when the title takes more lines beside them
 * ([titleLinesBeside]) than with the rest of the trailing cluster alone ([titleLinesAlone]). The
 * lines are counted before the row density's limit. The desktop has the same rule
 * (`src/shared/row-dates.ts` in vicu).
 */
internal fun datesStepDown(titleLinesBeside: Int, titleLinesAlone: Int): Boolean =
    titleLinesBeside > titleLinesAlone

/**
 * A task's date phrases on a row, in order: the due phrase (or, where the view asks for it, the day
 * of the completion), then the time block. A date-only due date on the block's own day is left out,
 * and the block phrase is overdue in its place when that day has passed (contract section 16.4).
 */
internal fun rowDatePhrases(
    due: String,
    start: String?,
    end: String?,
    completedOn: String?,
    context: DateContext,
    today: LocalDate,
    zone: TimeZone,
    format: DateDisplayFormat,
): List<RowDatePhrase> {
    val block = TimeBlocks.blockOf(start, end, zone)
    val dates = block?.let { TimeBlocks.rowDates(due, it, today, zone) }
    val phrases = ArrayList<RowDatePhrase>(2)
    if (completedOn != null) {
        val text = DateDisplay.formatDue(DateContext.LOGBOOK_GROUP, completedOn, today, zone, format)
        if (text.isNotEmpty()) phrases += RowDatePhrase(text, RowDateKind.QUIET)
    } else if (!DateUtils.isNullDate(due) && due.isNotBlank() && dates?.showsDue != false) {
        val text = DateDisplay.formatDue(context, due, today, zone, format)
        val kind = when {
            DateUtils.isOverdue(due, today, zone) -> RowDateKind.OVERDUE
            DateUtils.isToday(due, today, zone) -> RowDateKind.TODAY
            else -> RowDateKind.QUIET
        }
        // A date-only task under its own day header says nothing here.
        if (text.isNotEmpty()) phrases += RowDatePhrase(text, kind)
    }
    if (block != null) {
        val text = DateDisplay.formatBlockRow(block.start.toLocalDateTime(zone), block.end.toLocalDateTime(zone), today, format)
        phrases += RowDatePhrase(text, if (dates?.blockOverdue == true) RowDateKind.OVERDUE else RowDateKind.BLOCK)
    }
    return phrases
}

/** [rowDatePhrases] for the day and clock on screen, worked out again only when one of them changes. */
@Composable
internal fun rememberRowDatePhrases(
    due: String,
    start: String?,
    end: String?,
    completedOn: String?,
    context: DateContext,
): List<RowDatePhrase> {
    // Reading LocalClockDay makes the phrases follow midnight and a change of time zone.
    val day = LocalClockDay.current
    val format = LocalDateFormat.current
    return remember(due, start, end, completedOn, context, day, format) {
        rowDatePhrases(due, start, end, completedOn, context, day.date, day.zone, format)
    }
}

private val RowDateFontSize = 11.sp
private val RowDatePaddingH = 4.dp
private val RowDateGap = 6.dp

/** One date phrase: overdue is the error role on an 8% tint of itself, due today the dueToday colour, a block primary. */
@Composable
internal fun RowDatePhraseText(phrase: RowDatePhrase, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val textColor = when (phrase.kind) {
        RowDateKind.OVERDUE -> scheme.error
        RowDateKind.TODAY -> LocalVicuColors.current.dueToday.color
        RowDateKind.QUIET -> scheme.onSurfaceVariant
        RowDateKind.BLOCK -> scheme.primary
    }
    val fill = if (phrase.kind == RowDateKind.OVERDUE) scheme.error.copy(alpha = 0.08f) else Color.Transparent
    Text(
        text = phrase.text,
        modifier = modifier
            .background(fill, RoundedCornerShape(4.dp))
            .padding(horizontal = RowDatePaddingH, vertical = 1.dp),
        color = textColor,
        fontSize = RowDateFontSize,
        maxLines = 1,
    )
}

/** The phrases side by side, in the trailing cluster or at the start of the meta line. */
@Composable
internal fun RowDatePhrases(phrases: List<RowDatePhrase>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowDateGap),
    ) {
        phrases.forEach { RowDatePhraseText(it) }
    }
}
