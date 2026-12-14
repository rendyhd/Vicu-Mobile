package com.rendyhd.vicu.ui.screens.settings

import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.work_project_menu
import com.rendyhd.vicu.resources.project_menu_standalone
import com.rendyhd.vicu.data.repository.StandaloneProjectsSource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Project
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.ui.components.task.moveCustomActions
import com.rendyhd.vicu.ui.components.category.CategoryHeader
import com.rendyhd.vicu.ui.components.category.CategoryLabels
import com.rendyhd.vicu.ui.navigation.LongPressReorderableRow
import com.rendyhd.vicu.ui.navigation.ProjectListItem
import com.rendyhd.vicu.ui.navigation.buildProjectTree
import com.rendyhd.vicu.ui.navigation.droppedPlace
import com.rendyhd.vicu.ui.navigation.indexOfCategory
import com.rendyhd.vicu.ui.navigation.indexOfProject
import com.rendyhd.vicu.ui.navigation.levelSiblings
import com.rendyhd.vicu.ui.navigation.moveItem
import com.rendyhd.vicu.ui.navigation.moveProjectItem
import com.rendyhd.vicu.ui.navigation.visibleProjectRows
import com.rendyhd.vicu.ui.navigation.withoutDescendants
import com.rendyhd.vicu.util.ProjectCategories
import com.rendyhd.vicu.util.ProjectCategoryState
import com.rendyhd.vicu.ui.screens.routines.RoutineSharing
import com.rendyhd.vicu.ui.screens.routines.rememberSharedRoutineLookup
import com.rendyhd.vicu.util.moveIdBy
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState
import com.rendyhd.vicu.resources.common_delete
import com.rendyhd.vicu.resources.common_edit
import com.rendyhd.vicu.resources.settings_projects_add_subproject
import com.rendyhd.vicu.resources.settings_projects_archive
import com.rendyhd.vicu.resources.settings_projects_empty
import com.rendyhd.vicu.resources.settings_projects_hint
import com.rendyhd.vicu.resources.settings_projects_restore
import com.rendyhd.vicu.resources.settings_projects_set_inbox
import com.rendyhd.vicu.resources.settings_projects_title
import com.rendyhd.vicu.i18n.UiText

private const val PROJECT_KEY_PREFIX = "settings_project/"
private const val CATEGORY_KEY_PREFIX = "settings_category/"
private const val LABEL_KEY_PREFIX = "settings_label/"

/** The lazy item key of a reorderable label's row in Settings (Manual label sort). */
internal fun settingsLabelKey(labelId: Long): String = "$LABEL_KEY_PREFIX$labelId"

/** The label a lazy item [key] stands for, or null for any other row. */
internal fun settingsLabelId(key: Any?): Long? =
    (key as? String)?.takeIf { it.startsWith(LABEL_KEY_PREFIX) }?.removePrefix(LABEL_KEY_PREFIX)?.toLongOrNull()

/** The lazy item key of an active project's row: the rows that can be dragged. */
internal fun settingsProjectKey(projectId: Long): String = "$PROJECT_KEY_PREFIX$projectId"

/** The project a lazy item [key] stands for, or null for any other row. */
internal fun settingsProjectId(key: Any?): Long? =
    (key as? String)?.takeIf { it.startsWith(PROJECT_KEY_PREFIX) }?.removePrefix(PROJECT_KEY_PREFIX)?.toLongOrNull()

/** The lazy item key of a category's header: a place a dragged project can go, never dragged itself. */
internal fun settingsCategoryKey(categoryId: String): String = "$CATEGORY_KEY_PREFIX$categoryId"

/** The category a lazy item [key] stands for, or null for any other row. */
internal fun settingsCategoryId(key: Any?): String? =
    (key as? String)?.takeIf { it.startsWith(CATEGORY_KEY_PREFIX) }?.removePrefix(CATEGORY_KEY_PREFIX)?.takeIf { it.isNotEmpty() }

/**
 * The Projects tab: the Inbox, the project tree under the headers of the user's categories (drag to
 * reorder, also past a header into that category; a menu per project and per category), the
 * archived projects, how projects are shown, review, labels and custom lists. One list, like the
 * other tabs; dialogs are opened through [openDialog] and drawn by [SettingsDialogHost].
 *
 * [projectItems] is the tree as [SettingsViewModel.projectItems] has it. While a row is dragged the
 * tab draws the order being made; at the drop the view model takes over and keeps the new order on
 * show until it is stored.
 */
@Composable
internal fun ProjectsTab(
    state: SettingsUiState,
    projectItems: List<ProjectListItem>,
    categories: ProjectCategoryState,
    archivedExpanded: Boolean,
    onArchivedExpandedChange: (Boolean) -> Unit,
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
    listState: LazyListState,
) {
    val haptic = LocalHapticFeedback.current
    val sharedRoutines = rememberSharedRoutineLookup()
    val work = rememberWorkMarking()
    val standaloneSource: StandaloneProjectsSource = koinInject()
    val standaloneIds by standaloneSource.standaloneIds.collectAsStateWithLifecycle(emptySet())
    val standaloneScope = rememberCoroutineScope()
    val setStandalone: (Project, Boolean) -> Unit = { project, want ->
        standaloneScope.launch { standaloneSource.setStandalone(project, want) }
    }
    var liveItems by remember { mutableStateOf<List<ProjectListItem>?>(null) }
    var liveLabels by remember { mutableStateOf<List<Label>?>(null) }
    val items = liveItems ?: projectItems
    val labels = liveLabels ?: state.labels
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val sourceProjectId = settingsProjectId(from.key)
        if (sourceProjectId != null) {
            val current = liveItems ?: projectItems
            val targetIndex = settingsCategoryId(to.key)?.let { current.indexOfCategory(it) }
                ?: settingsProjectId(to.key)?.let { current.indexOfProject(it) }
                ?: return@rememberReorderableLazyListState
            val moved = moveProjectItem(current, sourceProjectId, targetIndex)
            if (moved != null) {
                liveItems = moved
                haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) // a reorder step (design-system-v1, haptics)
            }
            return@rememberReorderableLazyListState
        }
        val sourceLabelId = settingsLabelId(from.key)
        val targetLabelId = settingsLabelId(to.key)
        if (state.labelOrder.canReorder && sourceLabelId != null && targetLabelId != null) {
            val moved = moveItem(liveLabels ?: state.labels, sourceLabelId.toString(), targetLabelId.toString()) { it.id.toString() }
            if (moved != null) {
                liveLabels = moved
                haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
        }
    }

    val savedFilters: SavedFilterImportViewModel = koinViewModel()
    SavedFilterSheetHost(savedFilters)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
    ) {
        inboxSection(state, viewModel, openDialog)
        projectsSection(
            state = state,
            items = items,
            categories = categories,
            reorderState = reorderState,
            // Carried as one row: its subprojects would be left behind, rows to pass.
            onDragStarted = { projectId -> liveItems = (liveItems ?: projectItems).withoutDescendants(projectId) },
            onDragStopped = { projectId ->
                liveItems?.let { dropped ->
                    droppedPlace(dropped, projectId)?.let { (categoryId, ids) -> viewModel.moveProject(projectId, categoryId, ids) }
                }
                liveItems = null
            },
            viewModel = viewModel,
            openDialog = openDialog,
            sharedRoutines = sharedRoutines,
            work = work,
            standaloneIds = standaloneIds,
            onSetStandalone = setStandalone,
        )
        archivedProjectsSection(state, archivedExpanded, onArchivedExpandedChange, viewModel, openDialog, sharedRoutines)
        item(key = "projects_divider") {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        }
        displaySection(state, viewModel, openDialog)
        reviewSection(state, viewModel, openDialog)
        labelsSection(
            state = state,
            labels = labels,
            reorderState = reorderState,
            onLabelDragStopped = { labelId ->
                liveLabels?.let { dropped -> viewModel.reorderLabel(labelId, dropped.map { it.id }) }
                liveLabels = null
            },
            viewModel = viewModel,
            openDialog = openDialog,
        )
        customListsSection(state, viewModel, openDialog, savedFilters)
        item(key = "projects_tab_bottom_spacer") {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

/**
 * Deletes [project], asking first when "Confirm before deleting" is on, and always when it holds
 * shared routines ([sharedRoutines]), which go for everyone (section 6.9).
 */
private fun deleteProject(
    project: Project,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
    sharedRoutines: (Long) -> List<String>,
) {
    if (RoutineSharing.asksBeforeDeleting(state.behaviorPrefs.confirmBeforeDelete, sharedRoutines(project.id))) {
        openDialog(SettingsDialog.DeleteProject(project.id))
    } else {
        viewModel.deleteProject(project.id)
    }
}

/**
 * What a project's "more" menu offers. The Inbox can be edited and given subprojects, nothing else.
 * [onMoveToCategory] and [onAddCategoryAbove] are there for a top-level project (section 13).
 */
/** The "Work project" tick of a project row's menu. */
internal class WorkProjectChoice(val label: String, val isWork: Boolean, val onToggle: () -> Unit)

internal fun projectMenuItems(
    project: Project,
    isInbox: Boolean,
    onEdit: () -> Unit,
    onAddSubproject: () -> Unit,
    onSetInbox: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    onMoveToCategory: (() -> Unit)? = null,
    onAddCategoryAbove: (() -> Unit)? = null,
    /** "Work project" (contract 22.7): its label and whether it is ticked, and what a tap does; none while Work and Personal is off. */
    workProject: WorkProjectChoice? = null,
    /** "Standalone list" (contract 25.2): its label, whether it is ticked, and toggle; null for Inbox. */
    standaloneList: WorkProjectChoice? = null,
): List<RowMenuItem> = buildList {
    add(RowMenuItem(UiText.Res(Res.string.common_edit), onClick = onEdit))
    workProject?.let { add(RowMenuItem(UiText.Raw(it.label), checked = it.isWork, onClick = it.onToggle)) }
    standaloneList?.let { add(RowMenuItem(UiText.Raw(it.label), checked = it.isWork, onClick = it.onToggle)) }
    add(RowMenuItem(UiText.Res(Res.string.settings_projects_add_subproject), onClick = onAddSubproject))
    onMoveToCategory?.let { add(RowMenuItem(UiText.Res(CategoryLabels.MOVE_TO), onClick = it)) }
    onAddCategoryAbove?.let { add(RowMenuItem(UiText.Res(CategoryLabels.ADD_ABOVE), onClick = it)) }
    if (!isInbox) {
        add(RowMenuItem(UiText.Res(Res.string.settings_projects_set_inbox), onClick = onSetInbox))
        add(RowMenuItem(UiText.Res(Res.string.settings_projects_archive), onClick = onArchive))
        add(RowMenuItem(UiText.Res(Res.string.common_delete), destructive = true, onClick = onDelete))
    }
}

private fun LazyListScope.projectsSection(
    state: SettingsUiState,
    items: List<ProjectListItem>,
    categories: ProjectCategoryState,
    reorderState: ReorderableLazyListState,
    onDragStarted: (projectId: Long) -> Unit,
    onDragStopped: (projectId: Long) -> Unit,
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
    sharedRoutines: (Long) -> List<String>,
    work: WorkMarking,
    standaloneIds: Set<Long>,
    onSetStandalone: (Project, Boolean) -> Unit,
) {
    item(key = "projects_header") {
        SectionTitle(
            title = stringResource(Res.string.settings_projects_title),
            onAdd = { openDialog(SettingsDialog.ProjectEditor(null)) },
        )
    }

    item(key = "projects_hint") {
        Text(
            text = stringResource(Res.string.settings_projects_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
        )
    }

    if (items.isEmpty()) {
        item(key = "projects_empty") {
            Text(
                text = stringResource(Res.string.settings_projects_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        return
    }

    // What a screen reader (which cannot drag) moves by: the ids of each level in display order,
    // within its category.
    val siblings = levelSiblings(items)
    val categoryIds = categories.categories.map { it.id }
    // "Add category above" follows the drawer's list (section 13.2), where the Inbox is not listed.
    val groups = ProjectCategories.layout(state.projects, state.inboxProjectId, categories)
    items(
        items,
        key = { item ->
            when (item) {
                is ProjectListItem.Header -> settingsCategoryKey(item.category.id)
                is ProjectListItem.Row -> settingsProjectKey(item.row.project.id)
            }
        },
        contentType = { if (it is ProjectListItem.Header) "category" else "project" },
    ) { item ->
        when (item) {
            is ProjectListItem.Header -> {
                val category = item.category
                val index = categoryIds.indexOf(category.id)
                ReorderableItem(reorderState, key = settingsCategoryKey(category.id)) {
                    CategoryHeader(
                        category = category,
                        count = item.count,
                        collapsed = false,
                        startPadding = 16.dp,
                        onToggle = null,
                        onRename = { openDialog(SettingsDialog.RenameCategory(category.id)) },
                        onMoveUp = if (index > 0) ({ viewModel.moveCategory(category.id, -1) }) else null,
                        onMoveDown = if (index in 0 until categoryIds.lastIndex) ({ viewModel.moveCategory(category.id, 1) }) else null,
                        onDelete = { viewModel.deleteCategory(category) },
                    )
                }
            }
            is ProjectListItem.Row -> {
                val row = item.row
                val project = row.project
                val isInbox = project.id == state.inboxProjectId
                val levelIds = siblings[project.id].orEmpty()
                val topLevel = ProjectCategories.isTopLevel(project, state.projects, state.inboxProjectId)
                val workLabel = stringResource(Res.string.work_project_menu)
                val isWork = work.enabled && project.id in work.projects
                val standaloneLabel = stringResource(Res.string.project_menu_standalone)
                val isStandalone = !isInbox && project.id in standaloneIds
                LongPressReorderableRow(
                    reorderState = reorderState,
                    key = settingsProjectKey(project.id),
                    onDragStarted = { onDragStarted(project.id) },
                    onDragStopped = { onDragStopped(project.id) },
                ) { clickGuard ->
                    SettingsProjectRow(
                        project = project,
                        depth = row.depth,
                        isInbox = isInbox,
                        isWork = isWork,
                        isStandalone = isStandalone,
                        onEdit = clickGuard.guarded { openDialog(SettingsDialog.ProjectEditor(project.id)) },
                        menuItems = projectMenuItems(
                            project = project,
                            isInbox = isInbox,
                            onEdit = { openDialog(SettingsDialog.ProjectEditor(project.id)) },
                            onAddSubproject = { openDialog(SettingsDialog.SubprojectEditor(project.id)) },
                            onSetInbox = { viewModel.setInboxProject(project.id) },
                            onArchive = { openDialog(SettingsDialog.ArchiveProject(project.id)) },
                            onDelete = { deleteProject(project, state, viewModel, openDialog, sharedRoutines) },
                            onMoveToCategory = if (topLevel) ({ openDialog(SettingsDialog.MoveToCategory(project.id)) }) else null,
                            onAddCategoryAbove = if (topLevel && ProjectCategories.canSplitAt(groups, project.id)) {
                                { openDialog(SettingsDialog.AddCategoryAbove(project.id)) }
                            } else {
                                null
                            },
                            workProject = if (work.enabled && !isInbox) {
                                WorkProjectChoice(workLabel, isWork) { work.setProject(project.id, !isWork, state.projects) }
                            } else {
                                null
                            },
                            standaloneList = if (!isInbox) {
                                WorkProjectChoice(standaloneLabel, isStandalone) { onSetStandalone(project, !isStandalone) }
                            } else {
                                null
                            },
                        ),
                        modifier = Modifier.moveCustomActions(
                            onMoveUp = moveIdBy(levelIds, project.id, -1)
                                ?.let { order -> { viewModel.moveProject(project.id, item.categoryId, order) } },
                            onMoveDown = moveIdBy(levelIds, project.id, 1)
                                ?.let { order -> { viewModel.moveProject(project.id, item.categoryId, order) } },
                        ),
                    )
                }
            }
        }
    }

    item(key = "new_category") {
        TextButton(
            onClick = { openDialog(SettingsDialog.NewCategory) },
            modifier = Modifier.padding(start = 4.dp),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(CategoryLabels.NEW))
        }
    }
}

/** The archived projects: one row that opens and closes them, shown only when there are any. */
private fun LazyListScope.archivedProjectsSection(
    state: SettingsUiState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
    sharedRoutines: (Long) -> List<String>,
) {
    if (state.archivedProjects.isEmpty()) return

    item(key = "archived_projects_group") {
        ArchivedGroupRow(
            count = state.archivedProjects.size,
            expanded = expanded,
            onToggle = { onExpandedChange(!expanded) },
        )
    }

    if (expanded) {
        val archivedRows = visibleProjectRows(buildProjectTree(state.archivedProjects), emptySet())
        items(archivedRows, key = { "archived_project_${it.project.id}" }, contentType = { "archived_project" }) { row ->
            val project = row.project
            ArchivedProjectRow(
                project = project,
                depth = row.depth,
                onRestore = { viewModel.restoreProject(project) },
                menuItems = buildList {
                    add(RowMenuItem(UiText.Res(Res.string.settings_projects_restore), onClick = { viewModel.restoreProject(project) }))
                    // An Inbox archived elsewhere is not deleted from here, as before.
                    if (project.id != state.inboxProjectId) {
                        add(
                            RowMenuItem(UiText.Res(Res.string.common_delete), destructive = true, onClick = {
                                deleteProject(project, state, viewModel, openDialog, sharedRoutines)
                            }),
                        )
                    }
                },
            )
        }
    }
}
