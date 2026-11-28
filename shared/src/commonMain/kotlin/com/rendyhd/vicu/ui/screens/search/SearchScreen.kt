package com.rendyhd.vicu.ui.screens.search

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import com.rendyhd.vicu.data.repository.WorkState
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.ui.components.WorkModeMark
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.ui.components.shared.listScrollbar
import com.rendyhd.vicu.ui.components.shared.FabClearance
import com.rendyhd.vicu.ui.components.shared.VicuSnackbarHost
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.ui.components.section.SectionHeader
import com.rendyhd.vicu.ui.components.shared.EmptyState
import com.rendyhd.vicu.ui.components.task.TaskItem
import com.rendyhd.vicu.ui.components.task.RowView
import com.rendyhd.vicu.ui.components.task.projectMetas
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_back
import com.rendyhd.vicu.resources.common_clear
import com.rendyhd.vicu.resources.search_completed
import com.rendyhd.vicu.resources.search_dismiss
import com.rendyhd.vicu.resources.search_empty
import com.rendyhd.vicu.resources.search_empty_subtitle
import com.rendyhd.vicu.resources.search_no_results
import com.rendyhd.vicu.resources.search_no_results_filters
import com.rendyhd.vicu.resources.search_no_results_term
import com.rendyhd.vicu.resources.search_placeholder
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.i18n.load

/**
 * A search result with the small word of its mode when the mode in effect would have left it out
 * (contract 22.4): search finds everything and says which side a task is on.
 */
@Composable
private fun WorkMarked(task: Task, work: WorkState, modifier: Modifier, content: @Composable () -> Unit) {
    val other = work.filtering && !work.passes(task)
    if (!other) {
        Box(modifier) { content() }
        return
    }
    Box(modifier) {
        content()
        WorkModeMark(
            work = work.isWork(task),
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 2.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onTaskClick: (Long) -> Unit = {},
    onNavigateBack: () -> Unit = {},
    viewModel: SearchViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val labels by viewModel.labels.collectAsStateWithLifecycle()
    val work by viewModel.work.collectAsStateWithLifecycle()
    val rowView = remember(projects) { RowView(projects = projectMetas(projects)) }

    // Rows kept on screen after completing them are let go when the screen is left.
    val snackbarHostState = remember { SnackbarHostState() }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        // Search bar
        TextField(
            value = state.query,
            onValueChange = viewModel::onQueryChanged,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            placeholder = { Text(stringResource(Res.string.search_placeholder)) },
            leadingIcon = {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(Res.string.common_back),
                    )
                }
            },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onQueryChanged("") }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.common_clear))
                    }
                }
            },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )

        SearchFilterBar(filters = state.filters, labels = labels, onChange = viewModel::onFiltersChanged)

        VicuSnackbarHost(snackbarHostState)

        // The server is being asked in the background; the cached matches are already on screen.
        if (state.isRefreshing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .listScrollbar(listState)
                .padding(top = 4.dp),
            contentPadding = PaddingValues(bottom = FabClearance),
        ) {
            if (state.query.isBlank() && !state.filters.isActive) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.Search,
                        title = stringResource(Res.string.search_empty),
                        subtitle = stringResource(Res.string.search_empty_subtitle),
                    )
                }
            } else if (state.results.isEmpty() && state.completedResults.isEmpty()) {
                // Nothing is said about "no results" until the cached matches were read and the
                // server had its say; an empty list next to a progress bar is not an answer yet.
                if (state.resultsReady && !state.isRefreshing) item {
                    EmptyState(
                        icon = Icons.Outlined.SearchOff,
                        title = stringResource(Res.string.search_no_results),
                        subtitle = stringResource(if (state.filters.isActive) Res.string.search_no_results_filters else Res.string.search_no_results_term),
                    )
                }
            } else {
                items(state.results, key = { it.id }, contentType = { "task" }) { task ->
                    WorkMarked(task, work, Modifier.animateItem()) {
                    TaskItem(
                        task = if (task.id in state.completedTaskIds) task.copy(done = true) else task,
                        onToggleDone = {
                            if (task.id in state.completedTaskIds) {
                                viewModel.undoComplete(task)
                            } else {
                                viewModel.toggleDone(task)
                            }
                        },
                        onClick = { onTaskClick(task.id) },
                        onSubtaskToggleDone = viewModel::toggleDone,
                        onSubtaskClick = { child -> onTaskClick(child.id) },
                        rowView = rowView,
                    )
                    }
                }
                if (state.completedResults.isNotEmpty()) {
                    item(key = "completed_header", contentType = "header") {
                        SectionHeader(title = stringResource(Res.string.search_completed))
                    }
                    items(state.completedResults, key = { it.id }, contentType = { "task" }) { task ->
                        WorkMarked(task, work, Modifier.animateItem()) {
                        TaskItem(
                            task = task,
                            onToggleDone = { viewModel.toggleDone(task) },
                            onClick = { onTaskClick(task.id) },
                            onSubtaskToggleDone = viewModel::toggleDone,
                            onSubtaskClick = { child -> onTaskClick(child.id) },
                            rowView = rowView,
                        )
                        }
                    }
                }
            }
        }
    }

    val dismissLabel = stringResource(Res.string.search_dismiss)
    LaunchedEffect(state.error) {
        val error = state.error ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = error.load(),
            actionLabel = dismissLabel,
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed || result == SnackbarResult.Dismissed) {
            viewModel.clearError()
        }
    }

}
