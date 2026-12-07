package com.rendyhd.vicu.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.lifecycleScope
import com.rendyhd.vicu.R
import com.rendyhd.vicu.data.local.CustomListStore
import com.rendyhd.vicu.data.local.dao.ProjectDao
import com.rendyhd.vicu.data.local.entity.ProjectEntity
import com.rendyhd.vicu.domain.model.CustomList
import com.rendyhd.vicu.domain.model.TaskOrder
import com.rendyhd.vicu.ui.components.shared.IconRegistry
import com.rendyhd.vicu.ui.components.shared.SmartListIdentity
import com.rendyhd.vicu.ui.components.shared.taskOrderLabel
import com.rendyhd.vicu.ui.theme.LocalVicuColors
import com.rendyhd.vicu.ui.theme.VicuTheme
import com.rendyhd.vicu.util.parseHexColor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class WidgetConfigActivity : ComponentActivity() {

    private val projectDao: ProjectDao by inject()
    private val customListStore: CustomListStore by inject()

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Default result is CANCELED — back out = no widget placed
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            VicuTheme {
                ConfigScreen(
                    appWidgetId = appWidgetId,
                    projectDao = projectDao,
                    customListStore = customListStore,
                    onSelect = { config -> saveConfigAndFinish(config) },
                )
            }
        }
    }

    private fun saveConfigAndFinish(config: WidgetConfig) {
        lifecycleScope.launch {
            WidgetConfigStore.saveConfig(this@WidgetConfigActivity, appWidgetId, config)
            val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(appWidgetId)
            updateAppWidgetState(this@WidgetConfigActivity, TaskWidgetStateDefinition, glanceId) { prefs ->
                val state = TaskWidgetStateDefinition.parseState(prefs).withConfig(config)
                prefs.toMutablePreferences().apply {
                    this[TaskWidgetStateDefinition.KEY_STATE] = TaskWidgetStateDefinition.encodeState(state)
                }
            }
            TaskListWidget().update(this@WidgetConfigActivity, glanceId)
            WidgetUpdateScheduler.enqueueImmediateUpdate(this@WidgetConfigActivity, appWidgetId)
            WidgetUpdateScheduler.schedulePeriodicRefresh(this@WidgetConfigActivity)

            val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            setResult(RESULT_OK, resultValue)
            finish()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigScreen(
    appWidgetId: Int,
    projectDao: ProjectDao,
    customListStore: CustomListStore,
    onSelect: (WidgetConfig) -> Unit,
) {
    val context = LocalContext.current
    val todayName = stringResource(R.string.widget_view_today)
    val inboxName = stringResource(R.string.widget_view_inbox)
    val upcomingName = stringResource(R.string.widget_view_upcoming)
    val anytimeName = stringResource(R.string.widget_view_anytime)
    val identity = LocalVicuColors.current.identity
    var projects by remember { mutableStateOf<List<ProjectEntity>>(emptyList()) }
    var customLists by remember { mutableStateOf<List<CustomList>>(emptyList()) }
    var selectedConfig by remember { mutableStateOf(WidgetConfig()) }
    var configLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(appWidgetId) {
        selectedConfig = WidgetConfigStore.getConfig(context, appWidgetId) ?: WidgetConfig()
        configLoaded = true
        projects = projectDao.getAllSync()
        customLists = customListStore.getAll().first()
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.widget_config_title)) })
        },
        bottomBar = {
            Button(
                onClick = { onSelect(selectedConfig) },
                enabled = configLoaded,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            ) {
                Text(stringResource(R.string.widget_config_save))
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SectionLabel(stringResource(R.string.widget_config_appearance))
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable {
                        selectedConfig = selectedConfig.copy(
                            transparentBackground = !selectedConfig.transparentBackground,
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.widget_config_transparent), modifier = Modifier.weight(1f))
                Switch(
                    checked = selectedConfig.transparentBackground,
                    onCheckedChange = {
                        selectedConfig = selectedConfig.copy(transparentBackground = it)
                    },
                )
            }
            if (selectedConfig.viewType.supportsProjectGrouping) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clickable { selectedConfig = selectedConfig.copy(groupByProject = !selectedConfig.groupByProject) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.widget_config_group_by_project), modifier = Modifier.weight(1f))
                    Switch(
                        checked = selectedConfig.groupByProject,
                        onCheckedChange = { selectedConfig = selectedConfig.copy(groupByProject = it) },
                    )
                }
                if (selectedConfig.groupByProject) {
                    GroupOrderSettings(
                        projects = projects,
                        config = selectedConfig,
                        onChange = { selectedConfig = it },
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionLabel(stringResource(R.string.widget_config_smart_lists))
            val allTasksName = stringResource(R.string.widget_config_all_tasks)
            ConfigOption(
                icon = Icons.AutoMirrored.Outlined.List,
                label = allTasksName,
                selected = selectedConfig.viewType == WidgetViewType.ALL_TASKS,
                onClick = {
                    selectedConfig = selectedConfig.copy(viewType = WidgetViewType.ALL_TASKS, viewId = "", viewName = allTasksName)
                },
            )
            ConfigOption(
                icon = SmartListIdentity.TODAY.icon,
                iconTint = SmartListIdentity.TODAY.color(identity),
                label = todayName,
                selected = selectedConfig.viewType == WidgetViewType.TODAY,
                onClick = {
                    selectedConfig = selectedConfig.copy(viewType = WidgetViewType.TODAY, viewId = "", viewName = todayName)
                },
            )
            ConfigOption(
                icon = SmartListIdentity.INBOX.icon,
                iconTint = SmartListIdentity.INBOX.color(identity),
                label = inboxName,
                selected = selectedConfig.viewType == WidgetViewType.INBOX,
                onClick = {
                    selectedConfig = selectedConfig.copy(viewType = WidgetViewType.INBOX, viewId = "", viewName = inboxName)
                },
            )
            ConfigOption(
                icon = SmartListIdentity.UPCOMING.icon,
                iconTint = SmartListIdentity.UPCOMING.color(identity),
                label = upcomingName,
                selected = selectedConfig.viewType == WidgetViewType.UPCOMING,
                onClick = {
                    selectedConfig = selectedConfig.copy(viewType = WidgetViewType.UPCOMING, viewId = "", viewName = upcomingName)
                },
            )
            ConfigOption(
                icon = SmartListIdentity.ANYTIME.icon,
                iconTint = SmartListIdentity.ANYTIME.color(identity),
                label = anytimeName,
                selected = selectedConfig.viewType == WidgetViewType.ANYTIME,
                onClick = {
                    selectedConfig = selectedConfig.copy(viewType = WidgetViewType.ANYTIME, viewId = "", viewName = anytimeName)
                },
            )

            val topLevelProjects = projects.filter { it.parentProjectId == 0L }
            if (topLevelProjects.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SectionLabel(stringResource(R.string.widget_config_projects))
                topLevelProjects.forEach { project ->
                    ConfigOption(
                        icon = Icons.Outlined.Folder,
                        iconTint = parseHexColor(project.hexColor) ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        label = project.title,
                        selected = selectedConfig.viewType == WidgetViewType.PROJECT &&
                            selectedConfig.viewId == project.id.toString(),
                        onClick = {
                            selectedConfig = selectedConfig.copy(
                                viewType = WidgetViewType.PROJECT,
                                viewId = project.id.toString(),
                                viewName = project.title,
                            )
                        },
                    )
                }
            }

            if (customLists.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SectionLabel(stringResource(R.string.widget_config_custom_lists))
                customLists.forEach { list ->
                    ConfigOption(
                        icon = IconRegistry.customListIcon(list.icon) ?: Icons.AutoMirrored.Outlined.List,
                        iconTint = parseHexColor(list.color) ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        label = list.name,
                        selected = selectedConfig.viewType == WidgetViewType.CUSTOM_LIST &&
                            selectedConfig.viewId == list.id,
                        onClick = {
                            selectedConfig = selectedConfig.copy(
                                viewType = WidgetViewType.CUSTOM_LIST,
                                viewId = list.id,
                                viewName = list.name,
                            )
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun GroupOrderSettings(
    projects: List<ProjectEntity>,
    config: WidgetConfig,
    onChange: (WidgetConfig) -> Unit,
) {
    var editProjects by remember { mutableStateOf(false) }
    var taskMenuOpen by remember { mutableStateOf(false) }
    val projectsById = remember(projects) { projects.associateBy { it.id } }
    val projectNames = remember(projects) { projects.associate { it.id to it.title } }
    val orderedIds = remember(config.projectOrder, projectNames) { config.orderedProjectIds(projectNames) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.widget_config_task_sort), modifier = Modifier.weight(1f))
        Box {
            TextButton(onClick = { taskMenuOpen = true }) {
                Text(config.taskOrder?.let { taskOrderLabel(it) } ?: stringResource(R.string.widget_config_view_order))
            }
            DropdownMenu(expanded = taskMenuOpen, onDismissRequest = { taskMenuOpen = false }) {
                (listOf(null) + TaskOrder.entries).forEach { order ->
                    DropdownMenuItem(
                        text = { Text(order?.let { taskOrderLabel(it) } ?: stringResource(R.string.widget_config_view_order)) },
                        onClick = {
                            onChange(config.copy(taskOrderKey = order?.key))
                            taskMenuOpen = false
                        },
                    )
                }
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.widget_config_project_order), modifier = Modifier.weight(1f))
        TextButton(
            onClick = { editProjects = !editProjects },
            enabled = orderedIds.isNotEmpty(),
        ) { Text(stringResource(if (editProjects) R.string.widget_config_hide_order else R.string.widget_config_reorder)) }
    }
    if (editProjects) {
        fun move(from: Int, to: Int) {
            val changed = orderedIds.toMutableList()
            changed.add(to, changed.removeAt(from))
            onChange(config.copy(projectOrder = changed))
        }
        orderedIds.forEachIndexed { index, projectId ->
            val name = projectNames.getValue(projectId)
            val parentPath = parentPathOf(projectId, projectsById)
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(name)
                    if (parentPath != null) {
                        Text(
                            text = parentPath,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = { move(index, index - 1) }, enabled = index > 0) {
                    Icon(Icons.Outlined.ArrowUpward, contentDescription = stringResource(R.string.widget_config_move_project_up, name))
                }
                IconButton(onClick = { move(index, index + 1) }, enabled = index < orderedIds.lastIndex) {
                    Icon(Icons.Outlined.ArrowDownward, contentDescription = stringResource(R.string.widget_config_move_project_down, name))
                }
            }
        }
        if (config.projectOrder.isNotEmpty()) {
            TextButton(
                onClick = { onChange(config.copy(projectOrder = emptyList())) },
                modifier = Modifier.padding(horizontal = 16.dp),
            ) { Text(stringResource(R.string.widget_config_reset_order)) }
        }
    }
}

private fun parentPathOf(projectId: Long, projectsById: Map<Long, ProjectEntity>): String? {
    val visited = mutableSetOf(projectId)
    val ancestors = mutableListOf<String>()
    var parentId = projectsById[projectId]?.parentProjectId ?: 0L
    while (parentId != 0L && visited.add(parentId)) {
        val parent = projectsById[parentId] ?: break
        ancestors += parent.title
        parentId = parent.parentProjectId
    }
    return ancestors.takeIf { it.isNotEmpty() }?.asReversed()?.joinToString(" / ")
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun ConfigOption(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        RadioButton(selected = selected, onClick = onClick)
    }
}
