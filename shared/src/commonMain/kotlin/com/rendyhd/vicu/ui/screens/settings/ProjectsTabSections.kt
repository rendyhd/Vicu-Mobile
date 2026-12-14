package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.data.repository.AnytimePreferences
import com.rendyhd.vicu.data.repository.ProjectShowDonePreferences
import com.rendyhd.vicu.resources.settings_anytime_exclude_dated_description
import com.rendyhd.vicu.resources.settings_anytime_exclude_dated_title
import com.rendyhd.vicu.resources.settings_show_done_description
import com.rendyhd.vicu.resources.settings_show_done_title
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.data.local.SubprojectDisplayMode
import com.rendyhd.vicu.domain.model.CustomList
import com.rendyhd.vicu.domain.model.CustomListSyncStatus
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_retry
import com.rendyhd.vicu.resources.nav_inbox
import com.rendyhd.vicu.resources.settings_dialog_days
import com.rendyhd.vicu.resources.settings_display_count
import com.rendyhd.vicu.resources.settings_display_count_description
import com.rendyhd.vicu.resources.settings_display_count_include_subprojects
import com.rendyhd.vicu.resources.settings_display_count_include_subprojects_description
import com.rendyhd.vicu.resources.settings_display_own_order
import com.rendyhd.vicu.resources.settings_display_own_order_reset
import com.rendyhd.vicu.resources.settings_display_progress
import com.rendyhd.vicu.resources.settings_display_progress_description
import com.rendyhd.vicu.resources.settings_display_subprojects
import com.rendyhd.vicu.resources.settings_display_subprojects_description
import com.rendyhd.vicu.resources.settings_display_subprojects_rows
import com.rendyhd.vicu.resources.settings_display_subprojects_sections
import com.rendyhd.vicu.resources.settings_display_task_order
import com.rendyhd.vicu.resources.settings_display_title
import com.rendyhd.vicu.resources.settings_inbox_archived
import com.rendyhd.vicu.resources.settings_inbox_choose
import com.rendyhd.vicu.resources.settings_inbox_exclude_dated
import com.rendyhd.vicu.resources.settings_inbox_exclude_dated_description
import com.rendyhd.vicu.resources.settings_inbox_not_set
import com.rendyhd.vicu.resources.settings_inbox_project
import com.rendyhd.vicu.resources.settings_labels_empty
import com.rendyhd.vicu.resources.settings_labels_hint_manual
import com.rendyhd.vicu.resources.settings_labels_sort
import com.rendyhd.vicu.resources.settings_labels_title
import com.rendyhd.vicu.resources.settings_lists_empty
import com.rendyhd.vicu.resources.settings_lists_pending
import com.rendyhd.vicu.resources.settings_lists_syncing
import com.rendyhd.vicu.resources.settings_lists_title
import com.rendyhd.vicu.resources.settings_review_cadence
import com.rendyhd.vicu.resources.settings_review_enable
import com.rendyhd.vicu.resources.settings_review_enable_description
import com.rendyhd.vicu.resources.settings_review_exclude_inbox
import com.rendyhd.vicu.resources.settings_review_exclude_inbox_description
import com.rendyhd.vicu.resources.settings_review_excluded
import com.rendyhd.vicu.resources.settings_review_excluded_count
import com.rendyhd.vicu.resources.settings_review_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.ui.components.shared.labelOrderLabel
import com.rendyhd.vicu.ui.components.shared.taskOrderLabel
import com.rendyhd.vicu.ui.components.task.moveCustomActions
import com.rendyhd.vicu.ui.navigation.LongPressReorderableRow
import com.rendyhd.vicu.util.moveIdBy
import sh.calvin.reorderable.ReorderableLazyListState

// The sections of the Projects tab other than the project tree itself (ProjectsTab).

/** The Inbox: which project it is, and whether dated tasks leave it. */
internal fun LazyListScope.inboxSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
) {
    item(key = "inbox_header") {
        SubsectionHeading(stringResource(Res.string.nav_inbox))
    }

    item(key = "inbox_project") {
        val activeInbox = state.projects.find { it.id == state.inboxProjectId }
        val archivedInbox = state.archivedProjects.find { it.id == state.inboxProjectId }
        val inboxName = activeInbox?.title
            ?: archivedInbox?.let { stringResource(Res.string.settings_inbox_archived, it.title) }
            ?: stringResource(Res.string.settings_inbox_not_set)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = { openDialog(SettingsDialog.InboxPicker) })
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.settings_inbox_project),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = inboxName,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (archivedInbox != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = stringResource(Res.string.settings_inbox_choose),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }

    item(key = "inbox_exclude_dated") {
        SwitchRow(
            label = stringResource(Res.string.settings_inbox_exclude_dated),
            description = stringResource(Res.string.settings_inbox_exclude_dated_description),
            checked = state.behaviorPrefs.inboxExcludeDated,
            onCheckedChange = viewModel::setInboxExcludeDated,
        )
    }

    item(key = "inbox_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

/**
 * How projects are shown: the order of their tasks, subprojects in a project view, and the
 * drawer's progress rings.
 */
internal fun LazyListScope.displaySection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
) {
    item(key = "display_header") {
        SubsectionHeading(stringResource(Res.string.settings_display_title))
    }

    item(key = "task_order") {
        SettingsValueRow(
            label = stringResource(Res.string.settings_display_task_order),
            value = taskOrderLabel(state.taskOrders.global),
            onClick = { openDialog(SettingsDialog.TaskOrderPicker) },
        )
    }

    // The projects given their own order from their screen ("Sort tasks"), and a way back.
    val ownOrderCount = projectsWithOwnTaskOrder(state)
    if (ownOrderCount > 0) {
        item(key = "task_order_overrides") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pluralStringResource(Res.plurals.settings_display_own_order, ownOrderCount, ownOrderCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = viewModel::clearProjectTaskOrders) { Text(stringResource(Res.string.settings_display_own_order_reset)) }
            }
        }
    }

    item(key = "subproject_display_mode") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(text = stringResource(Res.string.settings_display_subprojects), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(Res.string.settings_display_subprojects_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            @OptIn(ExperimentalMaterial3Api::class)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(
                    SubprojectDisplayMode.SECTIONS to stringResource(Res.string.settings_display_subprojects_sections),
                    SubprojectDisplayMode.PROJECT_ROWS to stringResource(Res.string.settings_display_subprojects_rows),
                )
                options.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = state.behaviorPrefs.subprojectDisplayMode == mode,
                        onClick = { viewModel.setSubprojectDisplayMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    ) {
                        Text(label)
                    }
                }
            }
        }
    }

    item(key = "show_project_progress") {
        SwitchRow(
            label = stringResource(Res.string.settings_display_progress),
            description = stringResource(Res.string.settings_display_progress_description),
            checked = state.behaviorPrefs.showProjectProgress,
            onCheckedChange = viewModel::setShowProjectProgress,
        )
    }

    item(key = "show_project_task_count") {
        SwitchRow(
            label = stringResource(Res.string.settings_display_count),
            description = stringResource(Res.string.settings_display_count_description),
            checked = state.behaviorPrefs.showProjectTaskCount,
            onCheckedChange = viewModel::setShowProjectTaskCount,
        )
    }

    if (state.behaviorPrefs.showProjectTaskCount) {
        item(key = "include_subproject_task_count") {
            SwitchRow(
                label = stringResource(Res.string.settings_display_count_include_subprojects),
                description = stringResource(Res.string.settings_display_count_include_subprojects_description),
                checked = state.behaviorPrefs.includeSubprojectTaskCount,
                onCheckedChange = viewModel::setIncludeSubprojectTaskCount,
            )
        }
    }

    item(key = "show_done") {
        ShowDoneSetting()
    }

    item(key = "anytime_exclude_dated") {
        AnytimeExcludeDatedSetting()
    }

    item(key = "display_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

/**
 * "Show completed tasks" (contract 12.6), a synced setting: while it is on, every project's list and
 * the Inbox end with a folded Completed row.
 */
@Composable
private fun ShowDoneSetting() {
    val preferences = koinInject<ProjectShowDonePreferences>()
    val scope = rememberCoroutineScope()
    val showDone by preferences.showDone.collectAsStateWithLifecycle(false)
    SwitchRow(
        label = stringResource(Res.string.settings_show_done_title),
        description = stringResource(Res.string.settings_show_done_description),
        checked = showDone,
        onCheckedChange = { on -> scope.launch { preferences.set(on) } },
    )
}

/**
 * "Hide dated tasks in Anytime" (contract 11.3), a synced setting: while it is on, Anytime leaves
 * out tasks that have a due date.
 */
@Composable
private fun AnytimeExcludeDatedSetting() {
    val preferences = koinInject<AnytimePreferences>()
    val scope = rememberCoroutineScope()
    val excludeDated by preferences.excludeDated.collectAsStateWithLifecycle(false)
    SwitchRow(
        label = stringResource(Res.string.settings_anytime_exclude_dated_title),
        description = stringResource(Res.string.settings_anytime_exclude_dated_description),
        checked = excludeDated,
        onCheckedChange = { on -> scope.launch { preferences.set(on) } },
    )
}

/** How many of the user's projects (archived ones too) have an order of their own. */
internal fun projectsWithOwnTaskOrder(state: SettingsUiState): Int {
    val ids = state.taskOrders.projectOverrides.keys
    return state.projects.count { it.id in ids } + state.archivedProjects.count { it.id in ids }
}

/** The summary of the "Excluded from review" row: the project's name when there is one, else how many. */
internal fun excludedFromReviewSummary(projects: List<Project>): UiText =
    projects.singleOrNull()?.let { UiText.Raw(it.title) }
        ?: UiText.Plural(Res.plurals.settings_review_excluded_count, projects.size)

/** Review tracking, and the projects left out of it. */
internal fun LazyListScope.reviewSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
) {
    item(key = "review_header") {
        SubsectionHeading(stringResource(Res.string.settings_review_title))
    }
    item(key = "review_enabled") {
        SwitchRow(
            label = stringResource(Res.string.settings_review_enable),
            description = stringResource(Res.string.settings_review_enable_description),
            checked = state.reviewPrefs.enabled,
            onCheckedChange = viewModel::setReviewEnabled,
        )
    }
    if (state.reviewPrefs.enabled) {
        item(key = "review_cadence") {
            SettingsValueRow(
                label = stringResource(Res.string.settings_review_cadence),
                value = pluralStringResource(Res.plurals.settings_dialog_days, state.reviewPrefs.defaultCadenceDays, state.reviewPrefs.defaultCadenceDays),
                onClick = { openDialog(SettingsDialog.ReviewCadence) },
            )
        }
        item(key = "review_exclude_inbox") {
            SwitchRow(
                label = stringResource(Res.string.settings_review_exclude_inbox),
                description = stringResource(Res.string.settings_review_exclude_inbox_description),
                checked = state.reviewPrefs.excludeInbox,
                onCheckedChange = viewModel::setReviewExcludeInbox,
            )
        }
        if (state.excludedFromReview.isNotEmpty()) {
            item(key = "review_excluded") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = { openDialog(SettingsDialog.ExcludedFromReview) })
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.settings_review_excluded),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = excludedFromReviewSummary(state.excludedFromReview).text(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
    item(key = "review_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

internal fun LazyListScope.labelsSection(
    state: SettingsUiState,
    labels: List<Label> = state.labels,
    reorderState: ReorderableLazyListState? = null,
    onLabelDragStopped: (labelId: Long) -> Unit = {},
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
) {
    fun deleteLabel(label: Label) {
        if (state.behaviorPrefs.confirmBeforeDelete) {
            openDialog(SettingsDialog.DeleteLabel(label.id))
        } else {
            viewModel.deleteLabel(label.id)
        }
    }

    item(key = "labels_header") {
        SectionTitle(
            title = stringResource(Res.string.settings_labels_title),
            onAdd = { openDialog(SettingsDialog.LabelEditor(null)) },
        )
    }

    item(key = "labels_sort") {
        SettingsValueRow(
            label = stringResource(Res.string.settings_labels_sort),
            value = labelOrderLabel(state.labelOrder),
            onClick = { openDialog(SettingsDialog.LabelOrderPicker) },
        )
    }

    if (state.labelOrder.canReorder && labels.isNotEmpty()) {
        item(key = "labels_manual_hint") {
            Text(
                text = stringResource(Res.string.settings_labels_hint_manual),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
            )
        }
    }

    if (labels.isEmpty()) {
        item(key = "labels_empty") {
            Text(
                text = stringResource(Res.string.settings_labels_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    } else if (state.labelOrder.canReorder && reorderState != null) {
        val labelIds = labels.map { it.id }
        items(labels, key = { settingsLabelKey(it.id) }, contentType = { "label" }) { label ->
            LongPressReorderableRow(
                reorderState = reorderState,
                key = settingsLabelKey(label.id),
                onDragStopped = { onLabelDragStopped(label.id) },
            ) { clickGuard ->
                LabelRow(
                    label = label,
                    onEdit = clickGuard.guarded { openDialog(SettingsDialog.LabelEditor(label.id)) },
                    onDelete = { deleteLabel(label) },
                    modifier = Modifier.moveCustomActions(
                        onMoveUp = moveIdBy(labelIds, label.id, -1)
                            ?.let { order -> { viewModel.reorderLabel(label.id, order) } },
                        onMoveDown = moveIdBy(labelIds, label.id, 1)
                            ?.let { order -> { viewModel.reorderLabel(label.id, order) } },
                    ),
                )
            }
        }
    } else {
        items(labels, key = { "label_${it.id}" }, contentType = { "label" }) { label ->
            LabelRow(
                label = label,
                onEdit = { openDialog(SettingsDialog.LabelEditor(label.id)) },
                onDelete = { deleteLabel(label) },
            )
        }
    }

    item(key = "labels_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

internal fun LazyListScope.customListsSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
    savedFilters: SavedFilterImportViewModel? = null,
) {
    fun deleteCustomList(list: CustomList) {
        if (state.behaviorPrefs.confirmBeforeDelete) {
            openDialog(SettingsDialog.DeleteCustomList(list.id))
        } else {
            viewModel.deleteCustomList(list.id)
        }
    }

    item(key = "lists_header") {
        SectionTitle(
            title = stringResource(Res.string.settings_lists_title),
            onAdd = { openDialog(SettingsDialog.CustomListEditor(null)) },
        )
    }

    if (state.customListSyncStatus !is CustomListSyncStatus.Idle) {
        item(key = "lists_sync_status") {
            val status = state.customListSyncStatus
            val message = when (status) {
                CustomListSyncStatus.Idle -> ""
                CustomListSyncStatus.Syncing -> stringResource(Res.string.settings_lists_syncing)
                CustomListSyncStatus.Pending -> stringResource(Res.string.settings_lists_pending)
                is CustomListSyncStatus.Offline -> status.message.text()
                is CustomListSyncStatus.Error -> status.message.text()
                is CustomListSyncStatus.UpdateRequired -> status.message.text()
            }
            val canRetry = status is CustomListSyncStatus.Pending ||
                status is CustomListSyncStatus.Offline ||
                status is CustomListSyncStatus.Error
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status is CustomListSyncStatus.Error ||
                        status is CustomListSyncStatus.UpdateRequired
                    ) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f),
                )
                if (canRetry) {
                    TextButton(onClick = viewModel::retryCustomListSync) { Text(stringResource(Res.string.common_retry)) }
                }
            }
        }
    }

    savedFilters?.let { importer ->
        item(key = "lists_saved_filter_offer") { SavedFilterOffer(importer) }
    }

    if (state.customLists.isEmpty()) {
        item(key = "lists_empty") {
            Text(
                text = stringResource(Res.string.settings_lists_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    } else {
        items(state.customLists, key = { "list_${it.id}" }, contentType = { "list" }) { list ->
            CustomListRow(
                customList = list,
                onEdit = { openDialog(SettingsDialog.CustomListEditor(list.id)) },
                onDelete = { deleteCustomList(list) },
            )
        }
    }

    savedFilters?.let { importer ->
        item(key = "lists_import_saved_filters") { ImportSavedFiltersRow(importer) }
    }

    item(key = "lists_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}
