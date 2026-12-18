package com.rendyhd.vicu.ui.components.picker

import com.rendyhd.vicu.i18n.RuleText
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_back
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_save
import com.rendyhd.vicu.resources.picker_repeat_anchor_completion
import com.rendyhd.vicu.resources.picker_repeat_anchor_completion_sub
import com.rendyhd.vicu.resources.picker_repeat_anchor_due
import com.rendyhd.vicu.resources.picker_repeat_anchor_due_sub
import com.rendyhd.vicu.resources.picker_repeat_chip_after_done
import com.rendyhd.vicu.resources.picker_repeat_chip_times_left
import com.rendyhd.vicu.resources.picker_repeat_chip_until
import com.rendyhd.vicu.resources.picker_repeat_custom
import com.rendyhd.vicu.resources.picker_repeat_custom_title
import com.rendyhd.vicu.resources.picker_repeat_daily
import com.rendyhd.vicu.resources.picker_repeat_decrease_interval
import com.rendyhd.vicu.resources.picker_repeat_dont_repeat
import com.rendyhd.vicu.resources.picker_repeat_every_days
import com.rendyhd.vicu.resources.picker_repeat_every_heading
import com.rendyhd.vicu.resources.picker_repeat_every_weeks
import com.rendyhd.vicu.resources.picker_repeat_every_years
import com.rendyhd.vicu.resources.picker_repeat_from_heading
import com.rendyhd.vicu.resources.picker_repeat_hint_daily
import com.rendyhd.vicu.resources.picker_repeat_hint_monthly
import com.rendyhd.vicu.resources.picker_repeat_hint_monthly_day
import com.rendyhd.vicu.resources.picker_repeat_hint_weekly
import com.rendyhd.vicu.resources.picker_repeat_hint_weekly_day
import com.rendyhd.vicu.resources.picker_repeat_hint_yearly
import com.rendyhd.vicu.resources.picker_repeat_increase_interval
import com.rendyhd.vicu.resources.picker_repeat_monthly
import com.rendyhd.vicu.resources.picker_repeat_no_due_hint
import com.rendyhd.vicu.resources.picker_repeat_remove
import com.rendyhd.vicu.resources.picker_repeat_summary_completion_day
import com.rendyhd.vicu.resources.picker_repeat_summary_completion_week
import com.rendyhd.vicu.resources.picker_repeat_summary_completion_year
import com.rendyhd.vicu.resources.picker_repeat_summary_every_day
import com.rendyhd.vicu.resources.picker_repeat_summary_every_days
import com.rendyhd.vicu.resources.picker_repeat_summary_every_year
import com.rendyhd.vicu.resources.picker_repeat_summary_every_year_on
import com.rendyhd.vicu.resources.picker_repeat_summary_every_years
import com.rendyhd.vicu.resources.picker_repeat_summary_from_completion
import com.rendyhd.vicu.resources.picker_repeat_summary_from_due
import com.rendyhd.vicu.resources.picker_repeat_title
import com.rendyhd.vicu.resources.picker_repeat_unit_day
import com.rendyhd.vicu.resources.picker_repeat_unit_week
import com.rendyhd.vicu.resources.picker_repeat_unit_year
import com.rendyhd.vicu.resources.picker_repeat_weekly
import com.rendyhd.vicu.resources.picker_repeat_yearly
import com.rendyhd.vicu.resources.picker_repeat_anchor_not_set_days
import com.rendyhd.vicu.resources.picker_repeat_custom_hint_days
import com.rendyhd.vicu.resources.picker_repeat_custom_hint_days_ends
import com.rendyhd.vicu.resources.picker_repeat_due_becomes
import com.rendyhd.vicu.resources.picker_repeat_due_moves
import com.rendyhd.vicu.resources.picker_repeat_every_months
import com.rendyhd.vicu.resources.picker_repeat_every_weekday
import com.rendyhd.vicu.resources.picker_repeat_hint_every_month
import com.rendyhd.vicu.resources.picker_repeat_hint_weekdays
import com.rendyhd.vicu.resources.picker_repeat_last_working_day
import com.rendyhd.vicu.resources.picker_repeat_next
import com.rendyhd.vicu.resources.picker_repeat_unit_months
import com.rendyhd.vicu.resources.pro_repeat_after
import com.rendyhd.vicu.resources.pro_repeat_badge
import com.rendyhd.vicu.resources.pro_repeat_decrease_count
import com.rendyhd.vicu.resources.pro_repeat_ends
import com.rendyhd.vicu.resources.pro_repeat_increase_count
import com.rendyhd.vicu.resources.pro_repeat_last_day
import com.rendyhd.vicu.resources.pro_repeat_never
import com.rendyhd.vicu.resources.pro_repeat_on_date
import com.rendyhd.vicu.resources.pro_repeat_skip_missed
import com.rendyhd.vicu.resources.pro_repeat_skip_missed_completion_hint
import com.rendyhd.vicu.resources.pro_repeat_skip_missed_hint
import com.rendyhd.vicu.resources.pro_repeat_summary_final
import com.rendyhd.vicu.resources.pro_repeat_summary_skips_missed
import com.rendyhd.vicu.resources.pro_repeat_summary_times_total
import com.rendyhd.vicu.resources.pro_repeat_summary_until
import com.rendyhd.vicu.resources.pro_repeat_times_including
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.shared.VicuBottomSheet
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.RECURRENCE_DAY_SECONDS
import com.rendyhd.vicu.util.RECURRENCE_MODE_MONTHLY
import com.rendyhd.vicu.util.RECURRENCE_WEEK_SECONDS
import com.rendyhd.vicu.util.RECURRENCE_YEAR_SECONDS
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.RecurrenceAnchor
import com.rendyhd.vicu.util.RecurrenceChange
import com.rendyhd.vicu.util.RecurrenceDraft
import com.rendyhd.vicu.util.RecurrenceEndKind
import com.rendyhd.vicu.util.RecurrencePreset
import com.rendyhd.vicu.util.RecurrenceUnit
import com.rendyhd.vicu.util.RecurrenceValue
import com.rendyhd.vicu.util.WeekStart
import com.rendyhd.vicu.util.detectPickerPreset
import com.rendyhd.vicu.util.draftFromRecurrence
import com.rendyhd.vicu.util.formatRecurrence
import com.rendyhd.vicu.util.monthlyDay
import com.rendyhd.vicu.util.ordinalDay
import com.rendyhd.vicu.util.parseLocalDateOrNull
import com.rendyhd.vicu.util.presetChange
import com.rendyhd.vicu.util.recurrenceFromDraft
import com.rendyhd.vicu.util.pro.RepeatRule
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Compact chip/row label matching Desktop: e.g. `Weekly`, `Last working day`,
 * `Every 3 days · after done (4 left)` or `Monthly · until Dec 31`.
 */
@Composable
fun formatRecurrenceChipLabel(
    value: RecurrenceValue,
    rule: RepeatRule? = null,
    proOn: Boolean = false,
): String {
    if (!value.isRecurring) return ""
    val clockDay = LocalClockDay.current
    val dateFormat = LocalDateFormat.current

    val base = when {
        value.pattern != null -> patternLabel(value.pattern, dateFormat).text()
        value.repeatMode == RECURRENCE_MODE_MONTHLY -> stringResource(Res.string.picker_repeat_monthly)
        value.repeatAfter == RECURRENCE_DAY_SECONDS -> stringResource(Res.string.picker_repeat_daily)
        value.repeatAfter == RECURRENCE_WEEK_SECONDS -> stringResource(Res.string.picker_repeat_weekly)
        value.repeatAfter == RECURRENCE_YEAR_SECONDS -> stringResource(Res.string.picker_repeat_yearly)
        else -> RuleText.recurrence(RecurrenceValue(value.repeatAfter, 0)).text()
    }

    var label = if (value.fromCompletion && value.repeatAfter > 0L) {
        stringResource(Res.string.picker_repeat_chip_after_done, base)
    } else {
        base
    }

    if (proOn && rule != null) {
        when {
            rule.count != null -> {
                label = stringResource(Res.string.picker_repeat_chip_times_left, label, rule.count)
            }
            rule.until != null -> {
                val parsed = parseLocalDateOrNull(rule.until)
                if (parsed != null) {
                    val formatted = DateDisplay.formatShortMonthDay(parsed, clockDay.date, dateFormat)
                    label = stringResource(Res.string.picker_repeat_chip_until, label, formatted)
                }
            }
        }
    }
    return label
}

/**
 * The repeat picker: the quick list, and behind Custom the days, the interval, where it counts from
 * and (Pro) when it ends. [onSave] gets the repeat with its set days, and the due date when those
 * move it (contract section 27).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurrencePickerSheet(
    current: RecurrenceValue,
    /** The task's due date as it is stored, "" for none. */
    dueDate: String,
    startInCustom: Boolean = false,
    proEnabled: Boolean = false,
    repeatRule: RepeatRule? = null,
    onSave: (RecurrenceChange, RepeatRule?) -> Unit,
    onDismiss: () -> Unit,
) {
    val clockDay = LocalClockDay.current
    val dateFormat = LocalDateFormat.current
    val due = remember(dueDate, clockDay.zone) { DueDates.localDateOf(dueDate, clockDay.zone) }
    val activePreset = remember(current, repeatRule, proEnabled) {
        detectPickerPreset(current, repeatRule, proEnabled)
    }

    var inCustom by remember(startInCustom) { mutableStateOf(startInCustom) }
    var draft by remember(current, repeatRule, clockDay.date, due) {
        mutableStateOf(draftFromRecurrence(current, repeatRule, clockDay.date, due))
    }
    var showUntilCalendar by remember { mutableStateOf(false) }

    VicuBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
        ) {
            if (!inCustom) {
                QuickRecurrenceContent(
                    current = current,
                    activePreset = activePreset,
                    due = due,
                    today = clockDay.date,
                    dateFormat = dateFormat,
                    proEnabled = proEnabled,
                    repeatRule = repeatRule,
                    onPickPreset = { preset ->
                        onSave(presetChange(preset, dueDate, current, clockDay.date, clockDay.zone), repeatRule)
                        onDismiss()
                    },
                    onOpenCustom = {
                        draft = draftFromRecurrence(current, repeatRule, clockDay.date, due)
                        showUntilCalendar = false
                        inCustom = true
                    },
                    onClear = {
                        onSave(RecurrenceChange(RecurrenceValue.NONE), null)
                        onDismiss()
                    },
                )
            } else {
                CustomRecurrenceContent(
                    draft = draft,
                    isRecurring = current.isRecurring,
                    startedInCustom = startInCustom,
                    due = due,
                    today = clockDay.date,
                    weekStart = clockDay.weekStart,
                    dateFormat = dateFormat,
                    proEnabled = proEnabled,
                    showUntilCalendar = showUntilCalendar,
                    onDraftChange = { draft = it },
                    onToggleUntilCalendar = { showUntilCalendar = !showUntilCalendar },
                    onBack = {
                        if (startInCustom) onDismiss() else inCustom = false
                    },
                    onSave = {
                        val result = recurrenceFromDraft(draft, proEnabled, repeatRule, dueDate, clockDay.date, clockDay.zone)
                        onSave(result.change, result.rule)
                        onDismiss()
                    },
                    onRemove = {
                        onSave(RecurrenceChange(RecurrenceValue.NONE), null)
                        onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
private fun QuickRecurrenceContent(
    current: RecurrenceValue,
    activePreset: RecurrencePreset,
    due: LocalDate?,
    today: LocalDate,
    dateFormat: DateDisplayFormat,
    proEnabled: Boolean,
    repeatRule: RepeatRule?,
    onPickPreset: (RecurrencePreset) -> Unit,
    onOpenCustom: () -> Unit,
    onClear: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dailyHint = stringResource(Res.string.picker_repeat_hint_daily)
    val weeklyHint = if (due != null) {
        stringResource(Res.string.picker_repeat_hint_weekly_day, DateDisplay.formatWeekdayLong(due, dateFormat))
    } else {
        stringResource(Res.string.picker_repeat_hint_weekly)
    }
    val monthlyHint = if (due != null) {
        stringResource(Res.string.picker_repeat_hint_monthly_day, ordinalDay(monthlyDay(current, due), dateFormat.localeTag))
    } else {
        stringResource(Res.string.picker_repeat_hint_monthly)
    }
    val yearlyHint = if (due != null) {
        DateDisplay.formatMonthDayNoYear(due, dateFormat)
    } else {
        stringResource(Res.string.picker_repeat_hint_yearly)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.picker_repeat_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
        )
        if (current.isRecurring) {
            TextButton(onClick = onClear) {
                Text(
                    text = stringResource(Res.string.picker_repeat_dont_repeat),
                    color = scheme.error,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    if (current.isRecurring) {
        val currentDraft = remember(current, repeatRule, today, due) {
            draftFromRecurrence(current, repeatRule, today, due)
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = scheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            Text(
                text = draftSummaryText(currentDraft, due, today, dateFormat, proEnabled),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }

    Spacer(modifier = Modifier.height(4.dp))

    val presets = listOf(
        Triple(RecurrencePreset.DAILY, stringResource(Res.string.picker_repeat_daily), dailyHint),
        Triple(
            RecurrencePreset.WEEKDAYS,
            stringResource(Res.string.picker_repeat_every_weekday),
            stringResource(Res.string.picker_repeat_hint_weekdays),
        ),
        Triple(RecurrencePreset.WEEKLY, stringResource(Res.string.picker_repeat_weekly), weeklyHint),
        Triple(RecurrencePreset.MONTHLY, stringResource(Res.string.picker_repeat_monthly), monthlyHint),
        Triple(
            RecurrencePreset.LAST_WORKING_DAY,
            stringResource(Res.string.picker_repeat_last_working_day),
            stringResource(Res.string.picker_repeat_hint_every_month),
        ),
        Triple(RecurrencePreset.YEARLY, stringResource(Res.string.picker_repeat_yearly), yearlyHint),
    )

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        presets.forEach { (preset, label, hint) ->
            val selected = activePreset == preset
            Surface(
                onClick = { onPickPreset(preset) },
                shape = RoundedCornerShape(16.dp),
                color = if (selected) scheme.secondaryContainer else Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        role = Role.RadioButton
                        this.selected = selected
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                        )
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (selected) {
                                scheme.onSecondaryContainer.copy(alpha = 0.85f)
                            } else {
                                scheme.onSurfaceVariant
                            },
                        )
                    }
                    if (selected) {
                        Surface(
                            shape = CircleShape,
                            color = scheme.primaryContainer,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = scheme.onPrimaryContainer,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
        color = scheme.outlineVariant.copy(alpha = 0.6f),
    )

    val customSelected = activePreset == RecurrencePreset.CUSTOM
    val customSub = if (customSelected) {
        formatRecurrenceChipLabel(current, repeatRule, proEnabled)
    } else if (proEnabled) {
        stringResource(Res.string.picker_repeat_custom_hint_days_ends)
    } else {
        stringResource(Res.string.picker_repeat_custom_hint_days)
    }

    Surface(
        onClick = onOpenCustom,
        shape = RoundedCornerShape(16.dp),
        color = if (customSelected) scheme.secondaryContainer else scheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = if (customSelected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = stringResource(Res.string.picker_repeat_custom),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (customSelected) scheme.onSecondaryContainer else scheme.onSurface,
                    )
                    Text(
                        text = customSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (customSelected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = if (customSelected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CustomRecurrenceContent(
    draft: RecurrenceDraft,
    isRecurring: Boolean,
    startedInCustom: Boolean,
    due: LocalDate?,
    today: LocalDate,
    weekStart: WeekStart,
    dateFormat: DateDisplayFormat,
    proEnabled: Boolean,
    showUntilCalendar: Boolean,
    onDraftChange: (RecurrenceDraft) -> Unit,
    onToggleUntilCalendar: () -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onRemove: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val effInterval = draft.effectiveInterval
    val effAnchor = draft.effectiveAnchor

    // Top bar: Back/Cancel | Custom repeat | Save
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onBack,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
            if (!startedInCustom) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = stringResource(if (startedInCustom) Res.string.common_cancel else Res.string.common_back),
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            text = stringResource(Res.string.picker_repeat_custom_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
        )
        Button(
            onClick = onSave,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Text(
                text = stringResource(Res.string.common_save),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Live summary pill (fixed minHeight prevents 1-line vs 2-line jitter)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = draftSummaryText(draft, due, today, dateFormat, proEnabled),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = scheme.onSecondaryContainer,
            )
            val next = draft.nextDays(due, today)
            if (next.isNotEmpty()) {
                SummaryNote(stringResource(Res.string.picker_repeat_next, next.joinToString(" · ") { dayText(it, draft, today, dateFormat) }))
                if (next.first() != due) {
                    SummaryNote(
                        stringResource(
                            if (due != null) Res.string.picker_repeat_due_moves else Res.string.picker_repeat_due_becomes,
                            dayText(next.first(), draft, today, dateFormat),
                        ),
                    )
                }
            } else if (due == null && effAnchor == RecurrenceAnchor.DUE) {
                SummaryNote(stringResource(Res.string.picker_repeat_no_due_hint))
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // 1. Repeat every — full-width 4-column unit bar + steady interval row underneath (zero jump!)
    Text(
        text = stringResource(Res.string.picker_repeat_every_heading),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = scheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(8.dp))

    val units = listOf(
        RecurrenceUnit.DAYS to pluralStringResource(Res.plurals.picker_repeat_unit_day, effInterval),
        RecurrenceUnit.WEEKS to pluralStringResource(Res.plurals.picker_repeat_unit_week, effInterval),
        RecurrenceUnit.MONTHS to pluralStringResource(Res.plurals.picker_repeat_unit_months, effInterval),
        RecurrenceUnit.YEARS to pluralStringResource(Res.plurals.picker_repeat_unit_year, effInterval),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        units.forEach { (unit, label) ->
            val selected = draft.unit == unit
            Surface(
                onClick = { onDraftChange(draft.copy(unit = unit)) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) scheme.primaryContainer else scheme.surfaceContainer,
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        role = Role.RadioButton
                        this.selected = selected
                    },
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    val intervalLabel = when (draft.unit) {
        RecurrenceUnit.DAYS -> pluralStringResource(Res.plurals.picker_repeat_every_days, effInterval, effInterval)
        RecurrenceUnit.WEEKS -> pluralStringResource(Res.plurals.picker_repeat_every_weeks, effInterval, effInterval)
        RecurrenceUnit.MONTHS -> pluralStringResource(Res.plurals.picker_repeat_every_months, effInterval, effInterval)
        RecurrenceUnit.YEARS -> pluralStringResource(Res.plurals.picker_repeat_every_years, effInterval, effInterval)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = scheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = intervalLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurfaceVariant,
            )
            StepperControl(
                value = effInterval,
                enabled = true,
                canDecrease = effInterval > 1,
                canIncrease = effInterval < draft.maxInterval,
                decreaseLabel = stringResource(Res.string.picker_repeat_decrease_interval),
                increaseLabel = stringResource(Res.string.picker_repeat_increase_interval),
                onChange = { next -> onDraftChange(draft.copy(interval = next.coerceIn(1, draft.maxInterval))) },
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // 2. On — the days of a week or month repeat
    if (draft.unit == RecurrenceUnit.WEEKS || draft.unit == RecurrenceUnit.MONTHS) {
        RepeatDays(draft = draft, weekStart = weekStart, dateFormat = dateFormat, onDraftChange = onDraftChange)
        Spacer(modifier = Modifier.height(16.dp))
    }

    // 3. Repeat from — fixed 2-col cards; Completion disables in place with set days (zero jump!)
    Text(
        text = stringResource(Res.string.picker_repeat_from_heading),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = scheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnchorCard(
            title = stringResource(Res.string.picker_repeat_anchor_due),
            subtitle = stringResource(Res.string.picker_repeat_anchor_due_sub),
            selected = effAnchor == RecurrenceAnchor.DUE,
            enabled = true,
            onClick = { onDraftChange(draft.copy(anchor = RecurrenceAnchor.DUE)) },
            modifier = Modifier.weight(1f),
        )
        AnchorCard(
            title = stringResource(Res.string.picker_repeat_anchor_completion),
            subtitle = stringResource(
                if (draft.completionAllowed) Res.string.picker_repeat_anchor_completion_sub else Res.string.picker_repeat_anchor_not_set_days,
            ),
            selected = effAnchor == RecurrenceAnchor.COMPLETION,
            enabled = draft.completionAllowed,
            onClick = { onDraftChange(draft.copy(anchor = RecurrenceAnchor.COMPLETION)) },
            modifier = Modifier.weight(1f),
        )
    }

    if (proEnabled) {
        val catchUpEnabled = effAnchor == RecurrenceAnchor.DUE
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = scheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (catchUpEnabled) 1f else 0.45f)
                .clickable(enabled = catchUpEnabled) {
                    onDraftChange(draft.copy(catchUp = !draft.catchUp))
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(Res.string.pro_repeat_skip_missed),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            if (catchUpEnabled) Res.string.pro_repeat_skip_missed_hint else Res.string.pro_repeat_skip_missed_completion_hint,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = catchUpEnabled && draft.catchUp,
                    enabled = catchUpEnabled,
                    onCheckedChange = { checked -> onDraftChange(draft.copy(catchUp = checked)) },
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 4. Pro Ends
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.pro_repeat_ends),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurfaceVariant,
            )
            Surface(
                shape = CircleShape,
                color = scheme.surfaceContainer,
            ) {
                Text(
                    text = stringResource(Res.string.pro_repeat_badge),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val endChoices = listOf(
            RecurrenceEndKind.NEVER to stringResource(Res.string.pro_repeat_never),
            RecurrenceEndKind.UNTIL to stringResource(Res.string.pro_repeat_on_date),
            RecurrenceEndKind.COUNT to stringResource(Res.string.pro_repeat_after),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            endChoices.forEach { (kind, label) ->
                val selected = draft.ends == kind
                Surface(
                    onClick = { onDraftChange(draft.copy(ends = kind)) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) scheme.secondaryContainer else scheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            role = Role.RadioButton
                            this.selected = selected
                        },
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                }
            }
        }

        if (draft.ends == RecurrenceEndKind.UNTIL) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                onClick = onToggleUntilCalendar,
                shape = RoundedCornerShape(12.dp),
                color = scheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.pro_repeat_last_day),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    Text(
                        text = DateDisplay.formatDayMonthYear(draft.until, dateFormat),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.primary,
                    )
                }
            }
            if (showUntilCalendar) {
                Spacer(modifier = Modifier.height(8.dp))
                MonthCalendar(
                    selected = draft.until,
                    onSelect = { day ->
                        onDraftChange(draft.copy(until = day))
                        onToggleUntilCalendar()
                    },
                )
            }
        }

        if (draft.ends == RecurrenceEndKind.COUNT) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = scheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.pro_repeat_times_including),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    StepperControl(
                        value = draft.count,
                        enabled = true,
                        canDecrease = draft.count > 1,
                        canIncrease = draft.count < 999,
                        decreaseLabel = stringResource(Res.string.pro_repeat_decrease_count),
                        increaseLabel = stringResource(Res.string.pro_repeat_increase_count),
                        onChange = { next -> onDraftChange(draft.copy(count = next.coerceIn(1, 999))) },
                    )
                }
            }
        }
    }

    if (isRecurring) {
        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = onRemove) {
                Text(
                    text = stringResource(Res.string.picker_repeat_remove),
                    color = scheme.error,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun AnchorCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) scheme.secondaryContainer else scheme.surfaceContainer,
        border = if (selected) BorderStroke(1.dp, scheme.primary) else null,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            },
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) {
                    scheme.onSecondaryContainer.copy(alpha = 0.85f)
                } else {
                    scheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StepperControl(
    value: Int,
    enabled: Boolean,
    canDecrease: Boolean,
    canIncrease: Boolean,
    decreaseLabel: String,
    increaseLabel: String,
    onChange: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            onClick = { onChange(value - 1) },
            enabled = enabled && canDecrease,
            shape = CircleShape,
            color = scheme.surfaceContainerHighest,
            modifier = Modifier.size(32.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Remove,
                    contentDescription = decreaseLabel,
                    tint = scheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(28.dp),
        )
        Surface(
            onClick = { onChange(value + 1) },
            enabled = enabled && canIncrease,
            shape = CircleShape,
            color = scheme.surfaceContainerHighest,
            modifier = Modifier.size(32.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = increaseLabel,
                    tint = scheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** A line under the summary's sentence: the next dates, where the due date goes. */
@Composable
private fun SummaryNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.padding(top = 3.dp),
    )
}

/** "Thu, Dec 31"; the next dates are months apart at most, so only a yearly repeat names another year. */
private fun dayText(day: LocalDate, draft: RecurrenceDraft, today: LocalDate, dateFormat: DateDisplayFormat): String =
    DateDisplay.formatWeekdayDate(day, if (draft.unit == RecurrenceUnit.YEARS) today else day, dateFormat)

@Composable
private fun draftSummaryText(
    draft: RecurrenceDraft,
    due: LocalDate?,
    today: LocalDate,
    dateFormat: DateDisplayFormat,
    proEnabled: Boolean,
): String {
    val effInterval = draft.effectiveInterval
    val effAnchor = draft.effectiveAnchor

    var sentence = if (effAnchor == RecurrenceAnchor.COMPLETION) {
        val interval = when (draft.unit) {
            RecurrenceUnit.YEARS -> pluralStringResource(Res.plurals.picker_repeat_summary_completion_year, effInterval, effInterval)
            RecurrenceUnit.WEEKS -> pluralStringResource(Res.plurals.picker_repeat_summary_completion_week, effInterval, effInterval)
            else -> pluralStringResource(Res.plurals.picker_repeat_summary_completion_day, effInterval, effInterval)
        }
        stringResource(Res.string.picker_repeat_summary_from_completion, interval)
    } else {
        val pattern = draft.pattern
        val frequency = when {
            pattern != null -> patternSentence(pattern, dateFormat).text()
            draft.unit == RecurrenceUnit.DAYS -> if (effInterval == 1) {
                stringResource(Res.string.picker_repeat_summary_every_day)
            } else {
                stringResource(Res.string.picker_repeat_summary_every_days, effInterval)
            }
            else -> if (due != null && effInterval == 1) {
                stringResource(
                    Res.string.picker_repeat_summary_every_year_on,
                    DateDisplay.formatMonthDayNoYear(due, dateFormat),
                )
            } else if (effInterval == 1) {
                stringResource(Res.string.picker_repeat_summary_every_year)
            } else {
                stringResource(Res.string.picker_repeat_summary_every_years, effInterval)
            }
        }
        stringResource(Res.string.picker_repeat_summary_from_due, frequency)
    }

    if (proEnabled) {
        when (draft.ends) {
            RecurrenceEndKind.UNTIL -> {
                val formatted = DateDisplay.formatShortMonthDay(draft.until, today, dateFormat)
                sentence += stringResource(Res.string.pro_repeat_summary_until, formatted)
            }
            RecurrenceEndKind.COUNT -> {
                val count = draft.count.coerceIn(1, 999)
                sentence += if (count == 1) {
                    stringResource(Res.string.pro_repeat_summary_final)
                } else {
                    stringResource(Res.string.pro_repeat_summary_times_total, count)
                }
            }
            RecurrenceEndKind.NEVER -> Unit
        }
        if (effAnchor == RecurrenceAnchor.DUE && draft.catchUp) {
            sentence += " · ${stringResource(Res.string.pro_repeat_summary_skips_missed)}"
        }
    }

    return sentence
}
