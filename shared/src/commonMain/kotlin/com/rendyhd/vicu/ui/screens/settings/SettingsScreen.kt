package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.rendyhd.vicu.i18n.load
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.ui.components.shared.VicuSnackbarHost
import com.rendyhd.vicu.ui.rememberCompletionSoundPicker
import com.rendyhd.vicu.ui.components.shared.VicuTopAppBar
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.data.repository.AppUpdates
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.about_tab_new_version
import com.rendyhd.vicu.resources.settings_tab_about
import com.rendyhd.vicu.resources.settings_tab_assistant
import com.rendyhd.vicu.resources.settings_tab_general
import com.rendyhd.vicu.resources.settings_tab_input
import com.rendyhd.vicu.resources.settings_tab_notifications
import com.rendyhd.vicu.resources.settings_tab_projects
import com.rendyhd.vicu.resources.settings_title
import org.jetbrains.compose.resources.stringResource

/**
 * Settings: the tabs (General, Projects, Notifications, Input, Assistant, About), their scroll positions and the
 * one open dialog. Everything that has to survive a rotation lives in saveable state here: the tab,
 * whether the archived projects are open, the open dialog (by id, see [SettingsDialog]) and each
 * tab's scroll. The tabs are in GeneralTab, ProjectsTab, NotificationsTab and InputTab; the
 * dialogs are drawn by [SettingsDialogHost].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenDrawer: () -> Unit = {},
    /** Opens Ask (Try it), with the microphone on for Talk. */
    onOpenAsk: (talk: Boolean) -> Unit = {},
    viewModel: SettingsViewModel = koinViewModel(),
    assistantViewModel: AssistantSettingsViewModel = koinViewModel(),
) {
    val assistantState by assistantViewModel.uiState.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val useDeviceColors by viewModel.useDeviceColors.collectAsStateWithLifecycle()
    val pureBlack by viewModel.pureBlack.collectAsStateWithLifecycle()
    val routineHistoryCount by viewModel.routineHistoryCount.collectAsStateWithLifecycle()
    val syncedDataUnsynced by viewModel.syncedDataUnsynced.collectAsStateWithLifecycle()
    val projectItems by viewModel.projectItems.collectAsStateWithLifecycle()
    val projectCategories by viewModel.categories.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var scrollToHearing by rememberSaveable { mutableStateOf(false) }
    // The archived projects start closed each time Settings is opened (not a stored preference).
    var archivedProjectsExpanded by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable(stateSaver = SettingsDialogSaver) { mutableStateOf<SettingsDialog?>(null) }

    // One scroll state per tab, so switching tabs does not lose the place in the one left.
    val generalListState = rememberLazyListState()
    val projectsListState = rememberLazyListState()
    val notificationsListState = rememberLazyListState()
    val gesturesListState = rememberLazyListState()
    val assistantListState = rememberLazyListState()
    val aboutListState = rememberLazyListState()

    // The app-wide "Vicu 3.0.3 is available" message's What's new opens this tab.
    val updates: AppUpdates = koinInject()
    val aboutRequested by updates.aboutRequested.collectAsStateWithLifecycle()
    val updatesState by updates.state.collectAsStateWithLifecycle()
    LaunchedEffect(aboutRequested) {
        if (aboutRequested) {
            selectedTab = ABOUT_TAB
            updates.aboutShown()
        }
    }

    // Custom completion-sound picker; the platform keeps access to the file across restarts.
    val pickCompletionSound = rememberCompletionSoundPicker { viewModel.setCompletionSoundUri(it) }

    // Show snackbar messages
    LaunchedEffect(state.error, state.successMessage) {
        val msg = (state.error ?: state.successMessage)?.load()
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    AssistantMessages(assistantState, assistantViewModel) { snackbarHostState.showSnackbar(it) }

    val tabTitles = listOf(
        stringResource(Res.string.settings_tab_general),
        stringResource(Res.string.settings_tab_projects),
        stringResource(Res.string.settings_tab_notifications),
        stringResource(Res.string.settings_tab_input),
        stringResource(Res.string.settings_tab_assistant),
        stringResource(Res.string.settings_tab_about),
    )
    val newVersion = stringResource(Res.string.about_tab_new_version)

    Scaffold(
        topBar = {
            VicuTopAppBar(
                title = { Text(stringResource(Res.string.settings_title)) },
                onOpenDrawer = onOpenDrawer,
            )
        },
        snackbarHost = { VicuSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                // Without 'imePadding', the keyboard would cover the lower fields of the long
                // Assistant tab. With it, the focused field scrolls up above the keyboard.
                .imePadding(),
        ) {
            // Scrollable so the four tabs keep their full names on a narrow phone; no edge padding,
            // so they start at the edge and all fit at common widths.
            PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 0.dp) {
                tabTitles.forEachIndexed { index, title ->
                    val dot = index == ABOUT_TAB && updatesState.showsDot
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            if (dot) {
                                BadgedBox(
                                    badge = { Badge(Modifier.semantics { contentDescription = newVersion }) },
                                ) { Text(title) }
                            } else {
                                Text(title)
                            }
                        },
                    )
                }
            }

            when (selectedTab) {
                0 -> GeneralTab(
                    state = state,
                    useDeviceColors = useDeviceColors,
                    pureBlack = pureBlack,
                    viewModel = viewModel,
                    openDialog = { dialog = it },
                    onPickCompletionSound = pickCompletionSound,
                    listState = generalListState,
                )
                1 -> ProjectsTab(
                    state = state,
                    projectItems = projectItems,
                    categories = projectCategories,
                    archivedExpanded = archivedProjectsExpanded,
                    onArchivedExpandedChange = { archivedProjectsExpanded = it },
                    viewModel = viewModel,
                    openDialog = { dialog = it },
                    listState = projectsListState,
                )
                2 -> NotificationsTab(
                    state = state,
                    viewModel = viewModel,
                    openDialog = { dialog = it },
                    listState = notificationsListState,
                )
                3 -> InputTab(
                    state = state,
                    viewModel = viewModel,
                    listState = gesturesListState,
                    onOpenHearing = {
                        scrollToHearing = true
                        selectedTab = ASSISTANT_TAB
                    },
                )
                ASSISTANT_TAB -> AssistantTab(
                    state = assistantState,
                    viewModel = assistantViewModel,
                    listState = assistantListState,
                    onOpenAsk = onOpenAsk,
                    scrollToHearing = scrollToHearing,
                    onHearingScrolled = { scrollToHearing = false },
                )
                ABOUT_TAB -> AboutTab(listState = aboutListState)
            }
        }
    }

    SettingsDialogHost(
        dialog = dialog,
        state = state,
        routineHistoryCount = routineHistoryCount,
        syncedDataUnsynced = syncedDataUnsynced,
        viewModel = viewModel,
        open = { dialog = it },
        dismiss = { dialog = null },
    )
}

/** Settings, Assistant (tab 4) and Settings, About (issue 123, tab 5). */
private const val ASSISTANT_TAB = 4
private const val ABOUT_TAB = 5
