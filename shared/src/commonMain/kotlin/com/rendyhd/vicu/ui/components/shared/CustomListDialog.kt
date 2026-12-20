package com.rendyhd.vicu.ui.components.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.SuggestionChip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import com.rendyhd.vicu.domain.model.ListSortKey
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.domain.model.CustomList
import com.rendyhd.vicu.domain.model.CustomListFilter
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.ui.components.category.LocalProjectCategories
import com.rendyhd.vicu.ui.components.collab.LocalCollab
import com.rendyhd.vicu.util.CustomListFilterBuilder
import com.rendyhd.vicu.util.normalizeListColor
import com.rendyhd.vicu.util.parseHexColor
import com.rendyhd.vicu.util.randomUuid
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_color
import com.rendyhd.vicu.resources.common_create
import com.rendyhd.vicu.resources.common_name
import com.rendyhd.vicu.resources.common_none
import com.rendyhd.vicu.resources.common_save
import com.rendyhd.vicu.resources.custom_list_add_to
import com.rendyhd.vicu.resources.custom_list_assigned
import com.rendyhd.vicu.resources.custom_list_assigned_any
import com.rendyhd.vicu.resources.custom_list_assigned_me
import com.rendyhd.vicu.resources.custom_list_assigned_nobody
import com.rendyhd.vicu.resources.custom_list_assigned_others
import com.rendyhd.vicu.resources.custom_list_changed
import com.rendyhd.vicu.resources.custom_list_reminder
import com.rendyhd.vicu.resources.custom_list_reminder_has
import com.rendyhd.vicu.resources.custom_list_reminder_none
import com.rendyhd.vicu.resources.custom_list_changed_any
import com.rendyhd.vicu.resources.custom_list_changed_days
import com.rendyhd.vicu.resources.custom_list_changed_today
import com.rendyhd.vicu.resources.custom_list_comments
import com.rendyhd.vicu.resources.custom_list_comments_any
import com.rendyhd.vicu.resources.custom_list_comments_unread
import com.rendyhd.vicu.resources.custom_list_due_all
import com.rendyhd.vicu.resources.custom_list_due_filter
import com.rendyhd.vicu.resources.custom_list_due_has_date
import com.rendyhd.vicu.resources.custom_list_due_no_date
import com.rendyhd.vicu.resources.custom_list_due_overdue
import com.rendyhd.vicu.resources.custom_list_due_this_month
import com.rendyhd.vicu.resources.custom_list_due_this_week
import com.rendyhd.vicu.resources.custom_list_due_today
import com.rendyhd.vicu.resources.custom_list_edit_title
import com.rendyhd.vicu.resources.custom_list_categories
import com.rendyhd.vicu.resources.custom_list_categories_all
import com.rendyhd.vicu.resources.custom_list_categories_excluded
import com.rendyhd.vicu.resources.custom_list_categories_included
import com.rendyhd.vicu.resources.custom_list_categories_none_excluded
import com.rendyhd.vicu.resources.custom_list_category_unavailable
import com.rendyhd.vicu.resources.custom_list_exclude
import com.rendyhd.vicu.resources.custom_list_exclude_subprojects
import com.rendyhd.vicu.resources.custom_list_exclude_subtasks
import com.rendyhd.vicu.resources.custom_list_icon
import com.rendyhd.vicu.resources.custom_list_imported_filter
import com.rendyhd.vicu.resources.custom_list_imported_view
import com.rendyhd.vicu.resources.custom_list_inbox_default
import com.rendyhd.vicu.resources.custom_list_include
import com.rendyhd.vicu.resources.custom_list_include_done
import com.rendyhd.vicu.resources.custom_list_include_overdue
import com.rendyhd.vicu.resources.custom_list_include_subprojects
import com.rendyhd.vicu.resources.custom_list_include_today
import com.rendyhd.vicu.resources.custom_list_blocked
import com.rendyhd.vicu.resources.custom_list_blocked_hide
import com.rendyhd.vicu.resources.custom_list_blocked_note
import com.rendyhd.vicu.resources.custom_list_blocked_only
import com.rendyhd.vicu.resources.custom_list_blocked_show
import com.rendyhd.vicu.resources.custom_list_blockers_first
import com.rendyhd.vicu.resources.custom_list_blockers_first_note
import com.rendyhd.vicu.resources.custom_list_labels
import com.rendyhd.vicu.resources.custom_list_labels_all
import com.rendyhd.vicu.resources.custom_list_labels_selected
import com.rendyhd.vicu.resources.custom_list_new_title
import com.rendyhd.vicu.resources.custom_list_newer_version
import com.rendyhd.vicu.resources.custom_list_order
import com.rendyhd.vicu.resources.custom_list_order_a_to_z
import com.rendyhd.vicu.resources.custom_list_order_ascending
import com.rendyhd.vicu.resources.custom_list_order_descending
import com.rendyhd.vicu.resources.custom_list_order_done_first
import com.rendyhd.vicu.resources.custom_list_order_highest
import com.rendyhd.vicu.resources.custom_list_order_latest
import com.rendyhd.vicu.resources.custom_list_order_least_done
import com.rendyhd.vicu.resources.custom_list_order_lowest
import com.rendyhd.vicu.resources.custom_list_order_most_done
import com.rendyhd.vicu.resources.custom_list_order_newest
import com.rendyhd.vicu.resources.custom_list_order_oldest
import com.rendyhd.vicu.resources.custom_list_order_open_first
import com.rendyhd.vicu.resources.custom_list_order_soonest
import com.rendyhd.vicu.resources.custom_list_order_z_to_a
import com.rendyhd.vicu.resources.custom_list_project_unavailable
import com.rendyhd.vicu.resources.custom_list_projects
import com.rendyhd.vicu.resources.custom_list_projects_all
import com.rendyhd.vicu.resources.custom_list_projects_excluded
import com.rendyhd.vicu.resources.custom_list_projects_included
import com.rendyhd.vicu.resources.custom_list_projects_none_excluded
import com.rendyhd.vicu.resources.custom_list_rule
import com.rendyhd.vicu.resources.custom_list_rule_help
import com.rendyhd.vicu.resources.custom_list_rule_nulls
import com.rendyhd.vicu.resources.custom_list_shared_heading
import com.rendyhd.vicu.resources.custom_list_shared_note
import com.rendyhd.vicu.resources.custom_list_shared_only
import com.rendyhd.vicu.resources.custom_list_sort_by
import com.rendyhd.vicu.resources.custom_list_sort_created
import com.rendyhd.vicu.resources.custom_list_sort_done
import com.rendyhd.vicu.resources.custom_list_sort_done_at
import com.rendyhd.vicu.resources.custom_list_sort_due_date
import com.rendyhd.vicu.resources.custom_list_sort_end_date
import com.rendyhd.vicu.resources.custom_list_sort_id
import com.rendyhd.vicu.resources.custom_list_sort_percent_done
import com.rendyhd.vicu.resources.custom_list_sort_project_order
import com.rendyhd.vicu.resources.custom_list_sort_project_order_note
import com.rendyhd.vicu.resources.custom_list_sort_reminder
import com.rendyhd.vicu.resources.picker_priority_title
import com.rendyhd.vicu.resources.custom_list_sort_start_date
import com.rendyhd.vicu.resources.custom_list_sort_title
import com.rendyhd.vicu.resources.custom_list_sort_updated
import com.rendyhd.vicu.resources.custom_list_then_by
import com.rendyhd.vicu.resources.custom_list_then_order
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.resources.custom_list_phrase_a_to_z
import com.rendyhd.vicu.resources.custom_list_phrase_ascending
import com.rendyhd.vicu.resources.custom_list_phrase_descending
import com.rendyhd.vicu.resources.custom_list_phrase_done_first
import com.rendyhd.vicu.resources.custom_list_phrase_highest
import com.rendyhd.vicu.resources.custom_list_phrase_latest
import com.rendyhd.vicu.resources.custom_list_phrase_least_done
import com.rendyhd.vicu.resources.custom_list_phrase_lowest
import com.rendyhd.vicu.resources.custom_list_phrase_most_done
import com.rendyhd.vicu.resources.custom_list_phrase_newest
import com.rendyhd.vicu.resources.custom_list_phrase_oldest
import com.rendyhd.vicu.resources.custom_list_phrase_open_first
import com.rendyhd.vicu.resources.custom_list_phrase_soonest
import com.rendyhd.vicu.resources.custom_list_phrase_z_to_a

private val DUE_DATE_OPTIONS = listOf(
    "all" to UiText.Res(Res.string.custom_list_due_all),
    "overdue" to UiText.Res(Res.string.custom_list_due_overdue),
    "today" to UiText.Res(Res.string.custom_list_due_today),
    "this_week" to UiText.Res(Res.string.custom_list_due_this_week),
    "this_month" to UiText.Res(Res.string.custom_list_due_this_month),
    "has_due_date" to UiText.Res(Res.string.custom_list_due_has_date),
    "no_due_date" to UiText.Res(Res.string.custom_list_due_no_date),
)

/** The sorts the editor offers, named in the catalog: every key [CustomListFilterBuilder.sortTasks] understands. */
internal val SORT_BY_CHOICES: List<Pair<String, UiText>> = listOf(
    "due_date" to UiText.Res(Res.string.custom_list_sort_due_date),
    "start_date" to UiText.Res(Res.string.custom_list_sort_start_date),
    "end_date" to UiText.Res(Res.string.custom_list_sort_end_date),
    "created" to UiText.Res(Res.string.custom_list_sort_created),
    "updated" to UiText.Res(Res.string.custom_list_sort_updated),
    "done_at" to UiText.Res(Res.string.custom_list_sort_done_at),
    "priority" to UiText.Res(Res.string.picker_priority_title),
    "percent_done" to UiText.Res(Res.string.custom_list_sort_percent_done),
    "title" to UiText.Res(Res.string.custom_list_sort_title),
    "done" to UiText.Res(Res.string.custom_list_sort_done),
    "id" to UiText.Res(Res.string.custom_list_sort_id),
    "position" to UiText.Res(Res.string.custom_list_sort_project_order),
    "reminder" to UiText.Res(Res.string.custom_list_sort_reminder),
)

/** What a sort choice does, where its name alone does not say it (cross-app semantics 3.6). */
internal val SORT_BY_NOTES: Map<String, UiText> = mapOf(
    "position" to UiText.Res(Res.string.custom_list_sort_project_order_note),
)

/** The blocked condition (cross-app semantics 3.2): absent is Show. */
internal val BLOCKED_OPTIONS = listOf(
    "" to UiText.Res(Res.string.custom_list_blocked_show),
    "hide" to UiText.Res(Res.string.custom_list_blocked_hide),
    "only" to UiText.Res(Res.string.custom_list_blocked_only),
)

/** The two orders of [sortBy], named for the field ("Soonest first", "A to Z"), in the catalog. */
internal fun orderChoices(sortBy: String): List<Pair<String, UiText>> {
    val (asc, desc) = when (sortBy) {
        "due_date", "start_date", "end_date", "reminder" ->
            UiText.Res(Res.string.custom_list_order_soonest) to UiText.Res(Res.string.custom_list_order_latest)
        "created", "updated", "done_at", "id" ->
            UiText.Res(Res.string.custom_list_order_oldest) to UiText.Res(Res.string.custom_list_order_newest)
        "priority" -> UiText.Res(Res.string.custom_list_order_lowest) to UiText.Res(Res.string.custom_list_order_highest)
        "percent_done" ->
            UiText.Res(Res.string.custom_list_order_least_done) to UiText.Res(Res.string.custom_list_order_most_done)
        "title" -> UiText.Res(Res.string.custom_list_order_a_to_z) to UiText.Res(Res.string.custom_list_order_z_to_a)
        "done" -> UiText.Res(Res.string.custom_list_order_open_first) to UiText.Res(Res.string.custom_list_order_done_first)
        else -> UiText.Res(Res.string.custom_list_order_ascending) to UiText.Res(Res.string.custom_list_order_descending)
    }
    return listOf("asc" to asc, "desc" to desc)
}

/**
 * The two orders of [sortBy] as they read after the field in a sentence ("Priority, highest first"),
 * for the saved-filter summary in Settings; [orderChoices] are the editor's menu items.
 */
internal fun orderPhrases(sortBy: String): List<Pair<String, UiText>> {
    val (asc, desc) = when (sortBy) {
        "due_date", "start_date", "end_date", "reminder" -> Res.string.custom_list_phrase_soonest to Res.string.custom_list_phrase_latest
        "created", "updated", "done_at", "id" -> Res.string.custom_list_phrase_oldest to Res.string.custom_list_phrase_newest
        "priority" -> Res.string.custom_list_phrase_lowest to Res.string.custom_list_phrase_highest
        "percent_done" -> Res.string.custom_list_phrase_least_done to Res.string.custom_list_phrase_most_done
        "title" -> Res.string.custom_list_phrase_a_to_z to Res.string.custom_list_phrase_z_to_a
        "done" -> Res.string.custom_list_phrase_open_first to Res.string.custom_list_phrase_done_first
        else -> Res.string.custom_list_phrase_ascending to Res.string.custom_list_phrase_descending
    }
    return listOf("asc" to UiText.Res(asc), "desc" to UiText.Res(desc))
}

/** "Then by" choices: None and every key but the first. */
internal fun thenByOptions(sortBy: String, current: String): List<Pair<String, UiText>> {
    val others = SORT_BY_CHOICES.filter { it.first != sortBy }
    val kept = if (current.isEmpty() || others.any { it.first == current }) others
    else others + (current to UiText.Res(Res.string.custom_list_newer_version))
    return listOf("" to UiText.Res(Res.string.common_none)) + kept
}

/** "Changed" counts local days with today included (cross-app semantics 3.3); 0 is no condition. */
private val CHANGED_OPTIONS = listOf(
    0 to UiText.Res(Res.string.custom_list_changed_any),
    1 to UiText.Res(Res.string.custom_list_changed_today),
    3 to UiText.Res(Res.string.custom_list_changed_days, 3),
    7 to UiText.Res(Res.string.custom_list_changed_days, 7),
    30 to UiText.Res(Res.string.custom_list_changed_days, 30),
)

/** The "Changed" choices, with a value from another device that is not among them kept selectable. */
internal fun changedOptions(current: Int?): List<Pair<String, UiText>> {
    val offered = CHANGED_OPTIONS.map { (days, label) -> days.toString() to label }
    return if (current == null || current < 1 || CHANGED_OPTIONS.any { it.first == current }) offered
    else offered + (current.toString() to UiText.Res(Res.string.custom_list_changed_days, current))
}

internal val ASSIGNED_OPTIONS = listOf(
    "" to UiText.Res(Res.string.custom_list_assigned_any),
    "me" to UiText.Res(Res.string.custom_list_assigned_me),
    "others" to UiText.Res(Res.string.custom_list_assigned_others),
    "nobody" to UiText.Res(Res.string.custom_list_assigned_nobody),
)

internal val COMMENTS_OPTIONS = listOf(
    "" to UiText.Res(Res.string.custom_list_assigned_any),
    "unread" to UiText.Res(Res.string.custom_list_comments_unread),
    "any" to UiText.Res(Res.string.custom_list_comments_any),
)

/** The reminder condition (cross-app semantics 3.2): a time or place reminder, or none. */
internal val REMINDER_OPTIONS = listOf(
    "" to UiText.Res(Res.string.custom_list_assigned_any),
    "any" to UiText.Res(Res.string.custom_list_reminder_has),
    "none" to UiText.Res(Res.string.custom_list_reminder_none),
)

/** [options] plus [value] when this version does not offer it (from a newer app), so saving keeps it. */
internal fun withKeptValue(options: List<Pair<String, UiText>>, value: String): List<Pair<String, UiText>> =
    if (options.any { it.first == value }) options else options + (value to UiText.Res(Res.string.custom_list_newer_version))

/** The switch position for a stored `include_overdue`: an absent key means on. */
internal fun includeOverdueSwitchOn(stored: Boolean?): Boolean = stored != false

/** What the switch stores: the key stays absent unless the user turned overdue off. */
internal fun includeOverdueToStore(switchOn: Boolean): Boolean? = if (switchOn) null else false

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomListDialog(
    customList: CustomList? = null,
    projects: List<Project>,
    labels: List<Label>,
    onSave: (CustomList) -> Unit,
    onDismiss: () -> Unit,
    inboxProjectId: Long = 0L,
) {
    val sortedProjects = remember(projects, inboxProjectId) {
        projects.filter { !it.isArchived }
            .sortedWith(
                compareBy<Project> { it.id != inboxProjectId }
                    .thenBy { it.position },
            )
    }
    val isEdit = customList != null
    var name by remember { mutableStateOf(customList?.name ?: "") }
    var icon by remember { mutableStateOf(customList?.icon?.ifBlank { "filter_list" } ?: "filter_list") }
    var color by remember { mutableStateOf(customList?.color.orEmpty()) }
    var selectedProjectIds by remember {
        mutableStateOf(customList?.filter?.projectIds?.toSet() ?: emptySet())
    }
    var projectFilterMode by remember {
        mutableStateOf(customList?.filter?.projectFilterMode ?: "include")
    }
    var includeSubprojects by remember {
        mutableStateOf(customList?.filter?.includeSubprojects ?: false)
    }
    var selectedCategoryIds by remember {
        mutableStateOf(customList?.filter?.categoryIds?.toSet() ?: emptySet())
    }
    var categoryFilterMode by remember {
        mutableStateOf(customList?.filter?.categoryFilterMode ?: "include")
    }
    var excludeSubtasks by remember {
        mutableStateOf(customList?.filter?.excludeSubtasks ?: false)
    }
    val categories = LocalProjectCategories.current.categories
    val unknownCategoryIds = remember(selectedCategoryIds, categories) {
        val known = categories.mapTo(HashSet()) { it.id }
        selectedCategoryIds.filter { it !in known }
    }
    val showCategories = categories.isNotEmpty() || selectedCategoryIds.isNotEmpty()
    var sortBy by remember { mutableStateOf(customList?.filter?.sortBy ?: "due_date") }
    var orderBy by remember { mutableStateOf(customList?.filter?.orderBy ?: "asc") }
    // The editor shows one "then by"; keys after it (an imported filter's) are kept.
    var thenBy by remember { mutableStateOf(customList?.filter?.thenBy?.firstOrNull()?.sortBy.orEmpty()) }
    var thenOrder by remember { mutableStateOf(customList?.filter?.thenBy?.firstOrNull()?.orderBy ?: "asc") }
    val namedLabels = remember(labels) { labels.map { RuleEditing.Named(it.id, it.title) } }
    val namedProjects = remember(projects) { projects.map { RuleEditing.Named(it.id, it.title) } }
    var rule by remember {
        val shown = RuleEditing.toDisplay(customList?.filter?.rule, namedLabels, namedProjects)
        mutableStateOf(TextFieldValue(shown, TextRange(shown.length)))
    }
    var ruleIncludeNulls by remember { mutableStateOf(customList?.filter?.ruleIncludeNulls ?: false) }
    val savedRule = remember(rule.text, namedLabels, namedProjects) {
        RuleEditing.fromDisplay(rule.text, namedLabels, namedProjects)
    }
    var ruleFocused by remember { mutableStateOf(false) }
    var dueDateFilter by remember { mutableStateOf(customList?.filter?.dueDateFilter ?: "all") }
    var selectedLabelIds by remember {
        mutableStateOf(customList?.filter?.labelIds?.toSet() ?: emptySet())
    }
    var addToProjectId by remember {
        mutableStateOf(customList?.filter?.addToProjectId ?: 0L)
    }
    var includeDone by remember { mutableStateOf(customList?.filter?.includeDone ?: false) }
    var includeTodayAllProjects by remember {
        mutableStateOf(customList?.filter?.includeTodayAllProjects ?: false)
    }
    var includeOverdue by remember {
        mutableStateOf(includeOverdueSwitchOn(customList?.filter?.includeOverdue))
    }
    var changedWithinDays by remember { mutableStateOf(customList?.filter?.changedDays ?: 0) }
    var assigned by remember { mutableStateOf(customList?.filter?.assigned.orEmpty()) }
    var comments by remember { mutableStateOf(customList?.filter?.comments.orEmpty()) }
    var reminder by remember { mutableStateOf(customList?.filter?.reminder.orEmpty()) }
    // A value from a newer app is kept until one of these is picked.
    var blocked by remember { mutableStateOf(customList?.filter?.blocked.orEmpty()) }
    var blockersFirst by remember { mutableStateOf(customList?.filter?.blockersFirst ?: false) }
    var sharedOnly by remember { mutableStateOf(customList?.filter?.sharedOnly ?: false) }
    // The collaboration conditions only mean something once a project is shared; a list that
    // already has one (synced from another device) shows them so they can be changed.
    val anyShared = LocalCollab.current.state.anyShared
    val hadCollaboration = remember {
        customList?.filter?.let { !it.assigned.isNullOrEmpty() || !it.comments.isNullOrEmpty() || it.sharedOnly } == true
    }

    val ruleDescription = stringResource(Res.string.custom_list_rule)
    var showProjectPicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showLabelPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isEdit) Res.string.custom_list_edit_title else Res.string.custom_list_new_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (customList?.savedFilterId != null || customList?.projectView != null) {
                    ImportedListNote(fromView = customList.projectView != null)
                    Spacer(modifier = Modifier.height(12.dp))
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.common_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(Res.string.custom_list_icon),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                IconPicker(
                    selectedKey = icon,
                    onSelect = { icon = it },
                    selectedTint = parseHexColor(color),
                    allowNone = true,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(Res.string.common_color),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                IconColorPicker(selectedHex = color, onSelect = { color = it })

                Spacer(modifier = Modifier.height(16.dp))

                // Project filter
                Text(
                    text = stringResource(Res.string.custom_list_projects),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = projectFilterMode == "include",
                        onClick = { projectFilterMode = "include" },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    ) {
                        Text(stringResource(Res.string.custom_list_include))
                    }
                    SegmentedButton(
                        selected = projectFilterMode == "exclude",
                        onClick = { projectFilterMode = "exclude" },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    ) {
                        Text(stringResource(Res.string.custom_list_exclude))
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showProjectPicker = !showProjectPicker },
                    shape = MaterialTheme.shapes.small,
                    tonalElevation = 1.dp,
                ) {
                    Text(
                        text = if (selectedProjectIds.isEmpty()) {
                            if (projectFilterMode == "exclude") stringResource(Res.string.custom_list_projects_none_excluded)
                            else stringResource(Res.string.custom_list_projects_all)
                        } else {
                            val picked = selectedProjectIds.size
                            if (projectFilterMode == "exclude") pluralStringResource(Res.plurals.custom_list_projects_excluded, picked, picked)
                            else pluralStringResource(Res.plurals.custom_list_projects_included, picked, picked)
                        },
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (showProjectPicker) {
                    LazyColumn(modifier = Modifier.heightIn(max = 150.dp)) {
                        items(
                            sortedProjects,
                            key = { it.id },
                            contentType = { "project" },
                        ) { project ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedProjectIds = if (project.id in selectedProjectIds)
                                            selectedProjectIds - project.id
                                        else
                                            selectedProjectIds + project.id
                                    }
                                    .padding(vertical = 2.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = project.id in selectedProjectIds,
                                    onCheckedChange = {
                                        selectedProjectIds = if (project.id in selectedProjectIds)
                                            selectedProjectIds - project.id
                                        else
                                            selectedProjectIds + project.id
                                    },
                                )
                                Text(
                                    text = project.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
                if (selectedProjectIds.isNotEmpty() || includeSubprojects) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                if (projectFilterMode == "exclude") Res.string.custom_list_exclude_subprojects
                                else Res.string.custom_list_include_subprojects,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = includeSubprojects, onCheckedChange = { includeSubprojects = it })
                    }
                }

                // Project category filter
                if (showCategories) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(Res.string.custom_list_categories),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = categoryFilterMode != "exclude",
                            onClick = { categoryFilterMode = "include" },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        ) {
                            Text(stringResource(Res.string.custom_list_include))
                        }
                        SegmentedButton(
                            selected = categoryFilterMode == "exclude",
                            onClick = { categoryFilterMode = "exclude" },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        ) {
                            Text(stringResource(Res.string.custom_list_exclude))
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCategoryPicker = !showCategoryPicker },
                        shape = MaterialTheme.shapes.small,
                        tonalElevation = 1.dp,
                    ) {
                        Text(
                            text = if (selectedCategoryIds.isEmpty()) {
                                if (categoryFilterMode == "exclude") stringResource(Res.string.custom_list_categories_none_excluded)
                                else stringResource(Res.string.custom_list_categories_all)
                            } else {
                                val picked = selectedCategoryIds.size
                                if (categoryFilterMode == "exclude") pluralStringResource(Res.plurals.custom_list_categories_excluded, picked, picked)
                                else pluralStringResource(Res.plurals.custom_list_categories_included, picked, picked)
                            },
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (showCategoryPicker) {
                        LazyColumn(modifier = Modifier.heightIn(max = 150.dp)) {
                            items(
                                categories,
                                key = { it.id },
                                contentType = { "category" },
                            ) { category ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedCategoryIds = if (category.id in selectedCategoryIds)
                                                selectedCategoryIds - category.id
                                            else
                                                selectedCategoryIds + category.id
                                        }
                                        .padding(vertical = 2.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = category.id in selectedCategoryIds,
                                        onCheckedChange = {
                                            selectedCategoryIds = if (category.id in selectedCategoryIds)
                                                selectedCategoryIds - category.id
                                            else
                                                selectedCategoryIds + category.id
                                        },
                                    )
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            items(
                                unknownCategoryIds,
                                key = { "unknown:$it" },
                                contentType = { "unknown_category" },
                            ) { id ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedCategoryIds = selectedCategoryIds - id }
                                        .padding(vertical = 2.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = true,
                                        onCheckedChange = { selectedCategoryIds = selectedCategoryIds - id },
                                    )
                                    Text(
                                        text = stringResource(Res.string.custom_list_category_unavailable),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                // Due date filter
                DropdownSelector(
                    label = stringResource(Res.string.custom_list_due_filter),
                    options = DUE_DATE_OPTIONS,
                    selected = dueDateFilter,
                    onSelect = { dueDateFilter = it },
                )

                // Only the today / this week / this month windows have an overdue part to switch.
                if (CustomListFilterBuilder.windowHonorsIncludeOverdue(dueDateFilter)) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(Res.string.custom_list_include_overdue), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = includeOverdue, onCheckedChange = { includeOverdue = it })
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                DropdownSelector(
                    label = stringResource(Res.string.custom_list_changed),
                    options = changedOptions(changedWithinDays),
                    selected = changedWithinDays.toString(),
                    onSelect = { changedWithinDays = it.toIntOrNull() ?: 0 },
                )

                Spacer(modifier = Modifier.height(12.dp))

                DropdownSelector(
                    label = stringResource(Res.string.custom_list_reminder),
                    options = withKeptValue(REMINDER_OPTIONS, reminder),
                    selected = reminder,
                    onSelect = { reminder = it },
                )

                if (anyShared || hadCollaboration) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(Res.string.custom_list_shared_heading),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DropdownSelector(
                        label = stringResource(Res.string.custom_list_assigned),
                        options = withKeptValue(ASSIGNED_OPTIONS, assigned),
                        selected = assigned,
                        onSelect = { assigned = it },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    DropdownSelector(
                        label = stringResource(Res.string.custom_list_comments),
                        options = withKeptValue(COMMENTS_OPTIONS, comments),
                        selected = comments,
                        onSelect = { comments = it },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(Res.string.custom_list_shared_only), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = sharedOnly, onCheckedChange = { sharedOnly = it })
                    }
                    Text(
                        text = stringResource(Res.string.custom_list_shared_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                // The rule, in Vikunja's filter syntax (cross-app semantics 3.5).
                Text(
                    text = stringResource(Res.string.custom_list_rule),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                val problem = (savedRule as? RuleEditing.Saved.Problem)?.message?.text()
                OutlinedTextField(
                    value = rule,
                    onValueChange = { rule = it },
                    placeholder = { Text("done = false && priority > 2", fontFamily = FontFamily.Monospace) }, // i18n-ignore: filter syntax example
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    isError = problem != null,
                    supportingText = {
                        Text(
                            problem
                                ?: stringResource(Res.string.custom_list_rule_help),
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                    ),
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { ruleFocused = it.isFocused }
                        .semantics { contentDescription = ruleDescription },
                )
                if (ruleFocused) {
                    val suggestions = remember(rule, namedLabels, namedProjects) {
                        RuleEditing.suggest(rule.text, rule.selection.end, namedLabels, namedProjects)
                    }
                    if (suggestions.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            suggestions.forEach { suggestion ->
                                SuggestionChip(
                                    onClick = {
                                        val text = rule.text.replaceRange(suggestion.start, suggestion.end, suggestion.insert)
                                        val cursor = suggestion.start + suggestion.insert.length
                                        rule = TextFieldValue(text, TextRange(cursor))
                                    },
                                    label = { Text(suggestion.label) },
                                )
                            }
                        }
                    }
                }
                if (rule.text.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(Res.string.custom_list_rule_nulls),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = ruleIncludeNulls, onCheckedChange = { ruleIncludeNulls = it })
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                // Sort by, then by (cross-app semantics 3.6); each order is named for its field.
                // One field per line: side by side, a phone left the order about 100 dp, and
                // "Soonest first" broke inside the word.
                DropdownSelector(
                    label = stringResource(Res.string.custom_list_sort_by),
                    options = withKeptValue(SORT_BY_CHOICES, sortBy),
                    selected = sortBy,
                    onSelect = {
                        sortBy = it
                        if (thenBy == it) thenBy = ""
                    },
                    notes = SORT_BY_NOTES,
                )
                Spacer(modifier = Modifier.height(8.dp))
                DropdownSelector(
                    label = stringResource(Res.string.custom_list_order),
                    options = orderChoices(sortBy),
                    selected = orderBy,
                    onSelect = { orderBy = it },
                )

                Spacer(modifier = Modifier.height(12.dp))

                DropdownSelector(
                    label = stringResource(Res.string.custom_list_then_by),
                    options = thenByOptions(sortBy, thenBy),
                    selected = thenBy,
                    onSelect = { thenBy = it },
                    notes = SORT_BY_NOTES,
                )
                if (thenBy.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    DropdownSelector(
                        label = stringResource(Res.string.custom_list_then_order),
                        options = orderChoices(thenBy),
                        selected = thenOrder,
                        onSelect = { thenOrder = it },
                    )
                }

                // Blockers first (cross-app semantics 3.6): after every sort key.
                Spacer(modifier = Modifier.height(8.dp))
                SwitchWithNote(
                    title = stringResource(Res.string.custom_list_blockers_first),
                    note = stringResource(Res.string.custom_list_blockers_first_note),
                    checked = blockersFirst,
                    onCheckedChange = { blockersFirst = it },
                )

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                // Label filter
                Text(
                    text = stringResource(Res.string.custom_list_labels),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLabelPicker = !showLabelPicker },
                    shape = MaterialTheme.shapes.small,
                    tonalElevation = 1.dp,
                ) {
                    Text(
                        text = if (selectedLabelIds.isEmpty()) stringResource(Res.string.custom_list_labels_all)
                        else pluralStringResource(Res.plurals.custom_list_labels_selected, selectedLabelIds.size, selectedLabelIds.size),
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (showLabelPicker) {
                    LazyColumn(modifier = Modifier.heightIn(max = 150.dp)) {
                        items(labels, key = { it.id }, contentType = { "label" }) { label ->
                            val dotColor = parseHexColor(label.hexColor)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedLabelIds = if (label.id in selectedLabelIds)
                                            selectedLabelIds - label.id
                                        else
                                            selectedLabelIds + label.id
                                    }
                                    .padding(vertical = 2.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = label.id in selectedLabelIds,
                                    onCheckedChange = {
                                        selectedLabelIds = if (label.id in selectedLabelIds)
                                            selectedLabelIds - label.id
                                        else
                                            selectedLabelIds + label.id
                                    },
                                )
                                if (dotColor != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = label.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                // Add tasks to project
                Text(
                    text = stringResource(Res.string.custom_list_add_to),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                AddToProjectSelector(
                    projects = sortedProjects,
                    selectedProjectId = addToProjectId,
                    onSelect = { addToProjectId = it },
                )

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                // Toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(Res.string.custom_list_include_done), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = includeDone, onCheckedChange = { includeDone = it })
                }

                // Blocked tasks (cross-app semantics 3.2 and 3.10): Show, Hide or Only.
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(Res.string.custom_list_blocked), style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(4.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val selectedBlocked = if (blocked == "show") "" else blocked
                    BLOCKED_OPTIONS.forEachIndexed { index, (value, optionLabel) ->
                        SegmentedButton(
                            selected = selectedBlocked == value,
                            onClick = { blocked = value },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = BLOCKED_OPTIONS.size),
                        ) {
                            Text(optionLabel.text())
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.custom_list_blocked_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(Res.string.custom_list_exclude_subtasks), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = excludeSubtasks, onCheckedChange = { excludeSubtasks = it })
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(Res.string.custom_list_include_today), style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = includeTodayAllProjects,
                        onCheckedChange = { includeTodayAllProjects = it },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            CustomList(
                                id = customList?.id ?: randomUuid(),
                                name = name.trim(),
                                icon = icon,
                                // A copy, so conditions this editor does not show (priorities set
                                // on desktop) are kept.
                                filter = (customList?.filter ?: CustomListFilter()).copy(
                                    projectIds = selectedProjectIds.toList(),
                                    projectFilterMode = projectFilterMode,
                                    includeSubprojects = selectedProjectIds.isNotEmpty() && includeSubprojects,
                                    categoryIds = selectedCategoryIds.toList(),
                                    categoryFilterMode = if (selectedCategoryIds.isNotEmpty() && categoryFilterMode == "exclude") "exclude" else "include",
                                    excludeSubtasks = excludeSubtasks,
                                    addToProjectId = addToProjectId,
                                    sortBy = sortBy,
                                    orderBy = orderBy,
                                    dueDateFilter = dueDateFilter,
                                    labelIds = selectedLabelIds.toList(),
                                    includeDone = includeDone,
                                    includeTodayAllProjects = includeTodayAllProjects,
                                    includeOverdue = includeOverdueToStore(includeOverdue),
                                    assigned = assigned.ifEmpty { null },
                                    comments = comments.ifEmpty { null },
                                    sharedOnly = sharedOnly,
                                    changedWithinDays = changedWithinDays.takeIf { it >= 1 },
                                    reminder = reminder.ifEmpty { null },
                                    blocked = blocked.ifEmpty { null },
                                    blockersFirst = blockersFirst,
                                    rule = (savedRule as? RuleEditing.Saved.Rule)?.text,
                                    ruleIncludeNulls = ruleIncludeNulls && rule.text.isNotBlank(),
                                    thenBy = if (thenBy.isEmpty()) emptyList()
                                    else listOf(ListSortKey(thenBy, thenOrder)) + customList?.filter?.thenBy.orEmpty().drop(1),
                                ),
                                savedFilterId = customList?.savedFilterId,
                                projectView = customList?.projectView,
                                importBase = customList?.importBase,
                                color = normalizeListColor(color).orEmpty(),
                            )
                        )
                    }
                },
                enabled = name.isNotBlank() && savedRule is RuleEditing.Saved.Rule,
            ) {
                Text(stringResource(if (isEdit) Res.string.common_save else Res.string.common_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.common_cancel))
            }
        },
    )
}

/** The note at the top of an imported list's editor (cross-app semantics 3.7). */
@Composable
private fun ImportedListNote(fromView: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                stringResource(if (fromView) Res.string.custom_list_imported_view else Res.string.custom_list_imported_filter),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DropdownSelector(
    label: String,
    options: List<Pair<String, UiText>>,
    selected: String,
    onSelect: (String) -> Unit,
    /** A line under an option that needs one, in the menu and under the field while it is picked. */
    notes: Map<String, UiText> = emptyMap(),
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.find { it.first == selected }?.second?.text() ?: selected
    val selectedNote = notes[selected]?.text()

    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(4.dp))

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            supportingText = selectedNote?.let { note -> { Text(note) } },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { (value, displayLabel) ->
                val note = notes[value]
                DropdownMenuItem(
                    text = {
                        if (note == null) {
                            Text(displayLabel.text())
                        } else {
                            Column {
                                Text(displayLabel.text())
                                Text(
                                    text = note.text(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToProjectSelector(
    projects: List<Project>,
    selectedProjectId: Long,
    onSelect: (Long) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val inboxDefault = stringResource(Res.string.custom_list_inbox_default)
    val selectedName = if (selectedProjectId == 0L) inboxDefault
    else projects.find { it.id == selectedProjectId }?.title ?: stringResource(Res.string.custom_list_project_unavailable)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            readOnly = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(inboxDefault) },
                onClick = {
                    onSelect(0L)
                    expanded = false
                },
            )
            projects.forEach { project ->
                DropdownMenuItem(
                    text = { Text(project.title) },
                    onClick = {
                        onSelect(project.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** A switch with its title and a line under it saying what it does. */
@Composable
private fun SwitchWithNote(title: String, note: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
