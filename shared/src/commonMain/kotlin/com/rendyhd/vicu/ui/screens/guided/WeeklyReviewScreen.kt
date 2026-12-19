package com.rendyhd.vicu.ui.screens.guided

import com.rendyhd.vicu.i18n.RuleText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.ai.dictation.DictationMic
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.task.TaskRowLayout
import com.rendyhd.vicu.ui.components.task.isShortCluster
import com.rendyhd.vicu.ui.components.task.rememberRowTitleLines
import com.rendyhd.vicu.ui.components.task.rowDateForm
import com.rendyhd.vicu.ui.navigation.ScreenReady
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.Guided
import com.rendyhd.vicu.util.GuidedQueue
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_close
import com.rendyhd.vicu.resources.common_done
import com.rendyhd.vicu.resources.guided_group_clear
import com.rendyhd.vicu.resources.guided_group_creative
import com.rendyhd.vicu.resources.guided_group_current
import com.rendyhd.vicu.resources.guided_step_done
import com.rendyhd.vicu.resources.guided_step_mind
import com.rendyhd.vicu.resources.guided_step_not_done
import com.rendyhd.vicu.resources.guided_step_nothing
import com.rendyhd.vicu.resources.guided_step_projects
import com.rendyhd.vicu.resources.guided_step_tasks
import com.rendyhd.vicu.resources.guided_step_upcoming
import com.rendyhd.vicu.resources.guided_weekly_done_summary
import com.rendyhd.vicu.resources.guided_weekly_done_title
import com.rendyhd.vicu.resources.guided_weekly_finish
import com.rendyhd.vicu.resources.guided_weekly_next
import com.rendyhd.vicu.resources.review_weekly
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The GTD part a step belongs to, shown above its first step. */
private fun groupOf(stepId: String, clear: String, creative: String, current: String): String = when (stepId) {
    Guided.STEP_INBOX, Guided.STEP_MIND -> clear
    Guided.STEP_WAITING -> creative
    else -> current
}

/**
 * The weekly review (docs/cross-app-semantics-v1.md, section 14.7): a checklist of steps in GTD
 * order, each opening its session or its list, Next for the first one not done, and Finish.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyReviewScreen(
    onClose: () -> Unit,
    onOpenSort: (GuidedQueue) -> Unit,
    onOpenReview: () -> Unit,
    onQuickAdd: () -> Unit,
    onTaskClick: (Long) -> Unit,
    viewModel: WeeklyReviewViewModel = koinViewModel(),
    dictation: DictationMic = koinInject(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ScreenReady(!state.loading)
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val groupClear = stringResource(Res.string.guided_group_clear)
    val groupCreative = stringResource(Res.string.guided_group_creative)
    val groupCurrent = stringResource(Res.string.guided_group_current)

    fun openStep(id: String) {
        when (id) {
            Guided.STEP_INBOX -> onOpenSort(GuidedQueue.INBOX)
            Guided.STEP_OVERDUE -> onOpenSort(GuidedQueue.OVERDUE)
            Guided.STEP_WAITING -> onOpenSort(GuidedQueue.WAITING)
            Guided.STEP_REVIEW -> onOpenReview()
            Guided.STEP_MIND -> {
                viewModel.markDone(id)
                if (state.dictationReady) dictation.tryIt(brainDump = true) else onQuickAdd()
            }
            else -> {
                viewModel.markDone(id)
                open = if (open == id) null else id
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(Res.string.review_weekly))
                        val lastDone = state.lastDone
                        if (lastDone != null && !state.finished) {
                            Text(lastDone.text(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.common_close)) } },
                actions = { if (!state.finished && !state.loading) TextButton(onClick = viewModel::finish) { Text(stringResource(Res.string.guided_weekly_finish)) } },
            )
        },
        bottomBar = {
            if (!state.loading && !state.finished) {
                Surface(tonalElevation = 2.dp) {
                    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Spacer(Modifier.weight(1f))
                        val next = state.next
                        if (next == null) {
                            Button(onClick = viewModel::finish) { Text(stringResource(Res.string.guided_weekly_finish)) }
                        } else {
                            Button(onClick = { openStep(next.step.id) }) { Text(stringResource(Res.string.guided_weekly_next, RuleText.weeklyStepTitle(next.step.id, next.step.title).text())) }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.finished -> FinishedPane(
                    title = stringResource(Res.string.guided_weekly_done_title),
                    summary = stringResource(Res.string.guided_weekly_done_summary, state.steps.count { it.done }, state.steps.size),
                    canUndo = false,
                    busy = false,
                    onUndo = {},
                    onDone = onClose,
                )
                else -> LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                    var group: String? = null
                    for (item in state.steps) {
                        val heading = groupOf(item.step.id, groupClear, groupCreative, groupCurrent)
                        if (heading != group) {
                            group = heading
                            item(key = "h-$heading") {
                                Text(
                                    heading,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
                                )
                            }
                        }
                        item(key = item.step.id) {
                            StepRow(item, expanded = open == item.step.id, onClick = { openStep(item.step.id) })
                        }
                        if (open == item.step.id) {
                            val tasks = if (item.step.id == Guided.STEP_DONE) state.recentlyDone else state.lookAhead
                            items(tasks, key = { "${item.step.id}-${it.id}" }) { task ->
                                LookRow(task, done = item.step.id == Guided.STEP_DONE, onClick = { onTaskClick(task.id) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepRow(item: WeeklyStepUi, expanded: Boolean, onClick: () -> Unit) {
    val step = item.step
    val count = step.count ?: 0
    val detail = when {
        step.id == Guided.STEP_MIND -> stringResource(Res.string.guided_step_mind)
        step.count == 0 -> stringResource(Res.string.guided_step_nothing)
        step.id == Guided.STEP_DONE -> pluralStringResource(Res.plurals.guided_step_done, count, count)
        step.id == Guided.STEP_UPCOMING ->
            pluralStringResource(Res.plurals.guided_step_upcoming, count, count, Guided.LOOK_AHEAD_DAYS)
        step.id == Guided.STEP_REVIEW -> pluralStringResource(Res.plurals.guided_step_projects, count, count)
        else -> pluralStringResource(Res.plurals.guided_step_tasks, count, count)
    }
    val looks = step.id == Guided.STEP_DONE || step.id == Guided.STEP_UPCOMING
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (item.done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = stringResource(if (item.done) Res.string.common_done else Res.string.guided_step_not_done),
            tint = if (item.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(RuleText.weeklyStepTitle(step.id, step.title).text(), style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            when {
                looks && expanded -> Icons.Outlined.ExpandLess
                looks -> Icons.Outlined.ExpandMore
                else -> Icons.AutoMirrored.Outlined.KeyboardArrowRight
            },
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A task of Look back or Look ahead: only looked at; a tap opens it. */
@Composable
private fun LookRow(task: Task, done: Boolean, onClick: () -> Unit) {
    val day = LocalClockDay.current
    val format = LocalDateFormat.current
    val at = if (done) task.doneAt else task.dueDate
    val date = DateDisplay.formatDue(DateContext.ROW, at, day.date, day.zone, format)
    // The date stands where a task row has it (design system 4).
    val titleLines = rememberRowTitleLines(task.title)
    TaskRowLayout(
        titleLines = titleLines,
        titleMaxLines = 1,
        shortCluster = isShortCluster(listOfNotNull(rowDateForm(DateContext.ROW, at, day.date, day.zone))),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 56.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        markRoom = 0.dp,
        title = {
            Text(task.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, onTextLayout = titleLines.onLayout)
        },
        cluster = {
            if (date.isNotBlank()) Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        },
    )
}
