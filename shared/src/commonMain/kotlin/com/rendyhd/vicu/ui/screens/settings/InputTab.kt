package com.rendyhd.vicu.ui.screens.settings

import org.koin.compose.getKoin
import androidx.compose.runtime.remember
import com.rendyhd.vicu.i18n.text
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.SwipeLeft
import androidx.compose.material.icons.outlined.SwipeRight
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.data.local.SwipeAction
import com.rendyhd.vicu.data.repository.WhenChoicesPreferences
import com.rendyhd.vicu.ui.components.picker.WhenChoicesEditor
import com.rendyhd.vicu.ui.components.task.EntryChipsEditor
import com.rendyhd.vicu.ui.components.task.EntryOpenFullRow
import com.rendyhd.vicu.ui.components.task.SwipeActions
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.settings_input_keep_open
import com.rendyhd.vicu.resources.settings_input_keep_open_description
import com.rendyhd.vicu.resources.settings_input_quick_add
import com.rendyhd.vicu.resources.settings_input_when
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.resources.common_change
import com.rendyhd.vicu.resources.settings_gestures_choose_left
import com.rendyhd.vicu.resources.settings_gestures_choose_right
import com.rendyhd.vicu.resources.settings_gestures_drag_text
import com.rendyhd.vicu.resources.settings_gestures_long_press
import com.rendyhd.vicu.resources.settings_gestures_long_press_description
import com.rendyhd.vicu.resources.settings_gestures_long_press_drag
import com.rendyhd.vicu.resources.settings_gestures_other
import com.rendyhd.vicu.resources.settings_gestures_swipe_intro
import com.rendyhd.vicu.resources.settings_gestures_swipe_left
import com.rendyhd.vicu.resources.settings_gestures_swipe_right
import com.rendyhd.vicu.resources.settings_gestures_swipes
import com.rendyhd.vicu.resources.settings_gestures_tap
import com.rendyhd.vicu.resources.settings_gestures_tap_checkbox
import com.rendyhd.vicu.resources.settings_gestures_tap_checkbox_description
import com.rendyhd.vicu.resources.settings_gestures_tap_description
import com.rendyhd.vicu.resources.settings_gestures_undo_tip

// ========== Input Tab ==========

/**
 * The Input tab (the Gestures tab of earlier versions): how tasks are entered and handled. Quick add
 * (its chips, open at full height, keep open), the title's parsing, the swipes and the other
 * gestures.
 */
@Composable
internal fun InputTab(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    listState: LazyListState,
    onOpenHearing: () -> Unit = {},
) {
    // Android only: nothing binds it on iOS, where Siri and the Control Center control add tasks.
    val koin = getKoin()
    val assistantButton = remember(koin) { koin.getOrNull<AssistantButtonPlatform>() }
    val swipeRight = state.behaviorPrefs.swipeRight
    val swipeLeft = state.behaviorPrefs.swipeLeft
    val onSwipeRightChange: (SwipeAction) -> Unit = viewModel::setSwipeRight
    val onSwipeLeftChange: (SwipeAction) -> Unit = viewModel::setSwipeLeft
    // Which swipe is being chosen: true for the right one, false for the left, null for none.
    var choosingRight by rememberSaveable { mutableStateOf<Boolean?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
    ) {
        quickAddSection(state, viewModel)
        whenChoicesSection()
        inputParsingSection(state, viewModel)
        if (assistantButton != null) {
            assistantButtonSection(assistantButton, state.behaviorPrefs.assistantButton, viewModel, onOpenHearing)
        }

        item(key = "swipes_header") {
            SectionHeader(icon = Icons.Outlined.Swipe, title = stringResource(Res.string.settings_gestures_swipes))
        }

        item(key = "swipes_intro") {
            Text(
                text = stringResource(Res.string.settings_gestures_swipe_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        item(key = "swipe_right") {
            SwipeSettingRow(
                icon = Icons.Outlined.SwipeRight,
                gesture = stringResource(Res.string.settings_gestures_swipe_right),
                action = swipeRight,
                onClick = { choosingRight = true },
            )
        }

        item(key = "swipe_left") {
            SwipeSettingRow(
                icon = Icons.Outlined.SwipeLeft,
                gesture = stringResource(Res.string.settings_gestures_swipe_left),
                action = swipeLeft,
                onClick = { choosingRight = false },
            )
        }

        item(key = "swipes_divider") {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        }

        item(key = "gestures_header") {
            SectionHeader(icon = Icons.Outlined.Gesture, title = stringResource(Res.string.settings_gestures_other))
        }

        item(key = "gesture_tap") {
            GestureRow(
                icon = Icons.Outlined.TouchApp,
                gesture = stringResource(Res.string.settings_gestures_tap),
                description = stringResource(Res.string.settings_gestures_tap_description),
                color = MaterialTheme.colorScheme.tertiary,
            )
        }

        item(key = "gesture_long_press") {
            GestureRow(
                icon = Icons.Outlined.TouchApp,
                gesture = stringResource(Res.string.settings_gestures_long_press),
                description = stringResource(Res.string.settings_gestures_long_press_description),
                color = MaterialTheme.colorScheme.tertiary,
            )
        }

        item(key = "gesture_drag") {
            GestureRow(
                icon = Icons.Outlined.DragHandle,
                gesture = stringResource(Res.string.settings_gestures_long_press_drag),
                description = stringResource(Res.string.settings_gestures_drag_text),
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        item(key = "gesture_checkbox") {
            GestureRow(
                icon = Icons.Outlined.CheckCircle,
                gesture = stringResource(Res.string.settings_gestures_tap_checkbox),
                description = stringResource(Res.string.settings_gestures_tap_checkbox_description),
                color = MaterialTheme.colorScheme.primary,
            )
        }

        item(key = "gestures_divider") {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        }

        item(key = "gestures_tip") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(Res.string.settings_gestures_undo_tip),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "gestures_bottom_spacer") {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    choosingRight?.let { right ->
        ChoiceDialog(
            title = if (right) stringResource(Res.string.settings_gestures_choose_right) else stringResource(Res.string.settings_gestures_choose_left),
            options = SwipeAction.entries.map { it.name to SwipeActions.name(it).text() },
            selected = (if (right) swipeRight else swipeLeft).name,
            onPick = { name ->
                val action = SwipeAction.valueOf(name)
                if (right) onSwipeRightChange(action) else onSwipeLeftChange(action)
                choosingRight = null
            },
            onDismiss = { choosingRight = null },
        )
    }
}

/** A swipe direction and the action it runs; tapping it opens the choice. */
@Composable
private fun SwipeSettingRow(
    icon: ImageVector,
    gesture: String,
    action: SwipeAction,
    onClick: () -> Unit,
) {
    val color = if (action == SwipeAction.NONE) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        SwipeActions.role(action).color
    }
    GestureRow(
        icon = icon,
        gesture = gesture,
        description = SwipeActions.description(action).text(),
        color = color,
        value = SwipeActions.name(action).text(),
        modifier = Modifier.clickable(onClickLabel = stringResource(Res.string.common_change), role = Role.Button, onClick = onClick),
    )
}

@Composable
private fun GestureRow(
    icon: ImageVector,
    gesture: String,
    description: String,
    color: Color,
    value: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = gesture,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (value != null) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * Quick add: which chips the sheet always shows and in what order ([EntryChipsEditor], also behind
 * the sheet's own Customize chip), whether it opens at full height, and whether it stays open
 * after adding.
 */
internal fun LazyListScope.quickAddSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    item(key = "quick_add_header") {
        SectionHeader(icon = Icons.Outlined.AddTask, title = stringResource(Res.string.settings_input_quick_add))
    }

    item(key = "quick_add_chips") {
        EntryChipsEditor(
            layout = state.behaviorPrefs.entryChips,
            onPinned = viewModel::setEntryChipsPinned,
            onOrder = viewModel::setEntryChipOrder,
        )
    }

    item(key = "quick_add_open_full") {
        EntryOpenFullRow(checked = state.behaviorPrefs.entryChips.openFull, onChange = viewModel::setEntryOpenFull)
    }

    item(key = "keep_entry_open") {
        SwitchRow(
            label = stringResource(Res.string.settings_input_keep_open),
            description = stringResource(Res.string.settings_input_keep_open_description),
            checked = state.behaviorPrefs.keepEntryOpen,
            onCheckedChange = viewModel::setKeepEntryOpen,
        )
    }

    item(key = "quick_add_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

/** When: the times of day, day choices and Move by steps every When picker offers (contract section 23). */
internal fun LazyListScope.whenChoicesSection() {
    item(key = "when_header") {
        SectionHeader(icon = Icons.Outlined.CalendarMonth, title = stringResource(Res.string.settings_input_when))
    }
    item(key = "when_choices") { WhenChoicesSetting() }
    item(key = "when_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

@Composable
private fun WhenChoicesSetting() {
    val preferences = koinInject<WhenChoicesPreferences>()
    val scope = rememberCoroutineScope()
    val choices by preferences.choices.collectAsState(initial = null)
    val current = choices ?: return
    WhenChoicesEditor(
        choices = current,
        onTimes = { scope.launch { preferences.setTimes(it) } },
        onDays = { scope.launch { preferences.setDays(it) } },
        onMoveBy = { scope.launch { preferences.setMoveBy(it) } },
        onReset = { scope.launch { preferences.reset() } },
    )
}
