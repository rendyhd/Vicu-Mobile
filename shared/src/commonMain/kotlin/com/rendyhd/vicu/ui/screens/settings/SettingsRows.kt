package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.material.icons.outlined.Check
import com.rendyhd.vicu.ui.components.WorkModeMark
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.VisibilityOff
import com.rendyhd.vicu.resources.project_standalone_badge
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.domain.model.BottomBarSlot
import com.rendyhd.vicu.domain.model.BottomBarSlotType
import com.rendyhd.vicu.domain.model.CustomList
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.ui.components.section.sectionStateDescription
import com.rendyhd.vicu.ui.components.shared.IconRegistry
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.theme.LocalVicuColors
import com.rendyhd.vicu.ui.theme.VicuChipShape
import com.rendyhd.vicu.util.CustomListFilterBuilder
import com.rendyhd.vicu.util.CustomListRule
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.parseHexColor
import kotlinx.datetime.LocalTime
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_add
import com.rendyhd.vicu.resources.common_delete
import com.rendyhd.vicu.resources.common_edit
import com.rendyhd.vicu.resources.nav_anytime
import com.rendyhd.vicu.resources.nav_inbox
import com.rendyhd.vicu.resources.nav_plan
import com.rendyhd.vicu.resources.nav_today
import com.rendyhd.vicu.resources.nav_upcoming
import com.rendyhd.vicu.resources.settings_bottom_bar_custom_list
import com.rendyhd.vicu.resources.settings_bottom_bar_deleted_list
import com.rendyhd.vicu.resources.settings_bottom_bar_deleted_project
import com.rendyhd.vicu.resources.settings_bottom_bar_edit_slot
import com.rendyhd.vicu.resources.settings_bottom_bar_project
import com.rendyhd.vicu.resources.settings_bottom_bar_smart_list
import com.rendyhd.vicu.resources.settings_more_options
import com.rendyhd.vicu.resources.settings_projects_archived
import com.rendyhd.vicu.resources.settings_projects_collapse
import com.rendyhd.vicu.resources.settings_projects_expand
import com.rendyhd.vicu.resources.settings_projects_restore_named
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.settings_filter_assigned_me
import com.rendyhd.vicu.resources.settings_filter_assigned_others
import com.rendyhd.vicu.resources.settings_filter_categories
import com.rendyhd.vicu.resources.settings_filter_changed_days
import com.rendyhd.vicu.resources.settings_filter_changed_today
import com.rendyhd.vicu.resources.settings_filter_excl_overdue
import com.rendyhd.vicu.resources.settings_filter_excl_subprojects
import com.rendyhd.vicu.resources.settings_filter_excl_subtasks
import com.rendyhd.vicu.resources.settings_filter_incl_done
import com.rendyhd.vicu.resources.settings_filter_incl_subprojects
import com.rendyhd.vicu.resources.settings_filter_labels
import com.rendyhd.vicu.resources.settings_filter_projects
import com.rendyhd.vicu.resources.settings_filter_rule
import com.rendyhd.vicu.resources.settings_filter_shared_only
import com.rendyhd.vicu.resources.settings_filter_unassigned
import com.rendyhd.vicu.resources.settings_filter_unread_comments
import com.rendyhd.vicu.resources.settings_filter_window_has_due_date
import com.rendyhd.vicu.resources.settings_filter_window_no_due_date
import com.rendyhd.vicu.resources.settings_filter_window_overdue
import com.rendyhd.vicu.resources.settings_filter_window_this_month
import com.rendyhd.vicu.resources.settings_filter_window_this_week
import com.rendyhd.vicu.resources.settings_filter_window_today
import com.rendyhd.vicu.resources.settings_filter_with_comments
import com.rendyhd.vicu.resources.settings_filter_with_reminder
import com.rendyhd.vicu.resources.settings_filter_without_reminder

@Composable
internal fun SectionHeader(
    icon: ImageVector,
    title: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
internal fun InfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}

@Composable
internal fun SwitchRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
internal fun TimePickerRow(
    label: String,
    hour: Int,
    minute: Int,
    onClick: () -> Unit,
) {
    // The device's clock format ("8:00 AM" or "08:00"), as every other time in the app.
    val timeText = DateDisplay.formatTime(LocalTime(hour, minute), LocalDateFormat.current)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = timeText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
internal fun SettingsValueRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun SectionTitle(
    title: String,
    onAdd: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        IconButton(onClick = onAdd) {
            Icon(
                Icons.Default.Add,
                contentDescription = stringResource(Res.string.common_add),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** A sub-heading inside a tab (Inbox, Display, Review): accent text, no icon. */
@Composable
internal fun SubsectionHeading(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

/** One entry of a row's overflow menu. A [destructive] one is drawn in the error colour. */
internal class RowMenuItem(
    val label: UiText,
    val destructive: Boolean = false,
    /** A tick in front of the label: a choice that is on (the work project mark); null for a plain entry. */
    val checked: Boolean? = null,
    val onClick: () -> Unit,
)

/** The trailing "more" button of a row and the menu it opens. [contentDescription] names the row. */
@Composable
internal fun RowOverflowMenu(
    contentDescription: String,
    items: List<RowMenuItem>,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                Icons.Outlined.MoreVert,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = {
                        Text(
                            item.label.text(),
                            color = if (item.destructive) MaterialTheme.colorScheme.error else Color.Unspecified,
                        )
                    },
                    leadingIcon = if (item.checked == true) ({ Icon(Icons.Outlined.Check, contentDescription = null) }) else null,
                    onClick = {
                        open = false
                        item.onClick()
                    },
                )
            }
        }
    }
}

/** What a screen reader says for the "more" button of the row of [title]. */
@Composable
internal fun moreOptionsDescription(title: String): String = stringResource(Res.string.settings_more_options, title)

/** The small "Inbox" tag on the Inbox project's row. */
@Composable
private fun InboxChip() {
    Text(
        text = stringResource(Res.string.nav_inbox),
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, VicuChipShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

/** How far a project [depth] levels into the tree is moved in (the old Settings indent). */
internal fun settingsProjectIndent(depth: Int): Dp = (16 + depth * 24).dp

/**
 * An active project in the Projects tab: its folder in the project colour, the title, an "Inbox"
 * tag on the Inbox, and the "more" menu. Tapping the row edits the project.
 */
@Composable
internal fun SettingsProjectRow(
    project: Project,
    depth: Int,
    isInbox: Boolean,
    onEdit: () -> Unit,
    menuItems: List<RowMenuItem>,
    modifier: Modifier = Modifier,
    /** A work project (contract 22.7): a small mark after its title. */
    isWork: Boolean = false,
    /** A standalone list (contract 25.3): a muted eye-off mark after its title. */
    isStandalone: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClickLabel = stringResource(Res.string.common_edit), onClick = onEdit)
            .padding(start = settingsProjectIndent(depth), end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (project.showIcon) {
            Icon(
                Icons.Outlined.Folder,
                contentDescription = null,
                tint = parseHexColor(project.hexColor) ?: MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        // The title takes what it needs and the tag follows it; a long title gives way to the tag.
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = project.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isInbox) {
                Spacer(modifier = Modifier.width(8.dp))
                InboxChip()
            }
            if (isWork) {
                Spacer(modifier = Modifier.width(8.dp))
                WorkModeMark(work = true)
            }
            if (isStandalone) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    Icons.Outlined.VisibilityOff,
                    contentDescription = stringResource(Res.string.project_standalone_badge),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        RowOverflowMenu(contentDescription = moreOptionsDescription(project.title), items = menuItems)
    }
}

/**
 * The row that opens and closes the archived projects: "Archived" and how many. The whole row is
 * the button and announces whether the group is open.
 */
@Composable
internal fun ArchivedGroupRow(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val stateText = sectionStateDescription(expanded).text()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(
                onClickLabel = if (expanded) stringResource(Res.string.settings_projects_collapse) else stringResource(Res.string.settings_projects_expand),
                role = Role.Button,
                onClick = onToggle,
            )
            .semantics { stateDescription = stateText }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.settings_projects_archived),
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * An archived project: greyed and not tappable, with a Restore button and a menu that restores or
 * deletes it.
 */
@Composable
internal fun ArchivedProjectRow(
    project: Project,
    depth: Int,
    onRestore: () -> Unit,
    menuItems: List<RowMenuItem>,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = settingsProjectIndent(depth), end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (project.showIcon) {
            Icon(
                Icons.Outlined.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Text(
            text = project.title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onRestore) {
            Icon(
                Icons.Outlined.Unarchive,
                contentDescription = stringResource(Res.string.settings_projects_restore_named, project.title),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        RowOverflowMenu(contentDescription = moreOptionsDescription(project.title), items = menuItems)
    }
}

/** A label: its colour dot and title. Tapping the row edits it; the menu edits or deletes it. */
@Composable
internal fun LabelRow(
    label: Label,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dotColor = parseHexColor(label.hexColor)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClickLabel = stringResource(Res.string.common_edit), onClick = onEdit)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(dotColor ?: MaterialTheme.colorScheme.onSurfaceVariant),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label.title,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        RowOverflowMenu(
            contentDescription = moreOptionsDescription(label.title),
            items = listOf(
                RowMenuItem(UiText.Res(Res.string.common_edit), onClick = onEdit),
                RowMenuItem(UiText.Res(Res.string.common_delete), destructive = true, onClick = onDelete),
            ),
        )
    }
}

/** A custom list: its name and filter summary. Tapping the row edits it; the menu edits or deletes it. */
@Composable
internal fun CustomListRow(
    customList: CustomList,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClickLabel = stringResource(Res.string.common_edit), onClick = onEdit)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconRegistry.customListIcon(customList.icon)?.let { vector ->
            Icon(
                vector,
                contentDescription = null,
                tint = parseHexColor(customList.color) ?: MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = customList.name,
                style = MaterialTheme.typography.bodyLarge,
            )
            val filterSummary = filterSummaryParts(customList).map { it.text() }.joinToString(" · ") // i18n-ignore: the dot between the parts
            if (filterSummary.isNotBlank()) {
                Text(
                    text = filterSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        RowOverflowMenu(
            contentDescription = moreOptionsDescription(customList.name),
            items = listOf(
                RowMenuItem(UiText.Res(Res.string.common_edit), onClick = onEdit),
                RowMenuItem(UiText.Res(Res.string.common_delete), destructive = true, onClick = onDelete),
            ),
        )
    }
}

@Composable
internal fun BottomBarSlotRow(
    slot: BottomBarSlot,
    slotIndex: Int,
    projects: List<Project>,
    customLists: List<CustomList>,
    smartListColors: Boolean,
    onClick: () -> Unit,
) {
    val icon = IconRegistry.resolveIcon(slot)
    // The colour the icon has in the bar.
    val tint = IconRegistry.smartListIdentity(slot.type)
        ?.takeIf { smartListColors }
        ?.color(LocalVicuColors.current.identity)
        ?: parseHexColor(slot.colorHex)
        ?: MaterialTheme.colorScheme.onSurfaceVariant
    val label = when (slot.type) {
        BottomBarSlotType.TODAY -> stringResource(Res.string.nav_today)
        BottomBarSlotType.PLAN -> stringResource(Res.string.nav_plan)
        BottomBarSlotType.UPCOMING -> stringResource(Res.string.nav_upcoming)
        BottomBarSlotType.ANYTIME -> stringResource(Res.string.nav_anytime)
        BottomBarSlotType.PROJECT -> {
            projects.find { it.id.toString() == slot.referenceId }?.title ?: stringResource(Res.string.settings_bottom_bar_deleted_project)
        }
        BottomBarSlotType.CUSTOM_LIST -> {
            customLists.find { it.id == slot.referenceId }?.name ?: stringResource(Res.string.settings_bottom_bar_deleted_list)
        }
    }
    val typeLabel = when (slot.type) {
        BottomBarSlotType.TODAY,
        BottomBarSlotType.PLAN,
        BottomBarSlotType.UPCOMING,
        BottomBarSlotType.ANYTIME,
        -> stringResource(Res.string.settings_bottom_bar_smart_list)
        BottomBarSlotType.PROJECT -> stringResource(Res.string.settings_bottom_bar_project)
        BottomBarSlotType.CUSTOM_LIST -> stringResource(Res.string.settings_bottom_bar_custom_list)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${slotIndex + 1}", // i18n-ignore: a number
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(20.dp),
        )
        Icon(
            icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = typeLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.Default.Edit,
            contentDescription = stringResource(Res.string.settings_bottom_bar_edit_slot),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** The parts of the one-line summary under a custom list; the screen joins them with a dot. */
internal fun filterSummaryParts(list: CustomList): List<UiText> {
    val parts = mutableListOf<UiText>()
    val f = list.filter
    if (f.dueDateFilter != "all") {
        parts.add(
            when (f.dueDateFilter) {
                "today" -> UiText.Res(Res.string.settings_filter_window_today)
                "this_week" -> UiText.Res(Res.string.settings_filter_window_this_week)
                "this_month" -> UiText.Res(Res.string.settings_filter_window_this_month)
                "overdue" -> UiText.Res(Res.string.settings_filter_window_overdue)
                "has_due_date" -> UiText.Res(Res.string.settings_filter_window_has_due_date)
                "no_due_date" -> UiText.Res(Res.string.settings_filter_window_no_due_date)
                // A window of a newer version: its own name.
                else -> UiText.Raw(f.dueDateFilter.replace("_", " "))
            },
        )
        // Overdue tasks are part of the today / this week / this month windows unless the list
        // turned them off; say so, because it changes what the list shows.
        if (!f.includesOverdue && CustomListFilterBuilder.windowHonorsIncludeOverdue(f.dueDateFilter)) {
            parts.add(UiText.Res(Res.string.settings_filter_excl_overdue))
        }
    }
    if (f.projectIds.isNotEmpty()) {
        parts.add(UiText.Res(Res.string.settings_filter_projects, f.projectIds.size))
        if (f.includeSubprojects) {
            parts.add(
                UiText.Res(
                    if (f.projectFilterMode == "exclude") Res.string.settings_filter_excl_subprojects
                    else Res.string.settings_filter_incl_subprojects,
                ),
            )
        }
    }
    if (f.categoryIds.isNotEmpty()) {
        parts.add(UiText.Res(Res.string.settings_filter_categories, f.categoryIds.size))
    }
    if (f.labelIds.isNotEmpty()) {
        parts.add(UiText.Res(Res.string.settings_filter_labels, f.labelIds.size))
    }
    when (f.assigned) {
        "me" -> parts.add(UiText.Res(Res.string.settings_filter_assigned_me))
        "others" -> parts.add(UiText.Res(Res.string.settings_filter_assigned_others))
        "nobody" -> parts.add(UiText.Res(Res.string.settings_filter_unassigned))
    }
    when (f.comments) {
        "unread" -> parts.add(UiText.Res(Res.string.settings_filter_unread_comments))
        "any" -> parts.add(UiText.Res(Res.string.settings_filter_with_comments))
    }
    if (f.sharedOnly) parts.add(UiText.Res(Res.string.settings_filter_shared_only))
    when (f.reminder) {
        "any" -> parts.add(UiText.Res(Res.string.settings_filter_with_reminder))
        "none" -> parts.add(UiText.Res(Res.string.settings_filter_without_reminder))
    }
    when (val days = f.changedDays) {
        null -> {}
        1 -> parts.add(UiText.Res(Res.string.settings_filter_changed_today))
        else -> parts.add(UiText.Res(Res.string.settings_filter_changed_days, days))
    }
    val rule = f.rule?.takeIf { it.isNotBlank() }
    if (rule != null) parts.add(UiText.Res(Res.string.settings_filter_rule))
    // An imported list includes done tasks so that its rule decides (contract 3.7); when the rule
    // says something about done itself, "incl. done" would be wrong.
    if (f.includeDone && (rule == null || CustomListRule.terms(rule).none { it.field == "done" })) {
        parts.add(UiText.Res(Res.string.settings_filter_incl_done))
    }
    if (f.excludeSubtasks) {
        parts.add(UiText.Res(Res.string.settings_filter_excl_subtasks))
    }
    return parts
}
