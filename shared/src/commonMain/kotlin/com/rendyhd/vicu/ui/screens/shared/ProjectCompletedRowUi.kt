package com.rendyhd.vicu.ui.screens.shared

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.project_completed_description
import com.rendyhd.vicu.resources.project_completed_empty
import com.rendyhd.vicu.resources.project_completed_show_more
import com.rendyhd.vicu.resources.project_completed_title
import com.rendyhd.vicu.resources.project_menu_uncheck_all
import com.rendyhd.vicu.resources.section_collapse
import com.rendyhd.vicu.resources.section_collapsed
import com.rendyhd.vicu.resources.section_expand
import com.rendyhd.vicu.resources.section_expanded
import com.rendyhd.vicu.ui.components.section.ProjectMeta
import com.rendyhd.vicu.ui.components.task.RowView
import com.rendyhd.vicu.ui.components.task.TaskItem
import com.rendyhd.vicu.ui.theme.VicuMotion
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The Completed row at the very end of a project's list or the Inbox (contract 12.6): a quiet
 * folded button with the count, and while it is open the project's done tasks, newest completion
 * first, each showing the day it was completed, with "Show more" under them; a project without any
 * says "No completed tasks yet". The row shows with a count of 0 too. Nothing is drawn while the
 * setting is off.
 */
internal fun LazyListScope.projectCompletedItems(
    state: CompletedRowState,
    projectId: Long?,
    onToggle: () -> Unit,
    onShowMore: () -> Unit,
    onToggleDone: (Task) -> Unit,
    onTaskClick: (Long) -> Unit,
    enabled: Boolean = true,
    onUncheckAll: (() -> Unit)? = null,
) {
    if (!state.shown) return
    item(key = "completed_row", contentType = "completed_row") {
        CompletedRowHeader(
            count = state.count,
            expanded = state.expanded,
            enabled = enabled,
            onToggle = onToggle,
            onUncheckAll = if (state.count > 0) onUncheckAll else null,
            modifier = Modifier.animateItem(),
        )
    }
    if (!state.expanded) return
    if (state.tasks.isEmpty() && !state.hasMore) {
        item(key = "completed_empty", contentType = "completed_empty") {
            Text(
                text = stringResource(Res.string.project_completed_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).animateItem(),
            )
        }
        return
    }
    // Every done task is a row of its own, subtasks too, so the rows add up to the count.
    val rowView = RowView(projectId = projectId, showsCompletionDay = true)
    items(state.tasks, key = { "completed_task_${it.id}" }, contentType = { "completed_task" }) { task ->
        val sectionMeta = if (task.projectId != projectId) {
            state.sectionNames[task.projectId]?.let { ProjectMeta(it, "") }
        } else {
            null
        }
        TaskItem(
            task = task,
            onToggleDone = { onToggleDone(task) },
            onClick = { onTaskClick(task.id) },
            projectMeta = sectionMeta,
            rowView = rowView,
            modifier = Modifier.animateItem(),
        )
    }
    if (state.hasMore) {
        item(key = "completed_more", contentType = "completed_more") {
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                TextButton(onClick = onShowMore, enabled = enabled) {
                    Text(stringResource(Res.string.project_completed_show_more))
                }
            }
        }
    }
}

@Composable
private fun CompletedRowHeader(
    count: Int,
    expanded: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    onUncheckAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(durationMillis = VicuMotion.fadeFastMs),
        label = "completedChevron", // i18n-ignore: an animation name
    )
    val spoken = pluralStringResource(Res.plurals.project_completed_description, count, count)
    val spokenState = stringResource(if (expanded) Res.string.section_expanded else Res.string.section_collapsed)
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(modifier = Modifier.padding(top = 8.dp), color = scheme.outlineVariant)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        enabled = enabled,
                        onClickLabel = stringResource(if (expanded) Res.string.section_collapse else Res.string.section_expand),
                        role = Role.Button,
                        onClick = onToggle,
                    )
                    .heightIn(min = 48.dp)
                    .padding(start = 16.dp, end = if (onUncheckAll != null) 8.dp else 16.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = spoken
                        stateDescription = spokenState
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    // Decorative: the row announces Expanded or Collapsed itself.
                    contentDescription = null,
                    modifier = Modifier.size(18.dp).rotate(rotation),
                    tint = scheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(Res.string.project_completed_title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = count.toString(),
                    // Tabular figures, so the count does not shift as it changes.
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), // i18n-ignore: a font feature
                    color = scheme.onSurfaceVariant,
                )
            }
            if (onUncheckAll != null) {
                TextButton(
                    onClick = onUncheckAll,
                    enabled = enabled,
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Text(stringResource(Res.string.project_menu_uncheck_all))
                }
            }
        }
    }
}
