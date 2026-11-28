package com.rendyhd.vicu.ui.screens.review

import com.rendyhd.vicu.ui.components.shared.VicuSnackbarHost
import com.rendyhd.vicu.ui.navigation.ScreenReady
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.ui.components.shared.ReviewCadenceInputDialog
import com.rendyhd.vicu.ui.components.shared.VicuTopAppBar
import com.rendyhd.vicu.ui.theme.LocalVicuColors
import com.rendyhd.vicu.ui.theme.VicuChipShape
import com.rendyhd.vicu.util.parseHexColor
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.load
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_undo
import com.rendyhd.vicu.resources.nav_review
import com.rendyhd.vicu.resources.review_cadence_custom
import com.rendyhd.vicu.resources.review_cadence_default
import com.rendyhd.vicu.resources.review_cadence_every
import com.rendyhd.vicu.resources.review_cadence_title
import com.rendyhd.vicu.resources.review_caught_up
import com.rendyhd.vicu.resources.review_collapse
import com.rendyhd.vicu.resources.review_exclude
import com.rendyhd.vicu.resources.review_expand
import com.rendyhd.vicu.resources.review_loading
import com.rendyhd.vicu.resources.review_mark_named
import com.rendyhd.vicu.resources.review_marked_reviewed
import com.rendyhd.vicu.resources.review_more
import com.rendyhd.vicu.resources.review_no_open_tasks
import com.rendyhd.vicu.resources.review_no_tracked
import com.rendyhd.vicu.resources.review_reviewed
import com.rendyhd.vicu.resources.review_start
import com.rendyhd.vicu.resources.review_tab_all
import com.rendyhd.vicu.resources.review_tab_due
import com.rendyhd.vicu.resources.review_weekly
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    onOpenDrawer: () -> Unit,
    onNavigateToSearch: () -> Unit = {},
    onTaskClick: (Long) -> Unit = {},
    onStartReview: () -> Unit = {},
    onWeeklyReview: () -> Unit = {},
    viewModel: ReviewViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // A screen navigated to fades in once this is true (ScreenReveal).
    ScreenReady(!state.isLoading)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.error) {
        val message = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = message.load(), duration = SnackbarDuration.Long)
        viewModel.clearError()
    }

    LaunchedEffect(state.undo) {
        val prev = state.undo ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = UiText.Res(Res.string.review_marked_reviewed, prev.title).load(),
            actionLabel = UiText.Res(Res.string.common_undo).load(),
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undo() else viewModel.dismissUndo()
    }

    Scaffold(
        topBar = {
            VicuTopAppBar(
                title = { Text(stringResource(Res.string.nav_review)) },
                onOpenDrawer = onOpenDrawer,
                onNavigateToSearch = onNavigateToSearch,
            )
        },
        snackbarHost = { VicuSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            val reviewedCount = state.reviewedThisSession.size
            val remaining = state.due.count { !state.reviewedThisSession.contains(it.project.id) }
            val reviewable = reviewedCount + remaining
            val total = reviewable.coerceAtLeast(1)
            LinearProgressIndicator(
                // When there's nothing to review, show a full (caught-up) bar rather than
                // an empty track.
                progress = { if (reviewable == 0) 1f else reviewedCount.toFloat() / total.toFloat() },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            // The guided ways through (docs/cross-app-semantics-v1.md, sections 14.4 and 14.7).
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                FilledTonalButton(onClick = onStartReview, enabled = remaining > 0) { Text(stringResource(Res.string.review_start)) }
                OutlinedButton(onClick = onWeeklyReview) { Text(stringResource(Res.string.review_weekly)) }
            }
            PrimaryTabRow(selectedTabIndex = if (state.tab == ReviewTab.DUE) 0 else 1) {
                Tab(
                    selected = state.tab == ReviewTab.DUE,
                    onClick = { viewModel.setTab(ReviewTab.DUE) },
                    text = { Text(stringResource(Res.string.review_tab_due, state.due.size)) },
                )
                Tab(
                    selected = state.tab == ReviewTab.ALL,
                    onClick = { viewModel.setTab(ReviewTab.ALL) },
                    text = { Text(stringResource(Res.string.review_tab_all, state.all.size)) },
                )
            }
            val items = if (state.tab == ReviewTab.DUE) state.due else state.all
            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(if (state.tab == ReviewTab.DUE) Res.string.review_caught_up else Res.string.review_no_tracked))
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(items, key = { it.project.id }, contentType = { "review" }) { item ->
                        ReviewRow(
                            item = item,
                            expanded = item.project.id in state.expanded,
                            content = state.content[item.project.id],
                            reviewed = item.project.id in state.reviewedThisSession,
                            onToggleExpand = { viewModel.toggleExpanded(item.project.id) },
                            onTaskClick = onTaskClick,
                            onMarkReviewed = { viewModel.markReviewed(item.project) },
                            onSetCadence = { days -> viewModel.setCadence(item.project, days) },
                            onExclude = { viewModel.setExcluded(item.project, true) },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewRow(
    item: ReviewItem,
    expanded: Boolean,
    content: ReviewProjectContent?,
    reviewed: Boolean,
    onToggleExpand: () -> Unit,
    onTaskClick: (Long) -> Unit,
    onMarkReviewed: () -> Unit,
    onSetCadence: (Int?) -> Unit,
    onExclude: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var customCadenceOpen by remember(item.project.id) { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = stringResource(if (expanded) Res.string.review_collapse else Res.string.review_expand),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(parseHexColor(item.project.hexColor) ?: Color.Gray),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // The name keeps the width: the row's actions are two icon buttons, and a long
                // name (or a large font) takes a second line rather than being cut short.
                Text(
                    text = item.project.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                StalenessPillView(stalenessPill(item.status))
            }
            if (reviewed) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = stringResource(Res.string.review_reviewed),
                    modifier = Modifier.size(48.dp).padding(12.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            } else {
                IconButton(onClick = onMarkReviewed) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = stringResource(Res.string.review_mark_named, item.project.title))
                }
            }
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.review_more))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                listOf(7, 14, 30, 60, 90).forEach { d ->
                    DropdownMenuItem(
                        text = { Text(pluralStringResource(Res.plurals.review_cadence_every, d, d)) },
                        onClick = {
                            onSetCadence(d)
                            menuOpen = false
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.review_cadence_custom)) },
                    onClick = {
                        menuOpen = false
                        customCadenceOpen = true
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.review_cadence_default)) },
                    onClick = {
                        onSetCadence(null)
                        menuOpen = false
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.review_exclude)) },
                    onClick = {
                        onExclude()
                        menuOpen = false
                    },
                )
            }
        }
        if (expanded) {
            ReviewExpandedContent(content = content, onTaskClick = onTaskClick)
        }
    }
    if (customCadenceOpen) {
        ReviewCadenceInputDialog(
            title = stringResource(Res.string.review_cadence_title),
            initialDays = item.status.metadata.cadenceDaysOverride ?: item.status.effectiveCadenceDays,
            onConfirm = { days ->
                onSetCadence(days)
                customCadenceOpen = false
            },
            onDismiss = { customCadenceOpen = false },
        )
    }
}

@Composable
private fun ReviewExpandedContent(
    content: ReviewProjectContent?,
    onTaskClick: (Long) -> Unit,
) {
    val mutedStyle = MaterialTheme.typography.bodySmall
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    if (content == null || content.isLoading) {
        Text(
            text = stringResource(Res.string.review_loading),
            style = mutedStyle,
            color = mutedColor,
            modifier = Modifier.padding(start = 38.dp, end = 16.dp, bottom = 12.dp),
        )
        return
    }
    val isEmpty = content.tasks.isEmpty() && content.subProjects.all { it.tasks.isEmpty() }
    if (isEmpty) {
        Text(
            text = stringResource(Res.string.review_no_open_tasks),
            style = mutedStyle,
            color = mutedColor,
            modifier = Modifier.padding(start = 38.dp, end = 16.dp, bottom = 12.dp),
        )
        return
    }
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        content.tasks.forEach { task ->
            ReviewTaskRow(task = task, onTaskClick = onTaskClick)
        }
        content.subProjects.forEach { sub ->
            Text(
                text = sub.project.title,
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 38.dp, end = 16.dp, top = 8.dp, bottom = 2.dp),
            )
            if (sub.tasks.isEmpty()) {
                Text(
                    text = stringResource(Res.string.review_no_open_tasks),
                    style = mutedStyle,
                    color = mutedColor,
                    modifier = Modifier.padding(start = 52.dp, end = 16.dp, bottom = 4.dp),
                )
            } else {
                sub.tasks.forEach { task ->
                    ReviewTaskRow(task = task, onTaskClick = onTaskClick, extraIndent = true)
                }
            }
        }
    }
}

@Composable
private fun ReviewTaskRow(
    task: Task,
    onTaskClick: (Long) -> Unit,
    extraIndent: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onTaskClick(task.id) }
            .padding(start = if (extraIndent) 52.dp else 38.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = task.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The review state of a row: grey for "Not reviewed yet" and "3d ago", amber for the one overdue state. */
@Composable
private fun StalenessPillView(pill: StalenessPill) {
    val scheme = MaterialTheme.colorScheme
    val role = LocalVicuColors.current.dueToday
    Text(
        text = pill.text.text(),
        modifier = Modifier
            .background(if (pill.amber) role.container else scheme.surfaceVariant, VicuChipShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = if (pill.amber) role.onContainer else scheme.onSurfaceVariant,
        maxLines = 1,
    )
}
