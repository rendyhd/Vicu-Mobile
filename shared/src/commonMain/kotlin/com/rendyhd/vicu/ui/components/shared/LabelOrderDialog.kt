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
import com.rendyhd.vicu.domain.model.LabelOrder
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_close
import com.rendyhd.vicu.resources.shared_label_order_manual
import com.rendyhd.vicu.resources.shared_label_order_newest
import com.rendyhd.vicu.resources.shared_label_order_note
import com.rendyhd.vicu.resources.shared_label_order_oldest
import com.rendyhd.vicu.resources.shared_label_order_title
import com.rendyhd.vicu.resources.shared_label_order_title_desc
import org.jetbrains.compose.resources.stringResource

/**
 * Picks a label sort order (cross-app semantics section 26). Choosing a row applies it and closes
 * the dialog.
 */
@Composable
fun LabelOrderDialog(
    title: String,
    selected: LabelOrder,
    onSelect: (LabelOrder) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.selectableGroup()) {
                LabelOrder.entries.forEach { order ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = selected == order,
                                role = Role.RadioButton,
                                onClick = {
                                    onSelect(order)
                                    onDismiss()
                                },
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected == order, onClick = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(labelOrderLabel(order))
                    }
                }
                Text(
                    text = stringResource(Res.string.shared_label_order_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_close)) }
        },
    )
}

/** The name of a label order in the catalog. */
@Composable
fun labelOrderLabel(order: LabelOrder): String = stringResource(
    when (order) {
        LabelOrder.TITLE -> Res.string.shared_label_order_title
        LabelOrder.TITLE_DESC -> Res.string.shared_label_order_title_desc
        LabelOrder.NEWEST -> Res.string.shared_label_order_newest
        LabelOrder.OLDEST -> Res.string.shared_label_order_oldest
        LabelOrder.MANUAL -> Res.string.shared_label_order_manual
    },
)
