package com.rendyhd.vicu.ui.screens.taskdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.editor_relation_add_blocked
import com.rendyhd.vicu.resources.editor_relation_add_blocking
import com.rendyhd.vicu.resources.editor_relation_add_duplicateof
import com.rendyhd.vicu.resources.editor_relation_add_duplicates
import com.rendyhd.vicu.resources.editor_relation_add_follows
import com.rendyhd.vicu.resources.editor_relation_add_precedes
import com.rendyhd.vicu.resources.editor_relation_add_related
import com.rendyhd.vicu.resources.editor_relation_open_done
import com.rendyhd.vicu.resources.editor_relation_open_open
import com.rendyhd.vicu.resources.editor_relation_remove
import com.rendyhd.vicu.resources.picker_relation_done
import com.rendyhd.vicu.resources.task_attach_remove_from_parent
import com.rendyhd.vicu.ui.components.picker.relationDueIsUrgent
import com.rendyhd.vicu.ui.components.picker.relationKindText
import com.rendyhd.vicu.ui.components.picker.relationResultSubtitle
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.task.LocalTaskDoneStates
import com.rendyhd.vicu.ui.theme.LocalVicuColors
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.RelationKind
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What the + after a kind's heading says to a screen reader. */
private fun addDescriptionOf(kind: String): StringResource = when (kind) {
    RelationKind.BLOCKED -> Res.string.editor_relation_add_blocked
    RelationKind.BLOCKING -> Res.string.editor_relation_add_blocking
    RelationKind.PRECEDES -> Res.string.editor_relation_add_precedes
    RelationKind.FOLLOWS -> Res.string.editor_relation_add_follows
    RelationKind.DUPLICATEOF -> Res.string.editor_relation_add_duplicateof
    RelationKind.DUPLICATES -> Res.string.editor_relation_add_duplicates
    else -> Res.string.editor_relation_add_related
}

/** A kind's heading in the editor's relations, with a + that opens Add relation on that kind ([onAdd] null: none). */
@Composable
internal fun RelationGroupHeader(kind: String, onAdd: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = relationKindText(kind),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (onAdd != null) {
            IconButton(onClick = onAdd) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = stringResource(addDescriptionOf(kind)),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * A related task: whether it is done (the phone's own copy first), its title, its project when it is
 * not the edited task's and its due date; a tap opens it and the X removes the relation.
 */
@Composable
internal fun RelationTaskRow(
    related: Task,
    ownProjectId: Long?,
    projectTitleOf: (Long) -> String?,
    onOpen: () -> Unit,
    onRemove: (() -> Unit)?,
    removeIsFromParent: Boolean = false,
) {
    val done = LocalTaskDoneStates.current[related.id] ?: related.done
    val day = LocalClockDay.current
    val due = DateDisplay.formatDue(DateContext.CHIP, related.dueDate, day.date, day.zone, LocalDateFormat.current)
    val project = related.projectId.takeIf { it > 0 && it != ownProjectId }?.let(projectTitleOf)
    val subtitle = relationResultSubtitle(project, done, stringResource(Res.string.picker_relation_done), due)
    val shown = related.copy(done = done)
    val subtitleColor = when {
        !relationDueIsUrgent(shown, day) -> MaterialTheme.colorScheme.onSurfaceVariant
        DueDates.isOverdue(related.dueDate, day.date, day.zone) -> MaterialTheme.colorScheme.error
        else -> LocalVicuColors.current.dueToday.color
    }
    val openDescription = stringResource(
        if (done) Res.string.editor_relation_open_done else Res.string.editor_relation_open_open,
        related.title,
    )
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onOpen)
                // The description already says open or done, so the subtitle's "Done" is left out.
                .semantics(mergeDescendants = true) {
                    contentDescription = listOfNotNull(openDescription, relationResultSubtitle(project, false, "", due.takeUnless { done })).joinToString(", ")
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (done) {
                    Box(
                        modifier = Modifier.size(20.dp).background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.surface)
                    }
                } else {
                    Box(modifier = Modifier.size(20.dp).border(2.dp, MaterialTheme.colorScheme.outline, CircleShape))
                }
            }
            Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.Center) {
                Text(
                    text = related.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
                    val dueShown = due?.takeIf { it.isNotBlank() && !done }
                    if (dueShown != null && subtitleColor != mutedColor && project != null) {
                        val styled = buildAnnotatedString {
                            withStyle(SpanStyle(color = mutedColor)) {
                                append(project)
                                append(" · ")
                            }
                            withStyle(SpanStyle(color = subtitleColor)) {
                                append(dueShown)
                            }
                        }
                        Text(text = styled, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = subtitleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = if (removeIsFromParent) {
                        stringResource(Res.string.task_attach_remove_from_parent)
                    } else {
                        stringResource(Res.string.editor_relation_remove, related.title)
                    },
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
