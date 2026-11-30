package com.rendyhd.vicu.ui.screens.taskdetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.SubdirectoryArrowLeft
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_delete
import com.rendyhd.vicu.resources.common_open
import com.rendyhd.vicu.resources.editor_menu_duplicate
import com.rendyhd.vicu.resources.editor_subtask_move_bottom
import com.rendyhd.vicu.resources.editor_subtask_move_top
import com.rendyhd.vicu.resources.editor_subtask_on_list
import com.rendyhd.vicu.resources.editor_subtask_untick
import com.rendyhd.vicu.resources.editor_subtasks_done_heading
import com.rendyhd.vicu.resources.editor_subtasks_done_to_end
import com.rendyhd.vicu.resources.editor_subtasks_heading
import com.rendyhd.vicu.resources.editor_subtasks_hidden_done
import com.rendyhd.vicu.resources.editor_subtasks_hide_done
import com.rendyhd.vicu.resources.editor_subtasks_keep_done_end
import com.rendyhd.vicu.resources.editor_subtasks_sort
import com.rendyhd.vicu.resources.editor_subtasks_sort_az
import com.rendyhd.vicu.resources.entry_subtasks
import com.rendyhd.vicu.resources.task_attach_drop_out
import com.rendyhd.vicu.resources.task_attach_remove_from_parent
import com.rendyhd.vicu.util.SubtaskOrder.SubtaskDoneSetting
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The heading of the editor's subtasks (cross-app semantics 19): "Subtasks · 2 of 7" and, while
 * the list can be arranged, the sort button with its menu. Sort A to Z and Done to the end change
 * the order for everyone and need write access; Keep done at the end and Hide done are the
 * person's own choice for this list.
 */
@Composable
internal fun SubtaskHeading(
    done: Int,
    total: Int,
    canSort: Boolean,
    canChooseDone: Boolean,
    doneSetting: SubtaskDoneSetting?,
    onSortAToZ: () -> Unit,
    onDoneToEnd: () -> Unit,
    onDoneSetting: (SubtaskDoneSetting?) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(
            text = if (total > 0) stringResource(Res.string.editor_subtasks_heading, done, total) else stringResource(Res.string.entry_subtasks),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (canSort || canChooseDone) {
            var open by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { open = true }) {
                    Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = stringResource(Res.string.editor_subtasks_sort))
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    if (canSort) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.editor_subtasks_sort_az)) },
                            onClick = { open = false; onSortAToZ() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.editor_subtasks_done_to_end)) },
                            onClick = { open = false; onDoneToEnd() },
                        )
                    }
                    if (canSort && canChooseDone) HorizontalDivider()
                    if (canChooseDone) {
                        CheckableItem(
                            text = stringResource(Res.string.editor_subtasks_keep_done_end),
                            checked = doneSetting == SubtaskDoneSetting.END,
                        ) {
                            open = false
                            onDoneSetting(if (doneSetting == SubtaskDoneSetting.END) null else SubtaskDoneSetting.END)
                        }
                        CheckableItem(
                            text = stringResource(Res.string.editor_subtasks_hide_done),
                            checked = doneSetting == SubtaskDoneSetting.HIDE,
                        ) {
                            open = false
                            onDoneSetting(if (doneSetting == SubtaskDoneSetting.HIDE) null else SubtaskDoneSetting.HIDE)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckableItem(text: String, checked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        // The box only shows the state; the item is what is tapped.
        trailingIcon = { Checkbox(checked = checked, onCheckedChange = null) },
    )
}

/** The menu of a subtask row (19.4); each action is null where it is not offered. */
internal class SubtaskMenuActions(
    val moveToTop: (() -> Unit)?,
    val moveToBottom: (() -> Unit)?,
    val duplicate: (() -> Unit)?,
    val open: () -> Unit,
    val removeFromParent: (() -> Unit)?,
    val delete: (() -> Unit)?,
)

@Composable
internal fun SubtaskRowMenu(expanded: Boolean, onDismiss: () -> Unit, actions: SubtaskMenuActions) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        fun run(action: () -> Unit): () -> Unit = { onDismiss(); action() }
        actions.moveToTop?.let { DropdownMenuItem(text = { Text(stringResource(Res.string.editor_subtask_move_top)) }, onClick = run(it)) }
        actions.moveToBottom?.let { DropdownMenuItem(text = { Text(stringResource(Res.string.editor_subtask_move_bottom)) }, onClick = run(it)) }
        actions.duplicate?.let { DropdownMenuItem(text = { Text(stringResource(Res.string.editor_menu_duplicate)) }, onClick = run(it)) }
        DropdownMenuItem(text = { Text(stringResource(Res.string.common_open)) }, onClick = run(actions.open))
        actions.removeFromParent?.let {
            DropdownMenuItem(text = { Text(stringResource(Res.string.task_attach_remove_from_parent)) }, onClick = run(it))
        }
        actions.delete?.let {
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.common_delete), color = MaterialTheme.colorScheme.error) },
                onClick = run(it),
            )
        }
    }
}

/**
 * A subtask the add field's text finds (19.3): a done one offers Untick, an open one only says it is
 * on the list, so nothing gets added twice by mistake.
 */
@Composable
internal fun SubtaskMatchRow(subtask: Task, onUntick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 12.dp),
    ) {
        Text(
            text = subtask.title,
            style = MaterialTheme.typography.bodyMedium,
            textDecoration = if (subtask.done) TextDecoration.LineThrough else null,
            color = if (subtask.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (subtask.done) {
            TextButton(onClick = onUntick) { Text(stringResource(Res.string.editor_subtask_untick)) }
        } else {
            Text(
                text = stringResource(Res.string.editor_subtask_on_list),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

/** The heading over the done subtasks of Keep done at the end (19.2). */
@Composable
internal fun SubtaskDoneHeading() {
    Text(
        text = stringResource(Res.string.editor_subtasks_done_heading),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

/** Hide done's "3 done" line (19.2): a tap shows them, at the end, until the editor is left. */
@Composable
internal fun SubtaskHiddenDoneLine(count: Int, onShow: () -> Unit) {
    TextButton(onClick = onShow) {
        Text(pluralStringResource(Res.plurals.editor_subtasks_hidden_done, count, count))
    }
}

/**
 * Closes a subtask's menu once the finger that opened it moves past the touch slop: the long press
 * turns into the drag. Watches the whole list (a dragged row moves with the finger, so its own
 * coordinates would not change) and consumes nothing.
 */
internal fun Modifier.closeMenuWhenFingerMoves(menuOpen: () -> Boolean, close: () -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var origin: Offset? = null
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (!menuOpen()) {
                    origin = null
                    continue
                }
                val start = origin ?: change.position.also { origin = it }
                if ((change.position - start).getDistance() > viewConfiguration.touchSlop) close()
            }
        }
    }

/**
 * Where a held subtask is let go to take it out of its parent (cross-app semantics 24.6). It takes
 * the place of the Complete button while the subtask is dragged, at its height, so nothing moves.
 * [active] while the finger is over it. Without a drag, Remove from parent is in the row's menu.
 */
@Composable
internal fun SubtaskDropOutZone(parentTitle: String, active: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = if (active) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) colors.primary else colors.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            Icon(Icons.Outlined.SubdirectoryArrowLeft, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(Res.string.task_attach_drop_out, parentTitle),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Tells [onFinger] where the first finger is, in this element's coordinates, on every move, and
 * null when it comes up. It reads before the children (the held row), so it hears the finger come
 * up before they do, and consumes nothing.
 */
internal fun Modifier.followFinger(onFinger: (Offset?) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull() ?: continue
                onFinger(if (change.pressed) change.position else null)
            }
        }
    }
