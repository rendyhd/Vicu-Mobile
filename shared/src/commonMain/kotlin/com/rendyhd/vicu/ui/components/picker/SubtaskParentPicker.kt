package com.rendyhd.vicu.ui.components.picker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.data.repository.ParentChoice
import com.rendyhd.vicu.data.repository.SubtaskAttacher
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.task_attach_in_project
import com.rendyhd.vicu.resources.task_attach_no_matches
import com.rendyhd.vicu.resources.task_attach_no_tasks
import com.rendyhd.vicu.resources.task_attach_pick_parent
import com.rendyhd.vicu.resources.task_attach_search
import com.rendyhd.vicu.resources.task_attach_search_hint
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * "Make subtask of..." (cross-app semantics 24.3, 24.6): the task to put [attaching] under. With
 * nothing typed it lists the first task's project; typing searches every project, that one first,
 * and a task of another project names its project.
 */
@Composable
fun SubtaskParentPicker(
    attaching: List<Long>,
    onPick: (parentId: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val attacher = koinInject<SubtaskAttacher>()
    var query by remember { mutableStateOf("") }
    val choices by produceState<List<ParentChoice>?>(initialValue = null, attaching, query) {
        // Typing waits a moment, so each letter does not read the whole cache.
        if (query.isNotBlank()) delay(SEARCH_DELAY_MS)
        value = attacher.parentChoices(attaching, query)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.task_attach_pick_parent)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(Res.string.task_attach_search)) },
                    supportingText = if (query.isBlank()) {
                        { Text(stringResource(Res.string.task_attach_search_hint)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val shown = choices
                if (shown != null && shown.isEmpty()) {
                    Text(
                        text = stringResource(if (query.isBlank()) Res.string.task_attach_no_tasks else Res.string.task_attach_no_matches),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
                LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 320.dp)) {
                    items(shown.orEmpty(), key = { it.task.id }, contentType = { "task" }) { choice ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onPick(choice.task.id) }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(
                                text = choice.task.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            choice.otherProject?.let { project ->
                                Text(
                                    text = stringResource(Res.string.task_attach_in_project, project),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } },
    )
}

private const val SEARCH_DELAY_MS = 150L
