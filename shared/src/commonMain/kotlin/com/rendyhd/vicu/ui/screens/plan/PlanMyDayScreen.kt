package com.rendyhd.vicu.ui.screens.plan

import com.rendyhd.vicu.data.repository.otherModeOf

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.permission.NotificationPermissionCoordinator
import com.rendyhd.vicu.ui.components.assistant.dashedOutline
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.shared.VicuDragHandle
import com.rendyhd.vicu.ui.navigation.ScreenReady
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DraftBlock
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.LeftoverAction
import com.rendyhd.vicu.util.PlanDay
import com.rendyhd.vicu.util.PlannerNudge
import com.rendyhd.vicu.util.PlannerTimeline
import com.rendyhd.vicu.util.TimeBlocks
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_back
import com.rendyhd.vicu.resources.common_done
import com.rendyhd.vicu.resources.plan_day_accept
import com.rendyhd.vicu.resources.plan_day_action_desc
import com.rendyhd.vicu.resources.plan_day_any_time
import com.rendyhd.vicu.resources.plan_day_arrange
import com.rendyhd.vicu.resources.plan_day_arrange_note
import com.rendyhd.vicu.resources.plan_day_arrange_note_kept
import com.rendyhd.vicu.resources.plan_day_ask_again
import com.rendyhd.vicu.resources.plan_day_asking
import com.rendyhd.vicu.resources.plan_day_assistant_desc
import com.rendyhd.vicu.resources.plan_day_assistant_order
import com.rendyhd.vicu.resources.plan_day_coming_up
import com.rendyhd.vicu.resources.plan_day_draft_line
import com.rendyhd.vicu.resources.plan_day_exit
import com.rendyhd.vicu.resources.plan_day_first_free
import com.rendyhd.vicu.resources.plan_day_free_hours
import com.rendyhd.vicu.resources.plan_day_free_hours_now
import com.rendyhd.vicu.resources.plan_day_give_time
import com.rendyhd.vicu.resources.plan_day_give_time_desc
import com.rendyhd.vicu.resources.plan_day_inbox
import com.rendyhd.vicu.resources.plan_day_leftovers_note
import com.rendyhd.vicu.resources.plan_day_length_desc
import com.rendyhd.vicu.resources.plan_day_meter_line
import com.rendyhd.vicu.resources.plan_day_meter_tasks
import com.rendyhd.vicu.resources.plan_day_move
import com.rendyhd.vicu.resources.plan_day_move_to
import com.rendyhd.vicu.resources.plan_day_move_to_reason
import com.rendyhd.vicu.resources.plan_day_next
import com.rendyhd.vicu.resources.plan_day_no_date
import com.rendyhd.vicu.resources.plan_day_no_slot
import com.rendyhd.vicu.resources.plan_day_no_time
import com.rendyhd.vicu.resources.plan_day_no_time_desc
import com.rendyhd.vicu.resources.plan_day_no_time_today
import com.rendyhd.vicu.resources.plan_day_no_time_tomorrow
import com.rendyhd.vicu.resources.plan_day_none
import com.rendyhd.vicu.resources.plan_day_added
import com.rendyhd.vicu.resources.plan_day_add_more
import com.rendyhd.vicu.resources.plan_day_find
import com.rendyhd.vicu.resources.plan_day_nothing_found
import com.rendyhd.vicu.resources.plan_day_found
import com.rendyhd.vicu.resources.plan_day_nothing_more
import com.rendyhd.vicu.resources.plan_day_found_in
import com.rendyhd.vicu.resources.plan_day_show_more
import com.rendyhd.vicu.resources.plan_day_list_no_date
import com.rendyhd.vicu.resources.plan_day_list_next_seven
import com.rendyhd.vicu.resources.plan_day_list_project
import com.rendyhd.vicu.resources.plan_day_nothing_left
import com.rendyhd.vicu.resources.plan_day_nothing_yet
import com.rendyhd.vicu.resources.plan_day_nudge
import com.rendyhd.vicu.resources.plan_day_over
import com.rendyhd.vicu.resources.plan_day_planned_today
import com.rendyhd.vicu.resources.plan_day_planned_tomorrow
import com.rendyhd.vicu.resources.plan_day_earlier
import com.rendyhd.vicu.resources.plan_day_later
import com.rendyhd.vicu.resources.plan_day_ready_summary
import com.rendyhd.vicu.resources.plan_day_remind
import com.rendyhd.vicu.resources.plan_day_step_arrange
import com.rendyhd.vicu.resources.plan_day_step_choose
import com.rendyhd.vicu.resources.plan_day_step_leftovers
import com.rendyhd.vicu.resources.plan_day_step_ready
import com.rendyhd.vicu.resources.plan_day_step_of
import com.rendyhd.vicu.resources.plan_day_suggested
import com.rendyhd.vicu.resources.plan_day_title
import com.rendyhd.vicu.resources.plan_day_today
import com.rendyhd.vicu.resources.plan_day_tomorrow
import com.rendyhd.vicu.resources.plan_day_undo_all
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.resources.plan_day_apply_suggestions
import com.rendyhd.vicu.util.PlanEvents
import com.rendyhd.vicu.util.parseHexColor
import kotlinx.coroutines.delay
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

private val ChipShape = RoundedCornerShape(8.dp)
private val RowShape = RoundedCornerShape(10.dp)

/** The name of the day a session plans, as a heading. */
@Composable
private fun sessionDayName(day: LocalDate, today: LocalDate): String =
    stringResource(if (day == today) Res.string.plan_day_today else Res.string.plan_day_tomorrow)

private val PlanStepNames: List<StringResource> = listOf(
    Res.string.plan_day_step_leftovers,
    Res.string.plan_day_step_choose,
    Res.string.plan_day_step_arrange,
    Res.string.plan_day_step_ready,
)

/**
 * Plan my day on a phone (design M5, contract 14.10): the same four steps as the desktop, one at a
 * time, and every one works with taps. Arrange is the timeline with the draft on it; a dashed block
 * is tapped to move it, change its length or leave it without a time.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanMyDayScreen(
    onClose: () -> Unit = {},
    onTaskClick: (Long) -> Unit = {},
    viewModel: PlanMyDayViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ScreenReady(!state.isLoading)
    LaunchedEffect(viewModel) { viewModel.plannerOff.collect { off -> if (off) onClose() } }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.step == STEP_CHOOSE || state.step == STEP_ARRANGE,
    ) {
        viewModel.setStep(state.step - 1)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.plan_day_title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.plan_day_exit))
                    }
                },
                actions = {
                    if (state.assistantReady) AssistantSwitch(state.assistantOn, viewModel::setAssistantOn)
                },
            )
        },
        bottomBar = {
            if (state.step < STEP_READY) {
                SessionButtons(
                    step = state.step,
                    busy = state.accepting,
                    onBack = { viewModel.setStep(state.step - 1) },
                    onNext = { if (state.step == STEP_ARRANGE) viewModel.accept() else viewModel.setStep(state.step + 1) },
                )
            }
        },
    ) { padding ->
        // The keyboard takes its room from the page and the buttons stay under it: above it they
        // left a short screen no room for what "Add more" found. The bars' own room is said to be
        // taken, so the keyboard's is not added on top of the buttons' once more.
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            SessionHeader(state, viewModel::setDay)
            when (state.step) {
                STEP_LEFTOVERS -> LeftoversStep(state, viewModel)
                STEP_CHOOSE -> ChooseStep(state, viewModel)
                STEP_ARRANGE -> ArrangeStep(state, viewModel, onTaskClick)
                else -> ReadyStep(state, viewModel, onClose)
            }
        }
    }
}

/** The suggestions' switch: on while Ask is set up, off sends and shows nothing. */
@Composable
private fun AssistantSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val description = stringResource(Res.string.plan_day_assistant_desc)
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = description }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(6.dp))
        Switch(checked = on, onCheckedChange = null)
    }
}

@Composable
private fun SessionHeader(state: PlanMyDayUiState, onDay: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (0 until PLAN_STEP_COUNT).forEach { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (index <= state.step) colors.primary else colors.outlineVariant),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(
                    Res.string.plan_day_step_of,
                    state.step + 1,
                    PLAN_STEP_COUNT,
                    stringResource(PlanStepNames[state.step]),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            listOf(Res.string.plan_day_today, Res.string.plan_day_tomorrow).forEachIndexed { offset, labelRes ->
                val label = stringResource(labelRes)
                val selected = state.day != null && state.today != null &&
                    state.day == state.today.plus(offset, DateTimeUnit.DAY)
                val enabled = state.step <= STEP_CHOOSE
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .widthIn(min = 48.dp)
                        .selectable(selected = selected, enabled = enabled, role = Role.RadioButton) { onDay(offset) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            selected -> colors.onPrimaryContainer
                            enabled -> colors.onSurfaceVariant
                            else -> colors.onSurfaceVariant.copy(alpha = 0.6f)
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) colors.primaryContainer else Color.Transparent)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionButtons(step: Int, busy: Boolean, onBack: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (step > STEP_LEFTOVERS) {
            OutlinedButton(onClick = onBack, enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.common_back))
            }
        }
        Button(onClick = onNext, enabled = !busy, modifier = Modifier.weight(2f).heightIn(min = 48.dp)) {
            Text(stringResource(listOf(Res.string.plan_day_next, Res.string.plan_day_arrange, Res.string.plan_day_accept)[step]))
        }
    }
}

// --- Small parts -----------------------------------------------------------------------------------

/** A choice: 48 dp to the finger, a 32 dp chip to the eye, dashed while it is the assistant's. */
@Composable
private fun PlanChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    suggested: Boolean = false,
    selected: Boolean = false,
    leadingSpark: Boolean = false,
    description: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 32.dp)
                .dashedOutline(colors.primary, suggested)
                .then(
                    when {
                        selected -> Modifier.clip(ChipShape).background(colors.primaryContainer)
                        suggested -> Modifier
                        else -> Modifier.border(BorderStroke(1.dp, colors.outlineVariant), ChipShape)
                    },
                )
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingSpark) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp), tint = colors.primary)
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    selected -> colors.onPrimaryContainer
                    suggested -> colors.primary
                    else -> colors.onSurface
                },
                maxLines = 1,
            )
        }
    }
}

/** Why the assistant says so. */
@Composable
private fun WhyLine(text: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.Top) {
        Icon(
            Icons.Outlined.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.padding(top = 2.dp).size(12.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun GroupHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp),
    )
}

/** A task's project and due date. */
@Composable
private fun TaskMeta(task: Task, state: PlanMyDayUiState) {
    val colors = MaterialTheme.colorScheme
    val clock = LocalClockDay.current
    val format = LocalDateFormat.current
    val project = state.projects[task.projectId]
    val due = DateDisplay.formatDue(DateContext.ROW, task.dueDate, clock.date, clock.zone, format)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (project != null) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(parseHexColor(project.hexColor) ?: colors.onSurfaceVariant),
            )
            Text(
                text = project.title,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (due.isNotEmpty()) {
            Text(
                text = due,
                style = MaterialTheme.typography.bodySmall,
                color = if (DueDates.isOverdue(task.dueDate, clock.date, clock.zone)) colors.error else colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

// --- Step 1: Leftovers -----------------------------------------------------------------------------

private val LeftoverButtons = listOf(
    LeftoverAction.TODAY to Res.string.plan_day_today,
    LeftoverAction.TOMORROW to Res.string.plan_day_tomorrow,
    LeftoverAction.NO_DATE to Res.string.plan_day_no_date,
    LeftoverAction.DONE to Res.string.common_done,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LeftoversStep(state: PlanMyDayUiState, viewModel: PlanMyDayViewModel) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "note") {
            Text(
                text = stringResource(Res.string.plan_day_leftovers_note),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        if (state.assistantActive && state.asking) {
            item(key = "asking") {
                Text(
                    text = stringResource(Res.string.plan_day_asking),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        if (state.assistantActive && state.suggestedLeftovers.size > 1) {
            item(key = "apply") {
                PlanChip(
                    text = pluralStringResource(
                        Res.plurals.plan_day_apply_suggestions,
                        state.suggestedLeftovers.size,
                        state.suggestedLeftovers.size,
                    ),
                    onClick = viewModel::applySuggestions,
                    suggested = true,
                    leadingSpark = true,
                )
            }
        }
        if (state.leftoverRows.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = stringResource(Res.string.plan_day_nothing_left),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                )
            }
        }
        items(state.leftoverRows, key = { it.task.id }) { row ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (row.handled != null) 0.6f else 1f)
                    .border(1.dp, colors.outlineVariant, RowShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = row.task.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                TaskMeta(row.task, state)
                if (!row.reason.isNullOrEmpty()) WhyLine(row.reason)
                if (row.handled != null) {
                    Text(row.handled.text(), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        LeftoverButtons.forEach { (action, labelRes) ->
                            val label = stringResource(labelRes)
                            PlanChip(
                                text = label,
                                onClick = { viewModel.doLeftover(row.task, action) },
                                suggested = row.action == action,
                                description = stringResource(Res.string.plan_day_action_desc, label, row.task.title),
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- Step 2: Choose --------------------------------------------------------------------------------

@Composable
private fun ChooseStep(state: PlanMyDayUiState, viewModel: PlanMyDayViewModel) {
    val colors = MaterialTheme.colorScheme
    val day = state.day ?: return
    val today = state.today ?: return
    val name = sessionDayName(day, today)
    val suggestedIds = state.suggestedAdds.mapTo(HashSet()) { it.first.id }
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        item(key = "meter") { Meter(state, viewModel) }

        item(key = "day-heading") { GroupHeading(name) }
        if (state.onDay.isEmpty()) {
            item(key = "day-empty") {
                Text(
                    text = stringResource(Res.string.plan_day_nothing_yet),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
        candidates("day", state.onDay, state, viewModel, reasons = true)

        if (state.suggestedAdds.isNotEmpty()) {
            item(key = "suggested-heading") { GroupHeading(stringResource(Res.string.plan_day_suggested)) }
            items(state.suggestedAdds, key = { "suggested-${it.first.id}" }) { (task, pick) ->
                CandidateRow(task, state, viewModel, suggested = true, reason = pick.reason)
            }
        }

        val inbox = state.inbox.filter { it.id !in suggestedIds }
        if (inbox.isNotEmpty()) {
            item(key = "inbox-heading") { GroupHeading(stringResource(Res.string.plan_day_inbox)) }
            candidates("inbox", inbox, state, viewModel)
        }

        val comingUp = state.comingUp.filter { it.id !in suggestedIds }
        if (comingUp.isNotEmpty()) {
            item(key = "coming-heading") { GroupHeading(stringResource(Res.string.plan_day_coming_up)) }
            candidates("coming", comingUp, state, viewModel)
        }

        if (state.added.isNotEmpty()) {
            item(key = "added-heading") { GroupHeading(stringResource(Res.string.plan_day_added)) }
            candidates("added", state.added, state, viewModel)
        }

        addMore(state, viewModel, name, listState)
    }
}

/** Add more (contract 14.10): a list to pick, or tasks found by title, ten at a time. */
private fun LazyListScope.addMore(
    state: PlanMyDayUiState,
    viewModel: PlanMyDayViewModel,
    dayName: String,
    listState: LazyListState,
) {
    val finding = state.find.isNotBlank()
    item(key = "add-more-heading") { GroupHeading(stringResource(Res.string.plan_day_add_more)) }
    item(key = "add-more-find") {
        // While the field has the focus, "Add more" goes to the top of the list: when the field is
        // tapped, when a search starts, and each time the list gets shorter, which is the keyboard
        // taking its room. The keyboard comes a moment after the focus, and comes back to a field
        // that kept the focus, so going by the focus alone left what was found under the field and
        // out of view. A list that gets taller is left where it is: the keyboard went away.
        var focused by remember { mutableStateOf(false) }
        LaunchedEffect(focused, finding) {
            if (!focused) return@LaunchedEffect
            suspend fun headingToTop() {
                // The heading is the item just above the field.
                val fieldItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "add-more-find" }
                if (fieldItem != null) listState.scrollToItem(fieldItem.index - 1)
            }
            headingToTop()
            var height = listState.layoutInfo.viewportSize.height
            snapshotFlow { listState.layoutInfo.viewportSize.height }.collect { now ->
                if (now < height) headingToTop()
                height = now
            }
        }
        DrawerField(
            value = state.find,
            onValueChange = viewModel::setFind,
            placeholder = stringResource(Res.string.plan_day_find),
            modifier = Modifier.padding(top = 4.dp).onFocusChanged { focused = it.isFocused },
            onClear = if (finding) ({ viewModel.setFind("") }) else null,
        )
    }
    if (!finding) {
        item(key = "add-more-lists") { AddFromChips(state, viewModel::setAddFrom) }
    } else {
        item(key = "add-more-found") {
            val count = state.addMore.size + state.addMoreLeft
            Text(
                text = if (count == 0) {
                    stringResource(Res.string.plan_day_nothing_found)
                } else {
                    pluralStringResource(Res.plurals.plan_day_found, count, count)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
    if (!finding && state.addFrom != null && state.addMore.isEmpty()) {
        item(key = "add-more-empty") {
            Text(
                text = stringResource(Res.string.plan_day_nothing_more),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
        }
    }
    items(state.addMore, key = { "more-${it.id}" }) { task ->
        val group = state.addMoreIn[task.id]
        val note = when (group) {
            ChooseGroup.ON_DAY -> stringResource(Res.string.plan_day_found_in, dayName)
            ChooseGroup.INBOX -> stringResource(Res.string.plan_day_found_in, stringResource(Res.string.plan_day_inbox))
            ChooseGroup.COMING_UP -> stringResource(Res.string.plan_day_found_in, stringResource(Res.string.plan_day_coming_up))
            null -> null
        }
        CandidateRow(task, state, viewModel, note = note)
    }
    if (state.addMoreLeft > 0) {
        item(key = "add-more-show") {
            val next = minOf(PlanDay.ADD_MORE_PAGE, state.addMoreLeft)
            TextButton(onClick = viewModel::showMore, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(pluralStringResource(Res.plurals.plan_day_show_more, state.addMoreLeft, next, state.addMoreLeft))
            }
        }
    }
}

/** Add more's lists: No date, Next 7 days and a project. A second tap on the picked one puts it away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddFromChips(state: PlanMyDayUiState, onPick: (AddFrom?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val from = state.addFrom
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = from == AddFrom.NoDate,
            onClick = { onPick(AddFrom.NoDate) },
            label = { Text(stringResource(Res.string.plan_day_list_no_date)) },
        )
        FilterChip(
            selected = from == AddFrom.NextSeven,
            onClick = { onPick(AddFrom.NextSeven) },
            label = { Text(stringResource(Res.string.plan_day_list_next_seven)) },
        )
        Box {
            val project = (from as? AddFrom.Project)?.let { state.projects[it.id] }
            FilterChip(
                selected = project != null,
                onClick = { open = true },
                label = {
                    Text(
                        text = project?.title ?: stringResource(Res.string.plan_day_list_project),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 180.dp),
                    )
                },
                trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                if (project != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.plan_day_none)) },
                        onClick = {
                            onPick(null)
                            open = false
                        },
                    )
                }
                state.projectRows.forEach { row ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = row.project.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 12.dp * row.depth),
                            )
                        },
                        onClick = {
                            if (row.project.id != project?.id) onPick(AddFrom.Project(row.project.id))
                            open = false
                        },
                    )
                }
            }
        }
    }
}

private fun LazyListScope.candidates(
    group: String,
    tasks: List<Task>,
    state: PlanMyDayUiState,
    viewModel: PlanMyDayViewModel,
    reasons: Boolean = false,
) {
    items(tasks, key = { "$group-${it.id}" }) { task ->
        CandidateRow(
            task,
            state,
            viewModel,
            reason = if (reasons && state.assistantActive) state.picks[task.id]?.reason else null,
        )
    }
}

@Composable
private fun CandidateRow(
    task: Task,
    state: PlanMyDayUiState,
    viewModel: PlanMyDayViewModel,
    suggested: Boolean = false,
    reason: String? = null,
    /** Where a found task already is, in Add more. */
    note: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val ticked = task.id in state.ticked
    val zone = state.zone
    val day = state.day
    val placed = day != null && TimeBlocks.startsOn(task, day, zone)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 1.dp)
            .dashedOutline(colors.primary, suggested)
            .clip(RowShape)
            .background(if (ticked) colors.surfaceContainer else Color.Transparent)
            .toggleable(value = ticked, role = Role.Checkbox, onValueChange = { viewModel.toggleTick(task.id) })
            .padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = ticked, onCheckedChange = null, modifier = Modifier.padding(horizontal = 8.dp))
        Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            TaskMeta(task, state)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            if (!reason.isNullOrEmpty()) WhyLine(reason)
        }
        if (!placed) LengthChip(task, state, viewModel::cycleLength)
    }
}

@Composable
private fun LengthChip(task: Task, state: PlanMyDayUiState, onCycle: (Long) -> Unit) {
    val draft = state.draftOf(task.id).takeIf { state.step == STEP_ARRANGE }
    val minutes = draft?.let { it.end - it.start } ?: state.lengths[task.id] ?: state.defaultLength
    val length = PlannerTimeline.formatLength(minutes)
    PlanChip(
        text = length,
        onClick = { onCycle(task.id) },
        suggested = state.assistantActive && task.id in state.suggestedLengths,
        description = stringResource(Res.string.plan_day_length_desc, task.title, length),
    )
}

@Composable
private fun Meter(state: PlanMyDayUiState, viewModel: PlanMyDayViewModel) {
    val colors = MaterialTheme.colorScheme
    val format = LocalDateFormat.current
    val meter = state.meter
    val day = state.day ?: return
    val today = state.today ?: return
    val fraction = (meter.toPlace.toFloat() / maxOf(1, meter.free)).coerceIn(0f, 1f)
    val tasksText = pluralStringResource(Res.plurals.plan_day_meter_tasks, meter.tasks, meter.tasks)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.outlineVariant, RowShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(
                Res.string.plan_day_meter_line,
                tasksText,
                PlannerTimeline.formatLength(meter.toPlace),
                PlannerTimeline.formatLength(meter.free),
            ),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerHigh)
                .clearAndSetSemantics { },
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .clip(CircleShape)
                    .background(if (meter.over > 0) colors.error else colors.primary),
            )
        }
        if (meter.over > 0) {
            Text(
                text = stringResource(Res.string.plan_day_over, PlannerTimeline.formatLength(meter.over)),
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
            )
        } else {
            val from = clockLabel(state.hours.start, format)
            val to = clockLabel(state.hours.end, format)
            Text(
                text = stringResource(
                    if (day == today) Res.string.plan_day_free_hours_now else Res.string.plan_day_free_hours,
                    from,
                    to,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        if (state.assistantActive && meter.over > 0) {
            state.canWait.forEach { (task, item) ->
                val nextDay = DateDisplay.midSentence(
                    DateDisplay.formatDay(DateContext.ROW, day.plus(1, DateTimeUnit.DAY), today, format),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WhyLine(
                        text = if (item.reason.isNotEmpty()) {
                            stringResource(Res.string.plan_day_move_to_reason, task.title, nextDay, item.reason)
                        } else {
                            stringResource(Res.string.plan_day_move_to, task.title, nextDay)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    PlanChip(
                        text = stringResource(Res.string.plan_day_move),
                        onClick = { viewModel.moveToNextDay(task) },
                        suggested = true,
                        description = stringResource(Res.string.plan_day_move_to, task.title, nextDay),
                    )
                }
            }
        }
        if (state.assistantActive) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    state.asking -> Text(
                        text = stringResource(Res.string.plan_day_asking),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    state.failure != null -> Text(
                        text = state.failure.text(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    else -> Spacer(Modifier.weight(1f))
                }
                if (!state.asking) TextButton(onClick = viewModel::askAgain) { Text(stringResource(Res.string.plan_day_ask_again)) }
            }
        }
    }
}

// --- Step 3: Arrange -------------------------------------------------------------------------------

@Composable
private fun ArrangeStep(state: PlanMyDayUiState, viewModel: PlanMyDayViewModel, onTaskClick: (Long) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val day = state.day ?: return
    val today = state.today ?: return
    val minutePx = with(LocalDensity.current) { PlanHourHeight.toPx() } / 60f
    val marginPx = with(LocalDensity.current) { PlanOpeningMargin.toPx() }
    val scrollState = rememberScrollState()
    var sheetId by rememberSaveable { mutableStateOf<Long?>(null) }
    val fallbackColor = colors.primary
    val colorOf: (Task) -> Color = { task ->
        parseHexColor(state.projects[task.projectId]?.hexColor.orEmpty()) ?: fallbackColor
    }
    val nowMinute by produceState(viewModel.minutesNow(), day) {
        while (true) {
            delay(30_000)
            value = viewModel.minutesNow()
        }
    }

    // Opens on the first dashed block.
    val first = state.draft.placed.minOfOrNull { it.start }
    LaunchedEffect(Unit) {
        val minute = first ?: TimeBlocks.clockMinutes(state.hours.start)
        withFrameNanos { }
        scrollState.scrollTo(openingScroll(minute, minutePx, marginPx))
    }

    val kept = state.toPlace.filter { it.id in state.keep }
    val noSlot = state.draft.noSlot.mapNotNull { id -> state.toPlace.firstOrNull { it.id == id } }

    Column(Modifier.fillMaxSize()) {
        if (state.assistantActive && state.hasAnswer) {
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PlanChip(
                    stringResource(Res.string.plan_day_assistant_order),
                    { viewModel.setArrangeByAssistant(true) },
                    selected = state.byAssistant,
                )
                PlanChip(
                    stringResource(Res.string.plan_day_first_free),
                    { viewModel.setArrangeByAssistant(false) },
                    selected = !state.byAssistant,
                )
            }
        }
        Text(
            text = if (kept.isNotEmpty()) {
                stringResource(Res.string.plan_day_arrange_note_kept, state.draft.placed.size, kept.size)
            } else {
                stringResource(Res.string.plan_day_arrange_note, state.draft.placed.size)
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        if (kept.isNotEmpty() || noSlot.isNotEmpty()) {
            Column(Modifier.heightIn(max = 152.dp).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                noSlot.forEach { task ->
                    WaitingRow(task, stringResource(Res.string.plan_day_no_slot), colors.error) {
                        LengthChip(task, state, viewModel::cycleLength)
                        PlanChip(
                            stringResource(Res.string.plan_day_no_time),
                            { viewModel.toggleKeep(task.id) },
                            description = stringResource(Res.string.plan_day_no_time_desc, task.title),
                        )
                    }
                }
                kept.forEach { task ->
                    val keptStatus = stringResource(
                        if (day == today) Res.string.plan_day_no_time_today else Res.string.plan_day_no_time_tomorrow,
                    )
                    WaitingRow(task, keptStatus, colors.onSurfaceVariant) {
                        PlanChip(
                            stringResource(Res.string.plan_day_give_time),
                            { viewModel.toggleKeep(task.id) },
                            description = stringResource(Res.string.plan_day_give_time_desc, task.title),
                        )
                    }
                }
            }
        }
        PlanTimeline(
            day = day,
            blocks = state.blocks,
            markers = state.markers,
            routines = state.routines,
            hours = state.hours,
            nowMinute = nowMinute.takeIf { day == today },
            scrollState = scrollState,
            colorOf = colorOf,
            heldDone = emptySet(),
            onToggleDone = {},
            onBlockClick = { sheetId = it.id },
            onMarkerClick = { onTaskClick(it.id) },
            canEdit = state::canChange,
            onMove = viewModel::moveBlock,
            onResize = viewModel::resizeBlock,
            dashedIds = state.dashedIds,
            draft = true,
            reasonOf = { state.reasons[it.id] },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            // Events are busy time here too (contract 20.2), drawn read only beside the draft.
            events = state.events,
            eventColor = { id -> calendarColor(state.eventColors[id] ?: PlanEvents.MY_EVENTS_COLOR) },
            otherModeOf = state.work::otherModeOf,
        )
    }

    sheetId?.let { id ->
        val task = state.blocks.firstOrNull { it.task.id == id }?.task
        val draft = state.draftOf(id)
        when {
            task == null -> sheetId = null
            draft != null -> DraftBlockSheet(
                task = task,
                block = draft,
                reason = state.reasons[id],
                onNudge = { viewModel.nudgeBlock(task, it) },
                onLength = { viewModel.setBlockLength(task, it) },
                onNoTime = {
                    viewModel.toggleKeep(id)
                    sheetId = null
                },
                onDismiss = { sheetId = null },
            )
            else -> BlockSheet(
                task = task,
                canChange = state.canChange(task),
                canPlace = true,
                defaultLength = state.defaultLength,
                onSetLength = { viewModel.setBlockLength(task, it) },
                onNudge = { viewModel.nudgeBlock(task, it) },
                onMoveToDay = null,
                onRemoveTime = {
                    viewModel.removeTime(task)
                    sheetId = null
                },
                onAddBlock = {},
                onOpenTask = {
                    sheetId = null
                    onTaskClick(task.id)
                },
                onDismiss = { sheetId = null },
            )
        }
    }
}

/** A task the draft has no block for, with what can be done about it. */
@Composable
private fun WaitingRow(task: Task, status: String, statusColor: Color, actions: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(task.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(status, style = MaterialTheme.typography.bodySmall, color = statusColor)
        }
        actions()
    }
}

/** A tap on a dashed block: earlier, later, its length, or no time. Nothing here is saved. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DraftBlockSheet(
    task: Task,
    block: DraftBlock,
    reason: String?,
    onNudge: (Int) -> Unit,
    onLength: (Int) -> Unit,
    onNoTime: () -> Unit,
    onDismiss: () -> Unit,
) {
    val clock = LocalClockDay.current
    val format = LocalDateFormat.current
    val range = run {
        val start = TimeBlocks.blockOf(task, clock.zone)
        if (start == null) {
            ""
        } else {
            DateDisplay.formatBlockRange(start.start.toLocalDateTime(clock.zone), start.end.toLocalDateTime(clock.zone), format)
        }
    }
    val length = block.end - block.start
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
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(task.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                text = stringResource(Res.string.plan_day_draft_line, range, PlannerTimeline.formatLength(length)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!reason.isNullOrEmpty()) WhyLine(reason)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                PlanChip(stringResource(Res.string.plan_day_earlier), { onNudge(-TimeBlocks.STEP_MINUTES) })
                PlanChip(stringResource(Res.string.plan_day_later), { onNudge(TimeBlocks.STEP_MINUTES) })
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BlockSheetLengths.forEach { minutes ->
                    PlanChip(PlannerTimeline.formatLength(minutes), { onLength(minutes) }, selected = length == minutes)
                }
            }
            PlanChip(
                stringResource(Res.string.plan_day_no_time),
                onNoTime,
                description = stringResource(Res.string.plan_day_no_time_desc, task.title),
            )
        }
    }
}

// --- Step 4: Ready ---------------------------------------------------------------------------------

@Composable
private fun ReadyStep(state: PlanMyDayUiState, viewModel: PlanMyDayViewModel, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val format = LocalDateFormat.current
    val permission: NotificationPermissionCoordinator = koinInject()
    val day = state.day ?: return
    val today = state.today ?: return
    val nudgeTime = clockLabel(state.nudge ?: PlannerNudge.DEFAULT_TIME, format)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "title") {
            Text(
                stringResource(if (day == today) Res.string.plan_day_planned_today else Res.string.plan_day_planned_tomorrow),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(
                    Res.string.plan_day_ready_summary,
                    state.withTime.size,
                    state.withoutTime.size,
                    PlannerTimeline.formatLength(state.freeLeft),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        items(state.withTime, key = { "time-${it.id}" }) { task ->
            val block = TimeBlocks.blockOf(task, state.zone)
            SummaryRow(
                lead = block?.let {
                    DateDisplay.formatBlockRange(it.start.toLocalDateTime(state.zone), it.end.toLocalDateTime(state.zone), format)
                }.orEmpty(),
                leadColor = colors.primary,
                title = task.title,
                trail = block?.let { PlannerTimeline.formatLength(it.minutes) },
            )
        }
        items(state.withoutTime, key = { "none-${it.id}" }) { task ->
            val lead = PlanDay.dueTimeOn(task, day, state.zone)?.let { DateDisplay.formatTime(it, format) } ?: stringResource(Res.string.plan_day_any_time)
            SummaryRow(lead, colors.onSurfaceVariant, task.title, null)
        }
        item(key = "remind") {
            ToggleRow(stringResource(Res.string.plan_day_remind), state.remindersOn) { on ->
                viewModel.setBlockReminders(on)
                if (on) permission.onFeatureEnabled()
            }
        }
        item(key = "nudge") {
            ToggleRow(stringResource(Res.string.plan_day_nudge, nudgeTime), state.nudge != null) { on ->
                viewModel.setNudge(on)
                if (on) permission.onFeatureEnabled()
            }
        }
        item(key = "buttons") {
            Row(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = viewModel::undoAll, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(Res.string.plan_day_undo_all))
                }
                Button(onClick = onClose, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.common_done))
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(lead: String, leadColor: Color, title: String, trail: String?) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.outlineVariant, RowShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(lead, style = MaterialTheme.typography.labelMedium, color = leadColor, maxLines = 1)
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trail != null) {
            Text(trail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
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

internal fun clockLabel(clock: String, format: com.rendyhd.vicu.util.DateDisplayFormat): String {
    val minutes = TimeBlocks.clockMinutes(clock)
    return DateDisplay.formatTime(LocalTime(minutes / 60, minutes % 60), format)
}
