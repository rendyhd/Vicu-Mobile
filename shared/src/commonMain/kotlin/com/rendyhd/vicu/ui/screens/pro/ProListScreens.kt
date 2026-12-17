package com.rendyhd.vicu.ui.screens.pro

import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import com.rendyhd.vicu.ui.screens.shared.rememberRowDrag
import com.rendyhd.vicu.ui.screens.shared.GatheredTaskRow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.pro_people_groups
import com.rendyhd.vicu.resources.pro_person_topic_add
import com.rendyhd.vicu.resources.pro_person_topic_private
import com.rendyhd.vicu.resources.pro_person_topics
import com.rendyhd.vicu.resources.pro_person_topics_later
import com.rendyhd.vicu.ui.components.pro.LocalPro
import com.rendyhd.vicu.ui.components.pro.PersonMark
import com.rendyhd.vicu.ui.components.pro.ProHiddenSummary
import com.rendyhd.vicu.ui.components.pro.ProIcons
import com.rendyhd.vicu.ui.components.pro.ProTintChip
import com.rendyhd.vicu.ui.components.pro.ProViewSwitch
import com.rendyhd.vicu.ui.components.section.ProjectMeta
import com.rendyhd.vicu.ui.components.section.SectionHeader
import com.rendyhd.vicu.ui.components.section.openCount
import com.rendyhd.vicu.ui.components.section.showsGroupHeader
import com.rendyhd.vicu.ui.components.shared.EmptyState
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.shared.VicuDragHandle
import com.rendyhd.vicu.ui.components.shared.VicuSnackbarHost
import com.rendyhd.vicu.ui.components.shared.VicuTopAppBar
import com.rendyhd.vicu.ui.components.shared.listScrollbar
import com.rendyhd.vicu.ui.components.shared.rememberVicuTopBarScroll
import com.rendyhd.vicu.ui.components.task.SwipeableTaskItem
import com.rendyhd.vicu.ui.navigation.ScreenReady
import com.rendyhd.vicu.util.parseHexColor
import com.rendyhd.vicu.util.pro.AvailabilityView
import com.rendyhd.vicu.util.pro.ProScreens
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_open
import com.rendyhd.vicu.resources.common_share
import com.rendyhd.vicu.resources.pro_flagged
import com.rendyhd.vicu.resources.pro_flagged_empty_subtitle
import com.rendyhd.vicu.resources.pro_flagged_empty_title
import com.rendyhd.vicu.resources.pro_label_this_is_person
import com.rendyhd.vicu.resources.pro_off_notice
import com.rendyhd.vicu.resources.pro_off_settings
import com.rendyhd.vicu.resources.pro_people_add
import com.rendyhd.vicu.resources.pro_people_counts
import com.rendyhd.vicu.resources.pro_people_empty
import com.rendyhd.vicu.resources.pro_people_overdue
import com.rendyhd.vicu.resources.pro_people_title
import com.rendyhd.vicu.resources.pro_person_fallback
import com.rendyhd.vicu.resources.pro_person_from
import com.rendyhd.vicu.resources.pro_person_next_one_to_one
import com.rendyhd.vicu.resources.pro_person_not_marked
import com.rendyhd.vicu.resources.pro_person_recap
import com.rendyhd.vicu.resources.pro_person_share_agenda
import com.rendyhd.vicu.resources.pro_person_to_confirm
import com.rendyhd.vicu.resources.pro_person_you_owe
import com.rendyhd.vicu.resources.pro_recap_last_30
import com.rendyhd.vicu.resources.pro_recap_last_7
import com.rendyhd.vicu.resources.pro_recap_their_words
import com.rendyhd.vicu.resources.pro_recap_today
import com.rendyhd.vicu.resources.pro_recap_what_i_owe
import com.rendyhd.vicu.resources.pro_waiting_empty_subtitle
import com.rendyhd.vicu.resources.pro_waiting_empty_title
import com.rendyhd.vicu.resources.pro_waiting_open
import com.rendyhd.vicu.resources.pro_waiting_title

/** The frame of a Pro screen: the top bar, the error snackbar and one list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProScreenScaffold(
    title: String,
    onOpenDrawer: () -> Unit,
    onNavigateToSearch: () -> Unit,
    error: String? = null,
    onErrorShown: () -> Unit = {},
    trailingActions: @Composable (androidx.compose.foundation.layout.RowScope.() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    ScreenReady(true)
    val topBarScroll = rememberVicuTopBarScroll()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(error) {
        if (error != null) {
            snackbarHostState.showSnackbar(error)
            onErrorShown()
        }
    }
    Scaffold(
        modifier = topBarScroll.modifier,
        topBar = {
            VicuTopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                onOpenDrawer = onOpenDrawer,
                scroll = topBarScroll,
                onNavigateToSearch = onNavigateToSearch,
                trailingActions = trailingActions,
            )
        },
        snackbarHost = { VicuSnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding).listScrollbar(listState),
            contentPadding = PaddingValues(bottom = 24.dp),
            content = content,
        )
    }
}

/** A Pro page opened while Pro (or its layer) is off, from a link or the history: says so, changes nothing. */
@Composable
private fun ProOffNotice(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(Res.string.pro_off_notice),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onOpenSettings) { Text(stringResource(Res.string.pro_off_settings)) }
    }
}

/** A task row of a Pro screen: completing keeps it in place for a moment, as on every list. */
@Composable
internal fun ProTaskRow(
    task: Task,
    held: Set<Long>,
    viewModel: ProTaskListViewModel,
    onTaskClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    projectMeta: ProjectMeta? = null,
) {
    SwipeableTaskItem(
        task = if (task.id in held) task.copy(done = true) else task,
        onToggleDone = { if (task.id in held) viewModel.undoComplete(task) else viewModel.toggleDone(task) },
        onClick = { onTaskClick(task.id) },
        onSubtaskToggleDone = viewModel::toggleDone,
        onSubtaskClick = { child -> onTaskClick(child.id) },
        modifier = modifier,
        projectMeta = projectMeta,
    )
}

/** Flagged (contract 21.4): open flagged tasks by project, Available by default. */
@Composable
fun FlaggedScreen(
    onTaskClick: (Long) -> Unit,
    onOpenDrawer: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: FlaggedViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val held by viewModel.completedIds.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val rowDrag = rememberRowDrag(listState, viewModel.rows)
    ProScreenScaffold(stringResource(Res.string.pro_flagged), onOpenDrawer, onNavigateToSearch, error, viewModel::clearError, listState = listState) {
        if (!state.on) {
            item(key = "off") { ProOffNotice(onOpenSettings) }
        } else {
            item(key = "view_switch") { ProViewSwitch(state.view, viewModel::setView) }
            if (state.groups.isEmpty() && state.hidden == 0) {
                item(key = "empty") {
                    EmptyState(
                        icon = ProIcons.FLAGGED,
                        title = stringResource(Res.string.pro_flagged_empty_title),
                        subtitle = stringResource(Res.string.pro_flagged_empty_subtitle),
                    )
                }
            }
            state.groups.forEach { group ->
                if (!showsGroupHeader(group.tasks.size)) return@forEach
                item(key = "group_${group.projectId}", contentType = "header") {
                    SectionHeader(
                        title = group.title.text(),
                        dotColor = parseHexColor(group.hexColor),
                        count = openCount(group.tasks, held),
                    )
                }
                itemsIndexed(group.tasks, key = { _, it -> it.id }, contentType = { _, _ -> "task" }) { index, task ->
                    GatheredTaskRow(
                        drag = rowDrag,
                        rows = viewModel.rows,
                        order = state.order,
                        task = task,
                        above = group.tasks.getOrNull(index - 1),
                        below = group.tasks.getOrNull(index + 1),
                        held = task.id in held,
                        onToggleDone = { if (task.id in held) viewModel.undoComplete(task) else viewModel.toggleDone(task) },
                        onClick = { onTaskClick(task.id) },
                        onSubtaskToggleDone = viewModel::toggleDone,
                        onSubtaskClick = { child -> onTaskClick(child.id) },
                    )
                }
            }
            if (state.view == AvailabilityView.AVAILABLE) {
                item(key = "hidden") { ProHiddenSummary(state.hidden, onShow = { viewModel.setView(AvailabilityView.REMAINING) }) }
            }
        }
    }
}

/** Waiting on (contract 21.6): promises of theirs and tasks with an on-hold label, by person. */
@Composable
fun WaitingOnScreen(
    onTaskClick: (Long) -> Unit,
    onOpenDrawer: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPerson: (Long) -> Unit,
    viewModel: WaitingOnViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val held by viewModel.completedIds.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    ProScreenScaffold(stringResource(Res.string.pro_waiting_title), onOpenDrawer, onNavigateToSearch, error, viewModel::clearError) {
        if (!state.on) {
            item(key = "off") { ProOffNotice(onOpenSettings) }
        } else if (state.groups.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = ProIcons.WAITING_ON,
                    title = stringResource(Res.string.pro_waiting_empty_title),
                    subtitle = stringResource(Res.string.pro_waiting_empty_subtitle),
                )
            }
        } else {
            state.groups.forEach { group ->
                val groupKey = group.person ?: 0L
                item(key = "group_$groupKey", contentType = "header") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { SectionHeader(title = group.name.text(), count = group.tasks.size) }
                        if (group.person != null) {
                            TextButton(onClick = { onOpenPerson(group.person) }, modifier = Modifier.padding(end = 8.dp)) {
                                Text(stringResource(Res.string.pro_waiting_open, group.name.text()))
                            }
                        }
                    }
                }
                items(group.tasks, key = { it.id }, contentType = { "task" }) { task ->
                    ProTaskRow(task, held, viewModel, onTaskClick, Modifier.animateItem())
                }
            }
        }
    }
}

/** People (contract 21.5): who you work with, what is open both ways, the next due first. */
@Composable
fun PeopleScreen(
    onOpenDrawer: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPerson: (Long) -> Unit,
    onOpenGroup: (Long) -> Unit = {},
) {
    val pro = LocalPro.current
    val world = pro.world
    val rows = remember(world) { ProScreens.peopleRows(world.people, world.open, world::promiseFor, world.today, world.zone) }
    // A group's label (contract 21.16) is never offered as a person.
    val candidates = remember(world) { world.labels.filter { !world.isPerson(it.id) && !world.isGroup(it.id) }.sortedBy { it.title.lowercase() } }
    ProScreenScaffold(stringResource(Res.string.pro_people_title), onOpenDrawer, onNavigateToSearch) {
        if (!world.promisesOn) {
            item(key = "off") { ProOffNotice(onOpenSettings) }
            return@ProScreenScaffold
        }
        if (rows.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(Res.string.pro_people_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                )
            }
        }
        items(rows, key = { "person_${it.id}" }) { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.common_open)) { onOpenPerson(row.id) }
                    .padding(start = 4.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PersonMark(name = row.name, hexColor = row.hexColor, modifier = Modifier.padding(horizontal = 12.dp))
                Text(
                    row.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        stringResource(Res.string.pro_people_counts, row.theirs, row.mine),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (row.overdue > 0) {
                        Text(stringResource(Res.string.pro_people_overdue, row.overdue), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            HorizontalDivider(modifier = Modifier.padding(start = 48.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (candidates.isNotEmpty()) {
            item(key = "add_person") {
                var open by remember { mutableStateOf(false) }
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                    OutlinedButton(onClick = { open = true }) { Text(stringResource(Res.string.pro_people_add)) }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        candidates.forEach { label ->
                            DropdownMenuItem(
                                text = { Text(label.title) },
                                onClick = {
                                    open = false
                                    pro.actions?.setPerson(label.id, true)
                                },
                            )
                        }
                    }
                }
            }
        }
        // The groups (contract 21.16), each opening its read-only page.
        if (world.groups.isNotEmpty()) {
            item(key = "groups_header", contentType = "header") {
                SectionHeader(title = stringResource(Res.string.pro_people_groups), count = world.groups.size)
            }
            items(world.groups, key = { "group_${it.label}" }) { group ->
                val name = world.groupName(group.label)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.Button) { onOpenGroup(group.label) }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(ProIcons.PEOPLE, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(16.dp))
                    Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(modifier = Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

/**
 * A person's page (contract 21.5): the pattern of the last 90 days, the next 1:1's agenda, what
 * they promised you, what you owe them and what to confirm; the agenda and a recap go through
 * the share sheet.
 */
@Composable
fun PersonScreen(
    onTaskClick: (Long) -> Unit,
    onOpenDrawer: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    /** Opens the task entry with this person's label picked: a new 1:1 topic (contract 21.21). */
    onAddTopic: (Long) -> Unit = {},
    viewModel: PersonViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val held by viewModel.completedIds.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    var recapOpen by rememberSaveable { mutableStateOf(false) }
    val name = state.label?.title ?: stringResource(Res.string.pro_person_fallback)
    val fromTitle = stringResource(Res.string.pro_person_from, name)
    val oweTitle = stringResource(Res.string.pro_person_you_owe, name)
    val confirmTitle = stringResource(Res.string.pro_person_to_confirm)
    ProScreenScaffold(name, onOpenDrawer, onNavigateToSearch, error, viewModel::clearError) {
        when {
            !state.on -> item(key = "off") { ProOffNotice(onOpenSettings) }
            state.label != null && !state.isPerson -> item(key = "not_person") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(Res.string.pro_person_not_marked),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = viewModel::markAsPerson) { Text(stringResource(Res.string.pro_label_this_is_person)) }
                }
            }
            else -> {
                item(key = "header") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PersonMark(name = name, hexColor = state.label?.hexColor.orEmpty())
                            Spacer(Modifier.width(8.dp))
                            Text(
                                state.pattern,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = viewModel::shareAgenda) {
                                Icon(Icons.Outlined.Share, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(Res.string.pro_person_share_agenda))
                            }
                            OutlinedButton(onClick = { recapOpen = true }) {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(Res.string.pro_person_recap))
                            }
                        }
                    }
                }
                item(key = "agenda_header", contentType = "header") {
                    SectionHeader(title = stringResource(Res.string.pro_person_next_one_to_one), count = state.agenda.items.size)
                }
                items(state.agenda.items, key = { "agenda_$it" }) { line ->
                    Text(
                        "- $line", // i18n-ignore: a list dash before the agenda line, which util/pro writes in English
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }
                personSection("theirs", fromTitle, state.sections.theirs, held, viewModel, onTaskClick)
                personSection("mine", oweTitle, state.sections.mine, held, viewModel, onTaskClick)
                personSection("confirm", confirmTitle, state.sections.confirm, held, viewModel, onTaskClick)
                item(key = "topics_header", contentType = "header") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            SectionHeader(title = stringResource(Res.string.pro_person_topics), count = openCount(state.topics, held))
                        }
                        state.label?.let { label ->
                            TextButton(onClick = { onAddTopic(label.id) }, modifier = Modifier.padding(end = 8.dp)) {
                                Text(stringResource(Res.string.pro_person_topic_add))
                            }
                        }
                    }
                }
                topicSection("topics", null, state.topics, state.privateTopics, held, viewModel, onTaskClick)
                topicSection("topics_later", Res.string.pro_person_topics_later, state.laterTopics, state.privateTopics, held, viewModel, onTaskClick)
            }
        }
    }
    if (recapOpen) {
        RecapSheet(viewModel = viewModel, onDismiss = { recapOpen = false })
    }
}

private fun LazyListScope.personSection(
    key: String,
    title: String,
    tasks: List<Task>,
    held: Set<Long>,
    viewModel: ProTaskListViewModel,
    onTaskClick: (Long) -> Unit,
) {
    if (tasks.isEmpty()) return
    item(key = "section_$key", contentType = "header") {
        SectionHeader(title = title, count = openCount(tasks, held))
    }
    items(tasks, key = { "${key}_${it.id}" }, contentType = { "task" }) { task ->
        ProTaskRow(task, held, viewModel, onTaskClick, Modifier.animateItem())
    }
}

/** The 1:1 topics (contract 21.21), each opening its task; a topic with a private label is marked. */
private fun LazyListScope.topicSection(
    key: String,
    /** The section's header, or null when the caller draws it. */
    title: org.jetbrains.compose.resources.StringResource?,
    tasks: List<Task>,
    privateIds: Set<Long>,
    held: Set<Long>,
    viewModel: ProTaskListViewModel,
    onTaskClick: (Long) -> Unit,
) {
    if (tasks.isEmpty()) return
    if (title != null) {
        item(key = "section_$key", contentType = "header") {
            SectionHeader(title = stringResource(title), count = openCount(tasks, held))
        }
    }
    items(tasks, key = { "${key}_${it.id}" }, contentType = { "topic" }) { task ->
        Column(Modifier.animateItem()) {
            ProTaskRow(task, held, viewModel, onTaskClick)
            if (task.id in privateIds) {
                ProTintChip(stringResource(Res.string.pro_person_topic_private), Modifier.padding(start = 56.dp, bottom = 4.dp))
            }
        }
    }
}

/**
 * The recap (contract 21.8) for one person: the days it covers, what you owe and their words as
 * choices, a preview, and Share, which marks the promises in it as sent (decision 7).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecapSheet(viewModel: PersonViewModel, onDismiss: () -> Unit) {
    val fmt = LocalDateFormat.current
    var days by rememberSaveable { mutableStateOf(7) }
    var includeMine by rememberSaveable { mutableStateOf(true) }
    var includeQuotes by rememberSaveable { mutableStateOf(true) }
    val world = LocalPro.current.world
    val recap = remember(days, includeMine, includeQuotes, fmt, world) { viewModel.recap(days, includeMine, includeQuotes, fmt) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { VicuDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(Res.string.pro_person_recap), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    1 to stringResource(Res.string.pro_recap_today),
                    7 to stringResource(Res.string.pro_recap_last_7),
                    30 to stringResource(Res.string.pro_recap_last_30),
                ).forEach { (value, label) ->
                    FilterChip(selected = days == value, onClick = { days = value }, label = { Text(label) })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = includeMine, onClick = { includeMine = !includeMine }, label = { Text(stringResource(Res.string.pro_recap_what_i_owe)) })
                FilterChip(selected = includeQuotes, onClick = { includeQuotes = !includeQuotes }, label = { Text(stringResource(Res.string.pro_recap_their_words)) })
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(recap.text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) }
                Spacer(Modifier.weight(1f))
                Button(onClick = {
                    viewModel.shareRecap(recap)
                    onDismiss()
                }) { Text(stringResource(Res.string.common_share)) }
            }
        }
    }
}
