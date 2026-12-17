package com.rendyhd.vicu.ui.components.picker

import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_done
import com.rendyhd.vicu.resources.common_none
import com.rendyhd.vicu.resources.common_ok
import com.rendyhd.vicu.resources.picker_when_choice_description
import com.rendyhd.vicu.resources.picker_when_clear
import com.rendyhd.vicu.resources.picker_when_custom
import com.rendyhd.vicu.resources.picker_when_field
import com.rendyhd.vicu.resources.picker_when_not_found
import com.rendyhd.vicu.resources.picker_when_placeholder
import com.rendyhd.vicu.resources.picker_when_set_time
import com.rendyhd.vicu.resources.picker_when_time
import com.rendyhd.vicu.resources.picker_when_title
import com.rendyhd.vicu.ui.components.shared.LocalWhenChoices
import com.rendyhd.vicu.util.WhenChoices
import com.rendyhd.vicu.ui.screens.taskentry.dayChoiceHint
import com.rendyhd.vicu.util.DateUtils
import com.rendyhd.vicu.util.DateDisplay
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.shared.LocalIs24Hour
import com.rendyhd.vicu.ui.components.shared.VicuBottomSheet
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.SystemTimeSource
import com.rendyhd.vicu.util.WhenLogic
import com.rendyhd.vicu.util.WhenValue
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toLocalDateTime
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.when_choices_move_by
import com.rendyhd.vicu.resources.when_choices_move_by_step
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.i18n.text

/**
 * The When sheet (design review card 3.4b), the Android counterpart of the desktop When panel:
 * a text field read by the quick-add parser, the quick choices, a month calendar whose weeks start
 * on the account's week start ([MonthCalendar]) and a row of times. A quick choice or Done finishes; the calendar and the time chips only change the value,
 * and the text follows them. The rules live in [WhenLogic]. A day without a time becomes a
 * date-only due date (local 23:59:59, see [DueDates]).
 *
 * [onDateSelected] gets the due date as the ISO instant the task stores; [onClearDate] is offered
 * when [currentDate] holds a date, or with [allowClear]: a selection opens without a date (its tasks
 * have different ones) and must still be able to clear them all, as on the desktop.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WhenSheet(
    currentDate: String?,
    onDateSelected: (String) -> Unit,
    onClearDate: () -> Unit,
    onDismiss: () -> Unit,
    allowClear: Boolean = false,
) {
    val clockDay = LocalClockDay.current
    val zone = clockDay.zone
    val today = clockDay.date
    val fmt = LocalDateFormat.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initial = remember { WhenLogic.valueOfDue(currentDate, zone) }
    var selected by remember { mutableStateOf(initial) }
    // What the text reads as while the user types: shown in the calendar and the time chips, and
    // taken over by Done (or the keyboard's Done).
    var typed by remember { mutableStateOf<WhenValue?>(null) }
    var text by remember { mutableStateOf(WhenLogic.text(initial, today, fmt)) }
    var showCustomTime by remember { mutableStateOf(false) }
    val shown = typed ?: selected

    fun close(after: () -> Unit = {}) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            after()
            onDismiss()
        }
    }

    fun finish(value: WhenValue) {
        val due = WhenLogic.dueOf(value, zone)
        close { if (due != null) onDateSelected(due.toString()) }
    }

    /** A value picked by hand: the text follows it. */
    fun apply(value: WhenValue) {
        typed = null
        selected = value
        text = WhenLogic.text(value, today, fmt)
    }

    val typedReadsNothing = typed == null && text.isNotBlank() && text != WhenLogic.text(selected, today, fmt)

    VicuBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().imePadding().navigationBarsPadding()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(Res.string.picker_when_title), style = MaterialTheme.typography.titleMedium)

                OutlinedTextField(
                    value = text,
                    onValueChange = { raw ->
                        text = raw
                        val now = SystemTimeSource.now().toLocalDateTime(zone)
                        typed = WhenLogic.parseText(raw, now, zone, previous = selected.date, weekStart = clockDay.weekStart)?.value
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(Res.string.picker_when_field)) },
                    placeholder = { Text(stringResource(Res.string.picker_when_placeholder)) },
                    singleLine = true,
                    isError = typedReadsNothing,
                    supportingText = {
                        val value = typed
                        when {
                            value != null && text != WhenLogic.text(value, today, fmt) ->
                                Text(WhenLogic.text(value, today, fmt))
                            typedReadsNothing -> Text(stringResource(Res.string.picker_when_not_found))
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { typed?.let(::finish) }),
                )

                // The account's day choices (contract section 23.2); a choice with its own time
                // sets it, the others keep the time shown.
                val whenChoices = LocalWhenChoices.current
                val dayChoices = remember(today, clockDay.weekStart, whenChoices) {
                    val now = SystemTimeSource.now().toLocalDateTime(zone)
                    WhenChoices.days(whenChoices.days, now, whenChoices.times, clockDay.weekStart)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (pair in dayChoices.chunked(2)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            for (choice in pair) {
                                QuickChoiceButton(
                                    label = choice.id.labelText().text(),
                                    hint = dayChoiceHint(choice, fmt),
                                    onClick = {
                                        val time = choice.time
                                        finish(if (time != null) WhenValue(choice.date, time) else WhenLogic.withDate(shown, choice.date))
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                // Move by (23.3): only for a task that has a date, counted from the stored due
                // day or from today when that is earlier; the clock time stays.
                val storedDue = remember(currentDate) { DateUtils.parseIsoDate(currentDate) }
                if (initial.date != null && storedDue != null && whenChoices.moveBy.isNotEmpty()) {
                    Text(stringResource(Res.string.when_choices_move_by), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (step in whenChoices.moveBy) {
                            val day = WhenChoices.moveDay(initial.date, step, today)
                            AssistChip(
                                onClick = {
                                    val moved = WhenChoices.moveBy(storedDue, step, today, zone)
                                    close { onDateSelected(moved.toString()) }
                                },
                                label = { Text(stringResource(Res.string.when_choices_move_by_step, step.labelText().text(), DateDisplay.formatWeekdayDay(day, fmt))) },
                            )
                        }
                    }
                }

                // The calendar shows the value (a quick choice or typed text moves it); a tap on a
                // day picks it and keeps the time.
                MonthCalendar(
                    selected = shown.date,
                    onSelect = { picked -> if (picked != shown.date) apply(WhenLogic.withDate(shown, picked)) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(stringResource(Res.string.picker_when_time), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val namedTimes = whenChoices.times
                val timeIsPreset = shown.time != null && namedTimes.any { it.time == shown.time }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    FilterChip(
                        selected = shown.time == null,
                        onClick = { apply(WhenLogic.withTime(shown, null, today)) },
                        label = { Text(stringResource(Res.string.common_none)) },
                    )
                    for (timeOfDay in namedTimes) {
                        FilterChip(
                            selected = shown.time == timeOfDay.time,
                            onClick = { apply(WhenLogic.withTime(shown, timeOfDay.time, today)) },
                            label = { Text(timeOfDayLabel(timeOfDay, fmt)) },
                        )
                    }
                    FilterChip(
                        selected = shown.time != null && !timeIsPreset,
                        onClick = { showCustomTime = true },
                        label = {
                            Text(shown.time?.takeIf { !timeIsPreset }?.let { WhenLogic.timeLabel(it, fmt) } ?: stringResource(Res.string.picker_when_custom))
                        },
                    )
                }
            }

            // Pinned under the scrolling content so Done is always in reach.
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (initial.date != null || allowClear) {
                    TextButton(onClick = { close(onClearDate) }) {
                        Text(stringResource(Res.string.picker_when_clear), color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = { if (shown.date != null) finish(shown) else close() }) {
                    Text(stringResource(Res.string.common_done))
                }
            }
        }
    }

    if (showCustomTime) {
        CustomTimeDialog(
            initial = shown.time ?: LocalTime(9, 0),
            onPick = { time ->
                showCustomTime = false
                apply(WhenLogic.withTime(shown, time, today))
            },
            onDismiss = { showCustomTime = false },
        )
    }
}

@Composable
private fun QuickChoiceButton(
    label: String,
    hint: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val described = stringResource(Res.string.picker_when_choice_description, label, hint)
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) { contentDescription = described },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CustomTimeDialog(initial: LocalTime, onPick: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = LocalIs24Hour.current,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.picker_when_set_time)) },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onPick(LocalTime(state.hour, state.minute)) }) { Text(stringResource(Res.string.common_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } },
    )
}
