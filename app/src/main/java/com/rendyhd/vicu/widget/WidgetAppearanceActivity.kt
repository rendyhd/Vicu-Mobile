package com.rendyhd.vicu.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.GlanceStateDefinition
import androidx.lifecycle.lifecycleScope
import com.rendyhd.vicu.R
import com.rendyhd.vicu.ui.theme.VicuTheme
import kotlinx.coroutines.launch

/**
 * The settings of the Routines and the Quick add widget: only how the widget looks. Optional
 * (`configuration_optional`), so adding the widget does not open it; the launcher's edit button
 * on the widget does. The Tasks widget has these settings in [WidgetConfigActivity], with the
 * list it shows.
 */
class WidgetAppearanceActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val target = AppearanceTarget.of(this, appWidgetId)
        if (target == null) {
            finish()
            return
        }

        setContent {
            VicuTheme {
                AppearanceScreen(
                    showTextSize = target.hasText,
                    load = { target.read(this@WidgetAppearanceActivity, appWidgetId) },
                    onSave = { appearance -> saveAndFinish(target, appWidgetId, appearance) },
                )
            }
        }
    }

    private fun saveAndFinish(target: AppearanceTarget, appWidgetId: Int, appearance: WidgetAppearance) {
        lifecycleScope.launch {
            target.write(this@WidgetAppearanceActivity, appWidgetId, appearance)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }
}

/** The widget an appearance is set for, and where that widget keeps it. */
private class AppearanceTarget(
    private val widget: GlanceAppWidget,
    private val definition: GlanceStateDefinition<Preferences>,
    /** Quick add is two buttons: there is no text to size. */
    val hasText: Boolean,
) {
    suspend fun read(context: Context, appWidgetId: Int): WidgetAppearance {
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
        return WidgetAppearanceState.read(getAppWidgetState(context, definition, glanceId))
    }

    suspend fun write(context: Context, appWidgetId: Int, appearance: WidgetAppearance) {
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
        updateAppWidgetState(context, definition, glanceId) { prefs ->
            WidgetAppearanceState.write(prefs, appearance)
        }
        widget.update(context, glanceId)
    }

    companion object {
        fun of(context: Context, appWidgetId: Int): AppearanceTarget? {
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return null
            val provider = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider
            return when (provider?.className) {
                RoutineWidgetReceiver::class.java.name ->
                    AppearanceTarget(RoutineWidget(), RoutineWidgetStateDefinition, hasText = true)
                QuickAddWidgetReceiver::class.java.name ->
                    AppearanceTarget(QuickAddWidget(), QuickAddWidgetStateDefinition, hasText = false)
                else -> null
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceScreen(
    showTextSize: Boolean,
    load: suspend () -> WidgetAppearance,
    onSave: (WidgetAppearance) -> Unit,
) {
    var appearance by remember { mutableStateOf(WidgetAppearance()) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        appearance = runCatching { load() }.getOrDefault(WidgetAppearance())
        loaded = true
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.widget_config_title)) }) },
        bottomBar = {
            Button(
                onClick = { onSave(appearance) },
                enabled = loaded,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            ) {
                Text(stringResource(R.string.widget_config_save))
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = stringResource(R.string.widget_config_appearance),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            WidgetAppearanceSettings(
                appearance = appearance,
                onChange = { appearance = it },
                showTextSize = showTextSize,
            )
        }
    }
}
