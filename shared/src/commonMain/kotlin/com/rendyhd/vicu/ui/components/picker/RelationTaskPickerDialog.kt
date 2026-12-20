package com.rendyhd.vicu.ui.components.picker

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.editor_menu_add_relation
import com.rendyhd.vicu.resources.picker_relation_already_added
import com.rendyhd.vicu.resources.picker_relation_already_blocks
import com.rendyhd.vicu.resources.picker_relation_already_waits
import com.rendyhd.vicu.resources.picker_relation_done
import com.rendyhd.vicu.resources.picker_relation_kind_blocked
import com.rendyhd.vicu.resources.picker_relation_kind_blocking
import com.rendyhd.vicu.resources.picker_relation_kind_copiedfrom
import com.rendyhd.vicu.resources.picker_relation_kind_copiedto
import com.rendyhd.vicu.resources.picker_relation_kind_duplicateof
import com.rendyhd.vicu.resources.picker_relation_kind_duplicates
import com.rendyhd.vicu.resources.picker_relation_kind_follows
import com.rendyhd.vicu.resources.picker_relation_kind_parenttask
import com.rendyhd.vicu.resources.picker_relation_kind_precedes
import com.rendyhd.vicu.resources.picker_relation_kind_related
import com.rendyhd.vicu.resources.picker_relation_kind_subtask
import com.rendyhd.vicu.resources.picker_relation_loop_blocked
import com.rendyhd.vicu.resources.picker_relation_loop_blocking
import com.rendyhd.vicu.resources.picker_relation_offline_needs_sync
import com.rendyhd.vicu.resources.picker_relation_no_matches
import com.rendyhd.vicu.resources.picker_relation_no_tasks
import com.rendyhd.vicu.resources.picker_relation_open_in
import com.rendyhd.vicu.resources.picker_relation_says_blocked
import com.rendyhd.vicu.resources.picker_relation_says_blocking
import com.rendyhd.vicu.resources.picker_relation_says_duplicateof
import com.rendyhd.vicu.resources.picker_relation_says_duplicates
import com.rendyhd.vicu.resources.picker_relation_says_follows
import com.rendyhd.vicu.resources.picker_relation_says_precedes
import com.rendyhd.vicu.resources.picker_relation_says_related
import com.rendyhd.vicu.resources.picker_relation_search
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.shared.VicuBottomSheet
import com.rendyhd.vicu.ui.theme.LocalVicuColors
import com.rendyhd.vicu.util.ClockDay
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.RelationKind
import com.rendyhd.vicu.util.RelationPicking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The line under a task in the picker and in the editor's relations: the project it is in, its due
 * date and whether it is done, so tasks of the same title can be told apart. Null when there is
 * nothing to add.
 */
internal fun relationResultSubtitle(
    projectTitle: String?,
    done: Boolean,
    doneText: String = "Done", // i18n-ignore: default for tests, the screen passes the catalog text
    due: String? = null,
): String? =
    listOfNotNull(projectTitle?.takeIf { it.isNotBlank() }, due?.takeIf { it.isNotBlank() && !done }, if (done) doneText else null)
        .joinToString(" · ")
        .ifEmpty { null }

/** The name of a kind of relation in the language in use; a kind the app does not know is shown as it is. */
@Composable
fun relationKindText(kind: String): String {
    val id = when (kind) {
        RelationKind.SUBTASK -> Res.string.picker_relation_kind_subtask
        RelationKind.PARENTTASK -> Res.string.picker_relation_kind_parenttask
        RelationKind.RELATED -> Res.string.picker_relation_kind_related
        RelationKind.DUPLICATEOF -> Res.string.picker_relation_kind_duplicateof
        RelationKind.DUPLICATES -> Res.string.picker_relation_kind_duplicates
        RelationKind.BLOCKING -> Res.string.picker_relation_kind_blocking
        RelationKind.BLOCKED -> Res.string.picker_relation_kind_blocked
        RelationKind.PRECEDES -> Res.string.picker_relation_kind_precedes
        RelationKind.FOLLOWS -> Res.string.picker_relation_kind_follows
        RelationKind.COPIEDFROM -> Res.string.picker_relation_kind_copiedfrom
        RelationKind.COPIEDTO -> Res.string.picker_relation_kind_copiedto
        else -> null
    }
    return if (id != null) stringResource(id) else RelationKind.label(kind)
}

/** What picking a task does for [kind], with %1$s the task being edited. */
private fun saysFor(kind: String): StringResource = when (kind) {
    RelationKind.BLOCKED -> Res.string.picker_relation_says_blocked
    RelationKind.BLOCKING -> Res.string.picker_relation_says_blocking
    RelationKind.PRECEDES -> Res.string.picker_relation_says_precedes
    RelationKind.FOLLOWS -> Res.string.picker_relation_says_follows
    RelationKind.DUPLICATEOF -> Res.string.picker_relation_says_duplicateof
    RelationKind.DUPLICATES -> Res.string.picker_relation_says_duplicates
    else -> Res.string.picker_relation_says_related
}

/**
 * Add relation (cross-app semantics 3.10, "Editing"): the kind first (Blocked by unless [initialKind]
 * says otherwise), a sentence saying which way it goes, then a task: the open tasks of [task]'s
 * project before anything is typed, else what matches. A task that already has the relation, or would
 * wait on [task] while blocking it, is listed but cannot be picked.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RelationAddSheet(
    task: Task,
    candidates: List<Task>,
    onQueryChange: (String) -> Unit,
    onPick: (otherTaskId: Long, relationKind: String) -> Unit,
    onDismiss: () -> Unit,
    initialKind: String = RelationKind.BLOCKED,
    /** The title of a project by id, for the heading and the line under each task. */
    projectTitleOf: (Long) -> String? = { null },
) {
    var kind by rememberSaveable { mutableStateOf(initialKind.takeIf { it in RelationPicking.KINDS } ?: RelationKind.BLOCKED) }
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(candidates, task.id) { candidates.filter { it.id != task.id } }
    VicuBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
            Text(stringResource(Res.string.editor_menu_add_relation), style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(16.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                RelationPicking.KINDS.forEach { option ->
                    val selected = option == kind
                    FilterChip(
                        selected = selected,
                        onClick = { kind = option },
                        label = { Text(relationKindText(option)) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                        } else {
                            null
                        },
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    modifier = Modifier.padding(top = 2.dp).size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(saysFor(kind), task.title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    onQueryChange(it)
                },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text(stringResource(Res.string.picker_relation_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val projectTitle = projectTitleOf(task.projectId)
            if (query.isBlank() && projectTitle != null && shown.isNotEmpty()) {
                Text(
                    text = stringResource(Res.string.picker_relation_open_in, projectTitle),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                )
            }
            if (shown.isEmpty()) {
                Text(
                    text = stringResource(if (query.isBlank()) Res.string.picker_relation_no_tasks else Res.string.picker_relation_no_matches),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(shown, key = { it.id }, contentType = { "task" }) { candidate ->
                    CandidateRow(
                        task = task,
                        candidate = candidate,
                        kind = kind,
                        projectTitle = projectTitleOf(candidate.projectId),
                        onPick = { onPick(candidate.id, kind) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CandidateRow(task: Task, candidate: Task, kind: String, projectTitle: String?, onPick: () -> Unit) {
    val refusal = RelationPicking.refusal(task, candidate.id, kind)
    val needsSync = refusal == null && kind != RelationKind.BLOCKED && kind != RelationKind.BLOCKING && (task.id < 0L || candidate.id < 0L)
    val day = LocalClockDay.current
    val due = DateDisplay.formatDue(DateContext.CHIP, candidate.dueDate, day.date, day.zone, LocalDateFormat.current)
    val subtitle = when {
        refusal == RelationPicking.Refusal.ALREADY -> when (kind) {
            RelationKind.BLOCKED -> stringResource(Res.string.picker_relation_already_blocks, task.title)
            RelationKind.BLOCKING -> stringResource(Res.string.picker_relation_already_waits, task.title)
            else -> stringResource(Res.string.picker_relation_already_added)
        }
        refusal == RelationPicking.Refusal.LOOP -> stringResource(
            if (kind == RelationKind.BLOCKED) Res.string.picker_relation_loop_blocked else Res.string.picker_relation_loop_blocking,
        )
        needsSync -> stringResource(Res.string.picker_relation_offline_needs_sync)
        else -> relationResultSubtitle(projectTitle, candidate.done, stringResource(Res.string.picker_relation_done), due)
    }
    val enabled = refusal == null && !needsSync
    val description = listOfNotNull(candidate.title, subtitle).joinToString(", ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onPick) else Modifier)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                if (!enabled) disabled()
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (candidate.done) {
            Box(
                modifier = Modifier.size(20.dp).background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.surface)
            }
        } else {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .border(2.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant, CircleShape),
            )
        }
        Column(modifier = Modifier.weight(1f).then(if (enabled) Modifier else Modifier.alpha(0.6f))) {
            Text(
                text = candidate.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val warn = refusal == RelationPicking.Refusal.LOOP
                    val color = if (warn) LocalVicuColors.current.dueToday.color else MaterialTheme.colorScheme.onSurfaceVariant
                    if (warn) Icon(Icons.Outlined.WarningAmber, contentDescription = null, modifier = Modifier.size(14.dp), tint = color)
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (refusal == RelationPicking.Refusal.ALREADY) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Whether [task]'s due date is today or before: the editor's relation rows say it in the due colours. */
internal fun relationDueIsUrgent(task: Task, day: ClockDay): Boolean =
    !task.done && (DueDates.isOverdue(task.dueDate, day.date, day.zone) || DueDates.isDueToday(task.dueDate, day.date, day.zone))
