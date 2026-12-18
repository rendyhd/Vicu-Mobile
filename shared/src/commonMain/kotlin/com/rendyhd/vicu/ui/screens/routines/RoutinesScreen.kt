package com.rendyhd.vicu.ui.screens.routines

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FabPosition
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.rendyhd.vicu.ui.components.shared.listScrollbar
import com.rendyhd.vicu.domain.model.OccurrenceStatus
import com.rendyhd.vicu.domain.model.Routine
import com.rendyhd.vicu.domain.model.RoutineDay
import com.rendyhd.vicu.domain.model.RoutineDraft
import com.rendyhd.vicu.domain.model.RoutineOccurrence
import com.rendyhd.vicu.domain.model.RoutinePeriod
import com.rendyhd.vicu.domain.model.RoutineSchedule
import com.rendyhd.vicu.domain.model.RoutineSlot
import com.rendyhd.vicu.ui.components.shared.EmptyState
import com.rendyhd.vicu.ui.components.shared.IconColorPicker
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.LocalFabAlignStart
import com.rendyhd.vicu.ui.components.shared.VicuSnackbarHost
import com.rendyhd.vicu.ui.components.shared.copyPlainText
import com.rendyhd.vicu.ui.components.shared.LocalToday
import com.rendyhd.vicu.ui.components.shared.ScreenFab
import com.rendyhd.vicu.ui.components.shared.VicuTopAppBar
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.util.DateDisplay
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.rendyhd.vicu.domain.model.RoutineDefinition
import com.rendyhd.vicu.ui.components.shared.LocalIs24Hour
import com.rendyhd.vicu.ui.components.shared.SmartListIdentity
import com.rendyhd.vicu.ui.theme.LocalVicuColors
import com.rendyhd.vicu.ui.theme.routineMarkColor
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.RoutineDefinitionRules
import kotlinx.datetime.LocalTime
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VisibilityOff
import com.rendyhd.vicu.domain.model.CollabState
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.RoutinePersonalSettings
import com.rendyhd.vicu.domain.model.User
import com.rendyhd.vicu.domain.model.toCollabUser
import com.rendyhd.vicu.ui.components.collab.LocalCollab
import com.rendyhd.vicu.util.Collaboration
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.load
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_archive
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_complete
import com.rendyhd.vicu.resources.common_delete
import com.rendyhd.vicu.resources.common_done
import com.rendyhd.vicu.resources.common_edit
import com.rendyhd.vicu.resources.common_name
import com.rendyhd.vicu.resources.common_ok
import com.rendyhd.vicu.resources.common_save
import com.rendyhd.vicu.resources.common_undo
import com.rendyhd.vicu.resources.nav_routines
import com.rendyhd.vicu.resources.routines_actions
import com.rendyhd.vicu.resources.routines_add_time
import com.rendyhd.vicu.resources.routines_after_completion
import com.rendyhd.vicu.resources.routines_after_completion_hint
import com.rendyhd.vicu.resources.routines_all_header
import com.rendyhd.vicu.resources.routines_archived_header
import com.rendyhd.vicu.resources.routines_can_view_only
import com.rendyhd.vicu.resources.routines_choose_project
import com.rendyhd.vicu.resources.routines_color_label
import com.rendyhd.vicu.resources.routines_copy_csv
import com.rendyhd.vicu.resources.routines_daily
import com.rendyhd.vicu.resources.routines_damaged
import com.rendyhd.vicu.resources.routines_days_after_complete
import com.rendyhd.vicu.resources.routines_delete_text
import com.rendyhd.vicu.resources.routines_delete_title
import com.rendyhd.vicu.resources.routines_edit_title
import com.rendyhd.vicu.resources.routines_empty_none
import com.rendyhd.vicu.resources.routines_empty_today
import com.rendyhd.vicu.resources.routines_every_day
import com.rendyhd.vicu.resources.routines_every_weeks
import com.rendyhd.vicu.resources.routines_follow_up
import com.rendyhd.vicu.resources.routines_follow_up_15
import com.rendyhd.vicu.resources.routines_follow_up_30
import com.rendyhd.vicu.resources.routines_follow_up_60
import com.rendyhd.vicu.resources.routines_follow_up_minutes
import com.rendyhd.vicu.resources.routines_follow_up_off
import com.rendyhd.vicu.resources.routines_hide_for_me
import com.rendyhd.vicu.resources.routines_history_clip_label
import com.rendyhd.vicu.resources.routines_history_copied
import com.rendyhd.vicu.resources.routines_history_copied_partial
import com.rendyhd.vicu.resources.routines_keep_in_cd
import com.rendyhd.vicu.resources.routines_keep_in_cd_selected
import com.rendyhd.vicu.resources.routines_keep_in_cd_yours
import com.rendyhd.vicu.resources.routines_keep_in_cd_yours_selected
import com.rendyhd.vicu.resources.routines_keep_in_label
import com.rendyhd.vicu.resources.routines_kept_in
import com.rendyhd.vicu.resources.routines_name_hint
import com.rendyhd.vicu.resources.routines_new
import com.rendyhd.vicu.resources.routines_newer_version
import com.rendyhd.vicu.resources.routines_not_done
import com.rendyhd.vicu.resources.routines_not_logged
import com.rendyhd.vicu.resources.routines_off_subtitle
import com.rendyhd.vicu.resources.routines_off_title
import com.rendyhd.vicu.resources.routines_on_schedule
import com.rendyhd.vicu.resources.routines_options
import com.rendyhd.vicu.resources.routines_pause_reminders
import com.rendyhd.vicu.resources.routines_progress
import com.rendyhd.vicu.resources.routines_project_yours
import com.rendyhd.vicu.resources.routines_ready
import com.rendyhd.vicu.resources.routines_reminder_off
import com.rendyhd.vicu.resources.routines_reminder_on
import com.rendyhd.vicu.resources.routines_reminders_off_mine
import com.rendyhd.vicu.resources.routines_reminders_on_mine
import com.rendyhd.vicu.resources.routines_remove_time
import com.rendyhd.vicu.resources.routines_repeat_label
import com.rendyhd.vicu.resources.routines_restore
import com.rendyhd.vicu.resources.routines_resume_reminders
import com.rendyhd.vicu.resources.routines_rhythm
import com.rendyhd.vicu.resources.routines_saving
import com.rendyhd.vicu.resources.routines_schedule_hint
import com.rendyhd.vicu.resources.routines_share_about
import com.rendyhd.vicu.resources.routines_share_label
import com.rendyhd.vicu.resources.routines_share_only_you
import com.rendyhd.vicu.resources.routines_share_project_first
import com.rendyhd.vicu.resources.routines_share_with_cd
import com.rendyhd.vicu.resources.routines_sharing_explanation
import com.rendyhd.vicu.resources.routines_sharing_title
import com.rendyhd.vicu.resources.routines_show_again
import com.rendyhd.vicu.resources.routines_skip
import com.rendyhd.vicu.resources.routines_skipped
import com.rendyhd.vicu.resources.routines_summary_after_days
import com.rendyhd.vicu.resources.routines_summary_every_weeks
import com.rendyhd.vicu.resources.routines_time_set
import com.rendyhd.vicu.resources.routines_time_title
import com.rendyhd.vicu.resources.routines_times_label
import com.rendyhd.vicu.resources.routines_visible_kept_in
import com.rendyhd.vicu.resources.routines_weekday_1
import com.rendyhd.vicu.resources.routines_weekday_2
import com.rendyhd.vicu.resources.routines_weekday_3
import com.rendyhd.vicu.resources.routines_weekday_4
import com.rendyhd.vicu.resources.routines_weekday_5
import com.rendyhd.vicu.resources.routines_weekday_6
import com.rendyhd.vicu.resources.routines_weekday_7
import com.rendyhd.vicu.resources.routines_weekday_letter_1
import com.rendyhd.vicu.resources.routines_weekday_letter_2
import com.rendyhd.vicu.resources.routines_weekday_letter_3
import com.rendyhd.vicu.resources.routines_weekday_letter_4
import com.rendyhd.vicu.resources.routines_weekday_letter_5
import com.rendyhd.vicu.resources.routines_weekday_letter_6
import com.rendyhd.vicu.resources.routines_weekday_letter_7
import com.rendyhd.vicu.resources.routines_weekday_short_1
import com.rendyhd.vicu.resources.routines_weekday_short_2
import com.rendyhd.vicu.resources.routines_weekday_short_3
import com.rendyhd.vicu.resources.routines_weekday_short_4
import com.rendyhd.vicu.resources.routines_weekday_short_5
import com.rendyhd.vicu.resources.routines_weekday_short_6
import com.rendyhd.vicu.resources.routines_weekday_short_7
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.ui.components.collab.visibleToText
import com.rendyhd.vicu.i18n.AppSentences

@Composable
fun RoutinesScreen(
    onOpenDrawer: () -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    viewModel: RoutinesViewModel = koinViewModel(),
) {
    val routinesEnabled by viewModel.routinesEnabled.collectAsStateWithLifecycle()
    if (!routinesEnabled) {
        RoutinesTurnedOff(onOpenDrawer, onNavigateToSearch)
        return
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val remindersEnabled by viewModel.remindersEnabled.collectAsStateWithLifecycle()
    val collab = LocalCollab.current
    val snackbar = remember { SnackbarHostState() }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var pageMenuOpen by remember { mutableStateOf(false) }
    var editorRoutine by remember { mutableStateOf<Routine?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Routine?>(null) }
    var historyRoutine by remember { mutableStateOf<Routine?>(null) }

    Scaffold(
        topBar = {
            VicuTopAppBar(
                title = { Text(stringResource(Res.string.nav_routines)) },
                onOpenDrawer = onOpenDrawer,
                onNavigateToSearch = onNavigateToSearch,
                extraActions = {
                    Box {
                        IconButton(onClick = { pageMenuOpen = true }) {
                            Icon(Icons.Outlined.MoreVert, stringResource(Res.string.routines_options))
                        }
                        DropdownMenu(expanded = pageMenuOpen, onDismissRequest = { pageMenuOpen = false }) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (remindersEnabled) Res.string.routines_pause_reminders else Res.string.routines_resume_reminders,
                                        ),
                                    )
                                },
                                trailingIcon = {
                                    Switch(
                                        checked = remindersEnabled,
                                        onCheckedChange = null,
                                    )
                                },
                                onClick = {
                                    pageMenuOpen = false
                                    viewModel.setRemindersEnabled(!remindersEnabled)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.routines_copy_csv)) },
                                onClick = {
                                    pageMenuOpen = false
                                    viewModel.exportCsv { export ->
                                        scope.launch {
                                            clipboard.copyPlainText(UiText.Res(Res.string.routines_history_clip_label).load(), export.csv)
                                            snackbar.showSnackbar(
                                                UiText.Res(
                                                    if (export.complete) {
                                                        Res.string.routines_history_copied
                                                    } else {
                                                        Res.string.routines_history_copied_partial
                                                    },
                                                ).load(),
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ScreenFab(
                onClick = {
                    editorRoutine = null
                    showEditor = true
                },
                label = stringResource(Res.string.routines_new),
                // It adds a routine, not a task: holding it does not listen.
                taskDefaults = null,
            )
        },
        floatingActionButtonPosition = if (LocalFabAlignStart.current) FabPosition.Start else FabPosition.End,
        snackbarHost = { VicuSnackbarHost(snackbar) },
    ) { padding ->
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding).listScrollbar(listState),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "summary", contentType = "summary") {
                RoutineDaySummary(
                    day = state.day,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            if (state.day.occurrences.isEmpty()) {
                item(key = "empty_today", contentType = "empty") {
                    Text(
                        text = stringResource(
                            if (state.active.isEmpty()) Res.string.routines_empty_none else Res.string.routines_empty_today,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
            } else {
                items(state.day.occurrences, key = { it.key }, contentType = { "occurrence" }) { occurrence ->
                    RoutineOccurrenceRow(
                        occurrence = occurrence,
                        onToggle = { viewModel.toggle(occurrence) },
                        onSkip = { viewModel.skip(occurrence) },
                        modifier = Modifier.padding(horizontal = 12.dp).animateItem(),
                    )
                }
            }

            if (state.active.isNotEmpty()) {
                item(key = "all_header", contentType = "header") { SectionLabel(stringResource(Res.string.routines_all_header)) }
            }
            items(state.active, key = { it.definition.id }, contentType = { "routine" }) { routine ->
                RoutineDefinitionCard(
                    routine = routine,
                    onEdit = {
                        editorRoutine = routine
                        showEditor = true
                    },
                    onArchive = { viewModel.archive(routine, true) },
                    onDelete = { pendingDelete = routine },
                    onOpenHistory = { historyRoutine = routine },
                    access = RoutineCardAccess.of(routine, collab.state, state.personal),
                    onSetMyReminders = { viewModel.setRemindersFor(routine, it) },
                    onHideForMe = { viewModel.setHidden(routine, true) },
                    modifier = Modifier.padding(horizontal = 12.dp).animateItem(),
                )
            }

            if (state.archived.isNotEmpty()) {
                item(key = "archived_header", contentType = "header") { SectionLabel(stringResource(Res.string.routines_archived_header)) }
                items(state.archived, key = { "archived_${it.definition.id}" }, contentType = { "routine" }) { routine ->
                    RoutineDefinitionCard(
                        routine = routine,
                        onEdit = {},
                        onArchive = { viewModel.archive(routine, false) },
                        onDelete = { pendingDelete = routine },
                        onOpenHistory = { historyRoutine = routine },
                        archived = true,
                        access = RoutineCardAccess.of(routine, collab.state, state.personal),
                        onSetMyReminders = { viewModel.setRemindersFor(routine, it) },
                        onHideForMe = { viewModel.setHidden(routine, true) },
                        modifier = Modifier.padding(horizontal = 12.dp).animateItem(),
                    )
                }
            }

            val (newer, damaged) = state.issues.partition { it.updateRequired }
            if (newer.isNotEmpty()) {
                item(key = "issues-newer", contentType = "notice") {
                    Text(
                        text = pluralStringResource(Res.plurals.routines_newer_version, newer.size, newer.size),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            if (damaged.isNotEmpty()) {
                item(key = "issues", contentType = "notice") {
                    Text(
                        text = pluralStringResource(Res.plurals.routines_damaged, damaged.size, damaged.size),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            state.archiveWarning?.let { warning ->
                item(key = "archive-warning", contentType = "notice") {
                    Text(
                        text = AppSentences.shown(warning).text(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
    }

    if (showEditor) {
        RoutineEditorDialog(
            routine = editorRoutine,
            saving = state.isSaving,
            projects = state.projects,
            onDismiss = { if (!state.isSaving) showEditor = false },
            onSave = { draft, share ->
                viewModel.save(draft, editorRoutine?.definition?.id, share) {
                    showEditor = false
                }
            },
        )
    }

    pendingDelete?.let { routine ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(Res.string.routines_delete_title, routine.definition.name)) },
            text = { Text(stringResource(Res.string.routines_delete_text)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePermanently(routine)
                    pendingDelete = null
                }) { Text(stringResource(Res.string.common_delete)) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(Res.string.common_cancel)) } },
        )
    }

    historyRoutine?.let { routine ->
        // One flow per routine, not one per recomposition: a new instance would restart the
        // collection and flash the dialog empty.
        val historyFlow = remember(routine.definition.id) { viewModel.observeHistory(routine.definition.id) }
        val history by historyFlow.collectAsStateWithLifecycle(emptyList())
        RoutineHistoryDialog(
            routine = routine,
            history = history,
            onDismiss = { historyRoutine = null },
        )
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbar.showSnackbar(it.load())
            viewModel.clearError()
        }
    }
}

@Composable
fun RoutineDaySummary(day: RoutineDay, modifier: Modifier = Modifier) {
    val progress = if (day.scheduledCount == 0) {
        stringResource(Res.string.routines_ready)
    } else {
        stringResource(Res.string.routines_progress, day.completedCount, day.scheduledCount)
    }
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp)) {
            CircularProgressIndicator(
                progress = { if (day.scheduledCount == 0) 0f else day.completedCount.toFloat() / day.scheduledCount },
                modifier = Modifier.fillMaxSize(),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            Text(day.completedCount.toString(), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(stringResource(Res.string.routines_rhythm), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(progress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun RoutineOccurrenceRow(
    occurrence: RoutineOccurrence,
    onToggle: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    /** How far the routine is today, as `1/3`, when it has more than one time (Today, semantics 6.10). */
    progress: String? = null,
) {
    val complete = occurrence.status == OccurrenceStatus.COMPLETED
    val skipped = occurrence.status == OccurrenceStatus.SKIPPED
    val collab = LocalCollab.current
    // A read-only member of a shared routine's project sees it but cannot tick it off (6.9).
    val canLog = RoutineSharing.canWrite(occurrence.routine, collab.state)
    val loggedBy = RoutineSharing.loggedText(occurrence.routine, occurrence.status, occurrence.loggedByUserId, collab.state)
    Card(
        modifier = modifier.fillMaxWidth().then(if (canLog) Modifier.clickable(onClick = onToggle) else Modifier),
        colors = CardDefaults.cardColors(
            containerColor = if (complete) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .45f)
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val checkIcon = if (complete) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked
            val checkTint = if (complete) MaterialTheme.colorScheme.primary else routineTint(occurrence.routine.definition)
            if (canLog) {
                IconButton(onClick = onToggle) {
                    Icon(checkIcon, contentDescription = stringResource(if (complete) Res.string.common_undo else Res.string.common_complete), tint = checkTint)
                }
            } else {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(checkIcon, contentDescription = stringResource(if (complete) Res.string.common_done else Res.string.routines_not_done), tint = checkTint)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    occurrence.routine.definition.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val notLoggedText = stringResource(Res.string.routines_not_logged)
                val skippedText = stringResource(Res.string.routines_skipped)
                val loggedByText = loggedBy?.text()
                val detail = buildList {
                    add(timeText(occurrence.slot.reminderMinutes, LocalDateFormat.current))
                    progress?.let { add(it) }
                    if (occurrence.status == OccurrenceStatus.NOT_LOGGED) add(notLoggedText)
                    when {
                        loggedByText != null -> add(loggedByText)
                        skipped -> add(skippedText)
                    }
                }.joinToString(" · ")
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!complete && !skipped && canLog) {
                TextButton(onClick = onSkip) { Text(stringResource(Res.string.routines_skip)) }
            }
        }
    }
}

/** What the user may do with a routine's card, and its shared line (cross-app semantics 6.9). */
internal data class RoutineCardAccess(
    /** "Shared with Maya" or "Shared by Maya"; null while private. */
    val sharedLine: UiText? = null,
    /** The user owns it: share, archive and delete are theirs. */
    val owner: Boolean = true,
    /** The user can write to its project: edit and tick it off. */
    val canWrite: Boolean = true,
    /** Someone else's shared routine: the user's own reminder switch and Hide apply. */
    val sharedWithMe: Boolean = false,
    /** This account's reminders of it are on. */
    val myRemindersOn: Boolean = true,
) {
    companion object {
        fun of(routine: Routine, state: CollabState, personal: RoutinePersonalSettings): RoutineCardAccess {
            val owner = RoutineSharing.isOwn(routine, state.me)
            return RoutineCardAccess(
                sharedLine = RoutineSharing.cardText(routine, state),
                owner = owner,
                canWrite = RoutineSharing.canWrite(routine, state),
                sharedWithMe = !owner && routine.definition.shared,
                myRemindersOn = routine.definition.id !in personal.remindersOff,
            )
        }
    }
}

@Composable
private fun RoutineDefinitionCard(
    routine: Routine,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    onOpenHistory: () -> Unit,
    archived: Boolean = false,
    access: RoutineCardAccess = RoutineCardAccess(),
    onSetMyReminders: (Boolean) -> Unit = {},
    onHideForMe: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onOpenHistory),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                SmartListIdentity.ROUTINES.icon,
                contentDescription = null,
                tint = routineTint(routine.definition),
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(routine.definition.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    routineSummary(routine.definition, LocalDateFormat.current),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                access.sharedLine?.let { line ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        Icon(
                            Icons.Outlined.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            line.text(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Outlined.MoreVert, stringResource(Res.string.routines_actions)) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (!archived && access.canWrite) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.common_edit)) },
                            leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                            onClick = { menuOpen = false; onEdit() },
                        )
                    }
                    if (access.sharedWithMe && access.canWrite && !archived) {
                        DropdownMenuItem(
                            text = { Text(stringResource(if (access.myRemindersOn) Res.string.routines_reminders_off_mine else Res.string.routines_reminders_on_mine)) },
                            leadingIcon = {
                                Icon(if (access.myRemindersOn) Icons.Outlined.NotificationsOff else Icons.Outlined.NotificationsActive, null)
                            },
                            onClick = { menuOpen = false; onSetMyReminders(!access.myRemindersOn) },
                        )
                    }
                    if (access.sharedWithMe) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.routines_hide_for_me)) },
                            leadingIcon = { Icon(Icons.Outlined.VisibilityOff, null) },
                            onClick = { menuOpen = false; onHideForMe() },
                        )
                    }
                    if (access.owner) {
                        DropdownMenuItem(
                            text = { Text(stringResource(if (archived) Res.string.routines_restore else Res.string.common_archive)) },
                            leadingIcon = { Icon(if (archived) Icons.Outlined.Restore else Icons.Outlined.Archive, null) },
                            onClick = { menuOpen = false; onArchive() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.common_delete)) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) },
                            onClick = { menuOpen = false; onDelete() },
                        )
                    }
                }
            }
        }
    }
}

/** The colour of a routine's ring and icon on its card: its own colour, or the Routines colour without one. */
@Composable
internal fun routineTint(definition: RoutineDefinition): Color {
    val scheme = MaterialTheme.colorScheme
    return routineMarkColor(definition.color, scheme.onSurface, listOf(scheme.surfaceContainerLow))
        ?: SmartListIdentity.ROUTINES.color(LocalVicuColors.current.identity)
}

/** One time of a routine in the editor; [slot] is the stored slot it edits (null for a new time). */
private data class EditorTime(
    val key: Int,
    val minutes: Int,
    val remind: Boolean,
    val followUpMinutes: Int,
    val slot: RoutineSlot?,
)

private val FollowUpMinutes = listOf(0, 15, 30, 60)

@Composable
private fun followUpText(minutes: Int): String = when (minutes) {
    0 -> stringResource(Res.string.routines_follow_up_off)
    15 -> stringResource(Res.string.routines_follow_up_15)
    30 -> stringResource(Res.string.routines_follow_up_30)
    60 -> stringResource(Res.string.routines_follow_up_60)
    else -> stringResource(Res.string.routines_follow_up_minutes, minutes)
}

/**
 * The routine editor: a name, one to five times (each with its reminder and follow-up), how it
 * repeats and its colour. Nothing else is chosen; the repository writes what older app versions
 * still read.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoutineEditorDialog(
    routine: Routine?,
    saving: Boolean,
    projects: List<Project>,
    onDismiss: () -> Unit,
    onSave: (RoutineDraft, ShareChoice) -> Unit,
) {
    val definition = routine?.definition
    val dateFormat = LocalDateFormat.current
    var name by remember(routine) { mutableStateOf(definition?.name.orEmpty()) }
    // Empty is no colour of its own; a colour picked on the desktop is kept as it is.
    var color by remember(routine) { mutableStateOf(definition?.color.orEmpty()) }
    var times by remember(routine) {
        mutableStateOf(
            definition?.slots.orEmpty().sortedBy { it.reminderMinutes }.mapIndexed { index, slot ->
                EditorTime(index, slot.reminderMinutes, slot.reminderEnabled, slot.followUpMinutes, slot)
            }.ifEmpty { listOf(EditorTime(0, NEW_ROUTINE_MINUTES, remind = true, followUpMinutes = 0, slot = null)) },
        )
    }
    var nextKey by remember(routine) { mutableStateOf(times.size) }
    var pickingTime by remember(routine) { mutableStateOf<Int?>(null) }
    var afterCompletion by remember(routine) { mutableStateOf(definition?.schedule is RoutineSchedule.AfterCompletion) }
    var interval by remember(routine) {
        mutableStateOf((definition?.schedule as? RoutineSchedule.AfterCompletion)?.intervalDays?.toString() ?: "14")
    }
    val today = LocalToday.current.toString()
    val existingCalendar = definition?.schedule as? RoutineSchedule.Calendar
    var weekInterval by remember(routine) { mutableStateOf(existingCalendar?.weekInterval?.coerceAtLeast(1) ?: 1) }
    // Empty means every day, as stored.
    var weekdays by remember(routine) {
        mutableStateOf(existingCalendar?.weekdays?.takeIf { it.size < 7 } ?: emptySet())
    }
    val intervalDays = interval.toIntOrNull()
    var share by remember(routine) { mutableStateOf<ShareChoice>(ShareChoice.Unchanged) }
    // A person picked who is in several projects waits for the project.
    var shareComplete by remember(routine) { mutableStateOf(true) }
    val valid = name.isNotBlank() && times.isNotEmpty() && shareComplete &&
        (!afterCompletion || (intervalDays != null && intervalDays in 1..365))

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
            shape = RoundedCornerShape(28.dp),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(stringResource(if (routine == null) Res.string.routines_new else Res.string.routines_edit_title), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(12.dp))
                Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(Res.string.common_name)) },
                        placeholder = { Text(stringResource(Res.string.routines_name_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(18.dp))
                    EditorLabel(stringResource(Res.string.routines_times_label))
                    times.forEach { time ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { pickingTime = time.key }) {
                                Text(timeText(time.minutes, dateFormat), style = MaterialTheme.typography.titleMedium)
                            }
                            IconButton(onClick = {
                                times = times.map { if (it.key == time.key) it.copy(remind = !it.remind) else it }
                            }) {
                                Icon(
                                    if (time.remind) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                    contentDescription = stringResource(if (time.remind) Res.string.routines_reminder_on else Res.string.routines_reminder_off),
                                    tint = if (time.remind) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                var followUpMenu by remember { mutableStateOf(false) }
                                TextButton(onClick = { followUpMenu = true }, enabled = time.remind) {
                                    Text(
                                        stringResource(Res.string.routines_follow_up, followUpText(time.followUpMinutes)),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                DropdownMenu(expanded = followUpMenu, onDismissRequest = { followUpMenu = false }) {
                                    FollowUpMinutes.forEach { minutes ->
                                        DropdownMenuItem(
                                            text = { Text(followUpText(minutes)) },
                                            onClick = {
                                                followUpMenu = false
                                                times = times.map { if (it.key == time.key) it.copy(followUpMinutes = minutes) else it }
                                            },
                                        )
                                    }
                                }
                            }
                            if (times.size > 1) {
                                IconButton(onClick = { times = times.filterNot { it.key == time.key } }) {
                                    Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.routines_remove_time, timeText(time.minutes, dateFormat)))
                                }
                            }
                        }
                    }
                    if (times.size < RoutineDefinitionRules.MAX_TIMES) {
                        TextButton(onClick = {
                            val last = times.maxOfOrNull { it.minutes }
                            val minutes = last?.let { (it + 60).coerceAtMost(23 * 60 + 59) } ?: NEW_ROUTINE_MINUTES
                            times = times + EditorTime(nextKey, minutes, remind = true, followUpMinutes = 0, slot = null)
                            pickingTime = nextKey
                            nextKey++
                        }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(Res.string.routines_add_time))
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    EditorLabel(stringResource(Res.string.routines_repeat_label))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !afterCompletion, onClick = { afterCompletion = false }, label = { Text(stringResource(Res.string.routines_on_schedule)) })
                        FilterChip(selected = afterCompletion, onClick = { afterCompletion = true }, label = { Text(stringResource(Res.string.routines_after_completion)) })
                    }
                    Text(
                        stringResource(
                            if (afterCompletion) Res.string.routines_after_completion_hint else Res.string.routines_schedule_hint,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (afterCompletion) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(Res.string.routines_show_again), style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.width(8.dp))
                            OutlinedTextField(
                                value = interval,
                                onValueChange = { interval = it.filter(Char::isDigit).take(3) },
                                singleLine = true,
                                isError = intervalDays == null || intervalDays !in 1..365,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.width(80.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                pluralStringResource(Res.plurals.routines_days_after_complete, intervalDays ?: 0),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    } else {
                        val daily = weekdays.isEmpty()
                        // The days in the order of the account's week (contract section 2.1); what is saved is unchanged.
                        val weekOrder = LocalClockDay.current.weekStart.weekdays
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(selected = daily, onClick = { weekdays = emptySet() }, label = { Text(stringResource(Res.string.routines_daily)) })
                            weekOrder.forEach { weekday ->
                                val index = weekday.ordinal
                                val letter = weekdayLetter(index)
                                val dayName = weekdayName(index)
                                val day = index + 1
                                val selected = daily || day in weekdays
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val current = if (daily) (1..7).toSet() else weekdays
                                        val next = if (selected) current - day else current + day
                                        // At least one day; all seven is every day.
                                        if (next.isNotEmpty()) weekdays = if (next.size == 7) emptySet() else next
                                    },
                                    label = { Text(letter) },
                                    modifier = Modifier.semantics { contentDescription = dayName },
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..4).forEach { weeks ->
                                FilterChip(
                                    selected = weekInterval == weeks,
                                    onClick = { weekInterval = weeks },
                                    label = { Text(pluralStringResource(Res.plurals.routines_every_weeks, weeks, weeks)) },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    EditorLabel(stringResource(Res.string.routines_color_label))
                    IconColorPicker(selectedHex = color, onSelect = { color = it })

                    Spacer(Modifier.height(14.dp))
                    ShareWithField(
                        routine = routine,
                        projects = projects,
                        onChange = { choice, complete ->
                            share = choice
                            shareComplete = complete
                        },
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(Res.string.common_cancel)) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = valid && !saving,
                        onClick = {
                            val slots = times.map { time ->
                                time.slot?.copy(
                                    reminderMinutes = time.minutes,
                                    reminderEnabled = time.remind,
                                    followUpMinutes = time.followUpMinutes,
                                ) ?: RoutineSlot(
                                    id = "",
                                    label = "",
                                    period = RoutinePeriod.MORNING,
                                    reminderMinutes = time.minutes,
                                    reminderEnabled = time.remind,
                                    followUpMinutes = time.followUpMinutes,
                                )
                            }
                            val schedule = if (afterCompletion) {
                                RoutineSchedule.AfterCompletion(
                                    intervalDays = intervalDays ?: 14,
                                    firstDueDate = (definition?.schedule as? RoutineSchedule.AfterCompletion)?.firstDueDate ?: today,
                                )
                            } else {
                                RoutineSchedule.Calendar(
                                    weekdays = weekdays,
                                    weekInterval = weekInterval,
                                    anchorDate = existingCalendar?.anchorDate ?: today,
                                )
                            }
                            onSave(
                                RoutineDraft(
                                    name = name,
                                    iconName = definition?.iconName.orEmpty(),
                                    color = color,
                                    schedule = schedule,
                                    slots = slots,
                                ),
                                share,
                            )
                        },
                    ) { Text(stringResource(if (saving) Res.string.routines_saving else Res.string.common_save)) }
                }
            }
        }
    }

    pickingTime?.let { key ->
        val time = times.firstOrNull { it.key == key }
        if (time == null) {
            pickingTime = null
        } else {
            val pickerState = rememberTimePickerState(
                initialHour = time.minutes / 60,
                initialMinute = time.minutes % 60,
                is24Hour = LocalIs24Hour.current,
            )
            AlertDialog(
                onDismissRequest = { pickingTime = null },
                title = { Text(stringResource(Res.string.routines_time_title)) },
                text = { TimePicker(state = pickerState) },
                confirmButton = {
                    TextButton(onClick = {
                        val minutes = pickerState.hour * 60 + pickerState.minute
                        times = times.map { if (it.key == key) it.copy(minutes = minutes) else it }.sortedBy { it.minutes }
                        pickingTime = null
                    }) { Text(stringResource(Res.string.routines_time_set)) }
                },
                dismissButton = { TextButton(onClick = { pickingTime = null }) { Text(stringResource(Res.string.common_cancel)) } },
            )
        }
    }
}

/**
 * "Share with" (cross-app semantics 6.9): "Only you" or a person the user already shares a project
 * with, the "Visible to" line, and the project that will hold it, chosen when the person is in more
 * than one. The owner changes it; a member sees who shared it. [onChange] gets the choice and
 * whether it is complete (a project picked).
 */
@Composable
private fun ShareWithField(
    routine: Routine?,
    projects: List<Project>,
    onChange: (ShareChoice, complete: Boolean) -> Unit,
) {
    val collab = LocalCollab.current
    val state = collab.state
    var explaining by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        EditorLabel(stringResource(Res.string.routines_share_label))
        IconButton(onClick = { explaining = true }) {
            Icon(Icons.Outlined.Info, contentDescription = stringResource(Res.string.routines_share_about), modifier = Modifier.size(18.dp))
        }
    }
    if (explaining) {
        AlertDialog(
            onDismissRequest = { explaining = false },
            title = { Text(stringResource(Res.string.routines_sharing_title)) },
            text = { Text(stringResource(Res.string.routines_sharing_explanation)) },
            confirmButton = { TextButton(onClick = { explaining = false }) { Text(stringResource(Res.string.common_ok)) } },
        )
    }

    if (routine != null && !RoutineSharing.isOwn(routine, state.me)) {
        // A member: who shared it and who sees it, nothing to change.
        Text(RoutineSharing.sharedByText(routine, state).text(), style = MaterialTheme.typography.bodyMedium)
        VisibleToLine(state.access(routine.projectId).members, state.me)
        return
    }

    val eligible = remember(state, projects) { RoutineSharing.eligibleProjects(state, projects) }
    var permissions by remember { mutableStateOf<Map<Long, Map<Long, Int?>>>(emptyMap()) }
    LaunchedEffect(eligible.map { it.project.id }) {
        permissions = eligible.associate { it.project.id to runCatching { collab.memberPermissions(it.project.id) }.getOrDefault(emptyMap()) }
    }
    val people = remember(eligible, permissions, state.me) { RoutineSharing.people(eligible, state.me, permissions) }
    val sharedNow = routine?.let { RoutineSharing.isShared(it, state) } == true
    val currentProject = routine?.projectId ?: 0L
    // Until the user picks something the routine stays as it is, also while the people of its
    // project are not known yet: saving then never stops sharing by accident.
    var touched by remember(routine) { mutableStateOf(false) }
    var pickedPerson by remember(routine) { mutableStateOf<Long?>(null) }
    var pickedProject by remember(routine) { mutableStateOf<Long?>(null) }
    val personId = if (touched) {
        pickedPerson
    } else if (sharedNow) {
        people.firstOrNull { p -> p.projects.any { it.project.id == currentProject } }?.person?.id
    } else {
        null
    }
    val projectId = if (touched) pickedProject else if (sharedNow) currentProject else null
    val person = people.firstOrNull { it.person.id == personId }
    LaunchedEffect(touched, pickedPerson, pickedProject) {
        when {
            !touched -> onChange(ShareChoice.Unchanged, true)
            pickedPerson == null ->
                onChange(if (routine?.definition?.shared == true) ShareChoice.OnlyYou else ShareChoice.Unchanged, true)
            pickedProject == null -> onChange(ShareChoice.Unchanged, false)
            else -> onChange(ShareChoice.Through(pickedProject!!), true)
        }
    }

    var menuOpen by remember { mutableStateOf(false) }
    val onlyYou = stringResource(Res.string.routines_share_only_you)
    val shareChoice = person?.let { Collaboration.displayName(it.person.toCollabUser()) } ?: onlyYou
    val shareDescription = stringResource(Res.string.routines_share_with_cd, shareChoice)
    Box {
        OutlinedButton(
            onClick = { menuOpen = true },
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = shareDescription
            },
        ) {
            Text(
                shareChoice,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(onlyYou) },
                onClick = {
                    menuOpen = false
                    touched = true
                    pickedPerson = null
                    pickedProject = null
                },
            )
            people.forEach { option ->
                DropdownMenuItem(
                    enabled = option.canPick,
                    text = {
                        Column {
                            Text(Collaboration.displayName(option.person.toCollabUser()))
                            if (!option.canPick) {
                                Text(stringResource(Res.string.routines_can_view_only), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    },
                    onClick = {
                        menuOpen = false
                        touched = true
                        pickedPerson = option.person.id
                        val offered = RoutineSharing.projectsFor(option, currentProject)
                        pickedProject = RoutineSharing.projectWithoutAsking(option)?.project?.id
                            ?: offered.firstOrNull { it.project.id == currentProject }?.project?.id
                    },
                )
            }
        }
    }
    if (people.isEmpty()) {
        Text(
            stringResource(Res.string.routines_share_project_first),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val picked = person ?: return
    val offered = RoutineSharing.projectsFor(picked, currentProject)
    val chosen = offered.firstOrNull { it.project.id == projectId }
    if (offered.size == 1) {
        VisibleToLine(offered.single().members, state.me, keptIn = offered.single().project.title)
    } else {
        Spacer(Modifier.height(8.dp))
        EditorLabel(stringResource(Res.string.routines_keep_in_label))
        offered.forEach { option ->
            val selected = option.project.id == projectId
            val keepInDescription = keepInLabel(option, state.me, selected)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable {
                        touched = true
                        pickedPerson = picked.person.id
                        pickedProject = option.project.id
                    }
                    .semantics { contentDescription = keepInDescription },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected, onClick = null)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (option.yours) stringResource(Res.string.routines_project_yours, option.project.title) else option.project.title,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        visibleToText(option.members, state.me),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (chosen == null) {
            Text(
                stringResource(Res.string.routines_choose_project),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun keepInLabel(option: ShareProjectOption, me: Long?, selected: Boolean): String {
    val visible = visibleToText(option.members, me)
    val id = when {
        option.yours && selected -> Res.string.routines_keep_in_cd_yours_selected
        option.yours -> Res.string.routines_keep_in_cd_yours
        selected -> Res.string.routines_keep_in_cd_selected
        else -> Res.string.routines_keep_in_cd
    }
    return stringResource(id, option.project.title, visible)
}

@Composable
private fun VisibleToLine(members: List<User>, me: Long?, keptIn: String? = null) {
    val visible = visibleToText(members, me)
    Text(
        when {
            visible.isNotEmpty() && keptIn != null -> stringResource(Res.string.routines_visible_kept_in, visible, keptIn)
            keptIn != null -> stringResource(Res.string.routines_kept_in, keptIn)
            else -> visible
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun EditorLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 2.dp),
    )
}

/** A new routine starts at 09:00, every day. */
private const val NEW_ROUTINE_MINUTES = 9 * 60

/** The initial on a weekday chip; [index] 0 is Monday. */
@Composable
private fun weekdayLetter(index: Int): String = stringResource(
    when (index) {
        0 -> Res.string.routines_weekday_letter_1
        1 -> Res.string.routines_weekday_letter_2
        2 -> Res.string.routines_weekday_letter_3
        3 -> Res.string.routines_weekday_letter_4
        4 -> Res.string.routines_weekday_letter_5
        5 -> Res.string.routines_weekday_letter_6
        else -> Res.string.routines_weekday_letter_7
    },
)

/** The full day name a screen reader says; [index] 0 is Monday. */
@Composable
private fun weekdayName(index: Int): String = stringResource(
    when (index) {
        0 -> Res.string.routines_weekday_1
        1 -> Res.string.routines_weekday_2
        2 -> Res.string.routines_weekday_3
        3 -> Res.string.routines_weekday_4
        4 -> Res.string.routines_weekday_5
        5 -> Res.string.routines_weekday_6
        else -> Res.string.routines_weekday_7
    },
)

/** The short day name in a schedule line; [day] 1 is Monday. */
@Composable
private fun weekdayShortName(day: Int): String = stringResource(
    when (day) {
        1 -> Res.string.routines_weekday_short_1
        2 -> Res.string.routines_weekday_short_2
        3 -> Res.string.routines_weekday_short_3
        4 -> Res.string.routines_weekday_short_4
        5 -> Res.string.routines_weekday_short_5
        6 -> Res.string.routines_weekday_short_6
        else -> Res.string.routines_weekday_short_7
    },
)

internal fun timeText(minutes: Int, format: DateDisplayFormat): String =
    DateDisplay.formatTime(LocalTime(minutes / 60, minutes % 60), format)

/** "Every day · 08:00, 20:00", "Mon, Thu, every 2 weeks · 09:00", "14 days after completion · 18:00". */
@Composable
internal fun routineSummary(definition: RoutineDefinition, format: DateDisplayFormat): String {
    val schedule = when (val value = definition.schedule) {
        is RoutineSchedule.Calendar -> {
            val days = if (value.weekdays.isEmpty() || value.weekdays.size == 7) {
                stringResource(Res.string.routines_every_day)
            } else {
                value.weekdays.sorted().filter { it in 1..7 }.map { weekdayShortName(it) }.joinToString(", ")
            }
            if (value.weekInterval > 1) stringResource(Res.string.routines_summary_every_weeks, days, value.weekInterval) else days
        }
        is RoutineSchedule.AfterCompletion ->
            pluralStringResource(Res.plurals.routines_summary_after_days, value.intervalDays, value.intervalDays)
    }
    val times = definition.slots.sortedBy { it.reminderMinutes }.joinToString(", ") { timeText(it.reminderMinutes, format) }
    return listOf(schedule, times).filter { it.isNotBlank() }.joinToString(" · ")
}

/** What the screen shows while routines are turned off in Settings. */
@Composable
private fun RoutinesTurnedOff(onOpenDrawer: () -> Unit, onNavigateToSearch: () -> Unit) {
    Scaffold(
        topBar = {
            VicuTopAppBar(
                title = { Text(stringResource(Res.string.nav_routines)) },
                onOpenDrawer = onOpenDrawer,
                onNavigateToSearch = onNavigateToSearch,
            )
        },
    ) { padding ->
        EmptyState(
            icon = SmartListIdentity.ROUTINES.icon,
            title = stringResource(Res.string.routines_off_title),
            subtitle = stringResource(Res.string.routines_off_subtitle),
            modifier = Modifier.padding(padding),
        )
    }
}
