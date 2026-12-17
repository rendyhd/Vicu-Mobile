package com.rendyhd.vicu.ui.components.picker

import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_none
import com.rendyhd.vicu.resources.common_selected
import com.rendyhd.vicu.resources.picker_priority_high
import com.rendyhd.vicu.resources.picker_priority_low
import com.rendyhd.vicu.resources.picker_priority_medium
import com.rendyhd.vicu.resources.picker_priority_title
import com.rendyhd.vicu.resources.picker_priority_urgent
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import com.rendyhd.vicu.ui.components.task.PriorityDotSlot
import com.rendyhd.vicu.ui.components.task.PriorityMark

private data class PriorityOption(val value: Int, val label: StringResource)

@Composable
fun PriorityPickerDialog(
    current: Int?,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf(
        PriorityOption(0, Res.string.common_none),
        PriorityOption(1, Res.string.picker_priority_low),
        PriorityOption(2, Res.string.picker_priority_medium),
        PriorityOption(3, Res.string.picker_priority_high),
        PriorityOption(4, Res.string.picker_priority_urgent),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.picker_priority_title)) },
        text = {
            LazyColumn {
                items(options, key = { it.value }, contentType = { "priority" }) { option ->
                    val isSelected = option.value == current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onPick(option.value)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // The name stands beside the dot, so the dot itself is not read out.
                        Box(Modifier.size(PriorityDotSlot).clearAndSetSemantics {}) { PriorityMark(option.value) }

                        Text(
                            text = stringResource(option.label),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )

                        if (isSelected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = stringResource(Res.string.common_selected),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}
