package com.rendyhd.vicu.widget

import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.LocalContext
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.ColorFilter
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.background
import androidx.glance.unit.ColorProvider
import com.rendyhd.vicu.R
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.rendyhd.vicu.MainActivity
import com.rendyhd.vicu.putViewTarget
import com.rendyhd.vicu.voice.VoiceAddActivity
import com.rendyhd.vicu.ui.theme.VicuDarkColorScheme
import com.rendyhd.vicu.ui.theme.VicuDarkColors
import com.rendyhd.vicu.ui.theme.VicuLightColorScheme
import com.rendyhd.vicu.ui.theme.VicuLightColors
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.DateUtils
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

class TaskListWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT = DpSize(120.dp, 48.dp)
        private val MEDIUM = DpSize(200.dp, 100.dp)
        private val LARGE = DpSize(250.dp, 200.dp)
    }

    override val stateDefinition = TaskWidgetStateDefinition

    override val sizeMode = SizeMode.Responsive(setOf(COMPACT, MEDIUM, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val schemes = loadWidgetSchemes(context)
        provideContent {
            val prefs = currentState<androidx.datastore.preferences.core.Preferences>()
            val state = TaskWidgetStateDefinition.parseState(prefs)
            val appearance = state.look
            val look = remember(appearance) { widgetLook(context, schemes, appearance) }

            GlanceTheme(colors = look.colors) {
                CompositionLocalProvider(LocalWidgetLook provides look) {
                    val size = androidx.glance.LocalSize.current
                    when {
                        size.width < 200.dp || size.height < 100.dp -> CompactWidget(state)
                        else -> ScrollableWidget(state)
                    }
                }
            }
        }
    }
}

// Status and priority colours come from the Vicu roles (not the Material You theming of the widget),
// in the tone of the widget's background: a black widget takes the dark theme's in the light theme too.
private fun WidgetLook.overdueColor(): ColorProvider =
    role(light = VicuLightColorScheme.error, dark = VicuDarkColorScheme.error)

private fun priorityMarkDescription(context: Context, priority: Int): String? = when (priority) {
    1 -> context.getString(R.string.widget_priority_low)
    2 -> context.getString(R.string.widget_priority_medium)
    3 -> context.getString(R.string.widget_priority_high)
    4 -> context.getString(R.string.widget_priority_urgent)
    5 -> context.getString(R.string.widget_priority_do_now)
    else -> null
}

/**
 * The priority dot (docs/design-system-v1.md, section 3): the same as in the app, 8 dp with a 1 dp
 * edge inside it. A Glance image takes one tint, so the edge is a dot under the fill.
 */
@Composable
private fun PriorityDot(priority: Int) {
    val light = VicuLightColors.priorityDot(priority) ?: return
    val dark = VicuDarkColors.priorityDot(priority) ?: return
    val look = LocalWidgetLook.current
    Box(modifier = GlanceModifier.size(10.dp), contentAlignment = Alignment.Center) {
        Image(
            provider = ImageProvider(R.drawable.ic_priority_dot),
            contentDescription = priorityMarkDescription(LocalContext.current, priority),
            modifier = GlanceModifier.size(8.dp),
            colorFilter = ColorFilter.tint(look.role(light = light.rim, dark = dark.rim)),
        )
        Image(
            provider = ImageProvider(R.drawable.ic_priority_dot),
            contentDescription = null,
            modifier = GlanceModifier.size(6.dp),
            colorFilter = ColorFilter.tint(look.role(light = light.fill, dark = dark.fill)),
        )
    }
}

/** The widget's background: its colour at its opacity ([WidgetAppearance]). */
@Composable
private fun GlanceModifier.widgetBackground(): GlanceModifier =
    background(LocalWidgetLook.current.background)

/**
 * Builds an [Intent] to launch [MainActivity] for widget taps that open a screen.
 *
 * Must be dispatched via [androidx.glance.appwidget.action.actionStartActivity] rather than an
 * [androidx.glance.appwidget.action.ActionCallback]. Callbacks execute inside a broadcast receiver,
 * where `startActivity` is treated as a background launch on Android 10+. As a result, it is
 * either blocked or hidden behind the launcher, making the tap appear unresponsive. Still keep callbacks
 * only for background work, such as toggling a task.
 */
internal fun mainActivityIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

/**
 * Resolves which project the + button should add tasks to, based on the widget state.
 * - PROJECT widget → that project's ID
 * - CUSTOM_LIST widget → the list's addToProjectId (0 = inbox)
 * - Everything else → 0 (inbox)
 */
private fun resolveAddProjectId(state: TaskWidgetState): Long {
    if (!state.smartAdd) return 0L
    return when (state.viewType) {
        WidgetViewType.PROJECT -> state.viewId.toLongOrNull() ?: 0L
        WidgetViewType.CUSTOM_LIST -> state.addToProjectId
        else -> 0L
    }
}

/**
 * Builds the click action for the widget title.
 * When contextNav is enabled, navigates to the matching screen.
 * Otherwise, just opens the app.
 */
@Composable
private fun titleClickAction(state: TaskWidgetState): Action {
    val target = if (state.contextNav) state.viewType.toViewTarget(state.viewId) else null
    return if (target != null) {
        actionStartActivity(
            mainActivityIntent(LocalContext.current).apply { putViewTarget(target) }
        )
    } else {
        actionStartActivity<MainActivity>()
    }
}

@Composable
private fun CompactWidget(state: TaskWidgetState) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(16.dp)
            .widgetBackground()
            .clickable(titleClickAction(state))
            .padding(16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.viewName,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = LocalWidgetLook.current.sp(14),
                ),
                modifier = GlanceModifier.defaultWeight(),
            )
            AddButton(state)
        }
    }
}

@Composable
private fun ScrollableWidget(state: TaskWidgetState) {
    val look = LocalWidgetLook.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(16.dp)
            .widgetBackground()
            .padding(16.dp),
    ) {
        WidgetHeader(state)
        Spacer(modifier = GlanceModifier.height(8.dp))
        val error = state.error
        if (error != null) {
            Box(
                modifier = GlanceModifier.fillMaxSize()
                    .clickable(actionStartActivity<MainActivity>()),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = error,
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = look.sp(14)),
                )
            }
        } else if (state.tasks.isEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = LocalContext.current.getString(if (state.lastUpdated.isEmpty()) R.string.widget_loading else R.string.widget_no_tasks),
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = look.sp(14)),
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                if (state.groupByProject) {
                    state.projectGroups().forEach { tasks ->
                        items(tasks, itemId = { it.id }) { task ->
                            if (task.id == tasks.first().id) {
                                Column {
                                    WidgetProjectHeader(task)
                                    WidgetTaskRow(task)
                                }
                            } else {
                                WidgetTaskRow(task)
                            }
                        }
                    }
                } else {
                    items(state.tasks, itemId = { it.id }) { task ->
                        WidgetTaskRow(task)
                    }
                }
                if ((state.groupByProject || state.viewType == WidgetViewType.ALL_TASKS) && state.totalCount > state.tasks.size) {
                    item {
                        Text(
                            text = LocalContext.current.getString(R.string.widget_showing_tasks, state.tasks.size, state.totalCount),
                            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 8.dp).clickable(titleClickAction(state)),
                            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = look.sp(12)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetProjectHeader(task: WidgetTaskItem) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = task.projectName,
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = LocalWidgetLook.current.sp(14),
            ),
            maxLines = 1,
        )
        Box(
            modifier = GlanceModifier.size(48.dp).clickable(addTaskAction(task.projectId)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_add),
                contentDescription = LocalContext.current.getString(R.string.widget_add_task_to_project, task.projectName),
                modifier = GlanceModifier.size(32.dp),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurface),
            )
        }
    }
}

@Composable
private fun WidgetHeader(state: TaskWidgetState) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = state.viewName,
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontWeight = FontWeight.Medium,
                fontSize = LocalWidgetLook.current.sp(18),
            ),
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(titleClickAction(state)),
        )
        if (state.voiceButton) {
            VoiceButton()
            Spacer(GlanceModifier.width(8.dp))
        }
        AddButton(state)
    }
}

/** Adds a task by voice without opening the app ([VoiceAddActivity]). */
@Composable
private fun VoiceButton() {
    Box(
        modifier = GlanceModifier
            .height(36.dp)
            .width(46.dp)
            .cornerRadius(18.dp)
            .background(GlanceTheme.colors.secondaryContainer)
            .clickable(actionStartActivity<VoiceAddActivity>()),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_mic),
            contentDescription = LocalContext.current.getString(R.string.widget_add_by_voice),
            modifier = GlanceModifier.size(36.dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onSecondaryContainer),
        )
    }
}

@Composable
private fun addTaskAction(projectId: Long): Action = actionStartActivity(
        mainActivityIntent(LocalContext.current).apply {
            putExtra(MainActivity.EXTRA_SHOW_TASK_ENTRY, true)
            if (projectId != 0L) {
                putExtra(MainActivity.EXTRA_DEFAULT_PROJECT_ID, projectId)
            }
        }
    )

@Composable
private fun AddButton(state: TaskWidgetState) {
    val action = addTaskAction(resolveAddProjectId(state))
    Box(
        modifier = GlanceModifier
            .height(36.dp)
            .width(46.dp)
            .cornerRadius(18.dp)
            .background(GlanceTheme.colors.primary)
            .clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_add),
            contentDescription = LocalContext.current.getString(R.string.widget_add_task),
            modifier = GlanceModifier.size(36.dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
        )
    }
}

@Composable
private fun WidgetTaskRow(task: WidgetTaskItem) {
    val look = LocalWidgetLook.current
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(
                actionStartActivity(
                    mainActivityIntent(LocalContext.current).apply { putExtra("task_id", task.id) }
                )
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .size(36.dp)
                .cornerRadius(18.dp)
                .clickable(
                    actionRunCallback<ToggleTaskCallback>(
                        actionParametersOf(ToggleTaskCallback.TaskIdKey to task.id)
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(
                    if (task.done) R.drawable.ic_widget_circle_checked
                    else R.drawable.ic_widget_circle_unchecked
                ),
                contentDescription = LocalContext.current.getString(if (task.done) R.string.widget_completed else R.string.widget_mark_complete),
                modifier = GlanceModifier.size(22.dp),
                colorFilter = if (task.done) null else ColorFilter.tint(GlanceTheme.colors.outline),
            )
        }
        Spacer(modifier = GlanceModifier.width(12.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = task.title,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = look.sp(14),
                ),
                maxLines = 1,
            )
            // The time shows only when the due date has an explicit one, in the device's 12/24 hour style.
            val zone = TimeZone.currentSystemDefault()
            val dateLabel = DateDisplay.formatDue(
                DateContext.ROW,
                task.dueDate,
                Clock.System.todayIn(zone),
                zone,
                DateDisplayFormat.system(DateFormat.is24HourFormat(LocalContext.current)),
            )
            if (dateLabel.isNotEmpty()) {
                Text(
                    text = dateLabel,
                    style = TextStyle(
                        color = if (DateUtils.isOverdue(task.dueDate)) look.overdueColor() else GlanceTheme.colors.onSurfaceVariant,
                        fontSize = look.sp(11),
                    ),
                )
            }
        }
        PriorityDot(task.priority)
    }
}
