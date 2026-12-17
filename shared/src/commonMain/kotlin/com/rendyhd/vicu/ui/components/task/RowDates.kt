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
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.TimeBlocks
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

/** How a date phrase on a row is coloured (design-system sections 1 and 4). */
internal enum class RowDateKind { OVERDUE, TODAY, QUIET, BLOCK }

/** What a date phrase says (design-system section 4); [token] is its name in design-tokens-v1.json. */
internal enum class RowDateForm(val token: String) {
    DAY("day"),
    TIME("time"),
    DAY_AND_TIME("dayAndTime"),
    BLOCK("block"),
}

/** One date phrase of a row: the due phrase, the day it was completed, or the time block. */
@Immutable
internal data class RowDatePhrase(val text: String, val kind: RowDateKind, val form: RowDateForm)

/** Where a row's trailing cluster stands, always right aligned; [token] is its name in design-tokens-v1.json. */
internal enum class ClusterPlace(val token: String) {
    /** At the right end of the title's last line. */
    TITLE("title"),

    /** At the right end of the line under the title: the notes, the meta line or a line of its own. */
    NEXT("next"),
}

/** Whether phrases of these forms say no more than a day or a time, which a title of one line is cut off for. */
internal fun isShortCluster(forms: List<RowDateForm>): Boolean =
    forms.none { it == RowDateForm.DAY_AND_TIME || it == RowDateForm.BLOCK }

/**
 * Where a row's trailing cluster stands (design-system section 4, vectors `rowDates` in
 * design-tokens-v1.json; the desktop has the same rule, `src/shared/row-dates.ts` in vicu). The title
 * takes [lines] lines at the full width [line], without the row density's limit [maxLines], and its
 * last line is [last] wide; the cluster is [cluster] wide, 0 for none, with at least [gap] before it.
 */
internal fun clusterPlace(maxLines: Int, lines: Int, last: Int, line: Int, cluster: Int, gap: Int, short: Boolean): ClusterPlace = when {
    cluster <= 0 -> ClusterPlace.TITLE
    lines <= maxLines && last + gap + cluster <= line -> ClusterPlace.TITLE
    // A row of one title line stays one line: the title is cut off before a day or a time.
    maxLines == 1 && short -> ClusterPlace.TITLE
    else -> ClusterPlace.NEXT
}

/**
 * The form of the phrase [DateDisplay.format] makes for [context] (`rowDates.forms`): [days] is the
 * day counted from today. Null when the context says nothing about such a date.
 */
internal fun rowDateForm(context: DateContext, days: Int, hasTime: Boolean): RowDateForm? = when (context) {
    DateContext.ROW_IN_TODAY -> when {
        days != 0 -> if (hasTime) RowDateForm.DAY_AND_TIME else RowDateForm.DAY
        hasTime -> RowDateForm.TIME
        else -> null
    }
    DateContext.ROW_IN_DAY_GROUP -> if (hasTime) RowDateForm.TIME else null
    DateContext.LOGBOOK_TIME -> RowDateForm.TIME
    DateContext.ROW, DateContext.CHIP -> if (hasTime) RowDateForm.DAY_AND_TIME else RowDateForm.DAY
    else -> RowDateForm.DAY
}

/** [rowDateForm] of a stored date. */
internal fun rowDateForm(context: DateContext, date: String?, today: LocalDate, zone: TimeZone): RowDateForm? {
    val instant = DateUtils.parseIsoDate(date) ?: return null
    val days = today.daysUntil(instant.toLocalDateTime(zone).date)
    return rowDateForm(context, days, hasTime = !DueDates.isDateOnly(instant, zone))
}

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
        if (text.isNotEmpty()) phrases += RowDatePhrase(text, RowDateKind.QUIET, RowDateForm.DAY)
    } else if (!DateUtils.isNullDate(due) && due.isNotBlank() && dates?.showsDue != false) {
        val text = DateDisplay.formatDue(context, due, today, zone, format)
        val kind = when {
            DateUtils.isOverdue(due, today, zone) -> RowDateKind.OVERDUE
            DateUtils.isToday(due, today, zone) -> RowDateKind.TODAY
            else -> RowDateKind.QUIET
        }
        // A date-only task under its own day header says nothing here.
        val form = rowDateForm(context, due, today, zone)
        if (text.isNotEmpty() && form != null) phrases += RowDatePhrase(text, kind, form)
    }
    if (block != null) {
        val text = DateDisplay.formatBlockRow(block.start.toLocalDateTime(zone), block.end.toLocalDateTime(zone), today, format)
        val kind = if (dates?.blockOverdue == true) RowDateKind.OVERDUE else RowDateKind.BLOCK
        phrases += RowDatePhrase(text, kind, RowDateForm.BLOCK)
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

/** The line height of `caption`; without it the phrase takes the title's 24 sp. */
private val RowDateLineHeight = 16.sp

/** The room for the overdue tint on both sides of a phrase's text. */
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
        lineHeight = RowDateLineHeight,
        maxLines = 1,
    )
}

/** The phrases side by side, at the end of the trailing cluster. */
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
