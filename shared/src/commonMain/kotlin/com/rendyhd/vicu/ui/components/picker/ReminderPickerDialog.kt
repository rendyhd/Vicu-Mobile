package com.rendyhd.vicu.ui.components.picker

import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.i18n.labelText
import com.rendyhd.vicu.i18n.RuleText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_add
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_done
import com.rendyhd.vicu.resources.common_next
import com.rendyhd.vicu.resources.common_remove
import com.rendyhd.vicu.resources.common_save
import com.rendyhd.vicu.resources.picker_reminders_15_min
import com.rendyhd.vicu.resources.picker_reminders_1_day
import com.rendyhd.vicu.resources.picker_reminders_1_hour
import com.rendyhd.vicu.resources.picker_reminders_5_min
import com.rendyhd.vicu.resources.picker_reminders_add
import com.rendyhd.vicu.resources.picker_reminders_at_due
import com.rendyhd.vicu.resources.picker_reminders_at_location
import com.rendyhd.vicu.resources.picker_reminders_change_location
import com.rendyhd.vicu.resources.picker_reminders_needs_due
import com.rendyhd.vicu.resources.picker_reminders_none
import com.rendyhd.vicu.resources.picker_reminders_pick_date
import com.rendyhd.vicu.resources.picker_reminders_quick_add
import com.rendyhd.vicu.resources.picker_reminders_remove_location
import com.rendyhd.vicu.resources.picker_reminders_select_date
import com.rendyhd.vicu.resources.picker_reminders_set_time
import com.rendyhd.vicu.resources.picker_reminders_title
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.domain.model.TaskReminder
import com.rendyhd.vicu.location.PlaceReminder
import com.rendyhd.vicu.location.label
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.shared.LocalIs24Hour
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateUtils
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.ReminderFormat
import com.rendyhd.vicu.util.ReminderPickerStart
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.StringResource
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

private data class RelativeOption(val label: StringResource, val seconds: Long, val relativeTo: String)

private val RELATIVE_OPTIONS = listOf(
    RelativeOption(Res.string.picker_reminders_at_due, 0, "due_date"),
    RelativeOption(Res.string.picker_reminders_5_min, -300, "due_date"),
    RelativeOption(Res.string.picker_reminders_15_min, -900, "due_date"),
    RelativeOption(Res.string.picker_reminders_1_hour, -3600, "due_date"),
    RelativeOption(Res.string.picker_reminders_1_day, -86400, "due_date"),
)

// Where the add or edit of an absolute reminder is. The list dialog stays underneath the pickers.
private const val STEP_LIST = 0
private const val STEP_DATE = 1
private const val STEP_TIME = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderPickerDialog(
    reminders: List<TaskReminder>,
    onAddReminder: (TaskReminder) -> Unit,
    onRemoveReminder: (Int) -> Unit,
    onDismiss: () -> Unit,
    onEditReminder: ((Int, TaskReminder) -> Unit)? = null,
    dueDate: String = "",
    /** The task's location reminder; shown in the list when set. */
    locationReminder: PlaceReminder? = null,
    /** Opens the location reminder dialog; null where a task cannot have one yet (quick add). */
    onLocationClick: (() -> Unit)? = null,
    onRemoveLocation: () -> Unit = {},
) {
    // Relative reminders ("15 min before" etc.) anchor to the due date; without one they'd
    // never fire, so disable them and tell the user why.
    val hasDueDate = dueDate.isNotBlank() && !DateUtils.isNullDate(dueDate)
    val is24Hour = LocalIs24Hour.current
    val dateFormat = LocalDateFormat.current
    var showAddOptions by rememberSaveable { mutableStateOf(false) }
    var step by rememberSaveable { mutableStateOf(STEP_LIST) }
    // The day of the date step (UTC midnight millis, DueDates.datePickerMillis).
    var pickedDateMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    // -1 = adding new, >= 0 = editing existing at that index
    var editingIndex by rememberSaveable { mutableStateOf(-1) }

    // Where the date and time pickers open: on the reminder being edited, else on the next hour.
    var startHour by rememberSaveable { mutableStateOf(12) }
    var startMinute by rememberSaveable { mutableStateOf(0) }

    fun openPickers(existing: String?, index: Int) {
        val start = ReminderPickerStart.of(existing, Clock.System.now(), TimeZone.currentSystemDefault())
        startHour = start.hour
        startMinute = start.minute
        editingIndex = index
        pickedDateMillis = start.dateMillis
        step = STEP_DATE
    }

    fun closePickers() {
        step = STEP_LIST
        pickedDateMillis = null
        editingIndex = -1
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.picker_reminders_title)) },
        text = {
            Column {
                if (locationReminder != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = onLocationClick != null) { onLocationClick?.invoke() }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.Place,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = locationReminder.labelText().text(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onRemoveLocation) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(Res.string.picker_reminders_remove_location),
                                modifier = Modifier.padding(4.dp),
                            )
                        }
                    }
                }
                if (reminders.isEmpty() && locationReminder == null) {
                    Text(
                        stringResource(Res.string.picker_reminders_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 224.dp)) {
                        itemsIndexed(reminders, contentType = { _, _ -> "reminder" }) { index, reminder ->
                            // Tap to edit: only for absolute reminders (a relative one also carries
                            // the server's time in `reminder`).
                            val editable = !reminder.isRelative && reminder.reminder.isNotBlank() && !DateUtils.isNullDate(reminder.reminder)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = editable) { openPickers(reminder.reminder, index) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = RuleText.reminder(reminder, dateFormat).text(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { onRemoveReminder(index) }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = stringResource(Res.string.common_remove),
                                        modifier = Modifier.padding(4.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                if (!showAddOptions) {
                    TextButton(
                        onClick = { showAddOptions = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(Res.string.picker_reminders_add))
                    }
                } else {
                    Text(stringResource(Res.string.picker_reminders_quick_add), style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!hasDueDate) {
                            Text(
                                stringResource(Res.string.picker_reminders_needs_due),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        RELATIVE_OPTIONS.forEach { option ->
                            FilledTonalButton(
                                onClick = {
                                    onAddReminder(
                                        TaskReminder(
                                            relativePeriod = option.seconds,
                                            relativeTo = option.relativeTo,
                                        )
                                    )
                                    showAddOptions = false
                                },
                                enabled = hasDueDate,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(option.label))
                            }
                        }

                        FilledTonalButton(
                            onClick = { openPickers(existing = null, index = -1) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(Res.string.picker_reminders_pick_date))
                        }

                        if (onLocationClick != null) {
                            FilledTonalButton(
                                onClick = {
                                    showAddOptions = false
                                    onLocationClick()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(if (locationReminder == null) Res.string.picker_reminders_at_location else Res.string.picker_reminders_change_location))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.common_done))
            }
        },
        dismissButton = {},
    )

    val pickedMillis = pickedDateMillis
    if (step == STEP_DATE && pickedMillis != null) {
        val pickedDay = DueDates.dateFromDatePickerMillis(pickedMillis)
        DatePickerDialog(
            onDismissRequest = ::closePickers,
            confirmButton = {
                TextButton(onClick = { step = STEP_TIME }) { Text(stringResource(Res.string.common_next)) }
            },
            dismissButton = {
                TextButton(onClick = ::closePickers) { Text(stringResource(Res.string.common_cancel)) }
            },
        ) {
            // Scrolls when the dialog is shorter than the calendar (a phone in landscape).
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, top = 16.dp),
            ) {
                Text(
                    stringResource(Res.string.picker_reminders_select_date),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Text(
                    DateDisplay.formatDayMonthYear(pickedDay, dateFormat),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
                MonthCalendar(
                    selected = pickedDay,
                    onSelect = { pickedDateMillis = DueDates.datePickerMillis(it) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (step == STEP_TIME && pickedMillis != null) {
        val timePickerState = rememberTimePickerState(
            initialHour = startHour,
            initialMinute = startMinute,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = ::closePickers,
            title = { Text(stringResource(Res.string.picker_reminders_set_time)) },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        // The picked day, kept as its UTC midnight
                        val pickedDate = DueDates.dateFromDatePickerMillis(pickedMillis)
                        // Combine with user's picked local time, then convert to UTC for storage
                        val localDateTime = pickedDate.atTime(timePickerState.hour, timePickerState.minute)
                        val iso = localDateTime.toInstant(TimeZone.currentSystemDefault()).toString()
                        val reminder = TaskReminder(reminder = iso)

                        if (editingIndex >= 0 && onEditReminder != null) {
                            onEditReminder(editingIndex, reminder)
                        } else {
                            onAddReminder(reminder)
                        }
                        showAddOptions = false
                        closePickers()
                    },
                ) { Text(stringResource(if (editingIndex >= 0) Res.string.common_save else Res.string.common_add)) }
            },
            dismissButton = {
                TextButton(onClick = ::closePickers) { Text(stringResource(Res.string.common_cancel)) }
            },
        )
    }
}
