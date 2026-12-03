package com.rendyhd.vicu.ui.screens.project

import com.rendyhd.vicu.ui.components.shared.listScrollbar
import com.rendyhd.vicu.ui.components.category.CategoryLabels
import com.rendyhd.vicu.ui.components.category.CategoryNameDialog
import com.rendyhd.vicu.ui.components.category.MoveToCategoryDialog
import com.rendyhd.vicu.ui.components.shared.VicuSnackbarHost
import com.rendyhd.vicu.ui.screens.routines.RoutineSharing
import com.rendyhd.vicu.ui.screens.routines.rememberSharedRoutineLookup
import com.rendyhd.vicu.ui.screens.routines.rememberSharedRoutineNames
import com.rendyhd.vicu.voice.TaskDefaults
import com.rendyhd.vicu.ui.components.fab.FabDropTarget
import com.rendyhd.vicu.ui.components.fab.fabDropTarget
import com.rendyhd.vicu.ui.navigation.ScreenReady
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.project_menu_standalone
import com.rendyhd.vicu.resources.project_menu_uncheck_all
import com.rendyhd.vicu.resources.project_uncheck_all_confirm
import com.rendyhd.vicu.resources.project_uncheck_all_question
import com.rendyhd.vicu.resources.project_uncheck_all_question_sections
import com.rendyhd.vicu.resources.project_uncheck_all_title
import org.jetbrains.compose.resources.pluralStringResource
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.ui.components.shared.FabClearance
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.ui.components.section.SectionHeader
import com.rendyhd.vicu.ui.components.section.SectionLevel
import com.rendyhd.vicu.ui.components.selection.SelectionAction
import com.rendyhd.vicu.ui.components.selection.SelectionPickers
import com.rendyhd.vicu.ui.components.selection.SelectionTopBar
import com.rendyhd.vicu.ui.components.selection.assignAction
import com.rendyhd.vicu.ui.components.selection.SelectionViewModel
import com.rendyhd.vicu.ui.components.shared.ArchiveProjectDialog
import com.rendyhd.vicu.ui.components.shared.DeleteProjectDialog
import com.rendyhd.vicu.ui.components.shared.EmptyState
import com.rendyhd.vicu.ui.components.shared.ProjectEditDialog
import com.rendyhd.vicu.ui.components.shared.TaskOrderDialog
import com.rendyhd.vicu.ui.components.shared.LocalFabAlignStart
import com.rendyhd.vicu.ui.components.shared.ScreenFab
import com.rendyhd.vicu.ui.components.shared.VicuTopAppBar
import com.rendyhd.vicu.ui.components.shared.rememberVicuTopBarScroll
import com.rendyhd.vicu.ui.components.task.AddTaskButton
import com.rendyhd.vicu.ui.components.task.ReorderableTaskRow
import com.rendyhd.vicu.ui.components.task.SwipeableTaskItem
import com.rendyhd.vicu.ui.screens.shared.ProjectActions
import com.rendyhd.vicu.ui.screens.shared.projectCompletedItems
import com.rendyhd.vicu.domain.model.TaskOrder

import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.pro_plan_open
import com.rendyhd.vicu.ui.components.pro.LocalPro
import com.rendyhd.vicu.ui.components.pro.ProjectStatusDialog
import com.rendyhd.vicu.ui.components.pro.ProjectTypeDialog
import com.rendyhd.vicu.ui.components.pro.proHiddenItem
import com.rendyhd.vicu.ui.components.workHiddenItem

import com.rendyhd.vicu.resources.work_project_menu
import androidx.compose.material.icons.outlined.Check
import com.rendyhd.vicu.ui.components.pro.proViewSwitchItem
import com.rendyhd.vicu.util.pro.AvailabilityView
import com.rendyhd.vicu.util.isManuallyOrdered
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.util.moveOptions
import com.rendyhd.vicu.util.parseHexColor
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState
import com.rendyhd.vicu.resources.common_create
import com.rendyhd.vicu.resources.common_retry
import com.rendyhd.vicu.resources.common_undo
import com.rendyhd.vicu.resources.project_empty
import com.rendyhd.vicu.resources.project_empty_subtitle
import com.rendyhd.vicu.resources.project_options
import com.rendyhd.vicu.resources.project_pro_status
import com.rendyhd.vicu.resources.project_pro_type
import com.rendyhd.vicu.resources.project_title_fallback
import com.rendyhd.vicu.resources.shared_sort_tasks
import com.rendyhd.vicu.i18n.load

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectScreen(
    projectId: Long,
    onTaskClick: (Long) -> Unit = {},
    onOpenDrawer: () -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    onShowTaskEntry: (Long?, String?) -> Unit = { _, _ -> },
    /** Opens the project's 90-day plan (contract 21.20); offered only while it has one. */
    onOpenPlan: (Long) -> Unit = {},
    onProjectClick: (Long) -> Unit = {},
    onProjectGone: () -> Unit = {},
    viewModel: ProjectViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // A screen navigated to fades in once this is true (ScreenReveal).
    ScreenReady(!state.isLoading)
    val menu by viewModel.menu.collectAsStateWithLifecycle()
    val completed by viewModel.completed.collectAsStateWithLifecycle()
    val sharedRoutines = rememberSharedRoutineLookup()
    val exit by viewModel.exit.collectAsStateWithLifecycle()
    val reviewUndo by viewModel.reviewUndo.collectAsStateWithLifecycle()
    // The options menu's open dialog, by name so a rotation keeps it.
    var openDialog by rememberSaveable { mutableStateOf<String?>(null) }
    // The label filter's bar (contract 17.2); the picked labels live in the view model.
    var labelBarOpen by rememberSaveable { mutableStateOf(false) }
    // Pro's Type and Status (contract 21.2), while its availability layer is on.
    val pro = LocalPro.current
    val proEntries = if (pro.world.availabilityOn) {
        listOf(
            stringResource(Res.string.project_pro_type) to { openDialog = ProjectDialog.PRO_TYPE.name },
            stringResource(Res.string.project_pro_status) to { openDialog = ProjectDialog.PRO_STATUS.name },
        )
    } else {
        emptyList()
    } + if (pro.world.planOf(projectId) != null) {
        // A 90-day plan (contract 21.20), shown while the promises layer is on.
        listOf(stringResource(Res.string.pro_plan_open) to { onOpenPlan(projectId) })
    } else {
        emptyList()
    }

    // Rows kept on screen after completing them are let go when the screen is left.
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val topBarScroll = rememberVicuTopBarScroll()

    val haptic = LocalHapticFeedback.current
    // True once the current long-press drag has actually displaced the row. A lift that
    // never moves falls through to selection mode (multi-select keeps its entry point).
    var dragMoved by remember { mutableStateOf(false) }
    // dragMoved is the shared one-drag-at-a-time sentinel: set true here when a
    // displacement lands, read by whichever row's onDragStopped owns the active drag
    // (the library serializes drags, so there is exactly one).
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        val fromId = from.key as? Long
        val toId = to.key as? Long
        if (fromId != null && toId != null && viewModel.onTaskMoved(fromId, toId)) {
            dragMoved = true
            haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) // a reorder step (design-system-v1, haptics)
        }
    }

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
                    title = { Text(state.project?.title ?: stringResource(Res.string.project_title_fallback)) },
                    onOpenDrawer = onOpenDrawer,
                    scroll = topBarScroll,
                    onNavigateToSearch = onNavigateToSearch,
                    // No menu while the project is missing or archived.
                    trailingActions = {
                        if (state.labelChoices.isNotEmpty()) {
                            LabelFilterButton(
                                picked = state.pickedLabels.size,
                                open = labelBarOpen,
                                onClick = { labelBarOpen = !labelBarOpen },
                            )
                        }
                        if (menu.project != null) {
                            ProjectOptionsMenu(
                                entries = menu.entries(),
                                extra = proEntries,
                                workProject = menu.workProject,
                                onWorkProject = viewModel::setWorkProject,
                                standaloneList = menu.standaloneList,
                                onStandaloneList = viewModel::setStandaloneList,
                                canUncheckAll = completed.count > 0,
                                onUncheckAll = { openDialog = ProjectDialog.UNCHECK_ALL.name },
                                onChoose = { entry ->
                                    when (entry) {
                                        ProjectMenuEntry.SORT -> openDialog = ProjectDialog.SORT.name
                                        ProjectMenuEntry.EDIT -> openDialog = ProjectDialog.EDIT.name
                                        ProjectMenuEntry.ADD_SUBPROJECT -> openDialog = ProjectDialog.SUBPROJECT.name
                                        ProjectMenuEntry.MOVE_TO_CATEGORY -> openDialog = ProjectDialog.MOVE_TO_CATEGORY.name
                                        ProjectMenuEntry.SET_INBOX -> viewModel.setAsInbox()
                                        ProjectMenuEntry.MARK_REVIEWED -> viewModel.markReviewed()
                                        ProjectMenuEntry.ARCHIVE -> openDialog = ProjectDialog.ARCHIVE.name
                                        // A project holding shared routines is always asked about (6.9).
                                        ProjectMenuEntry.DELETE -> if (RoutineSharing.asksBeforeDeleting(menu.confirmBeforeDelete, menu.project?.let { sharedRoutines(it.id) }.orEmpty())) {
                                            openDialog = ProjectDialog.DELETE.name
                                        } else {
                                            viewModel.delete()
                                        }
                                    }
                                },
                            )
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!selectionActive) {
                ScreenFab(
                    onClick = { onShowTaskEntry(projectId, null) },
                    expanded = !listState.canScrollBackward,
                    taskDefaults = TaskDefaults(projectId = projectId, listName = state.project?.title),
                )
            }
        },
        floatingActionButtonPosition = if (LocalFabAlignStart.current) FabPosition.Start else FabPosition.End,
        snackbarHost = { VicuSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
        // The label filter's bar sits above the list, so opening it never lands out of view.
        if (labelBarOpen && state.labelChoices.isNotEmpty() && !selectionActive) {
            LabelFilterBar(
                choices = state.labelChoices,
                picked = state.pickedLabels,
                onToggle = viewModel::toggleLabel,
                onClear = viewModel::clearLabels,
            )
        }
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh(showSpinner = true) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            val allEmpty = state.unsectionedTasks.isEmpty() &&
                state.childProjects.isEmpty() &&
                !hasAnyTask(state.sections)

            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().listScrollbar(listState), contentPadding = PaddingValues(bottom = FabClearance)) {
                proViewSwitchItem(state.proView, viewModel::setProView)
                if (allEmpty && !state.isLoading && state.proHidden == 0 && state.workHidden.count == 0 && state.labelHidden == 0) {
                    item {
                        EmptyState(
                            icon = Icons.Outlined.Folder,
                            title = stringResource(Res.string.project_empty),
                            subtitle = stringResource(Res.string.project_empty_subtitle),
                        )
                    }
                } else {
                    // Unsectioned tasks (directly in parent project). Which rows can move a place
                    // (for a screen reader, which cannot drag): one pass.
                    val unsectionedMoves = moveOptions(state.unsectionedTasks, state.taskOrder)
                    items(state.unsectionedTasks, key = { it.id }, contentType = { "task" }) { task ->
                        val displayTask = if (task.id in state.completedTaskIds) task.copy(done = true) else task
                        val canDrag = !selectionActive &&
                            task.id !in state.completedTaskIds &&
                            isManuallyOrdered(task, state.taskOrder)
                        ReorderableTaskRow(
                            reorderableState = reorderableState,
                            task = task,
                            displayTask = displayTask,
                            canDrag = canDrag,
                            selectionActive = selectionActive,
                            selected = task.id in selectedIds,
                            onDragStarted = { dragMoved = false },
                            onDragStopped = {
                                if (dragMoved) {
                                    viewModel.onTaskDropped(task.id)
                                } else {
                                    selectionVm.toggle(task.id)
                                }
                            },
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
                            // Draggable rows enter selection via lift-without-move
                            // (onDragStopped above); the rest keep plain long-press.
                            onLongClick = if (canDrag) null else ({ selectionVm.toggle(task.id) }),
                            onMoveUp = unsectionedMoves[task.id]?.takeIf { canDrag && it.up }
                                ?.let { { viewModel.moveTaskBy(task.id, -1); Unit } },
                            onMoveDown = unsectionedMoves[task.id]?.takeIf { canDrag && it.down }
                                ?.let { { viewModel.moveTaskBy(task.id, 1); Unit } },
                        )
                    }

                    // Add-task affordance for the parent project. Shown only when it has child
                    // projects, so adding directly to the parent stays distinct from opening a
                    // child row or using a section's add action. With no children the FAB covers it.
                    if (state.sections.isNotEmpty() || state.childProjects.isNotEmpty()) {
                        item(key = "add_task_parent", contentType = "add_task") {
                            AddTaskButton(
                                onClick = { onShowTaskEntry(projectId, null) },
                            )
                        }
                    }

                    items(state.childProjects, key = { "subproject_${it.id}" }, contentType = { "subproject" }) { project ->
                        SubprojectRow(
                            project = project,
                            enabled = !selectionActive,
                            onClick = { onProjectClick(project.id) },
                            modifier = Modifier.animateItem(),
                        )
                    }

                    // Sections (child projects) — recursive renderer handles arbitrary nesting
                    projectSectionItems(
                        sections = state.sections,
                        depth = 0,
                        reorderableState = reorderableState,
                        completedTaskIds = state.completedTaskIds,
                        selectedIds = selectedIds,
                        selectionActive = selectionActive,
                        onSectionToggle = { pid -> viewModel.toggleSection(pid) },
                        onDragStarted = { dragMoved = false },
                        onDragStopped = { task ->
                            if (dragMoved) viewModel.onTaskDropped(task.id) else selectionVm.toggle(task.id)
                        },
                        onToggleDone = { task ->
                            if (task.id in state.completedTaskIds) viewModel.undoComplete(task) else viewModel.toggleDone(task)
                        },
                        onRowClick = { task ->
                            if (selectionActive) selectionVm.toggle(task.id) else onTaskClick(task.id)
                        },
                        onLongClickToggle = { task -> selectionVm.toggle(task.id) },
                        onMoveTask = { task, offset -> viewModel.moveTaskBy(task.id, offset) },
                        onAddTask = { pid -> onShowTaskEntry(pid, null) },
                    )
                }
                labelHiddenItem(state.labelHidden, viewModel::clearLabels)
                proHiddenItem(state.proView, state.proHidden) { viewModel.setProView(AvailabilityView.REMAINING) }
                workHiddenItem(state.workHidden, viewModel::setShowWorkHidden)
                // The project's own completed tasks, after everything else (contract 12.6).
                if (state.project != null && state.project?.isArchived != true) {
                    projectCompletedItems(
                        state = completed,
                        projectId = projectId,
                        onToggle = viewModel::toggleCompleted,
                        onShowMore = viewModel::showMoreCompleted,
                        onToggleDone = viewModel::toggleDone,
                        onTaskClick = onTaskClick,
                        enabled = !selectionActive,
                        onUncheckAll = { openDialog = ProjectDialog.UNCHECK_ALL.name },
                    )
                }
            }
        }
        }
    }

    val retryLabel = stringResource(Res.string.common_retry)
    LaunchedEffect(state.error) {
        // Archiving or deleting from here makes the project "archived" or "not found" on its way
        // out; that is not an error to show.
        if (exit != ProjectExit.NONE) return@LaunchedEffect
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

    // Archived or deleted from the options menu: go back the way a deleted list does.
    LaunchedEffect(exit) {
        if (exit == ProjectExit.LEFT) onProjectGone()
    }

    // "Mark reviewed" offers Undo, the same snackbar as the review screen's.
    val undoLabel = stringResource(Res.string.common_undo)
    LaunchedEffect(reviewUndo) {
        val previous = reviewUndo ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = ProjectActions.markedReviewedMessage(previous).load(),
            actionLabel = undoLabel,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoReview() else viewModel.dismissReviewUndo()
    }

    val dismissDialog = { openDialog = null }
    val menuProject = menu.project
    if (menuProject != null) {
        when (openDialog?.let { name -> ProjectDialog.entries.firstOrNull { it.name == name } }) {
            ProjectDialog.SORT -> TaskOrderDialog(
                title = stringResource(Res.string.shared_sort_tasks),
                selected = menu.taskOrder,
                inheritedOrder = menu.inheritedTaskOrder,
                onSelect = { order ->
                    viewModel.setTaskOrder(order)
                    dismissDialog()
                },
                onDismiss = dismissDialog,
            )
            ProjectDialog.EDIT -> ProjectEditDialog(
                project = menuProject,
                projects = menu.projects,
                onSave = { name, hexColor, parentId ->
                    viewModel.editProject(name, hexColor, parentId)
                    dismissDialog()
                },
                onDismiss = dismissDialog,
            )
            ProjectDialog.SUBPROJECT -> ProjectEditDialog(
                project = null,
                projects = menu.projects,
                initialParentId = menuProject.id,
                onSave = { name, hexColor, parentId ->
                    viewModel.addSubproject(name, hexColor, parentId)
                    dismissDialog()
                },
                onDismiss = dismissDialog,
            )
            ProjectDialog.MOVE_TO_CATEGORY -> MoveToCategoryDialog(
                projectTitle = menuProject.title,
                categories = menu.categories,
                currentId = menu.category?.id,
                onChoose = { category ->
                    viewModel.moveToCategory(category)
                    dismissDialog()
                },
                onNewCategory = { openDialog = ProjectDialog.NEW_CATEGORY.name },
                onDismiss = dismissDialog,
            )
            ProjectDialog.NEW_CATEGORY -> CategoryNameDialog(
                title = stringResource(CategoryLabels.NEW),
                confirmLabel = stringResource(Res.string.common_create),
                onConfirm = { name ->
                    viewModel.moveToNewCategory(name)
                    dismissDialog()
                },
                onDismiss = dismissDialog,
            )
            ProjectDialog.ARCHIVE -> ArchiveProjectDialog(
                project = menuProject,
                onConfirm = {
                    viewModel.archive()
                    dismissDialog()
                },
                onDismiss = dismissDialog,
                sharedRoutineNames = rememberSharedRoutineNames(menuProject.id),
            )
            ProjectDialog.DELETE -> DeleteProjectDialog(
                project = menuProject,
                onConfirm = {
                    viewModel.delete()
                    dismissDialog()
                },
                onDismiss = dismissDialog,
                sharedRoutineNames = rememberSharedRoutineNames(menuProject.id),
            )
            ProjectDialog.PRO_TYPE -> ProjectTypeDialog(
                current = pro.world.projectMode(menuProject.id),
                orderIsManual = (menu.taskOrder ?: menu.inheritedTaskOrder) == TaskOrder.MANUAL,
                onChoose = { mode -> pro.actions?.setProjectMode(menuProject.id, mode) },
                onManual = { viewModel.setTaskOrder(TaskOrder.MANUAL) },
                onDismiss = dismissDialog,
            )
            ProjectDialog.PRO_STATUS -> ProjectStatusDialog(
                onHold = pro.world.projectOnHold(menuProject.id),
                onChoose = { held -> pro.actions?.setProjectOnHold(menuProject.id, held) },
                onDismiss = dismissDialog,
            )
            ProjectDialog.UNCHECK_ALL -> AlertDialog(
                onDismissRequest = dismissDialog,
                title = { Text(stringResource(Res.string.project_uncheck_all_title)) },
                text = {
                    val count = completed.count
                    val message = if (completed.sectionNames.isNotEmpty()) {
                        pluralStringResource(Res.plurals.project_uncheck_all_question_sections, count, count, menuProject.title)
                    } else {
                        pluralStringResource(Res.plurals.project_uncheck_all_question, count, count, menuProject.title)
                    }
                    Text(message)
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.uncheckAllCompleted()
                            dismissDialog()
                        },
                    ) {
                        Text(stringResource(Res.string.project_uncheck_all_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = dismissDialog) {
                        Text(stringResource(Res.string.common_cancel))
                    }
                },
            )
            null -> Unit
        }
    }

    SelectionPickers(
        selectionVm = selectionVm,
        action = selectionAction,
        selectedCount = selectedIds.size,
        onDismiss = { selectionAction = null },
    )
}

/** The dialogs the options menu opens. */
private enum class ProjectDialog { SORT, EDIT, SUBPROJECT, MOVE_TO_CATEGORY, NEW_CATEGORY, ARCHIVE, DELETE, PRO_TYPE, PRO_STATUS, UNCHECK_ALL }

/** The top bar's "more" button and the project's options. */
@Composable
private fun ProjectOptionsMenu(
    entries: List<ProjectMenuEntry>,
    onChoose: (ProjectMenuEntry) -> Unit,
    /** Pro's entries (Type, Status), after the project's own. */
    extra: List<Pair<String, () -> Unit>> = emptyList(),
    /** The "Work project" tick (contract 22.7): null when Work and Personal is off. */
    workProject: Boolean? = null,
    onWorkProject: (Boolean) -> Unit = {},
    /** The "Standalone list" tick (contract 25.2): null on Inbox. */
    standaloneList: Boolean? = null,
    onStandaloneList: (Boolean) -> Unit = {},
    /** Whether "Uncheck all" is offered (contract 25.4). */
    canUncheckAll: Boolean = false,
    onUncheckAll: () -> Unit = {},
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(Res.string.project_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            entries.forEach { entry ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(entry.label),
                            color = if (entry.destructive) MaterialTheme.colorScheme.error else Color.Unspecified,
                        )
                    },
                    onClick = {
                        open = false
                        onChoose(entry)
                    },
                )
            }
            if (workProject != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.work_project_menu)) },
                    leadingIcon = { if (workProject) Icon(Icons.Outlined.Check, contentDescription = null) },
                    onClick = {
                        open = false
                        onWorkProject(!workProject)
                    },
                )
            }
            if (standaloneList != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.project_menu_standalone)) },
                    leadingIcon = { if (standaloneList) Icon(Icons.Outlined.Check, contentDescription = null) },
                    onClick = {
                        open = false
                        onStandaloneList(!standaloneList)
                    },
                )
            }
            if (canUncheckAll) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.project_menu_uncheck_all)) },
                    onClick = {
                        open = false
                        onUncheckAll()
                    },
                )
            }
            extra.forEach { (label, onClick) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        open = false
                        onClick()
                    },
                )
            }
        }
    }
}

@Composable
private fun SubprojectRow(
    project: Project,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (project.showIcon) {
            Icon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = null,
                tint = parseHexColor(project.hexColor)
                    ?: MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(16.dp))
        }
        Text(
            text = project.title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

private fun LazyListScope.projectSectionItems(
    sections: List<ProjectSection>,
    depth: Int,
    reorderableState: ReorderableLazyListState,
    completedTaskIds: Set<Long>,
    selectedIds: Set<Long>,
    selectionActive: Boolean,
    onSectionToggle: (Long) -> Unit,
    onDragStarted: () -> Unit,
    onDragStopped: (Task) -> Unit,
    onToggleDone: (Task) -> Unit,
    onRowClick: (Task) -> Unit,
    onLongClickToggle: (Task) -> Unit,
    onMoveTask: (Task, Int) -> Unit,
    onAddTask: (Long) -> Unit,
) {
    sections.forEach { section ->
        item(key = "section_${section.project.id}", contentType = "header") {
            val sectionColor = parseHexColor(section.project.hexColor)
            // A sub-project inside the project being viewed: a level 2 header with its dot.
            SectionHeader(
                title = section.project.title,
                level = SectionLevel.TWO,
                dotColor = sectionColor,
                count = openTaskCount(section, completedTaskIds),
                isExpanded = section.isExpanded,
                onToggle = { onSectionToggle(section.project.id) },
                modifier = Modifier
                    .fabDropTarget(FabDropTarget.project(section.project.id))
                    .padding(start = (depth * 16).dp),
            )
        }

        if (section.isExpanded) {
            val moves = moveOptions(section.tasks, section.order)
            items(section.tasks, key = { it.id }, contentType = { "task" }) { task ->
                val displayTask = if (task.id in completedTaskIds) task.copy(done = true) else task
                val canDrag = !selectionActive &&
                    task.id !in completedTaskIds &&
                    isManuallyOrdered(task, section.order)
                ReorderableTaskRow(
                    reorderableState = reorderableState,
                    task = task,
                    displayTask = displayTask,
                    canDrag = canDrag,
                    selectionActive = selectionActive,
                    selected = task.id in selectedIds,
                    onDragStarted = onDragStarted,
                    onDragStopped = { onDragStopped(task) },
                    onToggleDone = { onToggleDone(task) },
                    onClick = { onRowClick(task) },
                    onSubtaskToggleDone = onToggleDone,
                    onSubtaskClick = onRowClick,
                    onLongClick = if (canDrag) null else ({ onLongClickToggle(task) }),
                    contentStartPadding = ((depth + 1) * 16).dp,
                    onMoveUp = moves[task.id]?.takeIf { canDrag && it.up }
                        ?.let { { onMoveTask(task, -1) } },
                    onMoveDown = moves[task.id]?.takeIf { canDrag && it.down }
                        ?.let { { onMoveTask(task, 1) } },
                )
            }

            item(key = "add_task_section_${section.project.id}", contentType = "add_task") {
                AddTaskButton(
                    onClick = { onAddTask(section.project.id) },
                    modifier = Modifier.padding(start = ((depth + 1) * 16).dp),
                )
            }

            projectSectionItems(
                sections = section.children,
                depth = depth + 1,
                reorderableState = reorderableState,
                completedTaskIds = completedTaskIds,
                selectedIds = selectedIds,
                selectionActive = selectionActive,
                onSectionToggle = onSectionToggle,
                onDragStarted = onDragStarted,
                onDragStopped = onDragStopped,
                onToggleDone = onToggleDone,
                onRowClick = onRowClick,
                onLongClickToggle = onLongClickToggle,
                onMoveTask = onMoveTask,
                onAddTask = onAddTask,
            )
        }
    }
}
