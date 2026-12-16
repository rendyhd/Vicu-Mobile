package com.rendyhd.vicu.ui.components.shared

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.domain.model.TaskOrder
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_close
import com.rendyhd.vicu.resources.shared_order_default
import com.rendyhd.vicu.resources.shared_order_drag_note
import com.rendyhd.vicu.resources.shared_order_due_date_first
import com.rendyhd.vicu.resources.shared_order_due_date_priority
import com.rendyhd.vicu.resources.shared_order_manual
import com.rendyhd.vicu.resources.shared_order_newest
import com.rendyhd.vicu.resources.shared_order_oldest
import com.rendyhd.vicu.resources.shared_order_priority
import com.rendyhd.vicu.resources.shared_order_title
import org.jetbrains.compose.resources.stringResource

/**
 * Picks a task order. With [inheritedOrder] set (a project's choice) the first row is "Default",
 * which follows that order and is chosen as null; without it (the global choice in Settings) only
 * the orders are listed. Choosing a row closes the dialog.
 */
@Composable
fun TaskOrderDialog(
    title: String,
    selected: TaskOrder?,
    onSelect: (TaskOrder?) -> Unit,
    onDismiss: () -> Unit,
    inheritedOrder: TaskOrder? = null,
    showNote: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.selectableGroup()) {
                if (inheritedOrder != null) {
                    OrderRow(
                        label = stringResource(Res.string.shared_order_default, taskOrderLabel(inheritedOrder)),
                        selected = selected == null,
                        onClick = { onSelect(null) },
                    )
                }
                TaskOrder.entries.forEach { order ->
                    OrderRow(
                        label = taskOrderLabel(order),
                        selected = selected == order,
                        onClick = { onSelect(order) },
                    )
                }
                if (showNote) {
                    Text(
                        text = stringResource(Res.string.shared_order_drag_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_close)) }
        },
    )
}

/** The name of a task order in the catalog. */
@Composable
fun taskOrderLabel(order: TaskOrder): String = stringResource(
    when (order) {
        TaskOrder.DUE_DATE_FIRST -> Res.string.shared_order_due_date_first
        TaskOrder.DUE_DATE_THEN_PRIORITY -> Res.string.shared_order_due_date_priority
        TaskOrder.MANUAL -> Res.string.shared_order_manual
        TaskOrder.PRIORITY -> Res.string.shared_order_priority
        TaskOrder.TITLE -> Res.string.shared_order_title
        TaskOrder.NEWEST -> Res.string.shared_order_newest
        TaskOrder.OLDEST -> Res.string.shared_order_oldest
    },
)

@Composable
private fun OrderRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(label)
    }
}
