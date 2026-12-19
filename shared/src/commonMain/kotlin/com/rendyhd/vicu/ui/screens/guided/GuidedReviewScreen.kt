package com.rendyhd.vicu.ui.screens.guided

import com.rendyhd.vicu.i18n.parts
import com.rendyhd.vicu.i18n.RuleText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.ui.components.assistant.dashedOutline
import com.rendyhd.vicu.ui.components.picker.WhenSheet
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.task.TaskRowLayout
import com.rendyhd.vicu.ui.components.task.isShortCluster
import com.rendyhd.vicu.ui.components.task.rememberRowTitleLines
import com.rendyhd.vicu.ui.components.task.rowDateForm
import com.rendyhd.vicu.ui.navigation.ScreenReady
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateUtils
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.Guided
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_add
import com.rendyhd.vicu.resources.common_archive
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_close
import com.rendyhd.vicu.resources.common_delete
import com.rendyhd.vicu.resources.common_keep
import com.rendyhd.vicu.resources.guided_complete_named
import com.rendyhd.vicu.resources.guided_delete_named
import com.rendyhd.vicu.resources.guided_delete_text
import com.rendyhd.vicu.resources.guided_delete_title
import com.rendyhd.vicu.resources.guided_everything_back
import com.rendyhd.vicu.resources.guided_give_date
import com.rendyhd.vicu.resources.guided_new_task_hint
import com.rendyhd.vicu.resources.guided_next_step
import com.rendyhd.vicu.resources.guided_no_date
import com.rendyhd.vicu.resources.guided_no_open_task
import com.rendyhd.vicu.resources.guided_progress
import com.rendyhd.vicu.resources.guided_review_done_title
import com.rendyhd.vicu.resources.guided_review_mark
import com.rendyhd.vicu.resources.guided_review_none_summary
import com.rendyhd.vicu.resources.guided_review_none_title
import com.rendyhd.vicu.resources.guided_review_title
import com.rendyhd.vicu.resources.guided_still_working
import com.rendyhd.vicu.resources.guided_suggested
import com.rendyhd.vicu.resources.guided_summary_added
import com.rendyhd.vicu.resources.guided_summary_archived
import com.rendyhd.vicu.resources.guided_summary_no_projects
import com.rendyhd.vicu.resources.guided_summary_projects
import com.rendyhd.vicu.resources.guided_summary_reviewed
import com.rendyhd.vicu.resources.guided_summary_tasks
import com.rendyhd.vicu.resources.guided_task_fallback
import com.rendyhd.vicu.resources.guided_untouched_days
import com.rendyhd.vicu.resources.guided_untouched_heading
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The project review session (docs/cross-app-semantics-v1.md, section 14.4), one project per page:
 * how it is doing, whether it is still going, its untouched tasks, the next step, and Mark
 * reviewed. Changes on a page are written at once; the end says what the session did, with Undo all.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuidedReviewScreen(
    onClose: () -> Unit,
    onTaskClick: (Long) -> Unit,
    viewModel: GuidedReviewViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ScreenReady(!state.loading)
    var confirmDelete by remember { mutableStateOf<Task?>(null) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(stringResource(Res.string.guided_review_title))
                            if (!state.finished && state.total > 0) {
                                Text(
                                    stringResource(Res.string.guided_progress, state.index + 1, state.total),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.common_close)) } },
                )
                if (!state.finished && state.total > 0) {
                    LinearProgressIndicator(
                        progress = { state.index.toFloat() / state.total.toFloat() },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    )
                }
            }
        },
        bottomBar = {
            if (!state.loading && !state.finished && state.project != null) {
                CardButtons(
                    canGoBack = state.canGoBack,
                    busy = state.busy,
                    onBack = viewModel::back,
                    onSkip = viewModel::skip,
                    onNext = viewModel::markReviewed,
                    nextLabel = stringResource(Res.string.guided_review_mark),
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.finished -> FinishedPane(
                    title = stringResource(if (state.total == 0) Res.string.guided_review_none_title else Res.string.guided_review_done_title),
                    summary = reviewSummary(state),
                    canUndo = state.canUndo,
                    busy = state.busy,
                    onUndo = viewModel::undoAll,
                    onDone = onClose,
                )
                state.project != null -> ReviewPage(
                    state = state,
                    viewModel = viewModel,
                    onTaskClick = onTaskClick,
                    onDelete = { task -> if (state.confirmDelete) confirmDelete = task else viewModel.delete(task) },
                )
            }
        }
    }

    confirmDelete?.let { task ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(Res.string.guided_delete_title, task.title)) },
            text = { Text(stringResource(Res.string.guided_delete_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    viewModel.delete(task)
                }) { Text(stringResource(Res.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(Res.string.common_cancel)) } },
        )
    }
}

/** The end of a review: the projects it reviewed and archived, the tasks it changed, or that Undo all put it back. */
@Composable
private fun reviewSummary(state: GuidedReviewUiState): String {
    if (state.total == 0) return stringResource(Res.string.guided_review_none_summary)
    if (state.undone) return stringResource(Res.string.guided_everything_back)
    val parts = listOfNotNull(
        if (state.reviewedCount > 0) stringResource(Res.string.guided_summary_reviewed, state.reviewedCount) else null,
        if (state.archivedCount > 0) stringResource(Res.string.guided_summary_archived, state.archivedCount) else null,
        if (state.addedCount > 0) pluralStringResource(Res.plurals.guided_summary_added, state.addedCount, state.addedCount) else null,
    )
    val projects = if (parts.isEmpty()) {
        stringResource(Res.string.guided_summary_no_projects)
    } else {
        stringResource(Res.string.guided_summary_projects, parts.joinToString(", "))
    }
    val tasks = state.taskSummary?.let { stringResource(Res.string.guided_summary_tasks, it.text()) }
    return listOfNotNull(projects, tasks).joinToString("\n")
}

@Composable
private fun ReviewPage(
    state: GuidedReviewUiState,
    viewModel: GuidedReviewViewModel,
    onTaskClick: (Long) -> Unit,
    onDelete: (Task) -> Unit,
) {
    val project = state.project ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp)) {
        Column(Modifier.widthIn(max = 640.dp).align(Alignment.CenterHorizontally)) {
            Text(state.path, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(
                listOfNotNull(state.lastReviewed, state.health?.let(RuleText::healthLine)).takeIf { it.isNotEmpty() }?.let { parts(it).text() }.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (state.suggesting) SuggestionLine(null, waiting = true)

            ChoiceHeading(stringResource(Res.string.guided_still_working))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = true, onClick = {}, label = { Text(stringResource(Res.string.common_keep)) })
                if (state.canArchive) {
                    FilterChip(
                        selected = false,
                        onClick = viewModel::archive,
                        enabled = !state.busy,
                        label = { Text(stringResource(Res.string.common_archive)) },
                        leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    )
                }
            }

            if (state.untouched.isNotEmpty()) {
                ChoiceHeading(stringResource(Res.string.guided_untouched_heading, Guided.REVIEW_UNTOUCHED_DAYS))
                OutlinedCard(Modifier.fillMaxWidth()) {
                    state.untouched.forEachIndexed { i, row ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        UntouchedTaskRow(row, state.busy, viewModel, onOpen = { onTaskClick(row.task.id) }, onDelete = { onDelete(row.task) })
                    }
                }
            }

            ChoiceHeading(stringResource(Res.string.guided_next_step))
            val next = state.nextTask
            if (next != null) {
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onTaskClick(next.id) }) {
                            if (state.nextSuggested) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = stringResource(Res.string.guided_suggested), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp).padding(end = 4.dp))
                            }
                            // The date stands where a task row has it (design system 4).
                            val day = LocalClockDay.current
                            val titleLines = rememberRowTitleLines(next.title)
                            TaskRowLayout(
                                titleLines = titleLines,
                                titleMaxLines = 2,
                                shortCluster = isShortCluster(listOfNotNull(rowDateForm(DateContext.ROW, next.dueDate, day.date, day.zone))),
                                modifier = Modifier.weight(1f),
                                markRoom = 0.dp,
                                title = {
                                    Text(
                                        next.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        onTextLayout = titleLines.onLayout,
                                    )
                                },
                                cluster = { DueText(next) },
                            )
                        }
                        Column(Modifier.padding(top = 8.dp)) {
                            WhenChoices(
                                due = state.nextDue,
                                currentDue = next.dueDate,
                                suggested = state.nextDue != null,
                                onChoose = { due -> viewModel.schedule(next, due) },
                                toggle = false,
                            )
                        }
                    }
                }
            } else {
                Text(stringResource(Res.string.guided_no_open_task), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            NewStepField(suggestedTitle = state.newStepTitle, projectTitle = project.title, busy = state.busy, onAdd = viewModel::addStep)
        }
    }
}

/** An untouched task: left as it is, given a date or none, completed or deleted; once handled, what happened. */
@Composable
private fun UntouchedTaskRow(row: UntouchedRow, busy: Boolean, viewModel: GuidedReviewViewModel, onOpen: () -> Unit, onDelete: () -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val task = row.task
    val note = row.note
    val day = LocalClockDay.current
    val format = LocalDateFormat.current
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(enabled = task.title.isNotEmpty(), onClick = onOpen)) {
                Text(task.title.ifEmpty { stringResource(Res.string.guided_task_fallback) }, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val detail = note?.text() ?: row.untouchedDays?.let { pluralStringResource(Res.plurals.guided_untouched_days, it, it) }
                if (detail != null) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (note == null) {
                val close = row.suggestion?.close
                IconButton(onClick = { picking = true }, enabled = !busy) { Icon(Icons.Outlined.Event, contentDescription = stringResource(Res.string.guided_give_date, task.title)) }
                if (close == "done") {
                    FilledTonalIconButton(onClick = { viewModel.complete(task) }, enabled = !busy) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = stringResource(Res.string.guided_complete_named, task.title))
                    }
                } else {
                    IconButton(onClick = { viewModel.complete(task) }, enabled = !busy) { Icon(Icons.Outlined.CheckCircle, contentDescription = stringResource(Res.string.guided_complete_named, task.title)) }
                }
                if (close == "delete") {
                    FilledTonalIconButton(
                        onClick = onDelete,
                        enabled = !busy,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    ) { Icon(Icons.Outlined.Delete, contentDescription = stringResource(Res.string.guided_delete_named, task.title)) }
                } else {
                    IconButton(onClick = onDelete, enabled = !busy) { Icon(Icons.Outlined.Delete, contentDescription = stringResource(Res.string.guided_delete_named, task.title)) }
                }
            }
        }
        val suggestion = row.suggestion
        if (note == null && suggestion != null) {
            SuggestionLine(suggestion, waiting = false)
            val due = suggestion.due
            if (due != null || suggestion.clearDue) {
                val label = if (due != null) DateDisplay.format(DateContext.CHIP, due, day.date, !suggestion.dueHasTime, format) else stringResource(Res.string.guided_no_date)
                FilterChip(
                    selected = false,
                    onClick = { viewModel.schedule(task, if (due != null) DueChoice.On(due, suggestion.dueHasTime) else DueChoice.Clear) },
                    enabled = !busy,
                    label = { Text(label) },
                    leadingIcon = { Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.padding(top = 4.dp).dashedOutline(MaterialTheme.colorScheme.primary, true),
                )
            }
        }
    }
    if (picking) {
        WhenSheet(
            currentDate = task.dueDate.takeIf { DateUtils.parseIsoDate(it) != null },
            onDateSelected = { iso ->
                DateUtils.parseIsoDate(iso)?.let { instant ->
                    val local = instant.toLocalDateTime(day.zone)
                    viewModel.schedule(task, DueChoice.On(LocalDateTime(local.date, local.time), !DueDates.isDateOnly(instant, day.zone)))
                }
            },
            onClearDate = { viewModel.schedule(task, DueChoice.Clear) },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun DueText(task: Task, modifier: Modifier = Modifier) {
    val day = LocalClockDay.current
    val text = DateDisplay.formatDue(DateContext.ROW, task.dueDate, day.date, day.zone, LocalDateFormat.current)
    if (text.isBlank()) return
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (DueDates.isOverdue(task.dueDate, day.date, day.zone)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** "Or name a new task": a new next step in the project; the model's title fills it in, marked as suggested. */
@Composable
private fun NewStepField(suggestedTitle: String?, projectTitle: String, busy: Boolean, onAdd: (String) -> Unit) {
    var typed by rememberSaveable(projectTitle) { mutableStateOf<String?>(null) }
    val shown = typed ?: suggestedTitle.orEmpty()
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
        OutlinedTextField(
            value = shown,
            onValueChange = { typed = it },
            placeholder = { Text(stringResource(Res.string.guided_new_task_hint)) },
            singleLine = true,
            modifier = Modifier.weight(1f).dashedOutline(MaterialTheme.colorScheme.primary, typed == null && suggestedTitle != null),
        )
        TextButton(
            onClick = {
                onAdd(shown)
                typed = ""
            },
            enabled = shown.isNotBlank() && !busy,
        ) { Text(stringResource(Res.string.common_add)) }
    }
}
