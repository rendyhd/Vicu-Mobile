package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.data.local.BehaviorPrefs
import com.rendyhd.vicu.data.local.BehaviorPrefsStore
import com.rendyhd.vicu.ui.components.pro.LocalPro
import com.rendyhd.vicu.ui.screens.shared.ProjectActions
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.work_pro_area_work
import com.rendyhd.vicu.resources.work_pro_area_work_note
import com.rendyhd.vicu.util.ProjectCategoryState
import com.rendyhd.vicu.util.WorkScopeRules
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.util.pro.ProLayer
import com.rendyhd.vicu.util.pro.ProSettings
import com.rendyhd.vicu.util.pro.StartDates
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.rendyhd.vicu.resources.settings_pro_assistant
import com.rendyhd.vicu.resources.settings_pro_assistant_note
import com.rendyhd.vicu.resources.settings_pro_availability
import com.rendyhd.vicu.resources.settings_pro_availability_note
import com.rendyhd.vicu.resources.settings_pro_desktop_note
import com.rendyhd.vicu.resources.settings_pro_got_it
import com.rendyhd.vicu.resources.settings_pro_intro
import com.rendyhd.vicu.resources.settings_pro_no_categories
import com.rendyhd.vicu.resources.settings_pro_promises
import com.rendyhd.vicu.resources.settings_pro_promises_note
import com.rendyhd.vicu.resources.settings_pro_show_them
import com.rendyhd.vicu.resources.settings_pro_start_dates
import com.rendyhd.vicu.resources.settings_pro_start_dates_none
import com.rendyhd.vicu.resources.settings_pro_start_dates_some
import com.rendyhd.vicu.resources.settings_pro_switch
import com.rendyhd.vicu.resources.settings_pro_switch_description
import com.rendyhd.vicu.resources.settings_pro_title
import com.rendyhd.vicu.resources.settings_pro_work_area
import com.rendyhd.vicu.resources.settings_pro_work_area_note
import org.jetbrains.compose.resources.pluralStringResource

/**
 * Settings, General, Pro (contract 21.1), the desktop's Settings, Pro: the switch for this device,
 * the layers a phone uses, the assistant switch, the first-run note about start dates set elsewhere
 * and the work area. Turning Pro off writes nothing but this device's switch (O2).
 */
internal fun LazyListScope.proSection() {
    item(key = "pro_header") {
        Text(
            text = stringResource(Res.string.settings_pro_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
        )
    }
    item(key = "pro_settings") { ProSettingsSection() }
    // No divider: Plan follows as part of the same group (GeneralTab).
}

/** A row that is a checkbox: its name and a note under it. */
@Composable
private fun CheckRow(label: String, note: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(modifier = Modifier.padding(start = 12.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun ProSettingsSection() {
    val store = koinInject<BehaviorPrefsStore>()
    val scope = rememberCoroutineScope()
    val behavior by store.getPrefs().collectAsStateWithLifecycle(BehaviorPrefs())
    Column {
        Note(
            stringResource(Res.string.settings_pro_intro),
        )
        SwitchRow(
            label = stringResource(Res.string.settings_pro_switch),
            description = stringResource(Res.string.settings_pro_switch_description),
            checked = behavior.proEnabled,
            onCheckedChange = { on -> scope.launch { store.setProEnabled(on) } },
        )
        if (!behavior.proEnabled) return@Column
        CheckRow(
            label = stringResource(Res.string.settings_pro_availability),
            note = stringResource(Res.string.settings_pro_availability_note),
            checked = behavior.proLayers.availability,
        ) { on -> scope.launch { store.setProLayer(ProLayer.AVAILABILITY, on) } }
        CheckRow(
            label = stringResource(Res.string.settings_pro_promises),
            note = stringResource(Res.string.settings_pro_promises_note),
            checked = behavior.proLayers.promises,
        ) { on -> scope.launch { store.setProLayer(ProLayer.PROMISES, on) } }
        Note(stringResource(Res.string.settings_pro_desktop_note))
        CheckRow(
            label = stringResource(Res.string.settings_pro_assistant),
            note = stringResource(Res.string.settings_pro_assistant_note),
            checked = behavior.proAssistant,
        ) { on -> scope.launch { store.setProAssistant(on) } }
        if (!behavior.proOnboardingSeen) StartDateNotice(onSeen = { scope.launch { store.setProOnboardingSeen(true) } })
        if (behavior.isProEnabled(ProLayer.PROMISES)) WorkArea(workModeEnabled = behavior.workModeEnabled)
    }
}

/** The first-run note (contract 21.3): tasks that already have a start date from Vikunja's web app. */
@Composable
private fun StartDateNotice(onSeen: () -> Unit) {
    val world = LocalPro.current.world
    if (!world.on) return
    val starting = remember(world) { world.open.filter { StartDates.startDateOf(it, world.zone) != null } }
    var showing by rememberSaveable { mutableStateOf(false) }
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(stringResource(Res.string.settings_pro_start_dates), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp))
        Note(
            if (starting.isEmpty()) {
                stringResource(Res.string.settings_pro_start_dates_none)
            } else {
                pluralStringResource(Res.plurals.settings_pro_start_dates_some, starting.size, starting.size)
            },
        )
        if (showing) {
            starting.take(50).forEach { task ->
                Text(
                    task.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
                )
            }
        }
        Row(modifier = Modifier.padding(horizontal = 8.dp)) {
            if (starting.isNotEmpty() && !showing) TextButton(onClick = { showing = true }) { Text(stringResource(Res.string.settings_pro_show_them)) }
            TextButton(onClick = onSeen) { Text(stringResource(Res.string.settings_pro_got_it)) }
        }
    }
}

/** The work area (contract 21.1): the categories promises apply in; none ticked is every project. Synced. */
@Composable
private fun WorkArea(workModeEnabled: Boolean) {
    val pro = LocalPro.current
    // The area may be the work projects (contract 22.8): offered while Work and Personal is on, and kept visible once chosen.
    val areaIsWork = WorkScopeRules.isWorkProArea(pro.world.prefs[ProSettings.AREA_KEY])
    val categories by koinInject<ProjectActions>().categories.collectAsStateWithLifecycle(ProjectCategoryState.EMPTY)
    val chosen = remember(pro.world) { ProSettings.readArea(pro.world.prefs[ProSettings.AREA_KEY]).toSet() }
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(stringResource(Res.string.settings_pro_work_area), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp))
        Note(
            stringResource(Res.string.settings_pro_work_area_note),
        )
        if (workModeEnabled || areaIsWork) {
            CheckRow(
                label = stringResource(Res.string.work_pro_area_work),
                note = stringResource(Res.string.work_pro_area_work_note),
                checked = areaIsWork,
            ) { on -> if (on) pro.actions?.setAreaWork() else pro.actions?.setArea(emptyList()) }
        }
        if (categories.categories.isEmpty()) {
            Note(stringResource(Res.string.settings_pro_no_categories))
        } else {
            categories.categories.forEach { category ->
                CheckRow(label = category.name, note = null, checked = category.id in chosen) { on ->
                    val next = if (on) chosen + category.id else chosen - category.id
                    pro.actions?.setArea(categories.categories.map { it.id }.filter { it in next })
                }
            }
        }
    }
}
