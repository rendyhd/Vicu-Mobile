package com.rendyhd.vicu.ui.components.shared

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.ui.screens.shared.ProjectActions
import com.rendyhd.vicu.util.PRESET_COLORS
import com.rendyhd.vicu.util.parseHexColor
import org.koin.compose.koinInject
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_color
import com.rendyhd.vicu.resources.common_create
import com.rendyhd.vicu.resources.common_name
import com.rendyhd.vicu.resources.common_save
import com.rendyhd.vicu.resources.shared_project_create_title
import com.rendyhd.vicu.resources.shared_project_edit_title
import com.rendyhd.vicu.resources.shared_project_icon
import com.rendyhd.vicu.resources.shared_project_icon_folder
import com.rendyhd.vicu.resources.shared_project_icon_help
import com.rendyhd.vicu.resources.shared_project_icon_none
import com.rendyhd.vicu.resources.shared_project_parent
import com.rendyhd.vicu.resources.shared_project_top_level
import org.jetbrains.compose.resources.stringResource

/**
 * Collects all descendant project ids of [rootId] with a visited guard, so pre-existing
 * cyclic parent data can't cause infinite recursion.
 */
private fun collectDescendantIds(rootId: Long, projects: List<Project>): Set<Long> {
    val childrenByParent = projects.groupBy { it.parentProjectId }
    val result = mutableSetOf<Long>()
    val stack = ArrayDeque<Long>()
    childrenByParent[rootId]?.forEach { stack.addLast(it.id) }
    while (stack.isNotEmpty()) {
        val id = stack.removeLast()
        if (!result.add(id)) continue // visited guard breaks cycles
        childrenByParent[id]?.forEach { stack.addLast(it.id) }
    }
    return result
}

/**
 * The parent the dialog starts with: the edited project's own, or [initialParentId] for a new one
 * (0 is top level; "Add subproject" passes the project it was chosen on).
 */
internal fun startingParentId(project: Project?, initialParentId: Long): Long =
    project?.parentProjectId ?: initialParentId

/**
 * "Create Project" for a null [project], "Edit Project" otherwise. A new project starts below
 * [initialParentId] (top level for 0), which the user can still change.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProjectEditDialog(
    project: Project? = null,
    projects: List<Project>,
    onSave: (name: String, hexColor: String, parentProjectId: Long) -> Unit,
    onDismiss: () -> Unit,
    initialParentId: Long = 0L,
) {
    val isEdit = project != null
    var name by remember { mutableStateOf(project?.title ?: "") }
    // New projects default to "None" (empty hex → renderer falls back to the theme color).
    var selectedColor by remember { mutableStateOf(project?.hexColor.orEmpty()) }
    var parentId by remember { mutableLongStateOf(startingParentId(project, initialParentId)) }
    var parentDropdownExpanded by remember { mutableStateOf(false) }
    // The icon of an existing project, saved with Save (cross-app semantics 11.3): the folder, or
    // none so the name (which may start with an emoji) begins where the icon would be.
    var showIcon by remember { mutableStateOf(project?.showIcon ?: true) }
    val projectActions: ProjectActions = koinInject()

    // Exclude the project being edited AND its descendants from parent options, so a cycle
    // (A→B→A) can't be created — such a cycle would StackOverflow any recursive tree walk.
    val availableParents = remember(projects, project?.id) {
        if (project == null) {
            projects
        } else {
            val descendants = collectDescendantIds(project.id, projects)
            projects.filter { it.id != project.id && it.id !in descendants }
        }
    }

    val topLevelLabel = stringResource(Res.string.shared_project_top_level)
    val parentLabel = if (parentId == 0L) {
        topLevelLabel
    } else {
        availableParents.find { it.id == parentId }?.title ?: topLevelLabel
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isEdit) Res.string.shared_project_edit_title else Res.string.shared_project_create_title)) },
        text = {
            // The sharing section can make the dialog taller than the screen.
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.common_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(16.dp))

                ExposedDropdownMenuBox(
                    expanded = parentDropdownExpanded,
                    onExpandedChange = { parentDropdownExpanded = it },
                ) {
                    OutlinedTextField(
                        value = parentLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(Res.string.shared_project_parent)) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = parentDropdownExpanded)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    )

                    ExposedDropdownMenu(
                        expanded = parentDropdownExpanded,
                        onDismissRequest = { parentDropdownExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(topLevelLabel) },
                            onClick = {
                                parentId = 0L
                                parentDropdownExpanded = false
                            },
                        )
                        availableParents.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.title) },
                                onClick = {
                                    parentId = p.id
                                    parentDropdownExpanded = false
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(Res.string.common_color),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // "None" — hollow swatch; empty hex renders with the theme color.
                    val noneSelected = selectedColor.isBlank()
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (noneSelected) 3.dp else 1.dp,
                                color = if (noneSelected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = CircleShape,
                            )
                            .clickable { selectedColor = "" },
                    )
                    PRESET_COLORS.forEach { hex ->
                        val color = parseHexColor(hex) ?: Color.Gray
                        val normalizedSelected = selectedColor.let {
                            if (it.startsWith("#")) it else "#$it"
                        }
                        val isSelected = hex == normalizedSelected

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (isSelected) Modifier.border(
                                        3.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CircleShape,
                                    )
                                    else Modifier
                                )
                                .clickable { selectedColor = hex },
                        )
                    }
                }

                if (project != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(Res.string.shared_project_icon),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
                        FilterChip(
                            selected = showIcon,
                            onClick = { showIcon = true },
                            label = { Text(stringResource(Res.string.shared_project_icon_folder)) },
                            leadingIcon = { Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.semantics { role = Role.RadioButton },
                        )
                        FilterChip(
                            selected = !showIcon,
                            onClick = { showIcon = false },
                            label = { Text(stringResource(Res.string.shared_project_icon_none)) },
                            modifier = Modifier.semantics { role = Role.RadioButton },
                        )
                    }
                    Text(
                        text = stringResource(Res.string.shared_project_icon_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                // Sharing applies at once, apart from Save (admins of an existing project only).
                if (project != null) {
                    ProjectSharingSection(project = project, modifier = Modifier.padding(top = 24.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        if (project != null && showIcon != project.showIcon) projectActions.setShowIcon(project.id, showIcon)
                        onSave(name.trim(), selectedColor, parentId)
                    }
                },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(if (isEdit) Res.string.common_save else Res.string.common_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.common_cancel))
            }
        },
    )
}
