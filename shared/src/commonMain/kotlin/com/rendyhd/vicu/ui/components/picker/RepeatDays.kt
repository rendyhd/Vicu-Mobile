package com.rendyhd.vicu.ui.components.picker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.picker_repeat_first
import com.rendyhd.vicu.resources.picker_repeat_first_working_day
import com.rendyhd.vicu.resources.picker_repeat_fourth
import com.rendyhd.vicu.resources.picker_repeat_kind_date
import com.rendyhd.vicu.resources.picker_repeat_kind_weekday
import com.rendyhd.vicu.resources.picker_repeat_kind_working
import com.rendyhd.vicu.resources.picker_repeat_last
import com.rendyhd.vicu.resources.picker_repeat_last_day
import com.rendyhd.vicu.resources.picker_repeat_last_working_day
import com.rendyhd.vicu.resources.picker_repeat_on_heading
import com.rendyhd.vicu.resources.picker_repeat_second
import com.rendyhd.vicu.resources.picker_repeat_shorter_month
import com.rendyhd.vicu.resources.picker_repeat_third
import com.rendyhd.vicu.resources.picker_repeat_weekdays
import com.rendyhd.vicu.resources.picker_repeat_working_day_note
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.RecurrenceAnchor
import com.rendyhd.vicu.util.RecurrenceDraft
import com.rendyhd.vicu.util.RecurrenceMonthKind
import com.rendyhd.vicu.util.RecurrenceUnit
import com.rendyhd.vicu.util.RepeatPatterns
import com.rendyhd.vicu.util.WeekStart
import kotlinx.datetime.isoDayNumber
import org.jetbrains.compose.resources.stringResource

/**
 * The ON part of the Custom repeat screen (contract 27.6): the weekdays of a week repeat, or the
 * three ways a month repeat names its day.
 */
@Composable
internal fun RepeatDays(
    draft: RecurrenceDraft,
    weekStart: WeekStart,
    dateFormat: DateDisplayFormat,
    onDraftChange: (RecurrenceDraft) -> Unit,
) {
    val weekdays = weekStart.weekdays.map { it.isoDayNumber % 7 }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (draft.unit == RecurrenceUnit.WEEKS) {
            // Counted from the completion, the week has no day of its own; a second day sets the days again.
            val dimmed = draft.effectiveAnchor == RecurrenceAnchor.COMPLETION
            val workingWeek = RepeatPatterns.isWorkingWeek(draft.days)
            Row(
                modifier = Modifier.fillMaxWidth().alpha(if (dimmed) 0.4f else 1f),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Heading()
                OptionButton(
                    label = stringResource(Res.string.picker_repeat_weekdays),
                    selected = workingWeek && !dimmed,
                    shape = CircleShape,
                    minHeight = 32.dp,
                    small = true,
                    onClick = { onDraftChange(draft.copy(days = RepeatPatterns.WEEKDAYS.days)) },
                    modifier = Modifier,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().alpha(if (dimmed) 0.4f else 1f),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                for (day in weekdays) {
                    DayButton(
                        label = weekdayShort(day, dateFormat).take(1).uppercase(),
                        name = weekdayLong(day, dateFormat),
                        selected = day in draft.days,
                        several = true,
                        height = 44.dp,
                        onClick = { onDraftChange(draft.toggleDay(day)) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            return@Column
        }

        Heading()
        Row(modifier = Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((kind, label) in listOf(
                RecurrenceMonthKind.DATE to Res.string.picker_repeat_kind_date,
                RecurrenceMonthKind.WEEKDAY to Res.string.picker_repeat_kind_weekday,
                RecurrenceMonthKind.WORKING to Res.string.picker_repeat_kind_working,
            )) {
                OptionButton(
                    label = stringResource(label),
                    selected = draft.monthKind == kind,
                    shape = RoundedCornerShape(12.dp),
                    minHeight = 40.dp,
                    onClick = { onDraftChange(draft.copy(monthKind = kind)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        when (draft.monthKind) {
            RecurrenceMonthKind.DATE -> MonthDates(draft, onDraftChange)
            RecurrenceMonthKind.WEEKDAY -> {
                Row(modifier = Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((week, label) in listOf(
                        1 to Res.string.picker_repeat_first,
                        2 to Res.string.picker_repeat_second,
                        3 to Res.string.picker_repeat_third,
                        4 to Res.string.picker_repeat_fourth,
                        -1 to Res.string.picker_repeat_last,
                    )) {
                        OptionButton(
                            label = stringResource(label),
                            selected = draft.monthWeek == week,
                            shape = RoundedCornerShape(12.dp),
                            minHeight = 44.dp,
                            onClick = { onDraftChange(draft.copy(monthWeek = week)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (day in weekdays) {
                        DayButton(
                            label = weekdayShort(day, dateFormat).take(1).uppercase(),
                            name = weekdayLong(day, dateFormat),
                            selected = draft.monthWeekday == day,
                            height = 44.dp,
                            onClick = { onDraftChange(draft.copy(monthWeekday = day)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            RecurrenceMonthKind.WORKING -> {
                Row(modifier = Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((day, label) in listOf(
                        1 to Res.string.picker_repeat_first_working_day,
                        -1 to Res.string.picker_repeat_last_working_day,
                    )) {
                        OptionButton(
                            label = stringResource(label),
                            selected = draft.monthWorking == day,
                            shape = RoundedCornerShape(16.dp),
                            minHeight = 48.dp,
                            onClick = { onDraftChange(draft.copy(monthWorking = day)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Note(stringResource(Res.string.picker_repeat_working_day_note))
            }
        }
    }
}

/** The dates 1 to 31 in rows of seven, and "Last day" in the rest of the last row. */
@Composable
private fun MonthDates(draft: RecurrenceDraft, onDraftChange: (RecurrenceDraft) -> Unit) {
    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (week in (1..31).chunked(7)) {
            // The gaps are inside the cells, so "Last day" lines up with the columns above it.
            Row(modifier = Modifier.fillMaxWidth()) {
                for (date in week) {
                    DayButton(
                        label = date.toString(),
                        selected = draft.monthDate == date,
                        height = 36.dp,
                        onClick = { onDraftChange(draft.copy(monthDate = date)) },
                        modifier = Modifier.weight(1f).padding(horizontal = 2.dp),
                    )
                }
                if (week.size < 7) {
                    DayButton(
                        label = stringResource(Res.string.picker_repeat_last_day),
                        selected = draft.monthDate == -1,
                        height = 36.dp,
                        onClick = { onDraftChange(draft.copy(monthDate = -1)) },
                        modifier = Modifier.weight(7f - week.size).padding(horizontal = 2.dp),
                    )
                }
            }
        }
    }
    if (draft.monthDate > 28) Note(stringResource(Res.string.picker_repeat_shorter_month))
}

@Composable
private fun Heading() {
    Text(
        text = stringResource(Res.string.picker_repeat_on_heading),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Note(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A day that is filled when picked: a weekday (one of several when [several]) or a date. */
@Composable
private fun DayButton(
    label: String,
    selected: Boolean,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier,
    name: String = label,
    several: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainer,
        contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        modifier = modifier
            .defaultMinSize(minHeight = height)
            .semantics(mergeDescendants = true) {
                contentDescription = name
                if (several) {
                    role = Role.Checkbox
                    toggleableState = ToggleableState(selected)
                } else {
                    role = Role.RadioButton
                    this.selected = selected
                }
            },
    ) {
        Box(modifier = Modifier.defaultMinSize(minHeight = height), contentAlignment = Alignment.Center) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1, textAlign = TextAlign.Center)
        }
    }
}

/** One of a few named choices, outlined when picked: "Working day", "First", "Last working day". */
@Composable
private fun OptionButton(
    label: String,
    selected: Boolean,
    shape: Shape,
    minHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier,
    small: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) scheme.secondaryContainer else scheme.surfaceContainer,
        contentColor = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
        border = if (selected) BorderStroke(1.dp, scheme.primary) else null,
        modifier = modifier
            .semantics {
                role = if (small) Role.Button else Role.RadioButton
                this.selected = selected
            },
    ) {
        Box(modifier = Modifier.defaultMinSize(minHeight = minHeight), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = if (small) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = if (small) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = if (small) 14.dp else 2.dp, vertical = 2.dp),
            )
        }
    }
}
