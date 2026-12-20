package com.rendyhd.vicu.ui.screens.taskdetail

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_edit
import com.rendyhd.vicu.resources.common_undo
import com.rendyhd.vicu.resources.editor_attached
import com.rendyhd.vicu.resources.editor_attachment_delete_failed
import com.rendyhd.vicu.resources.editor_duplicate_failed
import com.rendyhd.vicu.resources.editor_duplicated
import com.rendyhd.vicu.resources.editor_duplicated_partial
import com.rendyhd.vicu.resources.editor_label_add_failed
import com.rendyhd.vicu.resources.editor_label_create_failed
import com.rendyhd.vicu.resources.editor_save_failed
import com.rendyhd.vicu.resources.editor_template_saved
import com.rendyhd.vicu.resources.editor_template_too_long
import com.rendyhd.vicu.resources.editor_title_kept_blank
import com.rendyhd.vicu.resources.editor_title_kept_shortcuts
import com.rendyhd.vicu.resources.editor_waiting_gone
import com.rendyhd.vicu.resources.editor_waiting_removed
import com.rendyhd.vicu.data.repository.WorkModeSource
import com.rendyhd.vicu.util.Logger
import com.rendyhd.vicu.util.PlatformFiles
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rendyhd.vicu.data.local.BehaviorPrefsStore
import com.rendyhd.vicu.data.local.NlpPrefsStore
import com.rendyhd.vicu.data.local.TempIdGenerator
import com.rendyhd.vicu.data.repository.Duplicated
import com.rendyhd.vicu.data.repository.SubtaskAttacher
import com.rendyhd.vicu.data.repository.TaskDuplicator
import com.rendyhd.vicu.data.repository.SubtaskListSettings
import com.rendyhd.vicu.data.repository.SubtaskOrderPreferences
import com.rendyhd.vicu.data.repository.SubtaskPlacer
import com.rendyhd.vicu.data.repository.SubtaskPositions
import com.rendyhd.vicu.data.repository.SubtaskPositionsRead
import com.rendyhd.vicu.data.repository.TaskTemplateStore
import com.rendyhd.vicu.data.repository.ProCapture
import com.rendyhd.vicu.data.repository.ProCaptureSource
import com.rendyhd.vicu.data.repository.ProLedgerRepository
import com.rendyhd.vicu.data.repository.RepeatPatternPreferences
import com.rendyhd.vicu.domain.model.Attachment
import com.rendyhd.vicu.domain.model.UploadingFile
import com.rendyhd.vicu.domain.model.WaitingUpload
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskReminder
import com.rendyhd.vicu.domain.model.User
import com.rendyhd.vicu.auth.AuthManager
import com.rendyhd.vicu.domain.repository.AttachResult
import com.rendyhd.vicu.domain.repository.AttachmentRepository
import com.rendyhd.vicu.util.WaitingUploadText
import com.rendyhd.vicu.domain.repository.LabelRepository
import com.rendyhd.vicu.domain.repository.ProjectRepository
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.ui.screens.shared.collectSearchRefresh
import com.rendyhd.vicu.util.AppMessages
import com.rendyhd.vicu.util.Constants
import com.rendyhd.vicu.util.DayClock
import com.rendyhd.vicu.util.DescriptionHtml
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.ImageTokens
import com.rendyhd.vicu.util.Collaboration
import com.rendyhd.vicu.util.Permission
import com.rendyhd.vicu.util.RelationKind
import com.rendyhd.vicu.util.RelationPicking
import com.rendyhd.vicu.util.HiddenTasks
import com.rendyhd.vicu.util.SubtaskOrder
import com.rendyhd.vicu.util.SubtaskOrder.SubtaskDoneSetting
import com.rendyhd.vicu.util.SubtaskOrder.SubtaskOrderPlan
import com.rendyhd.vicu.util.SubtaskRefresh
import com.rendyhd.vicu.util.descendantsDepthFirst
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.unfinishedDescendants
import com.rendyhd.vicu.util.RecurrenceValue
import com.rendyhd.vicu.util.WhenQuickChoice
import com.rendyhd.vicu.util.RecurrenceChange
import com.rendyhd.vicu.util.RepeatPattern
import com.rendyhd.vicu.util.RepeatPatterns
import com.rendyhd.vicu.util.postIfRefused
import com.rendyhd.vicu.util.parser.ParseResult
import com.rendyhd.vicu.util.parser.ParserConfig
import com.rendyhd.vicu.util.parser.TaskParser
import com.rendyhd.vicu.util.parser.TokenType
import com.rendyhd.vicu.util.parser.extractBangToday
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.rendyhd.vicu.resources.refused_undo_duplicate
import com.rendyhd.vicu.resources.refused_delete_task
import com.rendyhd.vicu.resources.selection_duplicated_one
import com.rendyhd.vicu.resources.refused_undo_move
import com.rendyhd.vicu.resources.network_order_not_saved
import com.rendyhd.vicu.resources.attachment_download_failed

data class TaskDetailUiState(
    val requestedTaskId: Long = 0L,
    /** The temporary id the editor was opened with, after it moved to the server's id ([requestedTaskId]). */
    val followedFromTaskId: Long = 0L,
    /** A task the open editor should go to (Duplicate and its Undo); the screen opens it, and [TaskDetailViewModel.loadTask] clears it. */
    val switchToTaskId: Long? = null,
    val task: Task? = null,
    val originalTask: Task? = null,
    /** The set days stored for the task (contract section 27); they count only beside the repeat they go with ([RepeatPatterns.of]). */
    val repeatPattern: RepeatPattern? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: UiText? = null,
    val allProjects: List<Project> = emptyList(),
    val allLabels: List<Label> = emptyList(),
    /** The subtasks in their order (cross-app semantics 19.1). */
    val subtasks: List<Task> = emptyList(),
    /** The rows shown first: every subtask, or the open ones and those done while open (19.2). */
    val subtaskMain: List<Task> = emptyList(),
    /** The done rows that go after [subtaskMain]: under the Done heading, or behind the "N done" line. */
    val subtaskRest: List<Task> = emptyList(),
    /** Where done subtasks show, the account's `subtask_done.<taskId>`; null is in their place. */
    val subtaskDone: SubtaskDoneSetting? = null,
    /** Hide done: the line was tapped, so the done ones show until the editor is left. */
    val showHiddenDone: Boolean = false,
    /** Whether this person may change the subtasks (write access to the task's project). */
    val canChangeSubtasks: Boolean = false,
    /** Whether the subtasks can be moved now: write access, every id on the server, the order view known. */
    val canMoveSubtasks: Boolean = false,
    /** Subtasks that arrived while the editor was open, with who made them (19.5). */
    val subtaskArrivals: Map<Long, User> = emptyMap(),
    /** Asking before a subtask from its menu is deleted (the confirmation setting, or it has subtasks). */
    val pendingSubtaskDelete: Task? = null,
    val relations: Map<String, List<Task>> = emptyMap(),
    val attachments: List<Attachment> = emptyList(),
    /** Files attached while the server could not be reached: waiting to upload, or refused. */
    val waitingUploads: List<WaitingUpload> = emptyList(),
    val showDeleteConfirmation: Boolean = false,
    val pendingSubtaskCompletion: Task? = null,
    /** Asking whether to complete the open task together with its unfinished subtasks. */
    val showCompleteConfirmation: Boolean = false,
    val isDeleted: Boolean = false,
    val inboxProjectId: Long = 0L,
    val isUploadingImage: Boolean = false,
    /** Files being sent to the server now, after the attachments, until the attachment they made is listed. */
    val uploadingFiles: List<UploadingFile> = emptyList(),
    /** "plan.pdf attached", for a screen reader, for a few seconds after an upload lands. */
    val uploadNotice: UiText? = null,
    /** Attachments being deleted: hidden until the server answers, back again if it refuses. */
    val deletingAttachmentIds: Set<Long> = emptySet(),
    /** Attachments being downloaded to open or share. */
    val downloadingAttachmentIds: Set<Long> = emptySet(),
    val parseResult: ParseResult? = null,
    val parserConfig: ParserConfig = ParserConfig(),
    val suppressedTypes: Set<TokenType> = emptySet(),
    val manuallyEditedTypes: Set<TokenType> = emptySet(),
    /** Pro's phrases and people (contract 5.5); off unless Pro is on here. */
    val proCapture: ProCapture = ProCapture.OFF,
)

class TaskDetailViewModel(
    private val taskRepository: TaskRepository,
    private val labelRepository: LabelRepository,
    private val attachmentRepository: AttachmentRepository,
    private val projectRepository: ProjectRepository,
    private val authManager: AuthManager,
    private val behaviorPrefsStore: BehaviorPrefsStore,
    private val nlpPrefsStore: NlpPrefsStore,
    private val platformFiles: PlatformFiles,
    private val appMessages: AppMessages,
    private val dayClock: DayClock,
    private val tempIds: TempIdGenerator? = null,
    private val taskDuplicator: TaskDuplicator? = null,
    private val templateStore: TaskTemplateStore? = null,
    private val subtaskOrders: SubtaskOrderPreferences? = null,
    /** Pro's phrases while Pro is on; none in tests. */
    private val proCaptureSource: ProCaptureSource? = null,
    /** Work and Personal (contract 22.6): a new task gets the work label in Work mode when it would not be work; none in tests. */
    private val workMode: WorkModeSource? = null,
    /** "Make subtask of..." and "Remove from parent" (cross-app semantics 24); none in tests. */
    private val subtaskAttacher: SubtaskAttacher? = null,
    /** The subtask list's positions on the server and reading it again (section 19); none in tests. */
    private val subtaskPositions: SubtaskPositions? = null,
    /** Moves new subtasks to the end and a copy after its original (section 19.1); none in tests. */
    private val subtaskPlacer: SubtaskPlacer? = null,
    /** Where a captured promise and estimate are kept (contract 21.7); none in tests. */
    private val proLedger: ProLedgerRepository? = null,
    /** The set days a repeat falls on (contract section 27); none in tests. */
    private val repeatPatterns: RepeatPatternPreferences? = null,
) : ViewModel() {

    companion object {
        private const val TAG = "TaskDetailVM"

        /** How long the editor must be idle before its changes are saved on their own. */
        internal const val AUTOSAVE_DELAY_MS = 1_000L

        /** How long "plan.pdf attached" is there for a screen reader. */
        internal const val UPLOAD_NOTICE_MS = 5_000L

        /** How long a subtask's copy is waited for (its server id, its row) before it is left where it landed. */
        private const val PLACE_COPY_WAIT_MS = 120_000L
        private const val PLACE_COPY_POLL_MS = 500L

        /** The steps of [moveSubtaskBy] that go to the top and the bottom of the row's part of the list. */
        const val MOVE_TO_TOP = Int.MIN_VALUE
        const val MOVE_TO_BOTTOM = Int.MAX_VALUE
    }

    private val _uiState = MutableStateFlow(TaskDetailUiState())
    val uiState: StateFlow<TaskDetailUiState> = _uiState.asStateFlow()

    /** Collectors started by loadTask; cancelled when a different task is loaded so a
     *  previously opened task's Room emissions can't overwrite the current task's state. */
    private val loadJobs = mutableListOf<Job>()

    /** Uploads under way from this editor, of any task it showed (each knows its task). */
    private val uploadsInFlight = MutableStateFlow<List<UploadingFile>>(emptyList())
    private var uploadKeys = 0L

    /** Preserved link HTML stripped from description for display, re-appended on save. */
    private var preservedLinkHtml = ""
    private var preservedRoutineHtml = ""

    /**
     * The notes the editor's draft started from, as the server stored them (description format,
     * "Notes changed in two places"). It follows the stored notes while the draft has no unsaved notes
     * of its own, stays put while it has, and after a save is what the server answered with. A save
     * hands it to the repository, which reads the task first and keeps both versions when the notes
     * were changed on another device meanwhile.
     */
    private var notesBase: String? = null

    /** Raw token text retained when a parse-preview chip is dismissed. */
    private var suppressedRawTexts: Map<TokenType, List<String>> = emptyMap()

    /**
     * Bumped by every loadTask. A save remembers the value it started under and only touches the
     * editor state if it is still current, so a save that finishes after another task was opened
     * cannot overwrite that task.
     */
    private var loadGeneration = 0
    private var autosaveJob: Job? = null
    private val saveMutex = Mutex()

    /** Saves started and not yet finished, per task id. */
    private val savesInFlight = mutableMapOf<Long, Int>()

    /** What the most recent save of a task is sending, while it is in flight. */
    private val inFlightPayload = mutableMapOf<Long, Task>()

    /** Whether the host shows the editor. This view model keeps its task after the editor is closed. */
    var editorOpen = false

    /** Set while the task is being deleted so no save runs against a task that is going away. */
    private var discardEdits = false

    /** A draft restored after process death, applied to the first stored value that arrives. */
    private var restoredDraft: TaskDetailDraft? = null
    private var draftToApply: TaskDetailDraft? = null

    private val _relationSearchQuery = MutableStateFlow("")

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    val relationSearchResults: StateFlow<List<Task>> = combine(
        _relationSearchQuery.debounce(250),
        _uiState.map { it.task?.let { t -> t.id to t.projectId } }.distinctUntilChanged(),
    ) { q, taskScope -> q to taskScope }
        .flatMapLatest { (q, taskScope) ->
            if (q.isBlank()) {
                // Nothing typed: the open tasks of the task's own project (the add sheet's suggestions).
                if (taskScope == null) {
                    flowOf(emptyList())
                } else {
                    val (taskId, projectId) = taskScope
                    taskRepository.getAllOpenTasksFlat().map { tasks ->
                        tasks.filter { it.projectId == projectId && it.id != taskId && !HiddenTasks.isHidden(it.description) }
                            .sortedWith(compareBy({ it.position }, { it.id }))
                            .take(RELATION_SUGGESTIONS)
                    }
                }
            } else {
                taskRepository.searchTasks(q).map { tasks -> tasks.filter { !HiddenTasks.isHidden(it.description) } }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // The server is asked about a relation search after the text rests, one request at a
        // time, and the one in flight is cancelled by a new text. The list reads Room only.
        viewModelScope.launch {
            _relationSearchQuery.collectSearchRefresh { text -> taskRepository.refreshAll(mapOf("q" to text)) }
        }
        viewModelScope.launch {
            nlpPrefsStore.config.collect { config ->
                _uiState.update { state ->
                    val newConfig = config.copy(suppressTypes = state.suppressedTypes)
                    state.copy(
                        parserConfig = newConfig,
                        parseResult = state.parseResult?.let {
                            state.task?.title?.takeIf(String::isNotBlank)?.let { title ->
                                parseTitle(title, newConfig, state.proCapture)
                            }
                        },
                    )
                }
            }
        }
        proCaptureSource?.let { source ->
            viewModelScope.launch {
                source.capture.collect { pro ->
                    _uiState.update { state ->
                        state.copy(
                            proCapture = pro,
                            parseResult = state.parseResult?.let {
                                state.task?.title?.takeIf(String::isNotBlank)?.let { title -> parseTitle(title, state.parserConfig, pro) }
                            },
                        )
                    }
                }
            }
        }
    }

    private fun parseTitle(title: String, config: ParserConfig, pro: ProCapture): ParseResult {
        val base = pro.config(config)
        val effective = if (base.pro && TokenType.REQUEST !in base.suppressTypes) {
            base.copy(suppressTypes = base.suppressTypes + TokenType.REQUEST)
        } else {
            base
        }
        return TaskParser.parse(title, effective, people = pro.parserPeople, weekStart = dayClock.day.value.weekStart)
    }

    fun loadTask(taskId: Long) {
        // Edits of the task being replaced are saved first. The request is captured now, before
        // the state is reset below; it finishes in the background and reports through the global
        // message channel because this editor session is gone by then.
        autosaveJob?.cancel()
        captureSaveRequest(final = true)?.let(::launchSave)
        loadGeneration++
        discardEdits = false
        draftToApply = restoredDraft?.takeIf { it.taskId == taskId }
        restoredDraft = null

        // This ViewModel is owned above the conditional detail screen and survives its dismissal.
        // Always restart the session so reopening the same task cannot reuse stale editor state.
        loadJobs.forEach { it.cancel() }
        loadJobs.clear()

        // Reset state for the new task so stale data from the previous task doesn't persist
        preservedLinkHtml = ""
        preservedRoutineHtml = ""
        notesBase = null
        suppressedRawTexts = emptyMap()
        resetSubtaskList()
        _uiState.update {
            it.copy(
                requestedTaskId = taskId,
                followedFromTaskId = 0L,
                switchToTaskId = null,
                task = null,
                originalTask = null,
                repeatPattern = null,
                isLoading = true,
                isDeleted = false,
                error = null,
                showCompleteConfirmation = false,
                parseResult = null,
                suppressedTypes = emptySet(),
                manuallyEditedTypes = emptySet(),
                parserConfig = it.parserConfig.copy(suppressTypes = emptySet()),
                subtasks = emptyList(),
                subtaskMain = emptyList(),
                subtaskRest = emptyList(),
                subtaskDone = null,
                showHiddenDone = false,
                canChangeSubtasks = false,
                canMoveSubtasks = false,
                subtaskArrivals = emptyMap(),
                pendingSubtaskDelete = null,
            )
        }

        collectTask(taskId)
        collectSubtaskSettings(taskId)

        loadJobs += viewModelScope.launch {
            projectRepository.getAll().collect { projects ->
                _uiState.update { it.copy(allProjects = projects).withSubtaskLayout() }
            }
        }

        loadJobs += viewModelScope.launch {
            authManager.inboxProjectId.collect { inboxId ->
                _uiState.update { it.copy(inboxProjectId = inboxId ?: 0L) }
            }
        }

        loadJobs += viewModelScope.launch {
            labelRepository.getAll().collect { labels ->
                _uiState.update { it.copy(allLabels = labels) }
            }
        }

        collectAttachments(taskId)
    }

    /** Follows the stored task [taskId]: its edits from elsewhere, and the server's id once an offline create goes through. */
    private fun collectTask(taskId: Long) {
        repeatPatterns?.let { store ->
            loadJobs += viewModelScope.launch {
                store.patterns.map { it[taskId] }.distinctUntilChanged().collect { pattern ->
                    // A collector of the id the task had offline must not blank the days of the real one.
                    _uiState.update { if (it.requestedTaskId == taskId) it.copy(repeatPattern = pattern) else it }
                }
            }
        }
        loadJobs += viewModelScope.launch {
            taskRepository.getById(taskId).collect { task ->
                if (task != null) {
                    // While one of our own saves of this task is running the stored row changes
                    // under us (optimistic write, server answer, or a rollback if it fails).
                    // Those emissions are echoes of the save, not news: the baseline stays put
                    // until the save finishes, so a failed save leaves the edits marked as unsaved.
                    val ownSaveRunning = (savesInFlight[taskId] ?: 0) > 0
                    takeInSubtasks(task.relatedTasks[RelationKind.SUBTASK].orEmpty())
                    val relations = task.relatedTasks
                        .filterKeys { it in com.rendyhd.vicu.util.RelationKind.DISPLAYABLE }
                        .filterValues { it.isNotEmpty() }
                    val split = DescriptionHtml.splitForEditor(task.description)
                    val displayDesc = ImageTokens.buildValue(split.htmlBody, split.imageRefs)
                    val incoming = task.copy(description = displayDesc)
                    _uiState.update { state ->
                        // Embedded note/page links are not editable here. Always adopt their newest
                        // server value, even when the visible description has a local draft.
                        preservedLinkHtml = split.linkHtml
                        preservedRoutineHtml = split.routineHtml
                        val draft = draftToApply?.takeIf { state.task == null }
                        draftToApply = null
                        // Notes changed on another device while the draft has unsaved notes are not
                        // asked about: the draft keeps the notes it started from as its base, and the
                        // save keeps both versions.
                        val unsavedNotes = state.task != null && state.originalTask != null &&
                            state.task.description != state.originalTask.description
                        when {
                            draft != null && draft.edited.description != draft.base.description ->
                                notesBase = storedDescription(draft.base.description)
                            state.task == null || state.originalTask == null -> notesBase = task.description
                            // The save in flight sets it from the server's answer.
                            ownSaveRunning -> Unit
                            !unsavedNotes -> notesBase = task.description
                        }
                        val merged = if (state.task == null || state.originalTask == null) {
                            draft?.let { applyDraft(it, incoming) } ?: incoming
                        } else {
                            reconcileTaskEditor(state.task, state.originalTask, incoming)
                        }
                        state.copy(
                            task = merged,
                            originalTask = if (ownSaveRunning) state.originalTask ?: incoming else incoming,
                            relations = relations,
                            isLoading = false,
                            parseResult = if (draft != null) {
                                merged.title.takeIf(String::isNotBlank)?.let { parseTitle(it, state.parserConfig, state.proCapture) }
                            } else {
                                state.parseResult
                            },
                            manuallyEditedTypes = if (draft != null) {
                                TokenType.entries.filter { it.name in draft.manuallyEditedTypes }.toSet()
                            } else {
                                state.manuallyEditedTypes
                            },
                        ).withSubtaskLayout()
                    }
                } else if (!followRealId(taskId)) {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    private fun collectAttachments(taskId: Long) {
        loadJobs += viewModelScope.launch {
            combine(attachmentRepository.getByTaskId(taskId), uploadsInFlight) { attachments, flights ->
                attachments to flights.filter { it.taskId == taskId }
            }.collect { (attachments, flights) ->
                // An upload's row goes once its attachment is listed, so the file stays in one place.
                val shown = flights.filter { it.attachmentId == null && !it.landedIn(attachments) }
                _uiState.update { it.copy(attachments = attachments, uploadingFiles = shown) }
                val done = flights.filter { it.attachmentId != null && it.landedIn(attachments) }.map { it.key }.toSet()
                if (done.isNotEmpty()) uploadsInFlight.update { list -> list.filterNot { it.key in done } }
            }
        }
        loadJobs += viewModelScope.launch {
            attachmentRepository.waitingUploads(taskId).collect { waiting ->
                _uiState.update { it.copy(waitingUploads = waiting) }
            }
        }

        loadJobs += viewModelScope.launch {
            attachmentRepository.refreshForTask(taskId)
        }
    }

    /**
     * When the temporary id [tempId] this editor shows has become a server id (its offline create
     * went through: the row was replaced), the editor moves to that id instead of losing the task.
     */
    private suspend fun followRealId(tempId: Long): Boolean {
        if (tempId >= 0 || _uiState.value.requestedTaskId != tempId) return false
        val realId = tempIds?.realIdFor(tempId) ?: return false
        _uiState.update { state ->
            state.copy(
                requestedTaskId = realId,
                followedFromTaskId = tempId,
                task = state.task?.copy(id = realId),
                originalTask = state.originalTask?.copy(id = realId),
            )
        }
        collectTask(realId)
        collectSubtaskSettings(realId)
        collectAttachments(realId)
        return true
    }

    fun updateTitle(rawTitle: String) {
        // A title is one line, whatever the keyboard or a paste delivered.
        val title = rawTitle.withoutLineBreaks()
        _uiState.update { state ->
            val activeSuppressed = state.suppressedTypes.filter { type ->
                val texts = suppressedRawTexts[type] ?: return@filter false
                texts.any { title.contains(it) }
            }.toSet()
            if (activeSuppressed != state.suppressedTypes) {
                suppressedRawTexts = suppressedRawTexts.filterKeys { it in activeSuppressed }
            }

            val config = state.parserConfig.copy(suppressTypes = activeSuppressed)
            state.copy(
                task = state.task?.copy(title = title),
                parseResult = title.takeIf(String::isNotBlank)?.let { parseTitle(it, config, state.proCapture) },
                suppressedTypes = activeSuppressed,
                parserConfig = config,
            )
        }
        scheduleAutosave()
    }

    fun suppressType(type: TokenType) {
        _uiState.update { state ->
            val result = state.parseResult ?: return@update state
            suppressedRawTexts = suppressedRawTexts + (
                type to result.tokens.filter { it.type == type }.map { it.raw }
            )
            val newSuppressed = state.suppressedTypes + type
            val config = state.parserConfig.copy(suppressTypes = newSuppressed)
            state.copy(
                parseResult = state.task?.title?.takeIf(String::isNotBlank)?.let {
                    parseTitle(it, config, state.proCapture)
                },
                suppressedTypes = newSuppressed,
                parserConfig = config,
            )
        }
    }

    fun updateDescription(description: String) {
        _uiState.update { it.copy(task = it.task?.copy(description = description)) }
        scheduleAutosave()
    }

    fun setDueDate(dueDate: String) {
        _uiState.update {
            it.copy(
                task = it.task?.copy(dueDate = dueDate),
                manuallyEditedTypes = it.manuallyEditedTypes + TokenType.DATE,
            )
        }
        scheduleAutosave()
    }

    /**
     * A quick move of the editor: the due date goes to [choice]'s day with its time of day kept, and
     * the app snackbar offers Undo. Undo puts the previous due date back, in the stored task when the
     * editor has moved on to another task or closed.
     */
    fun moveDue(choice: WhenQuickChoice) {
        val task = _uiState.value.task ?: return
        setDueDate(movedDue(task.dueDate, choice.date, dayClock.day.value.zone))
        appMessages.post(quickMoveMessage(choice), UiText.Res(Res.string.common_undo)) { restoreDue(task) }
    }

    /** Back to [before]: its due date and the block, which followed the due date (contract 16.3). */
    private fun restoreDue(before: Task) {
        fun Task.restored() = copy(
            dueDate = before.dueDate,
            startDate = before.startDate,
            endDate = before.endDate,
            reminders = before.reminders,
        )
        if (_uiState.value.task?.id == before.id) {
            _uiState.update {
                it.copy(task = it.task?.restored(), manuallyEditedTypes = it.manuallyEditedTypes + TokenType.DATE)
            }
            scheduleAutosave()
            return
        }
        viewModelScope.launch {
            val stored = taskRepository.getById(before.id).first() ?: return@launch
            appMessages.postIfRefused(taskRepository.update(stored.restored()), Res.string.refused_undo_move)
        }
    }

    fun clearDueDate() {
        _uiState.update {
            it.copy(
                task = it.task?.copy(dueDate = Constants.NULL_DATE_STRING),
                manuallyEditedTypes = it.manuallyEditedTypes + TokenType.DATE,
            )
        }
        scheduleAutosave()
    }

    fun setPriority(value: Int) {
        _uiState.update {
            it.copy(
                task = it.task?.copy(priority = value.coerceIn(0, 4)),
                manuallyEditedTypes = it.manuallyEditedTypes + TokenType.PRIORITY,
            )
        }
        scheduleAutosave()
    }

    /**
     * Pro's start date (contract 21.3): that day's local midnight, or none. Only offered while the
     * task has no time block, which holds the start itself.
     */
    fun setStartDate(day: kotlinx.datetime.LocalDate?) {
        val zone = dayClock.day.value.zone
        _uiState.update { state ->
            state.copy(
                task = state.task?.copy(
                    startDate = day?.let { com.rendyhd.vicu.util.pro.StartDates.dateOnlyStart(it, zone).toString() }
                        ?: Constants.NULL_DATE_STRING,
                ),
                manuallyEditedTypes = state.manuallyEditedTypes + TokenType.START,
            )
        }
        scheduleAutosave()
    }

    /** Pro's flag (contract 21.4): `is_favorite`, written as its own change of the task. */
    fun setFlag(flagged: Boolean) {
        _uiState.update {
            it.copy(
                task = it.task?.copy(isFavorite = flagged),
                manuallyEditedTypes = it.manuallyEditedTypes + TokenType.FLAG,
            )
        }
        scheduleAutosave()
    }

    /** Records that the user edited a Pro field with its sheet so title shortcuts won't overwrite it. */
    fun markManuallyEdited(type: TokenType) {
        _uiState.update { it.copy(manuallyEditedTypes = it.manuallyEditedTypes + type) }
    }

    /**
     * Persists a picker choice on dismiss and prevents title NLP from overriding it. Set days move
     * the due date to the first of them; the days themselves are stored at once, beside the task.
     */
    fun setRecurrence(change: RecurrenceChange) {
        val taskId = _uiState.value.task?.id ?: return
        val recurrence = change.value
        _uiState.update {
            it.copy(
                task = it.task?.copy(
                    repeatAfter = recurrence.repeatAfter,
                    repeatMode = recurrence.repeatMode,
                    dueDate = change.dueDate ?: it.task.dueDate,
                ),
                repeatPattern = recurrence.pattern,
                manuallyEditedTypes = it.manuallyEditedTypes + setOfNotNull(
                    TokenType.RECURRENCE,
                    TokenType.DATE.takeIf { change.dueDate != null },
                ),
            )
        }
        viewModelScope.launch { repeatPatterns?.set(taskId, recurrence.pattern) }
        scheduleAutosave()
    }

    fun setProject(projectId: Long) {
        _uiState.update {
            it.copy(
                task = it.task?.copy(projectId = projectId),
                manuallyEditedTypes = it.manuallyEditedTypes + TokenType.PROJECT,
            )
        }
        scheduleAutosave()
    }

    fun addLabel(labelId: Long) {
        val current = _uiState.value.task ?: return
        if (current.labels.any { it.id == labelId }) return
        // Optimistically reflect the label so the picker checkbox + chips update immediately,
        // without waiting for the server round-trip and Room re-emission (issue #6).
        val label = _uiState.value.allLabels.find { it.id == labelId }
        if (label != null) {
            _uiState.update { st ->
                val t = st.task ?: return@update st
                st.copy(task = t.copy(labels = t.labels + label))
            }
        }
        viewModelScope.launch {
            when (val result = labelRepository.addToTask(current.id, labelId)) {
                is NetworkResult.Error -> _uiState.update { st ->
                    // Roll back the optimistic add and surface the failure.
                    val t = st.task ?: return@update st.copy(error = result.shown)
                    st.copy(
                        task = t.copy(labels = t.labels.filterNot { it.id == labelId }),
                        error = result.shown,
                    )
                }
                else -> {}
            }
        }
    }

    fun removeLabel(labelId: Long) {
        val current = _uiState.value.task ?: return
        val removed = current.labels.find { it.id == labelId } ?: return
        // Optimistic remove.
        _uiState.update { st ->
            val t = st.task ?: return@update st
            st.copy(task = t.copy(labels = t.labels.filterNot { it.id == labelId }))
        }
        viewModelScope.launch {
            when (val result = labelRepository.removeFromTask(current.id, labelId)) {
                is NetworkResult.Error -> _uiState.update { st ->
                    // Roll back the optimistic remove and surface the failure.
                    val t = st.task ?: return@update st.copy(error = result.shown)
                    val restored = if (t.labels.none { it.id == labelId }) t.labels + removed else t.labels
                    st.copy(task = t.copy(labels = restored), error = result.shown)
                }
                else -> {}
            }
        }
    }

    fun createAndAddLabel(name: String, hexColor: String) {
        val task = _uiState.value.task ?: return
        viewModelScope.launch {
            val label = Label(id = 0, title = name, hexColor = hexColor)
            when (val result = labelRepository.create(label)) {
                is NetworkResult.Success -> {
                    labelRepository.addToTask(task.id, result.data.id)
                }
                is NetworkResult.Error -> _uiState.update { it.copy(error = result.shown) }
                else -> {}
            }
        }
    }

    fun addReminder(reminder: TaskReminder) {
        _uiState.update {
            it.copy(task = it.task?.copy(reminders = it.task.reminders + reminder))
        }
        scheduleAutosave()
    }

    fun removeReminder(index: Int) {
        _uiState.update {
            val updated = it.task?.reminders?.toMutableList()?.apply { removeAt(index) } ?: emptyList()
            it.copy(task = it.task?.copy(reminders = updated))
        }
        scheduleAutosave()
    }

    fun editReminder(index: Int, reminder: TaskReminder) {
        _uiState.update {
            val updated = it.task?.reminders?.toMutableList()?.apply { set(index, reminder) } ?: emptyList()
            it.copy(task = it.task?.copy(reminders = updated))
        }
        scheduleAutosave()
    }

    fun createSubtask(title: String) {
        val task = _uiState.value.task ?: return
        if (title.isBlank()) return

        viewModelScope.launch {
            val subtask = Task(
                id = 0,
                title = title,
                projectId = task.projectId,
            ).let { workMode?.forNewTask(it) ?: it }
            when (val result = taskRepository.createSubtask(task.id, subtask)) {
                is NetworkResult.Error -> _uiState.update { it.copy(error = result.shown) }
                else -> {}
            }
        }
    }

    fun addRelation(otherTaskId: Long, relationKind: String) {
        val task = _uiState.value.task ?: return
        if (RelationPicking.refusal(task, otherTaskId, relationKind) != null) return
        val write = RelationPicking.write(task.id, relationKind, otherTaskId)
        viewModelScope.launch {
            when (val result = taskRepository.createRelation(write.taskId, write.otherId, write.kind)) {
                is NetworkResult.Error -> _uiState.update { it.copy(error = result.shown) }
                else -> {}
            }
        }
    }

    fun removeRelation(relationKind: String, otherTaskId: Long) {
        val task = _uiState.value.task ?: return
        val write = RelationPicking.write(task.id, relationKind, otherTaskId)
        viewModelScope.launch {
            when (val result = taskRepository.deleteRelation(write.taskId, write.kind, write.otherId)) {
                is NetworkResult.Error -> _uiState.update { it.copy(error = result.shown) }
                else -> {}
            }
        }
    }

    /** Whether the editor offers "Make subtask of..." and "Remove from parent". */
    val canAttachSubtask: Boolean get() = subtaskAttacher != null

    /** Puts the open task under [parentId] (cross-app semantics 24.1); the snackbar says so, with Undo. */
    fun attachTo(parentId: Long) {
        val task = _uiState.value.task ?: return
        subtaskAttacher?.attachInBackground(listOf(task.id), parentId)
    }

    /** "Remove from parent" (24.4): the open task leaves [parentId] and stays where it is. */
    fun removeFromParent(parentId: Long) {
        val task = _uiState.value.task ?: return
        subtaskAttacher?.detachInBackground(task.id, parentId)
    }

    fun setRelationSearchQuery(q: String) {
        _relationSearchQuery.value = q
    }

    /**
     * The checkbox of the open task. Completing a task that still has unfinished subtasks asks
     * first, because completing it completes them too (the same question the lists ask).
     */
    fun requestToggleDone() {
        val task = _uiState.value.task ?: return
        if (!task.done && task.unfinishedDescendants().isNotEmpty()) {
            _uiState.update { it.copy(showCompleteConfirmation = true) }
        } else {
            toggleDone()
        }
    }

    fun confirmCompletion() {
        _uiState.update { it.copy(showCompleteConfirmation = false) }
        toggleDone()
    }

    fun dismissCompletion() {
        _uiState.update { it.copy(showCompleteConfirmation = false) }
    }

    /**
     * Completes or reopens the open task through the repository, not through the editor's save:
     * completion has its own path (subtasks, repeating tasks, queueing). Edits typed so far are
     * saved first and waited for, so a save cannot answer after the completion with the old state.
     * The editor and its baseline both move to the new state at once, so the change is not an
     * unsaved edit that a later save would send a second time.
     */
    private fun toggleDone() {
        val task = _uiState.value.task ?: return
        val target = !task.done
        val generation = loadGeneration
        viewModelScope.launch {
            saveIfChanged(final = false)
            _uiState.first { !it.isSaving }
            if (generation != loadGeneration) return@launch
            setEditorDone(target)
            val result = taskRepository.setDone(task.id, target)
            if (result is NetworkResult.Error) {
                if (generation == loadGeneration) setEditorDone(!target)
                _uiState.update { it.copy(error = result.shown) }
            }
        }
    }

    private fun setEditorDone(done: Boolean) {
        _uiState.update {
            it.copy(
                task = it.task?.copy(done = done),
                originalTask = it.originalTask?.copy(done = done),
            )
        }
    }

    fun requestToggleSubtaskDone(subtask: Task) {
        if (!subtask.done && subtask.unfinishedDescendants().isNotEmpty()) {
            _uiState.update { it.copy(pendingSubtaskCompletion = subtask) }
        } else {
            toggleSubtaskDone(subtask)
        }
    }

    fun confirmSubtaskCompletion() {
        val subtask = _uiState.value.pendingSubtaskCompletion ?: return
        _uiState.update { it.copy(pendingSubtaskCompletion = null) }
        toggleSubtaskDone(subtask)
    }

    fun dismissSubtaskCompletion() {
        _uiState.update { it.copy(pendingSubtaskCompletion = null) }
    }

    private fun toggleSubtaskDone(subtask: Task) {
        val parentId = _uiState.value.task?.id ?: return
        val target = !subtask.done
        // Optimistically flip the checkbox so it responds instantly; the repository also flips
        // the parent's cached relatedTasks, so the Room re-emission reconciles to the same state.
        takeInSubtasks(rawSubtasks.map { if (it.id == subtask.id) it.copy(done = target) else it })
        _uiState.update { st ->
            st.copy(
                relations = st.relations.mapValues { (_, list) ->
                    list.map { if (it.id == subtask.id) it.copy(done = target) else it }
                },
            ).withSubtaskLayout()
        }
        viewModelScope.launch {
            when (val result = taskRepository.toggleSubtaskDone(parentId, subtask)) {
                is NetworkResult.Error -> _uiState.update { it.copy(error = result.shown) }
                else -> {}
            }
        }
    }

    fun uploadAttachment(uriString: String) {
        val task = _uiState.value.task ?: return
        val key = ++uploadKeys
        viewModelScope.launch {
            val result = try {
                attachmentRepository.attachPicked(task.id, uriString) { fileName, size ->
                    val known = _uiState.value.attachments.mapTo(HashSet()) { it.id }
                    uploadsInFlight.update { it + UploadingFile(key, task.id, fileName, size, uriString, known) }
                }.also { if (it is AttachResult.Uploaded) landed(key, it.attachment.id) }
            } finally {
                // A finished upload stays (hidden) until its attachment is listed; anything else goes now.
                uploadsInFlight.update { list -> list.filterNot { it.key == key && it.attachmentId == null } }
            }
            // Posted to the app-wide snackbar: the editor may have been closed by now.
            when (result) {
                is AttachResult.Refused -> appMessages.post(result.shown)
                is AttachResult.Queued -> appMessages.post(WaitingUploadText.queued(result.fileName))
                is AttachResult.Uploaded -> announceAttached(result.attachment.fileName)
            }
        }
    }

    /**
     * Notes the attachment an upload made; the collector keeps the upload's row out of sight from
     * now on and lets it go once the attachment is listed.
     */
    private fun landed(key: Long, attachmentId: Long) {
        uploadsInFlight.update { list -> list.map { if (it.key == key) it.copy(attachmentId = attachmentId) else it } }
    }

    /** Tells a screen reader that [fileName] is attached, for a few seconds. */
    private fun announceAttached(fileName: String) {
        val notice = UiText.Res(Res.string.editor_attached, fileName)
        _uiState.update { it.copy(uploadNotice = notice) }
        viewModelScope.launch {
            delay(UPLOAD_NOTICE_MS)
            _uiState.update { if (it.uploadNotice == notice) it.copy(uploadNotice = null) else it }
        }
    }

    /** Removes a file that waits to upload (or was refused), with Undo. */
    fun removeWaitingUpload(id: Long) {
        viewModelScope.launch {
            val removed = attachmentRepository.removeWaiting(id) ?: return@launch
            appMessages.post(UiText.Res(Res.string.editor_waiting_removed, removed.fileName), UiText.Res(Res.string.common_undo)) {
                viewModelScope.launch {
                    if (!attachmentRepository.restoreWaiting(removed)) {
                        appMessages.post(UiText.Res(Res.string.editor_waiting_gone, removed.fileName))
                    }
                }
            }
        }
    }

    /** Sends a refused upload again. */
    fun retryWaitingUpload(id: Long) {
        viewModelScope.launch { attachmentRepository.retryWaiting(id) }
    }

    fun addImageAttachment(uriString: String) {
        val taskIdSnapshot = _uiState.value.task?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingImage = true) }
            when (val result = attachmentRepository.attachPicked(taskIdSnapshot, uriString, intoNotes = true)) {
                is AttachResult.Uploaded -> {
                    // Read the LATEST description inside .update so keystrokes typed
                    // during the upload aren't dropped by a pre-launch snapshot.
                    _uiState.update { current ->
                        val latestDesc = current.task?.description ?: ""
                        val newDesc = ImageTokens.appendImageToken(latestDesc, result.attachment.id)
                        current.copy(
                            task = current.task?.copy(description = newDesc),
                            isUploadingImage = false,
                        )
                    }
                    // Persist immediately so a token added mid-session survives a
                    // process kill before the sheet's onDispose save fires.
                    saveIfChanged(final = false)
                }
                is AttachResult.Refused -> {
                    _uiState.update { it.copy(isUploadingImage = false) }
                    appMessages.post(result.shown)
                }
                is AttachResult.Queued -> {
                    _uiState.update { it.copy(isUploadingImage = false) }
                    appMessages.post(WaitingUploadText.queued(result.fileName))
                }
            }
        }
    }

    /**
     * Deletes an attachment. The row is hidden while the server is asked and comes back if it
     * refuses (the cached row is only removed after the server agrees), so nothing is lost on
     * a failure. The screen asks the user to confirm before calling this.
     */
    fun deleteAttachment(attachmentId: Long) {
        val task = _uiState.value.task ?: return
        if (attachmentId in _uiState.value.deletingAttachmentIds) return
        _uiState.update { it.copy(deletingAttachmentIds = it.deletingAttachmentIds + attachmentId) }
        viewModelScope.launch {
            val result = attachmentRepository.delete(task.id, attachmentId)
            _uiState.update { it.copy(deletingAttachmentIds = it.deletingAttachmentIds - attachmentId) }
            if (result is NetworkResult.Error) {
                appMessages.post(UiText.Res(Res.string.editor_attachment_delete_failed, result.shown))
            }
        }
    }

    /** Downloads the attachment to the app cache and opens it in another app. */
    fun openAttachment(attachment: Attachment) {
        withCachedAttachment(attachment) { path -> platformFiles.openFile(path, attachment.mimeType) }
    }

    /** Downloads the attachment to the app cache and offers it to other apps. */
    fun shareAttachment(attachment: Attachment, report: ((UiText) -> Unit)? = null) {
        withCachedAttachment(attachment, report) { path -> platformFiles.shareFile(path, attachment.mimeType) }
    }

    /** Downloads the attachment and saves a copy where the user keeps files (Downloads; Files on iOS). */
    fun saveAttachment(attachment: Attachment, report: ((UiText) -> Unit)? = null) {
        withCachedAttachment(attachment, report) { path -> platformFiles.saveFile(path, attachment.fileName, attachment.mimeType) }
    }

    /** What there is to say goes to [report] when given (the image viewer covers the snackbar). */
    private fun withCachedAttachment(
        attachment: Attachment,
        report: ((UiText) -> Unit)? = null,
        present: suspend (String) -> UiText?,
    ) {
        if (attachment.id in _uiState.value.downloadingAttachmentIds) return
        _uiState.update { it.copy(downloadingAttachmentIds = it.downloadingAttachmentIds + attachment.id) }
        viewModelScope.launch {
            val result = attachmentRepository.downloadToCache(attachment)
            _uiState.update { it.copy(downloadingAttachmentIds = it.downloadingAttachmentIds - attachment.id) }
            val message = when (result) {
                is NetworkResult.Success -> present(result.data)
                is NetworkResult.Error -> UiText.Res(Res.string.attachment_download_failed, attachment.fileName, result.shown)
                else -> null
            } ?: return@launch
            if (report != null) report(message) else appMessages.post(message)
        }
    }

    fun showDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = true) }
    }

    /**
     * Entry point for the trash button. A task with descendants always gets the
     * structural choice dialog, even when ordinary delete confirmations are disabled.
     */
    fun requestDeleteTask() {
        viewModelScope.launch {
            val prefs = behaviorPrefsStore.getPrefs().first()
            if (_uiState.value.subtasks.isNotEmpty() || prefs.confirmBeforeDelete) {
                _uiState.update { it.copy(showDeleteConfirmation = true) }
            } else {
                deleteTask()
            }
        }
    }

    /**
     * Duplicate in the editor's menu (semantics 15): the edits are saved first, then the copy is
     * made from the saved task and opened here, since a copy is usually made to be changed.
     * The screen opens the copy ([TaskDetailUiState.switchToTaskId]), as it does a subtask: the host
     * shows the editor only for the task id it holds, so a task loaded behind its back made the
     * editor disappear. When the editor was closed or went to another task meanwhile, it stays
     * that way and the message offers Open.
     */
    fun duplicateTask() {
        val duplicator = taskDuplicator ?: return
        val id = _uiState.value.task?.id ?: return
        saveIfChanged()
        viewModelScope.launch {
            // Saves run one at a time under this lock; taking it waits for the one just started.
            saveMutex.withLock { }
            val source = taskRepository.getByIds(setOf(id)).firstOrNull() ?: _uiState.value.task ?: return@launch
            when (val result = duplicator.duplicate(source)) {
                is NetworkResult.Success -> {
                    val copy = result.data
                    val shown = isShown(id)
                    if (shown) _uiState.update { it.copy(switchToTaskId = copy.copy.id) }
                    appMessages.post(
                        when {
                            !copy.complete -> UiText.Res(Res.string.editor_duplicated_partial)
                            shown -> UiText.Res(Res.string.editor_duplicated)
                            else -> UiText.Res(Res.string.selection_duplicated_one, copy.copy.title)
                        },
                        UiText.Res(Res.string.common_undo),
                        openTaskId = copy.copy.id.takeUnless { shown },
                    ) { undoDuplicate(copy, source.id) }
                }
                is NetworkResult.Error -> appMessages.post(UiText.Res(Res.string.editor_duplicate_failed, result.shown))
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Undo of [duplicateTask] (issue 97): the copy and its copied subtasks are deleted, and when
     * the editor still shows the copy it goes back to the original ([originalId]).
     */
    private fun undoDuplicate(copy: Duplicated, originalId: Long) {
        val duplicator = taskDuplicator ?: return
        viewModelScope.launch {
            if (isShown(copy.copy.id)) {
                // Edits of the copy must not be saved back while it is being deleted.
                discardEdits = true
                autosaveJob?.cancel()
                _uiState.update { it.copy(switchToTaskId = originalId) }
            }
            appMessages.postIfRefused(duplicator.remove(listOf(copy)), Res.string.refused_undo_duplicate)
        }
    }

    /** Whether the open editor shows [taskId], also when that temporary id has become a server id since. */
    private suspend fun isShown(taskId: Long): Boolean {
        val realId = if (taskId < 0L) tempIds?.realIdFor(taskId) else null
        val shownId = _uiState.value.requestedTaskId
        return editorOpen && (shownId == taskId || shownId == realId)
    }

    /**
     * Save as template (section 18.1): the edits are saved first, then the saved task is taken as
     * it is, at once. [onEdit] is the Edit action of the answer.
     */
    fun saveAsTemplate(onEdit: (String) -> Unit) {
        val store = templateStore ?: return
        val id = _uiState.value.task?.id ?: return
        saveIfChanged()
        viewModelScope.launch {
            saveMutex.withLock { }
            val source = taskRepository.getByIds(setOf(id)).firstOrNull() ?: _uiState.value.task ?: return@launch
            val template = store.saveFrom(source)
            if (template == null) {
                appMessages.post(UiText.Res(Res.string.editor_template_too_long))
            } else {
                appMessages.post(UiText.Res(Res.string.editor_template_saved), UiText.Res(Res.string.common_edit)) { onEdit(template.id) }
            }
        }
    }

    // ---- Subtask lists (docs/cross-app-semantics-v1.md section 19) ----------------------------

    /** The subtasks in the server's order (`related_tasks.subtask`), as last stored. */
    private var rawSubtasks: List<Task> = emptyList()

    /** The last read of the order view; null until one succeeded for this showing. */
    private var positionsRead: SubtaskPositionsRead? = null

    /** The account's settings of this list (version 1 order, done subtasks). */
    private var listSettings = SubtaskListSettings()

    /** Subtasks that became done while the list is on screen: they keep their place (19.2). */
    private var heldDone: Set<Long> = emptySet()

    /** Every subtask this showing has seen; null until the first stored value. */
    private var seenSubtaskIds: Set<Long>? = null

    /** Subtasks that first appeared while the editor was open (19.5). */
    private var arrivedSubtaskIds: Set<Long> = emptySet()

    private var subtaskDragging = false

    /** The subtask being dragged and the list as it was shown when the drag started. */
    private var dragId: Long? = null
    private var dragBefore: List<SubtaskOrder.ShownSubtask> = emptyList()

    /** New orders being written; reads wait so they cannot bring the old order back. */
    private var orderWrites = 0
    private val orderWriteMutex = Mutex()

    private fun resetSubtaskList() {
        rawSubtasks = emptyList()
        positionsRead = null
        listSettings = SubtaskListSettings()
        heldDone = emptySet()
        seenSubtaskIds = null
        arrivedSubtaskIds = emptySet()
        subtaskDragging = false
        dragId = null
        dragBefore = emptyList()
    }

    /** Follows the account's settings of [taskId]'s list, and reads its order again when a new subtask was placed. */
    private fun collectSubtaskSettings(taskId: Long) {
        subtaskPlacer?.let { placer ->
            loadJobs += viewModelScope.launch {
                placer.placed.collect { parentId -> if (parentId == _uiState.value.task?.id) readSubtaskPositions() }
            }
        }
        val prefs = subtaskOrders ?: return
        loadJobs += viewModelScope.launch {
            prefs.settingsOf(taskId).collect { settings ->
                listSettings = settings
                _uiState.update { it.withSubtaskLayout() }
            }
        }
    }

    /**
     * The stored subtasks [incoming] (server order). A subtask that became done keeps its place
     * until the list is opened again; one that was reopened goes back at once. A subtask not seen
     * before arrived while the list was on screen.
     */
    private fun takeInSubtasks(incoming: List<Task>) {
        val before = rawSubtasks.associateBy { it.id }
        val seen = seenSubtaskIds
        if (seen != null) {
            val stillDone = incoming.filter { it.done }.mapTo(mutableSetOf()) { it.id }
            val newlyDone = incoming.filter { subtask -> subtask.done && before[subtask.id]?.done == false }.map { it.id }
            heldDone = heldDone.filterTo(mutableSetOf()) { it in stillDone } + newlyDone
            arrivedSubtaskIds = arrivedSubtaskIds + incoming.map { it.id }.filter { it > 0L && it !in seen }
        }
        seenSubtaskIds = (seen ?: emptySet()) + incoming.map { it.id }
        rawSubtasks = incoming
    }

    /** The project whose order view orders the list: the parent's, as stored. */
    private fun TaskDetailUiState.parentProjectId(): Long = (originalTask ?: task)?.projectId ?: 0L

    private fun TaskDetailUiState.positionOf(subtask: Task): Double? =
        if (subtask.projectId == parentProjectId()) positionsRead?.positions?.get(subtask.id) else null

    /**
     * This state with the subtasks ordered and laid out from what is known now. A list being
     * dragged stays where the finger put it.
     */
    private fun TaskDetailUiState.withSubtaskLayout(): TaskDetailUiState {
        val parent = originalTask ?: task
        val project = allProjects.firstOrNull { it.id == parent?.projectId }
        val permission = Collaboration.effectivePermission(project?.maxPermission?.takeIf { it >= 0 }, project?.isArchived == true)
        val canChange = parent != null && parent.id > 0L && permission >= Permission.WRITE
        val creators = positionsRead?.creators.orEmpty()
        val arrivals = arrivedSubtaskIds.mapNotNull { id -> creators[id]?.let { id to it } }.toMap()
        if (subtaskDragging) return copy(canChangeSubtasks = canChange, subtaskArrivals = arrivals)
        val ordered = SubtaskOrder.orderSubtasks(rawSubtasks, { positionOf(it) }, listSettings.legacyOrder) { it.id }
        val layout = SubtaskOrder.doneLayout(ordered.map { SubtaskOrder.DoneItem(it.id, it.done) }, listSettings.done, heldDone)
        val byId = ordered.associateBy { it.id }
        val canMove = canChange && subtaskPositions != null && positionsRead?.viewId != null &&
            ordered.size > 1 && ordered.all { it.id > 0L }
        return copy(
            subtasks = ordered,
            subtaskMain = layout.main.mapNotNull(byId::get),
            subtaskRest = layout.rest.mapNotNull(byId::get),
            subtaskDone = listSettings.done,
            canChangeSubtasks = canChange,
            canMoveSubtasks = canMove,
            subtaskArrivals = arrivals,
        )
    }

    /** The list as it is shown, in order: the main rows, then the done ones after them. */
    private fun TaskDetailUiState.shownSubtasks(): List<SubtaskOrder.ShownSubtask> =
        (subtaskMain + subtaskRest).map { it.shown(this) }

    private fun Task.shown(state: TaskDetailUiState) = SubtaskOrder.ShownSubtask(
        id = id,
        position = state.positionOf(this),
        elsewhere = projectId != state.parentProjectId(),
        title = title,
        done = done,
    )

    fun onSubtaskDragStarted(id: Long) {
        val state = _uiState.value
        if (!state.canMoveSubtasks) return
        dragId = id
        dragBefore = state.shownSubtasks()
        subtaskDragging = true
    }

    /** A dragged row passed [toId] in the same part of the list; nothing is written before the finger comes up. */
    fun moveSubtask(fromId: Long, toId: Long) {
        _uiState.update { state ->
            fun List<Task>.moved(): List<Task>? {
                val from = indexOfFirst { it.id == fromId }
                val to = indexOfFirst { it.id == toId }
                if (from < 0 || to < 0) return null
                return toMutableList().apply { add(to, removeAt(from)) }
            }
            state.subtaskMain.moved()?.let { return@update state.copy(subtaskMain = it) }
            state.subtaskRest.moved()?.let { return@update state.copy(subtaskRest = it) }
            state
        }
    }

    fun onSubtaskDragStopped() {
        val id = dragId
        val before = dragBefore
        subtaskDragging = false
        dragId = null
        dragBefore = emptyList()
        val state = _uiState.value
        val to = id?.let { moving -> (state.subtaskMain + state.subtaskRest).indexOfFirst { it.id == moving } } ?: -1
        val plan = id?.let { SubtaskOrder.planSubtaskMove(before, it, to, listSettings.hasLegacyOrder) }
        if (plan == null || plan.writes.isEmpty()) {
            _uiState.update { it.withSubtaskLayout() }
            return
        }
        applyOrderPlan(plan)
    }

    /** The part of the shown list [id] is in (main or the done ones after it), as indices of the whole list. */
    private fun TaskDetailUiState.groupRange(id: Long): IntRange? {
        if (subtaskMain.any { it.id == id }) return subtaskMain.indices
        if (subtaskRest.any { it.id == id }) return subtaskMain.size until subtaskMain.size + subtaskRest.size
        return null
    }

    /** Where Move up (-1), Move down (1), Move to top ([Int.MIN_VALUE]) or bottom ([Int.MAX_VALUE]) takes [id], or null. */
    private fun TaskDetailUiState.moveTarget(id: Long, step: Int): Int? {
        if (!canMoveSubtasks) return null
        val range = groupRange(id) ?: return null
        val from = (subtaskMain + subtaskRest).indexOfFirst { it.id == id }
        val to = when (step) {
            Int.MIN_VALUE -> range.first
            Int.MAX_VALUE -> range.last
            else -> from + step
        }
        return to.takeIf { it in range && it != from }
    }

    /** Whether Move up (-1), Move down (1), Move to top or Move to bottom can take [id] anywhere. */
    fun canMoveSubtask(id: Long, step: Int): Boolean = _uiState.value.moveTarget(id, step) != null

    /** Move up or Move down (TalkBack), Move to top or bottom (the subtask's menu), within its part of the list. */
    fun moveSubtaskBy(id: Long, step: Int) {
        val state = _uiState.value
        val to = state.moveTarget(id, step) ?: return
        val plan = SubtaskOrder.planSubtaskMove(state.shownSubtasks(), id, to, listSettings.hasLegacyOrder) ?: return
        if (plan.writes.isNotEmpty()) applyOrderPlan(plan)
    }

    fun moveSubtaskToTop(id: Long) = moveSubtaskBy(id, MOVE_TO_TOP)

    fun moveSubtaskToBottom(id: Long) = moveSubtaskBy(id, MOVE_TO_BOTTOM)

    /** Sort A to Z (19.1): the list renumbered by title, for everyone. */
    fun sortSubtasksAToZ() {
        val state = _uiState.value
        if (!state.canMoveSubtasks) return
        applyOrderPlan(SubtaskOrder.planSortAZ(state.subtasks.map { it.shown(state) }, SubtaskOrder.titleCompare(), listSettings.hasLegacyOrder))
    }

    /** Done to the end (19.1): open subtasks first, then the done ones, for everyone. */
    fun moveDoneSubtasksToEnd() {
        val state = _uiState.value
        if (!state.canMoveSubtasks) return
        applyOrderPlan(SubtaskOrder.planDoneToEnd(state.subtasks.map { it.shown(state) }, listSettings.hasLegacyOrder))
    }

    /**
     * Shows [plan] at once and writes it, one position at a time with the order view's id; then the
     * version 1 entry is cleared when the plan says so. Refused: the order from before comes back,
     * the snackbar says so, and the server's order is read again (some writes may have arrived).
     */
    private fun applyOrderPlan(plan: SubtaskOrderPlan) {
        val state = _uiState.value
        val parentId = state.task?.id?.takeIf { it > 0L } ?: return
        val read = positionsRead ?: return
        val viewId = read.viewId ?: return
        val remote = subtaskPositions ?: return
        val generation = loadGeneration
        val beforeSettings = listSettings
        positionsRead = read.copy(positions = read.positions + plan.writes.associate { it.id to it.position })
        if (plan.clearLegacy) listSettings = listSettings.copy(legacyOrder = null)
        _uiState.update { it.withSubtaskLayout() }
        orderWrites++
        viewModelScope.launch {
            val written = try {
                orderWriteMutex.withLock { remote.write(viewId, plan.writes) }
            } finally {
                orderWrites--
            }
            if (written && plan.clearLegacy) subtaskOrders?.clearLegacyOrder(parentId)
            if (written || generation != loadGeneration) return@launch
            positionsRead = read
            listSettings = beforeSettings
            _uiState.update { it.withSubtaskLayout() }
            appMessages.post(UiText.Res(Res.string.network_order_not_saved))
            readSubtaskPositions()
        }
    }

    /** Keep done at the end and Hide done (19.2): the account's choice for this list; null is in their place. */
    fun setSubtaskDone(setting: SubtaskDoneSetting?) {
        val prefs = subtaskOrders ?: return
        val taskId = _uiState.value.task?.id?.takeIf { it > 0L } ?: return
        listSettings = listSettings.copy(done = setting)
        _uiState.update { it.copy(showHiddenDone = false).withSubtaskLayout() }
        viewModelScope.launch { prefs.setDone(taskId, setting) }
    }

    /** The "3 done" line of Hide done: the done subtasks show until the editor is left. */
    fun showHiddenDoneSubtasks() {
        _uiState.update { it.copy(showHiddenDone = true) }
    }

    /**
     * Reads the order view's positions of the subtasks in the parent's project ([ids], or those
     * stored now) and orders the list by them. A read that comes back while a row is dragged or a
     * new order is written is dropped.
     */
    private suspend fun readSubtaskPositions(ids: List<Long>? = null) {
        val remote = subtaskPositions ?: return
        val state = _uiState.value
        val parent = (state.originalTask ?: state.task)?.takeIf { it.id > 0L } ?: return
        val generation = loadGeneration
        val asked = ids ?: rawSubtasks.filter { it.projectId == parent.projectId }.map { it.id }
        val read = remote.read(parent.projectId, asked) ?: return
        if (generation != loadGeneration || subtaskDragging || orderWrites > 0) return
        positionsRead = read
        _uiState.update { it.withSubtaskLayout() }
    }

    /**
     * Reads the open task and its subtasks' positions again every 15 s while the caller runs it
     * (the editor, while it is on screen and the app in front; 19.5). The first read is at once.
     * [editorBusy] is true while a field of the editor holds text that is not saved yet.
     */
    suspend fun keepSubtasksFresh(editorBusy: () -> Boolean) {
        if (subtaskPositions == null) return
        _uiState.first { it.task != null && !it.isLoading }
        while (true) {
            refreshSubtaskList(editorBusy())
            delay(SubtaskRefresh.INTERVAL_MS)
        }
    }

    private suspend fun refreshSubtaskList(editorBusy: Boolean) {
        val remote = subtaskPositions ?: return
        val state = _uiState.value
        val parent = state.task?.takeIf { it.id > 0L } ?: return
        val stored = state.originalTask
        val unsaved = editorBusy || state.isSaving || autosaveJob?.isActive == true ||
            (stored != null && (stored.title != parent.title || stored.description != parent.description))
        val tick = SubtaskRefresh.tick(
            dragging = subtaskDragging,
            writingOrder = orderWrites > 0,
            unsavedText = unsaved,
            waitingChanges = remote.hasWaitingChanges(listOf(parent.id) + rawSubtasks.map { it.id }),
            positionsKnown = positionsRead != null,
        )
        when (tick) {
            SubtaskRefresh.Tick.SKIP -> Unit
            SubtaskRefresh.Tick.POSITIONS_ONLY -> readSubtaskPositions()
            SubtaskRefresh.Tick.READ -> {
                val generation = loadGeneration
                remote.refreshTask(parent.id)
                if (generation != loadGeneration) return
                // The subtasks as the read stored them: one that just arrived is asked about at once.
                val fresh = taskRepository.getByIds(setOf(parent.id)).firstOrNull()
                val ids = fresh?.relatedTasks?.get(RelationKind.SUBTASK)
                    ?.filter { it.projectId == parent.projectId }
                    ?.map { it.id }
                readSubtaskPositions(ids)
            }
        }
    }

    /** Duplicate in a subtask's menu (19.4): a copy under the same parent, placed right after the original. */
    fun duplicateSubtask(subtask: Task) {
        val duplicator = taskDuplicator ?: return
        val parentId = _uiState.value.task?.id?.takeIf { it > 0L } ?: return
        viewModelScope.launch {
            val source = taskRepository.getByIds(setOf(subtask.id)).firstOrNull() ?: subtask
            when (val result = duplicator.duplicateAsSubtask(source, parentId)) {
                is NetworkResult.Success -> {
                    val copy = result.data
                    appMessages.post(
                        UiText.Res(if (copy.complete) Res.string.editor_duplicated else Res.string.editor_duplicated_partial),
                        UiText.Res(Res.string.common_undo),
                    ) { viewModelScope.launch { appMessages.postIfRefused(duplicator.remove(listOf(copy)), Res.string.refused_undo_duplicate) } }
                    placeAfter(copy.copy.id, subtask.id)
                }
                is NetworkResult.Error -> appMessages.post(UiText.Res(Res.string.editor_duplicate_failed, result.shown))
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /** Puts the copy [copyId] right after [originalId] once it has a server id and is listed here. */
    private suspend fun placeAfter(copyId: Long, originalId: Long) {
        val generation = loadGeneration
        val realId = withTimeoutOrNull(PLACE_COPY_WAIT_MS) {
            var listed: Long? = null
            while (listed == null) {
                val id = if (copyId > 0L) copyId else tempIds?.realIdFor(copyId)
                if (id != null && rawSubtasks.any { it.id == id }) listed = id else delay(PLACE_COPY_POLL_MS)
            }
            listed
        } ?: return
        if (generation != loadGeneration) return
        val parentId = _uiState.value.task?.id?.takeIf { it > 0L } ?: return
        // Behind the move to the end every new subtask gets; the editor reads the order once it is done.
        subtaskPlacer?.placeAfterInBackground(parentId, realId, originalId)
    }

    /**
     * A held subtask let go over the drop zone (section 24.6): the order from before the drag comes
     * back, nothing of the order is written, and the subtask leaves the parent as Remove from parent does.
     */
    fun onSubtaskDraggedOut(subtask: Task) {
        subtaskDragging = false
        dragId = null
        dragBefore = emptyList()
        _uiState.update { it.withSubtaskLayout() }
        removeSubtaskFromParent(subtask)
    }

    /** Remove from parent in a subtask's menu (section 24.4): it stays where it is, as a task of its own. */
    fun removeSubtaskFromParent(subtask: Task) {
        val parentId = _uiState.value.task?.id ?: return
        subtaskAttacher?.detachInBackground(subtask.id, parentId)
    }

    /** Delete in a subtask's menu: the ordinary delete, asked first by the confirmation setting or when it has subtasks. */
    fun requestDeleteSubtask(subtask: Task) {
        viewModelScope.launch {
            val stored = taskRepository.getByIds(setOf(subtask.id)).firstOrNull() ?: subtask
            val prefs = behaviorPrefsStore.getPrefs().first()
            if (stored.descendantsDepthFirst().isNotEmpty() || prefs.confirmBeforeDelete) {
                _uiState.update { it.copy(pendingSubtaskDelete = stored) }
            } else {
                deleteSubtask(stored, deleteSubtasks = true)
            }
        }
    }

    fun confirmDeleteSubtask(deleteSubtasks: Boolean) {
        val subtask = _uiState.value.pendingSubtaskDelete ?: return
        _uiState.update { it.copy(pendingSubtaskDelete = null) }
        viewModelScope.launch { deleteSubtask(subtask, deleteSubtasks) }
    }

    fun dismissDeleteSubtask() {
        _uiState.update { it.copy(pendingSubtaskDelete = null) }
    }

    private suspend fun deleteSubtask(subtask: Task, deleteSubtasks: Boolean) {
        val result = taskRepository.delete(subtask.id, deleteSubtasks)
        if (result is NetworkResult.Error) _uiState.update { it.copy(error = result.shown) }
    }

    /** The task a template just made: its title is selected when it opens, once. */
    private var selectTitleOf: Long? = null

    fun selectTitleOnOpen(taskId: Long) {
        selectTitleOf = taskId
    }

    fun consumeSelectTitle(taskId: Long): Boolean {
        if (selectTitleOf != taskId) return false
        selectTitleOf = null
        return true
    }

    fun dismissDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = false) }
    }

    fun deleteTask(deleteSubtasks: Boolean = true) {
        val task = _uiState.value.task ?: return
        // Edits of a task that is being deleted must not be saved back (that would resurrect it
        // or fail with "not found" once the screen closes).
        discardEdits = true
        autosaveJob?.cancel()
        // This view model outlives the editor: an answer that comes once another task is open must
        // not close that one.
        val generation = loadGeneration
        viewModelScope.launch {
            _uiState.update { it.copy(showDeleteConfirmation = false) }
            val result = taskRepository.delete(task.id, deleteSubtasks)
            if (generation != loadGeneration) {
                appMessages.postIfRefused(result, Res.string.refused_delete_task)
                return@launch
            }
            when (result) {
                is NetworkResult.Success -> _uiState.update { it.copy(isDeleted = true) }
                is NetworkResult.Error -> {
                    discardEdits = false
                    _uiState.update { it.copy(error = result.shown) }
                }
                else -> {}
            }
        }
    }

    /**
     * Saves the editor's changes now. This is the final save of a session (the screen is
     * stopping or closing, or another task is being opened), so it also applies the title's
     * shortcuts; [final] = false is the quieter variant used while the user may still be typing.
     */
    fun saveIfChanged(final: Boolean = true) {
        autosaveJob?.cancel()
        captureSaveRequest(final)?.let(::launchSave)
    }

    /** Saves once the editor has been idle for [AUTOSAVE_DELAY_MS]; every new edit restarts the wait. */
    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(AUTOSAVE_DELAY_MS)
            captureSaveRequest(final = false)?.let(::launchSave)
        }
    }

    /** Everything a save needs, captured when it is requested so later edits cannot change it. */
    private class SaveRequest(
        val generation: Int,
        /** The editor's task when the save was requested (title as typed). */
        val snapshot: Task,
        /** The task the editor started from. */
        val base: Task,
        /** What is sent to the repository. */
        val toSave: Task,
        val parsedLabelNames: List<String>,
        val allLabels: List<Label>,
        val movedProject: Boolean,
        /** The notes the draft started from, as stored; see [notesBase]. */
        val notesBase: String?,
        val proPromise: JsonObject? = null,
        val proEstimate: Int? = null,
        /** The repeat the title named, whose set days are stored once the save went through. */
        val repeat: RecurrenceValue? = null,
    )

    private class ShortcutOutcome(val result: TaskEditShortcutResult, val hasTokens: Boolean)

    private fun computeShortcuts(
        state: TaskDetailUiState,
        edited: Task,
        original: Task,
    ): ShortcutOutcome = when {
        state.parserConfig.enabled && state.parseResult != null -> ShortcutOutcome(
            result = applyTaskEditShortcuts(
                task = edited,
                parseResult = state.parseResult,
                projects = state.allProjects,
                zone = dayClock.day.value.zone,
                manuallyEditedTypes = state.manuallyEditedTypes,
                pro = state.proCapture,
                knownLabels = state.allLabels,
            ),
            hasTokens = state.parseResult.tokens.isNotEmpty(),
        )
        !state.parserConfig.enabled &&
            state.parserConfig.bangToday &&
            edited.title != original.title &&
            TokenType.DATE !in state.manuallyEditedTypes -> {
            val bang = extractBangToday(edited.title)
            if (bang.dueDate != null) {
                val day = dayClock.day.value
                ShortcutOutcome(
                    result = TaskEditShortcutResult(
                        task = edited.copy(
                            title = bang.title,
                            dueDate = DueDates.bang(day.date, day.zone).toString(),
                        ),
                        labelNames = emptyList(),
                    ),
                    hasTokens = true,
                )
            } else {
                ShortcutOutcome(TaskEditShortcutResult(edited, emptyList()), hasTokens = false)
            }
        }
        else -> ShortcutOutcome(TaskEditShortcutResult(edited, emptyList()), hasTokens = false)
    }

    private fun captureSaveRequest(final: Boolean): SaveRequest? {
        if (discardEdits) return null
        val state = _uiState.value
        if (state.isDeleted) return null
        val edited = state.task ?: return null
        val original = state.originalTask ?: return null

        val shortcuts = computeShortcuts(state, edited, original)

        var task = shortcuts.result.task
        var labelNames = shortcuts.result.labelNames
        var proPromise = shortcuts.result.proPromise
        var proEstimate = shortcuts.result.proEstimate
        var repeat = shortcuts.result.repeat
        var keptTitleMessage: UiText? = null
        if (shortcuts.hasTokens && !final) {
            // The title is probably still being typed: a half-typed "#proj" or "@lab" must not
            // create anything. Everything else is saved now, the title and its shortcuts wait
            // for the final save.
            task = edited.copy(title = original.title)
            labelNames = emptyList()
            proPromise = null
            proEstimate = null
            repeat = null
        } else if (task.title.isBlank()) {
            // Empty, or nothing but shortcuts: the server rejects an empty title. Keep the
            // previous one and drop whatever the shortcut words would have set.
            task = edited.copy(title = original.title)
            labelNames = emptyList()
            proPromise = null
            proEstimate = null
            repeat = null
            if (final) {
                keptTitleMessage = if (edited.title.isBlank()) {
                    UiText.Res(Res.string.editor_title_kept_blank)
                } else {
                    UiText.Res(Res.string.editor_title_kept_shortcuts)
                }
            }
        }

        if (keptTitleMessage != null) {
            appMessages.post(keptTitleMessage)
            _uiState.update { it.copy(task = it.task?.copy(title = original.title), parseResult = null) }
        }

        val parsedLabelNames = labelNames.filterNot { labelName ->
            task.labels.any { it.title.equals(labelName, ignoreCase = true) }
        }
        val hasProLedger = proPromise != null || proEstimate != null
        // "every weekday" typed on a task that repeats daily changes only the set days.
        val newDays = repeat != null && repeat.pattern != RepeatPatterns.of(state.repeatPattern, original)
        if (task == original && parsedLabelNames.isEmpty() && !hasProLedger && !newDays) return null

        // Re-append preserved link HTML before saving. task.description already
        // contains the rich-text HTML body + [[image:N]] tokens; link metadata
        // is stored separately and stitched back here.
        val toSave = task.copy(description = storedDescription(task.description))
        // The same content is already on its way (a stop save right after an autosave, or
        // leaving the screen while one runs): do not send it twice.
        if ((savesInFlight[toSave.id] ?: 0) > 0 && inFlightPayload[toSave.id] == toSave && parsedLabelNames.isEmpty() && !hasProLedger && !newDays) {
            return null
        }
        Logger.d(TAG, "saveIfChanged(final=$final): task has changes, saving...")
        return SaveRequest(
            generation = loadGeneration,
            snapshot = edited,
            base = original,
            toSave = toSave,
            parsedLabelNames = parsedLabelNames,
            allLabels = state.allLabels,
            movedProject = task.projectId != original.projectId,
            notesBase = notesBase,
            proPromise = proPromise,
            proEstimate = proEstimate,
            repeat = repeat,
        )
    }

    /** The editor's notes ([display]: the body and its image tokens) as stored, with the link and routine HTML put back. */
    private fun storedDescription(display: String): String {
        val (bodyHtml, imageRefs) = ImageTokens.parseValue(display)
        return DescriptionHtml.merge(bodyHtml, imageRefs, preservedLinkHtml, preservedRoutineHtml)
    }

    private fun launchSave(request: SaveRequest) {
        val taskId = request.toSave.id
        savesInFlight[taskId] = (savesInFlight[taskId] ?: 0) + 1
        inFlightPayload[taskId] = request.toSave
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                // One save at a time: two overlapping updates of the same task could otherwise
                // answer out of order and leave the older values in the cache.
                saveMutex.withLock { performSave(request) }
            } finally {
                val left = (savesInFlight[taskId] ?: 1) - 1
                if (left <= 0) {
                    savesInFlight.remove(taskId)
                    inFlightPayload.remove(taskId)
                } else {
                    savesInFlight[taskId] = left
                }
                _uiState.update { it.copy(isSaving = savesInFlight.isNotEmpty()) }
            }
        }
    }

    private suspend fun performSave(request: SaveRequest) {
        val taskToSave = request.toSave
        // Send the COMPLETE edited task: the repository diffs it against the cached row and sends
        // only what changed.
        when (val result = taskRepository.updateWithNotesBase(taskToSave, request.notesBase)) {
            is NetworkResult.Success -> {
                if (request.movedProject) {
                    // Vikunja does not move subtasks with their parent: move the whole subtree.
                    when (val moved = taskRepository.moveDescendantsToProject(taskToSave.id, taskToSave.projectId)) {
                        is NetworkResult.Error -> appMessages.post(moved.shown)
                        else -> {}
                    }
                }
                val split = DescriptionHtml.splitForEditor(result.data.description)
                val displayDesc = ImageTokens.buildValue(split.htmlBody, split.imageRefs)
                val displayed = result.data.copy(description = displayDesc)
                // Only touch the editor if it still shows the task this save was for.
                if (request.generation == loadGeneration) {
                    // After a send the base is what the server answered with.
                    notesBase = result.data.description
                    preservedLinkHtml = split.linkHtml
                    preservedRoutineHtml = split.routineHtml
                    val editedSince = _uiState.value.task?.let {
                        it.draftFields() != request.snapshot.draftFields()
                    } ?: false
                    if (!editedSince) suppressedRawTexts = emptyMap()
                    _uiState.update { adoptSavedTask(it, request, displayed, editedSince) }
                }

                for (labelName in request.parsedLabelNames) {
                    val labelId = request.allLabels
                        .firstOrNull { it.title.equals(labelName, ignoreCase = true) }
                        ?.id
                        ?: when (
                            val createResult = labelRepository.create(
                                Label(id = 0L, title = labelName, hexColor = ""),
                            )
                        ) {
                            is NetworkResult.Success -> createResult.data.id
                            is NetworkResult.Error -> {
                                Logger.w(TAG, "Auto-create label '$labelName' failed: ${createResult.message}")
                                appMessages.post(UiText.Res(Res.string.editor_label_create_failed, labelName, createResult.shown))
                                null
                            }
                            is NetworkResult.Loading -> null
                        }

                    if (labelId != null) {
                        when (val addResult = labelRepository.addToTask(displayed.id, labelId)) {
                            is NetworkResult.Error ->
                                appMessages.post(UiText.Res(Res.string.editor_label_add_failed, labelName, addResult.shown))
                            else -> {}
                        }
                    }
                }
                request.repeat?.let { repeatPatterns?.set(displayed.id, it.pattern) }
                if (request.proPromise != null || request.proEstimate != null) {
                    proLedger?.recordCapture(displayed.id, request.proPromise, request.proEstimate)
                }
            }
            is NetworkResult.Error -> {
                // The editor may be closed by now, so this goes to the app-level message channel.
                // The editor still holds the edits (the baseline did not move while the save ran), so
                // the next edit, the stop save or the closing save tries again.
                appMessages.post(UiText.Res(Res.string.editor_save_failed, request.base.title, result.shown))
            }
            else -> {}
        }
    }

    /**
     * The editor state after a save succeeded. Fields the user changed while the save was in
     * flight keep their edited value; the rest take what the server returned.
     */
    private fun adoptSavedTask(
        state: TaskDetailUiState,
        request: SaveRequest,
        displayed: Task,
        editedSince: Boolean,
    ): TaskDetailUiState {
        val current = state.task
        val merged = if (current == null || !editedSince) {
            displayed
        } else {
            reconcileTaskEditor(current, request.snapshot, displayed)
        }
        return if (editedSince) {
            state.copy(task = merged, originalTask = displayed)
        } else {
            state.copy(
                task = merged,
                originalTask = displayed,
                parseResult = null,
                suppressedTypes = emptySet(),
                manuallyEditedTypes = emptySet(),
                parserConfig = state.parserConfig.copy(suppressTypes = emptySet()),
            )
        }
    }

    /**
     * The unsaved edits of the open task as an opaque string for the saved instance state, or
     * null when there are none. Evaluated when the activity saves its state, so it is always
     * current without any work per keystroke.
     */
    fun currentDraftJson(): String? {
        val state = _uiState.value
        val task = state.task ?: return null
        val original = state.originalTask ?: return null
        if (state.isDeleted || discardEdits) return null
        if (task.draftFields() == original.draftFields()) return null
        return TaskDetailDraftCodec.encode(
            TaskDetailDraft(
                taskId = task.id,
                edited = task.draftFields(),
                base = original.draftFields(),
                manuallyEditedTypes = state.manuallyEditedTypes.map { it.name },
            ),
        )
    }

    /**
     * Hands back a draft from [currentDraftJson] after the process was recreated. Applied to the
     * next [loadTask] of the same task; ignored once this ViewModel has already loaded something.
     */
    fun restoreDraft(encoded: String?) {
        if (_uiState.value.requestedTaskId != 0L) return
        restoredDraft = TaskDetailDraftCodec.decode(encoded)
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}

/** How many open tasks of the project the add-relation sheet suggests before anything is typed. */
private const val RELATION_SUGGESTIONS = 30
