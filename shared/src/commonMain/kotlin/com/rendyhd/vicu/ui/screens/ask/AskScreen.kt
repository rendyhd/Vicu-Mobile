package com.rendyhd.vicu.ui.screens.ask

import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.ask_change_add_labels
import com.rendyhd.vicu.resources.ask_change_add_notes
import com.rendyhd.vicu.resources.ask_change_due
import com.rendyhd.vicu.resources.ask_change_priority
import com.rendyhd.vicu.resources.ask_change_project
import com.rendyhd.vicu.resources.ask_change_remove_labels
import com.rendyhd.vicu.resources.ask_change_title
import com.rendyhd.vicu.resources.ask_confirm_big_body
import com.rendyhd.vicu.resources.ask_confirm_big_title
import com.rendyhd.vicu.resources.ask_conversation_default
import com.rendyhd.vicu.resources.ask_decline
import com.rendyhd.vicu.resources.ask_earlier_conversations
import com.rendyhd.vicu.resources.ask_hello_ask
import com.rendyhd.vicu.resources.ask_hello_talk
import com.rendyhd.vicu.resources.ask_input_placeholder
import com.rendyhd.vicu.resources.ask_mic_listening
import com.rendyhd.vicu.resources.ask_mic_off
import com.rendyhd.vicu.resources.ask_mic_on
import com.rendyhd.vicu.resources.ask_mic_speaking
import com.rendyhd.vicu.resources.ask_mic_stop_answer
import com.rendyhd.vicu.resources.ask_new_chat
import com.rendyhd.vicu.resources.ask_no_date
import com.rendyhd.vicu.resources.ask_not_set_up_body
import com.rendyhd.vicu.resources.ask_not_set_up_title
import com.rendyhd.vicu.resources.ask_outcome_applied
import com.rendyhd.vicu.resources.ask_outcome_declined
import com.rendyhd.vicu.resources.ask_outcome_not_applied
import com.rendyhd.vicu.resources.ask_outcome_partly_applied
import com.rendyhd.vicu.resources.ask_priority_high
import com.rendyhd.vicu.resources.ask_priority_low
import com.rendyhd.vicu.resources.ask_priority_medium
import com.rendyhd.vicu.resources.ask_priority_none
import com.rendyhd.vicu.resources.ask_priority_urgent
import com.rendyhd.vicu.resources.ask_proposal_add
import com.rendyhd.vicu.resources.ask_proposal_change
import com.rendyhd.vicu.resources.ask_proposal_complete
import com.rendyhd.vicu.resources.ask_proposal_open_again
import com.rendyhd.vicu.resources.ask_send
import com.rendyhd.vicu.resources.ask_set_up
import com.rendyhd.vicu.resources.ask_skipped
import com.rendyhd.vicu.resources.ask_skipped_line
import com.rendyhd.vicu.resources.ask_skipped_not_found
import com.rendyhd.vicu.resources.ask_skipped_nothing
import com.rendyhd.vicu.resources.ask_skipped_read_only
import com.rendyhd.vicu.resources.ask_stop
import com.rendyhd.vicu.resources.ask_stopped
import com.rendyhd.vicu.resources.ask_task_complete
import com.rendyhd.vicu.resources.ask_task_number
import com.rendyhd.vicu.resources.ask_task_open_again
import com.rendyhd.vicu.resources.ask_thinking
import com.rendyhd.vicu.resources.ask_title
import com.rendyhd.vicu.resources.ask_title_talk
import com.rendyhd.vicu.resources.common_apply
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_retry
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.ai.AiContract
import com.rendyhd.vicu.ai.ask.AskSession
import com.rendyhd.vicu.ai.ask.PendingProposal
import com.rendyhd.vicu.ai.ask.ProposalOutcome
import com.rendyhd.vicu.ai.ask.Proposal
import com.rendyhd.vicu.ai.provider.ChatMessage
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.ui.components.assistant.DraftCard
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.shared.VicuTopAppBar
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.ai.ask.withDue
import com.rendyhd.vicu.ui.components.assistant.DraftChip
import com.rendyhd.vicu.ui.components.picker.WhenSheet
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import org.koin.compose.viewmodel.koinViewModel

/**
 * Ask: a conversation with the user's model about their tasks (`docs/ai-assistant-v1.md`, section 5),
 * and Talk, the same by voice (section 6). Task marks in answers are real rows; changes come as
 * cards to apply or decline.
 */
@Composable
fun AskScreen(
    onOpenDrawer: () -> Unit,
    onTaskClick: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onStartGuided: (String) -> Unit = {},
    viewModel: AskViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val guide by viewModel.guide.collectAsStateWithLifecycle()
    val session = state.session
    val ready = state.settings.askReady
    var historyOpen by remember { mutableStateOf(false) }
    val conversationName = stringResource(Res.string.ask_conversation_default)
    // The microphone never stays on behind another app or screen.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.micOff() }
    DisposableEffect(viewModel) { onDispose { viewModel.micOff() } }
    LaunchedEffect(viewModel) { viewModel.startTalkingIfAsked() }

    Scaffold(
        topBar = {
            VicuTopAppBar(
                title = { Text(stringResource(if (state.talkMode) Res.string.ask_title_talk else Res.string.ask_title)) },
                onOpenDrawer = onOpenDrawer,
                extraActions = {
                    Box {
                        IconButton(onClick = { historyOpen = true }, enabled = state.history.isNotEmpty()) {
                            Icon(Icons.Outlined.History, contentDescription = stringResource(Res.string.ask_earlier_conversations))
                        }
                        DropdownMenu(expanded = historyOpen, onDismissRequest = { historyOpen = false }) {
                            for (c in state.history) {
                                DropdownMenuItem(
                                    text = { Text(c.title.ifBlank { conversationName }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = {
                                        historyOpen = false
                                        viewModel.open(c)
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = viewModel::newChat) { Icon(Icons.Outlined.AddComment, contentDescription = stringResource(Res.string.ask_new_chat)) }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            if (!ready) {
                NotSetUp(onOpenSettings, Modifier.weight(1f))
                return@Column
            }
            if (session?.conversation?.messages?.isEmpty() == true) {
                AskAgenda(
                    items = guide.agenda,
                    starters = viewModel.starters(guide.inboxId),
                    enabled = !session.busy,
                    onItem = onStartGuided,
                    onStarter = { text -> viewModel.send(text) },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Conversation(state, viewModel, onTaskClick, Modifier.weight(1f))
            InputBar(state, viewModel)
        }
    }
}

@Composable
private fun NotSetUp(onOpenSettings: () -> Unit, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Text(stringResource(Res.string.ask_not_set_up_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        Text(
            stringResource(Res.string.ask_not_set_up_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        Button(onClick = onOpenSettings, modifier = Modifier.padding(top = 16.dp)) { Text(stringResource(Res.string.ask_set_up)) }
    }
}

@Composable
internal fun Conversation(state: AskUiState, viewModel: AskViewModel, onTaskClick: (Long) -> Unit, modifier: Modifier) {
    val session = state.session ?: return
    val conversation = session.conversation
    val listState = rememberLazyListState()
    val finalAnswer = AiContract.message("finalAnswer")
    LaunchedEffect(conversation.messages.size, session.streaming.length, session.pending, session.busy, session.error, session.stopped) {
        val count = listState.layoutInfo.totalItemsCount
        if (count > 0) listState.scrollToItem(count - 1)
    }
    var confirmBig by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (conversation.messages.isEmpty()) {
            item(key = "hello") {
                Text(
                    stringResource(if (state.talkMode) Res.string.ask_hello_talk else Res.string.ask_hello_ask),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        conversation.messages.forEachIndexed { index, message ->
            when (message) {
                is ChatMessage.User -> {
                    val text = AskSession.visibleText(message.text)
                    if (text != finalAnswer && text.isNotBlank()) item(key = "m$index") { UserBubble(text) }
                }
                is ChatMessage.Assistant -> {
                    if (message.text.isNotBlank()) {
                        item(key = "m$index") { AnswerText(message.text, conversation.knownTaskIds, state.tasks, viewModel, onTaskClick) }
                    }
                    for (call in message.toolCalls) {
                        val outcome = conversation.outcomes[call.id]
                        if (outcome != null) item(key = "o${call.id}") { OutcomeLine(outcome) }
                    }
                }
                is ChatMessage.ToolResults -> Unit
            }
        }
        (session.pending ?: session.lingering)?.let { pending ->
            item(key = "pending") {
                ProposalCard(
                    pending = pending,
                    onApply = { if (pending.proposal.size > AiContract.limits.proposalConfirmTwiceAbove) confirmBig = true else viewModel.apply() },
                    onDecline = viewModel::decline,
                    onEdit = viewModel::editCard,
                )
            }
        }
        if (session.streaming.isNotBlank()) {
            item(key = "streaming") { AnswerText(session.streaming, conversation.knownTaskIds, state.tasks, viewModel, onTaskClick) }
        }
        if (session.busy && session.streaming.isBlank() && session.pending == null) {
            item(key = "busy") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(session.activity?.text() ?: stringResource(Res.string.ask_thinking), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        if (session.stopped) {
            item(key = "stopped") {
                Column {
                    Text(stringResource(Res.string.ask_stopped), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = viewModel::retry) { Text(stringResource(Res.string.common_retry)) }
                }
            }
        }
        session.error?.let { error ->
            item(key = "error") {
                Column {
                    Text(error.text(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = viewModel::retry) { Text(stringResource(Res.string.common_retry)) }
                }
            }
        }
    }

    if (confirmBig) {
        val n = (session.pending ?: session.lingering)?.proposal?.size ?: 0
        AlertDialog(
            onDismissRequest = { confirmBig = false },
            title = { Text(pluralStringResource(Res.plurals.ask_confirm_big_title, n, n)) },
            text = { Text(stringResource(Res.string.ask_confirm_big_body, AiContract.limits.proposalConfirmTwiceAbove)) },
            confirmButton = { TextButton(onClick = { confirmBig = false; viewModel.apply() }) { Text(stringResource(Res.string.common_apply)) } },
            dismissButton = { TextButton(onClick = { confirmBig = false }) { Text(stringResource(Res.string.common_cancel)) } },
        )
    }
}

@Composable
private fun UserBubble(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}

/** Model text as plain text; a `[task:id]` of a task a tool returned is that task's row (section 5.1). */
@Composable
private fun AnswerText(text: String, known: Set<Long>, tasks: Map<Long, Task>, viewModel: AskViewModel, onTaskClick: (Long) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        var last = 0
        for (match in AskSession.TASK_MARK.findAll(text)) {
            val before = text.substring(last, match.range.first).trim()
            if (before.isNotEmpty()) Text(before, style = MaterialTheme.typography.bodyMedium)
            val id = match.groupValues[1].toLongOrNull()
            val task = id?.takeIf { it in known }?.let { tasks[it] }
            if (task != null) TaskMarkRow(task, onClick = { onTaskClick(task.id) }, onToggle = { viewModel.completeTask(task) })
            last = match.range.last + 1
        }
        val rest = text.substring(last).trim()
        if (rest.isNotEmpty()) Text(rest, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TaskMarkRow(task: Task, onClick: () -> Unit, onToggle: () -> Unit) {
    val day = LocalClockDay.current
    val format = LocalDateFormat.current
    OutlinedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggle) {
                Icon(
                    if (task.done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (task.done) stringResource(Res.string.ask_task_open_again, task.title) else stringResource(Res.string.ask_task_complete, task.title),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(task.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val due = DateDisplay.formatDue(DateContext.ROW, task.dueDate, day.date, day.zone, format)
                if (due.isNotBlank()) {
                    Text(
                        due,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (DueDates.isOverdue(task.dueDate, day.date, day.zone) && !task.done) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun OutcomeLine(outcome: ProposalOutcome) {
    val summary = outcome.summary
    Text(
        when (outcome.status) {
            "applied" -> stringResource(Res.string.ask_outcome_applied, summary)
            "partly_applied" -> stringResource(Res.string.ask_outcome_partly_applied, summary)
            "declined" -> stringResource(Res.string.ask_outcome_declined, summary)
            else -> stringResource(Res.string.ask_outcome_not_applied, summary)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A proposal: every task and its new value, before anything changes (section 5.4). */
@Composable
private fun ProposalCard(pending: PendingProposal, onApply: () -> Unit, onDecline: () -> Unit, onEdit: (Proposal) -> Unit) {
    val proposal = pending.proposal
    val snapshot = pending.snapshot
    val priorityNames = listOf(
        stringResource(Res.string.ask_priority_none),
        stringResource(Res.string.ask_priority_low),
        stringResource(Res.string.ask_priority_medium),
        stringResource(Res.string.ask_priority_high),
        stringResource(Res.string.ask_priority_urgent),
    )
    val day = LocalClockDay.current
    val format = LocalDateFormat.current
    // The date being changed: the task's id on an update card, the draft's ref on an add card.
    var editingTask by remember(proposal.callId) { mutableStateOf<Long?>(null) }
    var editingDraft by remember(proposal.callId) { mutableStateOf<String?>(null) }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                when (proposal) {
                    is Proposal.Create -> pluralStringResource(Res.plurals.ask_proposal_add, proposal.size, proposal.size)
                    is Proposal.Update -> pluralStringResource(Res.plurals.ask_proposal_change, proposal.size, proposal.size)
                    is Proposal.Complete ->
                        if (proposal.done) {
                            pluralStringResource(Res.plurals.ask_proposal_complete, proposal.size, proposal.size)
                        } else {
                            pluralStringResource(Res.plurals.ask_proposal_open_again, proposal.size, proposal.size)
                        }
                },
                style = MaterialTheme.typography.titleSmall,
            )
            when (proposal) {
                is Proposal.Create -> for (draft in proposal.result.drafts) {
                    DraftCard(
                        draft,
                        proposal.context,
                        proposal.result.dropped.filter { it.ref == draft.ref },
                        emptySet(),
                        editable = false,
                        onChange = {},
                        onRemove = null,
                        onDueClick = { editingDraft = draft.ref },
                    )
                }
                is Proposal.Update -> for (change in proposal.changes) {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)).padding(8.dp)) {
                        Text(change.before.title, style = MaterialTheme.typography.bodyMedium)
                        val lines = buildList {
                            change.title?.let { add(stringResource(Res.string.ask_change_title, it)) }
                            change.projectId?.let { add(stringResource(Res.string.ask_change_project, snapshot.path(it))) }
                            if (change.labelsAdd.isNotEmpty()) add(stringResource(Res.string.ask_change_add_labels, change.labelsAdd.joinToString(", ")))
                            if (change.labelsRemove.isNotEmpty()) add(stringResource(Res.string.ask_change_remove_labels, change.labelsRemove.joinToString(", ") { it.title }))
                            change.priority?.let { add(stringResource(Res.string.ask_change_priority, priorityNames[it])) }
                            change.appendNotes?.let { add(stringResource(Res.string.ask_change_add_notes, it)) }
                        }
                        if (change.due != null || change.clearDue) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(Res.string.ask_change_due), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                DraftChip(
                                    text = change.due?.let { (local, hasTime) -> DateDisplay.format(DateContext.CHIP, local, day.date, !hasTime, format) } ?: stringResource(Res.string.ask_no_date),
                                    guessed = false,
                                    changed = change.dueEdited,
                                    onClick = { editingTask = change.before.id },
                                )
                            }
                        }
                        for (line in lines) Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                is Proposal.Complete -> for (task in proposal.tasks) {
                    Text("• ${task.title}", style = MaterialTheme.typography.bodyMedium) // i18n-ignore: bullet and task title
                }
            }
            if (proposal.skipped.isNotEmpty()) {
                Text(stringResource(Res.string.ask_skipped), style = MaterialTheme.typography.labelMedium)
                for (s in proposal.skipped) {
                    val why = when (s.reason) {
                        "not_found" -> stringResource(Res.string.ask_skipped_not_found)
                        "read_only" -> stringResource(Res.string.ask_skipped_read_only)
                        else -> stringResource(Res.string.ask_skipped_nothing)
                    }
                    Text(stringResource(Res.string.ask_skipped_line, s.title ?: stringResource(Res.string.ask_task_number, s.taskId), why), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = onDecline) { Text(stringResource(Res.string.ask_decline)) }
                Button(onClick = onApply) { Text(stringResource(Res.string.common_apply)) }
            }
        }
    }

    val update = proposal as? Proposal.Update
    val create = proposal as? Proposal.Create
    val editedChange = editingTask?.let { id -> update?.changes?.firstOrNull { it.before.id == id } }
    val editedDraft = editingDraft?.let { ref -> create?.result?.drafts?.firstOrNull { it.ref == ref } }
    if (editedChange != null || editedDraft != null) {
        val zone = day.zone
        val current = editedChange?.due ?: editedDraft?.due?.let { it to editedDraft.dueHasTime }
        val write: (Pair<LocalDateTime, Boolean>?) -> Unit = { due ->
            when {
                editedChange != null && update != null -> onEdit(update.withDue(editedChange.before.id, due))
                editedDraft != null && create != null -> onEdit(create.withDue(editedDraft.ref, due))
            }
        }
        WhenSheet(
            currentDate = current?.let { (local, hasTime) -> DueDates.fromParsed(local, hasTime, zone).toString() },
            onDateSelected = { picked ->
                val instant = Instant.parse(picked)
                write(instant.toLocalDateTime(zone) to !DueDates.isDateOnly(instant, zone))
            },
            onClearDate = { write(null) },
            onDismiss = {
                editingTask = null
                editingDraft = null
            },
        )
    }
}

@Composable
internal fun InputBar(state: AskUiState, viewModel: AskViewModel) {
    var text by rememberSaveable { mutableStateOf("") }
    val busy = state.session?.busy == true && state.session.pending == null
    val mic = state.talk
    val micDescription = stringResource(
        when {
            mic.speaking -> Res.string.ask_mic_stop_answer
            mic.on -> Res.string.ask_mic_on
            else -> Res.string.ask_mic_off
        },
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        if (mic.on) {
            Text(
                when {
                    mic.speaking -> stringResource(Res.string.ask_mic_speaking)
                    mic.words.isNotBlank() -> mic.words
                    else -> stringResource(Res.string.ask_mic_listening)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state.settings.talkReady) {
                Surface(
                    onClick = viewModel::toggleMic,
                    shape = CircleShape,
                    color = if (mic.on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = if (mic.on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(48.dp).semantics {
                        contentDescription = micDescription
                    },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(if (mic.on) Icons.Outlined.Mic else Icons.Outlined.MicNone, contentDescription = null)
                    }
                }
                Spacer(Modifier.size(8.dp))
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(stringResource(Res.string.ask_input_placeholder)) },
                modifier = Modifier.weight(1f),
                maxLines = 5,
            )
            if (busy) {
                IconButton(onClick = viewModel::stop) {
                    Icon(Icons.Outlined.Stop, contentDescription = stringResource(Res.string.ask_stop))
                }
            } else {
                IconButton(
                    onClick = {
                        viewModel.send(text)
                        text = ""
                    },
                    enabled = text.isNotBlank(),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = stringResource(Res.string.ask_send))
                }
            }
        }
    }
}
