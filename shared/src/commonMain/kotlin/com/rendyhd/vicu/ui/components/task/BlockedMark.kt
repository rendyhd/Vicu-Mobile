package com.rendyhd.vicu.ui.components.task

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.task_row_blocked
import org.jetbrains.compose.resources.pluralStringResource

/**
 * Whether each task the phone holds is done, by id: what a row's Blocked mark reads of the tasks it
 * waits on (cross-app semantics 3.10). Provided at the app root; empty in previews and tests, where
 * the relation's own `done` decides.
 */
val LocalTaskDoneStates = compositionLocalOf<Map<Long, Boolean>> { emptyMap() }

/**
 * The Blocked mark of a task row (design system section 4): a circle with a line through it and the
 * number of open tasks it waits on, in the meta style, never a status colour.
 */
@Composable
fun BlockedMark(count: Int, modifier: Modifier = Modifier) {
    val description = pluralStringResource(Res.plurals.task_row_blocked, count, count)
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Block,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
