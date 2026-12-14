package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.ui.screens.plan.PlannerOptions
import com.rendyhd.vicu.util.parser.SyntaxMode
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.rendyhd.vicu.util.TodayRoutines
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.settings_bottom_bar_colors
import com.rendyhd.vicu.resources.settings_bottom_bar_colors_description
import com.rendyhd.vicu.resources.settings_bottom_bar_description
import com.rendyhd.vicu.resources.settings_bottom_bar_description_two_rows
import com.rendyhd.vicu.resources.settings_bottom_bar_reset
import com.rendyhd.vicu.resources.settings_bottom_bar_title
import com.rendyhd.vicu.domain.model.BottomBarSlot
import com.rendyhd.vicu.resources.settings_bottom_bar_second_row
import com.rendyhd.vicu.resources.settings_bottom_bar_second_row_description
import com.rendyhd.vicu.resources.settings_bottom_bar_first_row_tab
import com.rendyhd.vicu.resources.settings_bottom_bar_second_row_tab
import com.rendyhd.vicu.resources.settings_dialog_days
import com.rendyhd.vicu.resources.settings_logbook_hide_old
import com.rendyhd.vicu.resources.settings_logbook_hide_old_description
import com.rendyhd.vicu.resources.settings_logbook_keep_for
import com.rendyhd.vicu.resources.settings_logbook_title
import com.rendyhd.vicu.resources.settings_parsing_bang
import com.rendyhd.vicu.resources.settings_parsing_bang_description
import com.rendyhd.vicu.resources.settings_parsing_enabled
import com.rendyhd.vicu.resources.settings_parsing_enabled_description
import com.rendyhd.vicu.resources.settings_parsing_syntax_mode
import com.rendyhd.vicu.resources.settings_parsing_title
import com.rendyhd.vicu.resources.settings_plan_show
import com.rendyhd.vicu.resources.settings_plan_show_description
import com.rendyhd.vicu.resources.settings_plan_title
import com.rendyhd.vicu.resources.settings_prefs_confirm_delete
import com.rendyhd.vicu.resources.settings_prefs_confirm_delete_description
import com.rendyhd.vicu.resources.settings_prefs_left_handed
import com.rendyhd.vicu.resources.settings_prefs_left_handed_description
import com.rendyhd.vicu.resources.settings_prefs_sound
import com.rendyhd.vicu.resources.settings_prefs_sound_custom
import com.rendyhd.vicu.resources.settings_prefs_sound_default
import com.rendyhd.vicu.resources.settings_prefs_sound_description
import com.rendyhd.vicu.resources.settings_prefs_sound_pick
import com.rendyhd.vicu.resources.settings_prefs_sound_play
import com.rendyhd.vicu.resources.settings_prefs_sound_reset
import com.rendyhd.vicu.resources.settings_prefs_sound_tap_change
import com.rendyhd.vicu.resources.settings_prefs_subtasks
import com.rendyhd.vicu.resources.settings_prefs_subtasks_description
import com.rendyhd.vicu.resources.settings_prefs_subtasks_expandable
import com.rendyhd.vicu.resources.settings_prefs_subtasks_inside
import com.rendyhd.vicu.resources.settings_prefs_title
import com.rendyhd.vicu.resources.settings_routines_all
import com.rendyhd.vicu.resources.settings_routines_enable
import com.rendyhd.vicu.resources.settings_routines_enable_description
import com.rendyhd.vicu.resources.settings_routines_hidden
import com.rendyhd.vicu.resources.settings_routines_hidden_description
import com.rendyhd.vicu.resources.settings_routines_in_today
import com.rendyhd.vicu.resources.settings_routines_in_today_description
import com.rendyhd.vicu.resources.settings_routines_show
import com.rendyhd.vicu.resources.settings_routines_show_named
import com.rendyhd.vicu.resources.settings_routines_title
import com.rendyhd.vicu.resources.settings_routines_today_limit
import com.rendyhd.vicu.resources.settings_widget_context_nav
import com.rendyhd.vicu.resources.settings_widget_context_nav_description
import com.rendyhd.vicu.resources.settings_widget_smart_add
import com.rendyhd.vicu.resources.settings_widget_smart_add_description
import com.rendyhd.vicu.resources.settings_widget_title
import com.rendyhd.vicu.resources.settings_widget_voice
import com.rendyhd.vicu.resources.settings_widget_voice_description
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource

/**
 * Settings, General, Bottom Bar: the three slots after the Inbox and, once "Second row" is on,
 * a second set of three reached by a swipe on the bar. [editRow] is the row whose slots are listed
 * (0 or 1), chosen with the First row / Second row buttons.
 */
internal fun LazyListScope.bottomBarSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
    editRow: Int,
    onEditRow: (Int) -> Unit,
) {
    item(key = "bottombar_header") {
        Text(
            text = stringResource(Res.string.settings_bottom_bar_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
        )
    }

    item(key = "bottombar_desc") {
        Text(
            text = stringResource(
                if (state.bottomBarSecondRowEnabled) {
                    Res.string.settings_bottom_bar_description_two_rows
                } else {
                    Res.string.settings_bottom_bar_description
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }

    item(key = "bottombar_second_row") {
        SwitchRow(
            label = stringResource(Res.string.settings_bottom_bar_second_row),
            description = stringResource(Res.string.settings_bottom_bar_second_row_description),
            checked = state.bottomBarSecondRowEnabled,
            onCheckedChange = { on ->
                viewModel.setBottomBarSecondRow(on)
                onEditRow(if (on) 1 else 0)
            },
        )
    }

    val secondRowOn = state.bottomBarShownSecondRow.isNotEmpty()
    val row = if (secondRowOn) editRow.coerceIn(0, 1) else 0
    if (secondRowOn) {
        item(key = "bottombar_row_picker") {
            @OptIn(ExperimentalMaterial3Api::class)
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                val options = listOf(
                    stringResource(Res.string.settings_bottom_bar_first_row_tab),
                    stringResource(Res.string.settings_bottom_bar_second_row_tab),
                )
                options.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = row == index,
                        onClick = { onEditRow(index) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    ) {
                        Text(label)
                    }
                }
            }
        }
    }

    val rowSlots = if (row == 0) state.bottomBarSlots else state.bottomBarShownSecondRow
    rowSlots.forEachIndexed { position, slot ->
        // The slot's place in the bar's six: 0 to 2 the first row, 3 to 5 the second.
        val index = row * BottomBarSlot.ROW_SIZE + position
        item(key = "bottombar_slot_$index") {
            BottomBarSlotRow(
                slot = slot,
                slotIndex = position,
                projects = state.projects,
                customLists = state.customLists,
                smartListColors = state.bottomBarSmartListColors,
                onClick = { openDialog(SettingsDialog.BottomBarSlot(index)) },
            )
        }
    }

    item(key = "bottombar_smart_list_colors") {
        SwitchRow(
            label = stringResource(Res.string.settings_bottom_bar_colors),
            description = stringResource(Res.string.settings_bottom_bar_colors_description),
            checked = state.bottomBarSmartListColors,
            onCheckedChange = viewModel::setBottomBarSmartListColors,
        )
    }

    item(key = "bottombar_reset") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            TextButton(onClick = viewModel::resetBottomBar) {
                Text(stringResource(Res.string.settings_bottom_bar_reset))
            }
        }
    }

    item(key = "bottombar_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

/** The day planner, off by default and per device (contract 16.9), right after Pro, the same as the desktop's Settings, Pro, Plan. */
internal fun LazyListScope.plannerSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    item(key = "planner_header") {
        Text(
            text = stringResource(Res.string.settings_plan_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
        )
    }

    item(key = "planner_enabled") {
        SwitchRow(
            label = stringResource(Res.string.settings_plan_show),
            description = stringResource(Res.string.settings_plan_show_description),
            checked = state.behaviorPrefs.plannerEnabled,
            onCheckedChange = viewModel::setPlannerEnabled,
        )
    }

    if (state.behaviorPrefs.plannerEnabled) {
        item(key = "planner_options") {
            PlannerOptions(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
    }

    item(key = "planner_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

internal fun LazyListScope.widgetSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    item(key = "widget_header") {
        Text(
            text = stringResource(Res.string.settings_widget_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
        )
    }

    item(key = "widget_smart_add") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(Res.string.settings_widget_smart_add), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(Res.string.settings_widget_smart_add_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = state.widgetSmartAdd,
                onCheckedChange = viewModel::setWidgetSmartAdd,
            )
        }
    }

    item(key = "widget_context_nav") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(Res.string.settings_widget_context_nav), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(Res.string.settings_widget_context_nav_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = state.widgetContextNav,
                onCheckedChange = viewModel::setWidgetContextNav,
            )
        }
    }

    if (state.hasWidgetVoiceButton) {
        item(key = "widget_voice_button") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(Res.string.settings_widget_voice), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(Res.string.settings_widget_voice_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.widgetVoiceButton,
                    onCheckedChange = viewModel::setWidgetVoiceButton,
                )
            }
        }
    }

    item(key = "widget_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

internal fun LazyListScope.routinesSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    item(key = "routines_header") {
        Text(
            text = stringResource(Res.string.settings_routines_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
        )
    }
    item(key = "routines_enabled") {
        SwitchRow(
            label = stringResource(Res.string.settings_routines_enable),
            description = stringResource(Res.string.settings_routines_enable_description),
            checked = state.routineVisibility.enabled,
            onCheckedChange = viewModel::setRoutinesEnabled,
        )
    }
    if (state.routineVisibility.enabled) {
        item(key = "routines_in_today") {
            SwitchRow(
                label = stringResource(Res.string.settings_routines_in_today),
                description = stringResource(Res.string.settings_routines_in_today_description),
                checked = state.routineVisibility.showInToday,
                onCheckedChange = viewModel::setRoutinesShowInToday,
            )
        }
        if (state.routineVisibility.showInToday) {
            item(key = "routines_today_limit") { RoutinesTodayLimitRow(state.routineVisibility.todayLimit, viewModel::setRoutinesTodayLimit) }
        }
        item(key = "routines_hidden") { HiddenSharedRoutines() }
    }
    item(key = "routines_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

internal fun LazyListScope.logbookSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    openDialog: (SettingsDialog) -> Unit,
) {
    item(key = "logbook_header") {
        Text(
            text = stringResource(Res.string.settings_logbook_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
        )
    }
    item(key = "logbook_retention_enabled") {
        SwitchRow(
            label = stringResource(Res.string.settings_logbook_hide_old),
            description = stringResource(Res.string.settings_logbook_hide_old_description),
            checked = state.logbookPrefs.enabled,
            onCheckedChange = viewModel::setLogbookRetentionEnabled,
        )
    }
    if (state.logbookPrefs.enabled) {
        item(key = "logbook_retention_days") {
            SettingsValueRow(
                label = stringResource(Res.string.settings_logbook_keep_for),
                value = pluralStringResource(Res.plurals.settings_dialog_days, state.logbookPrefs.retentionDays, state.logbookPrefs.retentionDays),
                onClick = { openDialog(SettingsDialog.LogbookRetention) },
            )
        }
    }
    item(key = "logbook_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

internal fun LazyListScope.inputParsingSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    item(key = "nlp_header") {
        SectionHeader(icon = Icons.Outlined.TextFields, title = stringResource(Res.string.settings_parsing_title))
    }

    item(key = "nlp_enabled") {
        SwitchRow(
            label = stringResource(Res.string.settings_parsing_enabled),
            description = stringResource(Res.string.settings_parsing_enabled_description),
            checked = state.nlpConfig.enabled,
            onCheckedChange = viewModel::setNlpEnabled,
        )
    }

    if (state.nlpConfig.enabled) {
        item(key = "nlp_syntax_mode") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(Res.string.settings_parsing_syntax_mode),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(modifier = Modifier.height(8.dp))
                @OptIn(ExperimentalMaterial3Api::class)
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val options = listOf(
                        SyntaxMode.TODOIST to "Todoist",
                        SyntaxMode.VIKUNJA to "Vikunja",
                    )
                    options.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = state.nlpConfig.syntaxMode == mode,
                            onClick = { viewModel.setNlpSyntaxMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        ) {
                            Text(label)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                val hint = if (state.nlpConfig.syntaxMode == SyntaxMode.TODOIST) {
                    "#project  @label  p1-p4"
                } else {
                    "+project  *label  !1-!4"
                }
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    item(key = "nlp_bang_today") {
        SwitchRow(
            label = stringResource(Res.string.settings_parsing_bang),
            description = stringResource(Res.string.settings_parsing_bang_description),
            checked = state.nlpConfig.bangToday,
            onCheckedChange = viewModel::setBangToday,
        )
    }

    item(key = "nlp_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

internal fun LazyListScope.behaviorSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onPickCompletionSound: () -> Unit,
) {
    item(key = "behavior_header") {
        SectionHeader(icon = Icons.Outlined.Tune, title = stringResource(Res.string.settings_prefs_title))
    }

    item(key = "confirm_before_delete") {
        SwitchRow(
            label = stringResource(Res.string.settings_prefs_confirm_delete),
            description = stringResource(Res.string.settings_prefs_confirm_delete_description),
            checked = state.behaviorPrefs.confirmBeforeDelete,
            onCheckedChange = viewModel::setConfirmBeforeDelete,
        )
    }

    item(key = "week_start") {
        WeekStartSetting()
    }

    item(key = "language") {
        LanguageSetting()
    }

    item(key = "subtask_display_mode") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(text = stringResource(Res.string.settings_prefs_subtasks), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(Res.string.settings_prefs_subtasks_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            @OptIn(ExperimentalMaterial3Api::class)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(
                    com.rendyhd.vicu.data.local.SubtaskDisplayMode.INSIDE_TASK to stringResource(Res.string.settings_prefs_subtasks_inside),
                    com.rendyhd.vicu.data.local.SubtaskDisplayMode.EXPANDABLE to stringResource(Res.string.settings_prefs_subtasks_expandable),
                )
                options.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = state.behaviorPrefs.subtaskDisplayMode == mode,
                        onClick = { viewModel.setSubtaskDisplayMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    ) {
                        Text(label)
                    }
                }
            }
        }
    }

    item(key = "fab_align_start") {
        SwitchRow(
            label = stringResource(Res.string.settings_prefs_left_handed),
            description = stringResource(Res.string.settings_prefs_left_handed_description),
            checked = state.behaviorPrefs.fabAlignStart,
            onCheckedChange = viewModel::setFabAlignStart,
        )
    }

    item(key = "completion_sound_enabled") {
        SwitchRow(
            label = stringResource(Res.string.settings_prefs_sound),
            description = stringResource(Res.string.settings_prefs_sound_description),
            checked = state.behaviorPrefs.completionSoundEnabled,
            onCheckedChange = viewModel::setCompletionSoundEnabled,
        )
    }

    if (state.behaviorPrefs.completionSoundEnabled) {
        item(key = "completion_sound_custom") {
            val hasCustom = !state.behaviorPrefs.completionSoundUri.isNullOrBlank()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPickCompletionSound)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasCustom) stringResource(Res.string.settings_prefs_sound_custom) else stringResource(Res.string.settings_prefs_sound_pick),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = if (hasCustom) stringResource(Res.string.settings_prefs_sound_tap_change) else stringResource(Res.string.settings_prefs_sound_default),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = viewModel::playCompletionSound) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = stringResource(Res.string.settings_prefs_sound_play))
                }
                if (hasCustom) {
                    TextButton(onClick = { viewModel.setCompletionSoundUri(null) }) {
                        Text(stringResource(Res.string.settings_prefs_sound_reset))
                    }
                }
            }
        }
    }

    item(key = "behavior_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

/** The routines others shared with this account that it hid, each with Show (cross-app semantics 6.9). */
@Composable
private fun HiddenSharedRoutines(viewModel: HiddenRoutinesViewModel = koinViewModel()) {
    val hidden by viewModel.hidden.collectAsStateWithLifecycle()
    if (hidden.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(Res.string.settings_routines_hidden), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(Res.string.settings_routines_hidden_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        hidden.forEach { routine ->
            val showLabel = stringResource(Res.string.settings_routines_show_named, routine.definition.name)
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(routine.definition.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                TextButton(
                    onClick = { viewModel.show(routine) },
                    modifier = Modifier.semantics { contentDescription = showLabel },
                ) { Text(stringResource(Res.string.settings_routines_show)) }
            }
        }
    }
}

/** How many routines due now Today shows before "Show more" (cross-app semantics 6.10). */
@Composable
private fun RoutinesTodayLimitRow(limit: Int, onPick: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val allLabel = stringResource(Res.string.settings_routines_all)
    val label = { value: Int -> if (value == TodayRoutines.ALL) allLabel else value.toString() }
    SettingsValueRow(stringResource(Res.string.settings_routines_today_limit), label(limit), onClick = { open = true })
    if (open) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_routines_today_limit),
            options = TodayRoutines.LIMIT_CHOICES.map { it.toString() to label(it) },
            selected = limit.toString(),
            onPick = { picked ->
                onPick(picked.toInt())
                open = false
            },
            onDismiss = { open = false },
        )
    }
}
