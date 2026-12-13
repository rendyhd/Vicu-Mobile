package com.rendyhd.vicu.ui.screens.logbook

import com.rendyhd.vicu.ui.components.shared.listScrollbar
import com.rendyhd.vicu.ui.components.shared.VicuSnackbarHost
import com.rendyhd.vicu.ui.navigation.ScreenReady
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.ui.components.shared.FabClearance
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.ui.components.shared.EmptyState
import com.rendyhd.vicu.ui.components.shared.VicuTopAppBar
import com.rendyhd.vicu.ui.components.shared.rememberVicuTopBarScroll
import com.rendyhd.vicu.ui.components.section.SectionHeader
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.shared.LocalToday
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_retry
import com.rendyhd.vicu.resources.logbook_empty
import com.rendyhd.vicu.resources.logbook_empty_subtitle
import com.rendyhd.vicu.resources.logbook_load_older
import com.rendyhd.vicu.resources.nav_logbook
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.i18n.load

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogbookScreen(
    onTaskClick: (Long) -> Unit = {},
    onOpenDrawer: () -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    viewModel: LogbookViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // A screen navigated to fades in once this is true (ScreenReveal).
    ScreenReady(!state.isLoading)
    val today = LocalToday.current
    val zone = LocalClockDay.current.zone
    val dateFormat = LocalDateFormat.current
    // Newest first, grouped by the day of the completion; the day and the zone come from the
    // DayClock, so "Today" becomes "Yesterday" at midnight.
    val groups = remember(state.tasks, today, zone, dateFormat) {
        groupLogbookTasks(state.tasks, today, zone, dateFormat)
    }

    // Rows kept on screen after completing them are let go when the screen is left.
    val snackbarHostState = remember { SnackbarHostState() }

    val listState = rememberLazyListState()
    val topBarScroll = rememberVicuTopBarScroll()

    Scaffold(

        modifier = topBarScroll.modifier,
        topBar = {
            VicuTopAppBar(
                title = { Text(stringResource(Res.string.nav_logbook)) },
                onOpenDrawer = onOpenDrawer,
                scroll = topBarScroll,
                onNavigateToSearch = onNavigateToSearch,
            )
        },
        snackbarHost = { VicuSnackbarHost(snackbarHostState) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh(showSpinner = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().listScrollbar(listState), contentPadding = PaddingValues(bottom = FabClearance)) {
                if (state.tasks.isEmpty() && !state.isLoading && !state.hasMore) {
                    item {
                        EmptyState(
                            icon = Icons.Outlined.CheckCircle,
                            title = stringResource(Res.string.logbook_empty),
                            subtitle = stringResource(Res.string.logbook_empty_subtitle),
                        )
                    }
                } else {
                    groups.forEachIndexed { index, group ->
                        if (group.title.isNotEmpty()) {
                            item(key = "logbook_group_$index", contentType = "header") {
                                SectionHeader(title = group.title)
                            }
                        }
                        items(group.rows, key = { it.task.id }, contentType = { "task" }) { row ->
                            val task = row.task
                            LogbookRow(
                                task = if (task.id in state.uncompletedTaskIds) task.copy(done = false) else task,
                                time = row.time,
                                onToggleDone = {
                                    if (task.id in state.uncompletedTaskIds) {
                                        viewModel.undoUncomplete(task)
                                    } else {
                                        viewModel.toggleDone(task)
                                    }
                                },
                                onClick = { onTaskClick(task.id) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                    if (state.hasMore) {
                        item(key = "logbook-more", contentType = "more") {
                            // Reaching the end of what is loaded asks for the next older page; the
                            // button is the way to try again when that fetch failed.
                            LaunchedEffect(state.pagesLoaded, state.localPages) { viewModel.loadMore() }
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.isLoadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                } else {
                                    TextButton(onClick = viewModel::loadMore) { Text(stringResource(Res.string.logbook_load_older)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val retryLabel = stringResource(Res.string.common_retry)
    LaunchedEffect(state.error) {
        state.error?.let { msg ->
            val result = snackbarHostState.showSnackbar(
                message = msg.load(),
                actionLabel = retryLabel,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.refresh(true)
            }
            viewModel.clearError()
        }
    }

}
