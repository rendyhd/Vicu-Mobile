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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import com.rendyhd.vicu.ui.theme.LocalVicuColors

private data class PriorityOption(val value: Int, val label: StringResource, val color: Color?)

@Composable
fun PriorityPickerDialog(
    current: Int?,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalVicuColors.current
    val options = listOf(
        PriorityOption(0, Res.string.common_none, null),
        PriorityOption(1, Res.string.picker_priority_low, colors.priorityLow),
        PriorityOption(2, Res.string.picker_priority_medium, colors.priorityMedium),
        PriorityOption(3, Res.string.picker_priority_high, colors.priorityHigh),
        PriorityOption(4, Res.string.picker_priority_urgent, colors.priorityUrgent),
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
                        Surface(
                            shape = CircleShape,
                            color = option.color ?: MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                            modifier = Modifier.size(10.dp),
                        ) {}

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
