package com.rendyhd.vicu.ui.screens.anytime

import androidx.compose.foundation.lazy.itemsIndexed
import com.rendyhd.vicu.ui.screens.shared.rememberRowDrag
import com.rendyhd.vicu.ui.screens.shared.GatheredTaskRow
import com.rendyhd.vicu.ui.components.pro.proHiddenItem
import com.rendyhd.vicu.ui.components.pro.proViewSwitchItem
import com.rendyhd.vicu.util.pro.AvailabilityView
import com.rendyhd.vicu.ui.components.shared.listScrollbar
import com.rendyhd.vicu.ui.components.fab.FabDropTarget
import com.rendyhd.vicu.ui.components.fab.fabDropTarget
import com.rendyhd.vicu.ui.components.shared.VicuSnackbarHost
import com.rendyhd.vicu.ui.navigation.ScreenReady
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AllInclusive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.ui.components.shared.FabClearance
import com.rendyhd.vicu.voice.TaskDefaults
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.ui.components.section.SectionHeader
import com.rendyhd.vicu.ui.components.section.SectionLevel
import com.rendyhd.vicu.ui.components.selection.SelectionAction
import com.rendyhd.vicu.ui.components.selection.SelectionPickers
import com.rendyhd.vicu.ui.components.selection.SelectionTopBar
import com.rendyhd.vicu.ui.components.selection.assignAction
import com.rendyhd.vicu.ui.components.selection.SelectionViewModel
import com.rendyhd.vicu.ui.components.shared.EmptyState
import com.rendyhd.vicu.ui.components.shared.LocalFabAlignStart
import com.rendyhd.vicu.ui.components.shared.ScreenFab
import com.rendyhd.vicu.ui.components.shared.VicuTopAppBar
import com.rendyhd.vicu.ui.components.shared.rememberVicuTopBarScroll
import com.rendyhd.vicu.util.parseHexColor
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.anytime_empty
import com.rendyhd.vicu.resources.anytime_empty_subtitle
import com.rendyhd.vicu.resources.common_retry
import com.rendyhd.vicu.resources.nav_anytime
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.i18n.load

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnytimeScreen(
    onTaskClick: (Long) -> Unit = {},
    onOpenDrawer: () -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    onShowTaskEntry: (Long?, String?) -> Unit = { _, _ -> },
    viewModel: AnytimeViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // A screen navigated to fades in once this is true (ScreenReveal).
    ScreenReady(!state.isLoading)

    // Rows kept on screen after completing them are let go when the screen is left.
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val rowDrag = rememberRowDrag(listState, viewModel.rows)
    val topBarScroll = rememberVicuTopBarScroll()

    val selectionVm: SelectionViewModel = koinViewModel()
    val selectedIds by selectionVm.selectedIds.collectAsStateWithLifecycle()
    val selectionActive = selectedIds.isNotEmpty()
    var selectionAction by remember { mutableStateOf<SelectionAction?>(null) }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = selectionActive,
    ) { selectionVm.clear() }

    Scaffold(

        modifier = topBarScroll.modifier,
        topBar = {
            if (selectionActive) {
                SelectionTopBar(
                    count = selectedIds.size,
                    onClose = { selectionVm.clear() },
                    onToday = { selectionVm.bulkToday() },
                    onComplete = { selectionVm.bulkComplete(viewModel.completions) },
                    onSchedule = { selectionAction = SelectionAction.SCHEDULE },
                    onSetPriority = { selectionAction = SelectionAction.SET_PRIORITY },
                    onMove = { selectionAction = SelectionAction.MOVE_PROJECT },
                    onMakeSubtask = { selectionAction = SelectionAction.MAKE_SUBTASK },
                    onApplyLabel = { selectionAction = SelectionAction.APPLY_LABEL },
                    onRemove = { selectionAction = SelectionAction.REMOVE },
                    onAssign = selectionVm.assignAction { selectionAction = SelectionAction.ASSIGN },
                    onDuplicate = selectionVm::bulkDuplicate,
                    copyTitles = selectionVm::selectedTitles,
                )
            } else {
                VicuTopAppBar(
                    title = { Text(stringResource(Res.string.nav_anytime)) },
                    onOpenDrawer = onOpenDrawer,
                    scroll = topBarScroll,
                    onNavigateToSearch = onNavigateToSearch,
                )
            }
        },
        floatingActionButton = {
            if (!selectionActive) {
                ScreenFab(
                    onClick = { onShowTaskEntry(null, null) },
                    expanded = !listState.canScrollBackward,
                    taskDefaults = TaskDefaults(listName = "Anytime"),
                )
            }
        },
        floatingActionButtonPosition = if (LocalFabAlignStart.current) FabPosition.Start else FabPosition.End,
        snackbarHost = { VicuSnackbarHost(snackbarHostState) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh(showSpinner = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().listScrollbar(listState), contentPadding = PaddingValues(bottom = FabClearance)) {
                proViewSwitchItem(state.proView, viewModel::setProView)
                if (state.rows.isEmpty() && !state.isLoading && state.proHidden == 0) {
                    item {
                        EmptyState(
                            icon = Icons.Outlined.AllInclusive,
                            title = stringResource(Res.string.anytime_empty),
                            subtitle = stringResource(Res.string.anytime_empty_subtitle),
                        )
                    }
                } else {
                    itemsIndexed(
                        items = state.rows,
                        key = { _, it -> it.key },
                        contentType = { _, it -> if (it is AnytimeRow.Header) "header" else "task" },
                    ) { index, row ->
                        when (row) {
                            is AnytimeRow.Header -> {
                                val projectColor = remember(row.project.hexColor) { parseHexColor(row.project.hexColor) }
                                SectionHeader(
                                    title = row.project.title,
                                    level = if (row.depth == 0) SectionLevel.ONE else SectionLevel.TWO,
                                    dotColor = projectColor,
                                    count = row.taskCount,
                                    isExpanded = row.isExpanded,
                                    onToggle = { viewModel.toggleProject(row.project.id) },
                                    modifier = Modifier
                                        .fabDropTarget(FabDropTarget.project(row.project.id))
                                        .padding(start = indentFor(row.depth)),
                                )
                            }
                            is AnytimeRow.TaskRow -> {
                                val task = row.task
                                GatheredTaskRow(
                                    drag = rowDrag,
                                    rows = viewModel.rows,
                                    order = state.order,
                                    task = task,
                                    above = (state.rows.getOrNull(index - 1) as? AnytimeRow.TaskRow)?.task,
                                    below = (state.rows.getOrNull(index + 1) as? AnytimeRow.TaskRow)?.task,
                                    held = task.id in state.completedTaskIds,
                                    onToggleDone = {
                                        if (task.id in state.completedTaskIds) {
                                            viewModel.undoComplete(task)
                                        } else {
                                            viewModel.toggleDone(task)
                                        }
                                    },
                                    onClick = {
                                        if (selectionActive) selectionVm.toggle(task.id) else onTaskClick(task.id)
                                    },
                                    onSubtaskToggleDone = viewModel::toggleDone,
                                    onSubtaskClick = { child -> onTaskClick(child.id) },
                                    selectionActive = selectionActive,
                                    selected = task.id in selectedIds,
                                    onSelect = { selectionVm.toggle(task.id) },
                                    contentStartPadding = indentFor(row.depth),
                                    key = row.key,
                                )
                            }
                        }
                    }
                }
                proHiddenItem(state.proView, state.proHidden) { viewModel.setProView(AvailabilityView.REMAINING) }
            }
        }
    }

    val retryLabel = stringResource(Res.string.common_retry)
    LaunchedEffect(state.error) {
        state.error?.let { msg ->
            val result = snackbarHostState.showSnackbar(
                message = msg.load(),
                actionLabel = retryLabel,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.refresh(true)
            }
            viewModel.clearError()
        }
    }

    SelectionPickers(
        selectionVm = selectionVm,
        action = selectionAction,
        selectedCount = selectedIds.size,
        onDismiss = { selectionAction = null },
    )
}

/** Indentation of a project header or its tasks; capped so a deep tree still fits a phone. */
private fun indentFor(depth: Int): Dp = (depth.coerceAtMost(MAX_INDENT_LEVELS) * 16).dp

private const val MAX_INDENT_LEVELS = 6
