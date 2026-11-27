package com.rendyhd.vicu.ui.screens.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.calendar.CalendarChoice
import com.rendyhd.vicu.calendar.PlanCalendar
import com.rendyhd.vicu.calendar.PlanCalendars
import com.rendyhd.vicu.calendar.rememberCalendarPermission
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.plan_all_day
import com.rendyhd.vicu.resources.plan_calendar_colour_n
import com.rendyhd.vicu.resources.plan_calendar_colour_own
import com.rendyhd.vicu.resources.plan_calendar_colour_title
import com.rendyhd.vicu.resources.plan_calendar_counts_busy
import com.rendyhd.vicu.resources.plan_calendar_hide_choices
import com.rendyhd.vicu.resources.plan_calendar_not_chosen
import com.rendyhd.vicu.resources.plan_calendar_chosen
import com.rendyhd.vicu.resources.plan_calendar_summary_busy
import com.rendyhd.vicu.resources.plan_calendar_summary_busy_only
import com.rendyhd.vicu.resources.plan_calendar_summary_free
import com.rendyhd.vicu.resources.plan_calendar_summary_free_only
import com.rendyhd.vicu.resources.plan_calendar_show_choices
import com.rendyhd.vicu.resources.plan_calendar_show_on_plan
import com.rendyhd.vicu.resources.plan_calendar_busy_only_switch
import com.rendyhd.vicu.resources.plan_calendars_access_allow
import com.rendyhd.vicu.resources.plan_calendars_access_ask
import com.rendyhd.vicu.resources.plan_calendars_access_off
import com.rendyhd.vicu.resources.plan_calendars_intro
import com.rendyhd.vicu.resources.plan_calendars_none
import com.rendyhd.vicu.resources.plan_calendars_on_phone
import com.rendyhd.vicu.resources.plan_calendars_open_settings
import com.rendyhd.vicu.resources.plan_calendars_subtitle
import com.rendyhd.vicu.resources.plan_calendars_title
import com.rendyhd.vicu.resources.plan_event_change
import com.rendyhd.vicu.resources.plan_events_import
import com.rendyhd.vicu.resources.plan_events_new
import com.rendyhd.vicu.resources.plan_events_open
import com.rendyhd.vicu.resources.plan_events_text
import com.rendyhd.vicu.resources.plan_events_title
import com.rendyhd.vicu.resources.plan_two_parts
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.shared.VicuDragHandle
import com.rendyhd.vicu.util.CalendarEvents
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.ListedEvent
import com.rendyhd.vicu.util.PlanEvents
import com.rendyhd.vicu.util.PlannerTimeline
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime
import org.koin.compose.koinInject

/**
 * Your own Events in the Plan gear, by title (contract 20.3), with New event; and the way to the
 * phone's calendars where this platform reads them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanEventsSection(
    onNewEvent: () -> Unit,
    onImport: () -> Unit,
    onOpenEvent: (ListedEvent) -> Unit,
    onOpenCalendars: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val calendars = koinInject<PlanCalendars>()
    val events by calendars.ownEvents.collectAsStateWithLifecycle(emptyList())
    val format = LocalDateFormat.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(stringResource(Res.string.plan_events_title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(
            text = stringResource(Res.string.plan_events_text),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        events.forEach { listed ->
            val event = listed.event
            val time = event.time?.let {
                stringResource(
                    Res.string.plan_two_parts,
                    DateDisplay.formatTime(LocalTime.parse(it), format),
                    PlannerTimeline.formatLength(event.minutes),
                )
            } ?: stringResource(Res.string.plan_all_day)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClickLabel = stringResource(Res.string.plan_event_change)) { onOpenEvent(listed) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Event,
                    contentDescription = null,
                    tint = calendarColor(PlanEvents.MY_EVENTS_COLOR),
                    modifier = Modifier.padding(end = 12.dp).size(18.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(event.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(Res.string.plan_two_parts, time, PlanEvents.repeatText(event.repeat)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 4.dp),
        ) {
            OutlinedButton(onClick = onNewEvent) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(Res.string.plan_events_new), modifier = Modifier.padding(start = 6.dp))
            }
            OutlinedButton(onClick = onImport) {
                Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(Res.string.plan_events_import), modifier = Modifier.padding(start = 6.dp))
            }
        }
        if (onOpenCalendars != null) {
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClickLabel = stringResource(Res.string.plan_events_open)) { onOpenCalendars() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.plan_calendars_title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        stringResource(Res.string.plan_calendars_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
            }
        }
    }
}

/**
 * The phone's calendars (contract 20.9): the permission is asked when this opens, with why; a
 * refusal leaves Events working. Each calendar, grouped by account: shown, colour, counts as busy,
 * Busy only, kept on this device only.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CalendarsSheet(onDismiss: () -> Unit) {
    val calendars = koinInject<PlanCalendars>()
    val scope = rememberCoroutineScope()
    val permission = rememberCalendarPermission { calendars.accessChanged() }
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        calendars.accessChanged()
        if (!permission.granted && !asked) {
            asked = true
            permission.request()
        }
    }
    val list by calendars.phoneCalendars.collectAsStateWithLifecycle(emptyList())
    var open by rememberSaveable { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { VicuDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(Res.string.plan_calendars_title), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(Res.string.plan_calendars_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!permission.granted) {
                Text(
                    text = if (permission.refused) {
                        stringResource(Res.string.plan_calendars_access_off)
                    } else {
                        stringResource(Res.string.plan_calendars_access_ask)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = permission.request) { Text(stringResource(Res.string.plan_calendars_access_allow)) }
                    if (permission.refused) {
                        TextButton(onClick = permission.openSettings) { Text(stringResource(Res.string.plan_calendars_open_settings)) }
                    }
                }
                return@Column
            }
            if (list.isEmpty()) {
                Text(
                    stringResource(Res.string.plan_calendars_none),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            list.groupBy { it.account }.entries.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.key }).forEach { (account, items) ->
                Text(
                    text = account.ifBlank { stringResource(Res.string.plan_calendars_on_phone) },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                )
                items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }).forEach { calendar ->
                    CalendarRow(
                        calendar = calendar,
                        expanded = open == calendar.id,
                        onExpand = { open = if (open == calendar.id) null else calendar.id },
                        onChange = { change -> scope.launch { calendars.setChoice(calendar.id, change) } },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarRow(
    calendar: PlanCalendar,
    expanded: Boolean,
    onExpand: () -> Unit,
    onChange: ((CalendarChoice) -> CalendarChoice) -> Unit,
) {
    val choice = calendar.choice
    val color = calendarColor(calendar.color)
    val showOnPlanDesc = stringResource(Res.string.plan_calendar_show_on_plan, calendar.name)
    val ownColourDesc = stringResource(Res.string.plan_calendar_colour_own)
    val chosenDesc = stringResource(Res.string.plan_calendar_chosen)
    val notChosenDesc = stringResource(Res.string.plan_calendar_not_chosen)
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(
                        onClickLabel = if (expanded) {
                            stringResource(Res.string.plan_calendar_hide_choices)
                        } else {
                            stringResource(Res.string.plan_calendar_show_choices)
                        },
                    ) { onExpand() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.padding(end = 12.dp).size(14.dp).clip(CircleShape).background(color))
                Column(Modifier.weight(1f)) {
                    Text(calendar.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = stringResource(
                            when {
                                choice.countsAsBusy && choice.busyOnly -> Res.string.plan_calendar_summary_busy_only
                                choice.countsAsBusy -> Res.string.plan_calendar_summary_busy
                                choice.busyOnly -> Res.string.plan_calendar_summary_free_only
                                else -> Res.string.plan_calendar_summary_free
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = choice.shown,
                onCheckedChange = { shown -> onChange { it.copy(shown = shown) } },
                modifier = Modifier.semantics { contentDescription = showOnPlanDesc },
            )
        }
        if (expanded) {
            Text(stringResource(Res.string.plan_calendar_colour_title), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                val options = listOfNotNull(calendar.ownColor) + CalendarEvents.CALENDAR_COLORS.filter { it != calendar.ownColor }
                options.forEachIndexed { index, hex ->
                    val isOwn = index == 0 && calendar.ownColor != null
                    val selected = if (isOwn) choice.color == null || choice.color == hex else choice.color == hex
                    val swatch = calendarColor(hex)
                    val swatchDesc = if (isOwn) ownColourDesc else stringResource(Res.string.plan_calendar_colour_n, index + 1)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .selectable(selected = selected, role = Role.RadioButton) {
                                onChange { it.copy(color = if (isOwn) null else hex) }
                            }
                            .semantics {
                                contentDescription = swatchDesc
                                stateDescription = if (selected) chosenDesc else notChosenDesc
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .then(
                                    if (selected) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    }
                }
            }
            ChoiceSwitch(stringResource(Res.string.plan_calendar_counts_busy), choice.countsAsBusy) { on -> onChange { it.copy(countsAsBusy = on) } }
            ChoiceSwitch(stringResource(Res.string.plan_calendar_busy_only_switch), choice.busyOnly) { on -> onChange { it.copy(busyOnly = on) } }
            HorizontalDivider(Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun ChoiceSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}
