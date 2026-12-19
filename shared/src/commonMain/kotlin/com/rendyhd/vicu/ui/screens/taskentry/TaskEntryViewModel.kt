package com.rendyhd.vicu.ui.screens.taskentry

import com.rendyhd.vicu.data.repository.RepeatPatternPreferences
import com.rendyhd.vicu.data.repository.WorkModeSource
import com.rendyhd.vicu.util.AppMessages
import com.rendyhd.vicu.util.EntryChipLayout
import com.rendyhd.vicu.util.Logger
import com.rendyhd.vicu.util.randomUuid
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rendyhd.vicu.auth.AuthManager
import com.rendyhd.vicu.data.local.BehaviorPrefsStore
import com.rendyhd.vicu.data.local.NlpPrefsStore
import com.rendyhd.vicu.data.local.NotificationPrefsStore
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.SharedContent
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskReminder
import com.rendyhd.vicu.domain.model.User
import com.rendyhd.vicu.domain.repository.AttachResult
import com.rendyhd.vicu.domain.repository.AttachmentRepository
import com.rendyhd.vicu.domain.repository.LabelRepository
import com.rendyhd.vicu.domain.repository.ProjectRepository
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.location.LocationAccess
import com.rendyhd.vicu.location.LocationPermissionPlatform
import com.rendyhd.vicu.location.LocationRepository
import com.rendyhd.vicu.data.repository.ProCapture
import com.rendyhd.vicu.data.repository.ProCaptureSource
import com.rendyhd.vicu.data.repository.ProLedgerRepository
import com.rendyhd.vicu.data.repository.TaskTemplateStore
import com.rendyhd.vicu.location.LocationTrigger
import com.rendyhd.vicu.location.PlaceMatch
import com.rendyhd.vicu.location.SavedPlace
import com.rendyhd.vicu.util.Constants
import com.rendyhd.vicu.util.DateUtils
import com.rendyhd.vicu.util.DayClock
import com.rendyhd.vicu.util.DefaultReminder
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.ImageTokens
import com.rendyhd.vicu.util.WaitingUploadText
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.RecurrenceChange
import com.rendyhd.vicu.util.RecurrenceValue
import com.rendyhd.vicu.util.RepeatPatterns
import com.rendyhd.vicu.util.TaskTemplate
import com.rendyhd.vicu.util.TaskTemplates
import com.rendyhd.vicu.util.TextTaskCreator
import com.rendyhd.vicu.util.postIfRefused
import com.rendyhd.vicu.util.parser.ParseResult
import com.rendyhd.vicu.util.parser.ParserConfig
import com.rendyhd.vicu.util.parser.SyntaxPrefixes
import com.rendyhd.vicu.util.parser.TaskParser
import com.rendyhd.vicu.util.parser.TokenType
import com.rendyhd.vicu.util.parser.extractBangToday
import com.rendyhd.vicu.util.parser.getPrefixes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_undo
import com.rendyhd.vicu.resources.taskentry_template_no_images
import com.rendyhd.vicu.resources.taskentry_template_partial
import com.rendyhd.vicu.resources.taskentry_template_removed
import com.rendyhd.vicu.resources.taskentry_template_too_long
import com.rendyhd.vicu.resources.refused_undo_task
import com.rendyhd.vicu.resources.task_entry_save_failed
import com.rendyhd.vicu.resources.common_settings
import com.rendyhd.vicu.resources.entry_needs_always
import com.rendyhd.vicu.resources.entry_person_not_made
import com.rendyhd.vicu.resources.entry_person_not_made_because
import com.rendyhd.vicu.resources.entry_pro_off
import com.rendyhd.vicu.i18n.AppSentences


data class TaskEntryUiState(
    val title: String = "",
    val description: String = "",
    val dueDate: String = "",
    /**
     * True once the user picked or cleared the date. A date that came from the screen that opened
     * the entry (Today's FAB) is a seed, not manual, and a date typed in the title beats it.
     */
    val dueDateIsManual: Boolean = false,
    val priority: Int = 0,
    /** True once the user picked a priority, None included: the pick wins over "!3" in the title. */
    val priorityIsManual: Boolean = false,
    val projectId: Long = 0,
    /** True once the user picked a project: the pick wins over "#Work" in the title. */
    val projectIsManual: Boolean = false,
    val selectedLabelIds: Set<Long> = emptySet(),
    val reminders: List<TaskReminder> = emptyList(),
    /** null lets NLP decide; a non-null value, including None, is an explicit picker choice. */
    val manualRecurrence: RecurrenceValue? = null,
    val isSaving: Boolean = false,
    val savedTaskId: Long? = null,
    val error: UiText? = null,
    val allProjects: List<Project> = emptyList(),
    val allLabels: List<Label> = emptyList(),
    // NLP parser state
    val parseResult: ParseResult? = null,
    val parserConfig: ParserConfig = ParserConfig(),
    val suppressedTypes: Set<TokenType> = emptySet(),
    val pendingAttachmentUris: List<String> = emptyList(),
    val pendingAttachmentMimeType: String? = null,
    val inboxProjectId: Long = 0L,
    /** uuid → local URI for images pasted/staged before the task is saved. */
    val pendingImages: Map<String, String> = emptyMap(),
    /** When true, keep the entry sheet open after saving (mass-add). */
    val keepEntryOpen: Boolean = false,
    /** Which chips the sheet always shows, and whether it opens at full height (a device setting). */
    val chipLayout: EntryChipLayout = EntryChipLayout(),
    /** The saved places "when I get home" in the title may name (TokenType.PLACE). */
    val places: List<SavedPlace> = emptyList(),
    /** Pro's phrases and people (contract 5.5); off unless Pro is on here. */
    val proCapture: ProCapture = ProCapture.OFF,
    /** A promise read from `Jan:`: their words and how you will see it is done (contract 21.6). */
    val promiseWords: String = "",
    val promiseDoneWhen: String = "",
    /** Arrive or leave, set by tapping the place chip: wins over the words of the title. */
    val placeTrigger: LocationTrigger? = null,
    /** A place picked in the Remind tray: wins over a place the title names. */
    val pickedPlace: PlacePick? = null,
    /** The checklist of the full-height sheet: created as subtasks once the task exists. */
    val subtasks: List<String> = emptyList(),
    /** The draft was just cleared: Undo can put it back until the user types or the sheet closes. */
    val canUndoClear: Boolean = false,
    /** The account's templates; quick add offers them only when there are any. */
    val templates: List<TaskTemplate> = emptyList(),
    /** The template this sheet is editing (section 18.3): it then holds that template, not a draft. */
    val editingTemplate: TaskTemplate? = null,
    /** A task was just made from a template: the sheet closes and opens it. */
    val madeFromTemplateId: Long? = null,
) {
    /** Anything the user wrote or picked that Clear would take away. */
    val hasDraft: Boolean
        get() = title.isNotEmpty() || description.isNotBlank() || pendingImages.isNotEmpty() ||
            pendingAttachmentUris.isNotEmpty() || subtasks.isNotEmpty() || selectedLabelIds.isNotEmpty() ||
            reminders.isNotEmpty() || manualRecurrence != null || pickedPlace != null ||
            dueDateIsManual || priorityIsManual || projectIsManual


    /** The location reminder the title asks for ("when I get home"), or null. */
    val placeMatch: PlaceMatch?
        get() {
            val match = parseResult?.place?.takeIf { parserConfig.enabled } ?: return null
            return if (placeTrigger != null) match.copy(trigger = placeTrigger) else match
        }

    /** The location reminder the task gets: the picked place, else the place the title names. */
    val placeReminder: PlacePick?
        get() = pickedPlace ?: placeMatch?.let { PlacePick(it.place, it.trigger) }
}

/** "Remind me when I arrive at (or leave) [place]", before the task exists. */
data class PlacePick(val place: SavedPlace, val trigger: LocationTrigger)

class TaskEntryViewModel(
    private val taskRepository: TaskRepository,
    private val projectRepository: ProjectRepository,
    private val labelRepository: LabelRepository,
    private val attachmentRepository: AttachmentRepository,
    private val authManager: AuthManager,
    private val nlpPrefsStore: NlpPrefsStore,
    private val notificationPrefsStore: NotificationPrefsStore,
    private val behaviorPrefsStore: BehaviorPrefsStore,
    private val appMessages: AppMessages,
    private val dayClock: DayClock,
    private val locations: LocationRepository,
    private val locationPermission: LocationPermissionPlatform,
    private val templateStore: TaskTemplateStore? = null,
    /** Pro's phrases while Pro is on; none in tests. */
    private val proCaptureSource: ProCaptureSource? = null,
    /** Where a captured promise and estimate are kept (contract 21.7); none in tests. */
    private val proLedger: ProLedgerRepository? = null,
    /** Work and Personal (contract 22.6): a new task gets the work label in Work mode when it would not be work; none in tests. */
    private val workMode: WorkModeSource? = null,
    /** The set days a new task repeats on (contract section 27); none in tests. */
    private val repeatPatterns: RepeatPatternPreferences? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TaskEntryUiState())
    val uiState: StateFlow<TaskEntryUiState> = _uiState.asStateFlow()

    // Track raw texts for stale suppression detection
    private var suppressedRawTexts: Map<TokenType, List<String>> = emptyMap()

    /**
     * Types the user set with a chip's own control. The parser stops reading them, so their tokens
     * lose the highlight and stay plain text in the title; unlike a dismissed chip this never lifts
     * when the title changes (the desktop `pinType`).
     */
    private var pinnedTypes: Set<TokenType> = emptySet()

    /** The due date the opening screen asked for; a fresh draft (mass-add) starts from it again. */
    private var seedDueDate: String? = null

    /** Labels the sheet was opened with (a person's page adding a 1:1 topic), picked again after a reset. */
    private var seedLabelIds: Set<Long> = emptySet()

    /** The project the sheet opened with, from the list it was opened in; null before it opened. */
    private var entryProjectId: Long? = null

    /** What Clear took away, while Undo can still put it back. */
    private var clearedDraft: ClearedDraft? = null

    /** The draft a template edit stands in for, put back when the edit ends. */
    private var draftBeforeEdit: ClearedDraft? = null

    private class ClearedDraft(
        val state: TaskEntryUiState,
        val suppressedRawTexts: Map<TokenType, List<String>>,
        val pinnedTypes: Set<TokenType>,
    )

    /**
     * True once a screen has initialised the draft ([initWithDefaults] or [initWithSharedContent]).
     * A rotation recreates the sheet around this same view model; finding it set, the sheet keeps
     * the draft instead of resetting it to the defaults or to the shared text again.
     */
    var isInitialized: Boolean = false
        private set



    init {
        templateStore?.let { store ->
            viewModelScope.launch {
                store.templates.collect { templates -> _uiState.update { it.copy(templates = templates) } }
            }
        }
        viewModelScope.launch {
            projectRepository.getAll().collect { projects ->
                _uiState.update { state ->
                    val selectedProjectIsActive = projects.any { it.id == state.projectId }
                    val fallbackProjectId = state.inboxProjectId
                        .takeIf { inboxId -> projects.any { it.id == inboxId } }
                        ?: projects.firstOrNull()?.id
                        ?: 0L
                    state.copy(
                        allProjects = projects,
                        projectId = if (state.projectId != 0L && !selectedProjectIsActive) {
                            fallbackProjectId
                        } else {
                            state.projectId
                        },
                    )
                }
            }
        }
        viewModelScope.launch {
            labelRepository.getAll().collect { labels ->
                _uiState.update { it.copy(allLabels = labels) }
            }
        }
        viewModelScope.launch {
            authManager.inboxProjectId.collect { inboxId ->
                _uiState.update { it.copy(inboxProjectId = inboxId ?: 0L) }
            }
        }
        viewModelScope.launch {
            behaviorPrefsStore.getPrefs().collect { prefs ->
                _uiState.update { it.copy(keepEntryOpen = prefs.keepEntryOpen, chipLayout = prefs.entryChips) }
            }
        }
        viewModelScope.launch {
            nlpPrefsStore.config.collect { config ->
                _uiState.update { state ->
                    val newConfig = config.copy(suppressTypes = state.suppressedTypes)
                    state.copy(
                        parserConfig = newConfig,
                        parseResult = if (state.title.isNotBlank()) {
                            parse(state.title, newConfig, state.places, state.proCapture)
                        } else {
                            state.parseResult
                        },
                    )
                }
            }
        }
        viewModelScope.launch {
            locations.places.collect { places ->
                _uiState.update { state ->
                    state.copy(
                        places = places,
                        parseResult = if (state.title.isNotBlank()) {
                            parse(state.title, state.parserConfig, places, state.proCapture)
                        } else {
                            state.parseResult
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
                            parseResult = if (state.title.isNotBlank()) {
                                parse(state.title, state.parserConfig, state.places, pro)
                            } else {
                                state.parseResult
                            },
                        )
                    }
                }
            }
        }
    }

    private fun parse(title: String, config: ParserConfig, places: List<SavedPlace>, pro: ProCapture): ParseResult =
        TaskParser.parse(
            // Quick add is the one path that makes a person from a `$` name that matches nobody (21.5).
            title, pro.config(config, makesPeople = true), places = places, people = pro.parserPeople,
            weekStart = dayClock.day.value.weekStart,
        )

    fun initWithDefaults(defaultProjectId: Long?, defaultDueDate: String? = null, defaultLabelIds: Set<Long> = emptySet()) {
        isInitialized = true
        viewModelScope.launch {
            val projectId = resolveActiveProjectId(defaultProjectId)
            entryProjectId = projectId
            seedDueDate = defaultDueDate?.takeIf { it.isNotBlank() }
            seedLabelIds = defaultLabelIds
            _uiState.update {
                it.copy(
                    projectId = projectId,
                    dueDate = seedDueDate ?: "",
                    dueDateIsManual = false,
                    selectedLabelIds = seedLabelIds,
                )
            }
        }
    }

    fun initWithSharedContent(defaultProjectId: Long?, sharedContent: SharedContent) {
        isInitialized = true
        viewModelScope.launch {
            val projectId = resolveActiveProjectId(defaultProjectId)
            entryProjectId = projectId
            _uiState.update {
                it.copy(
                    projectId = projectId,
                    title = sharedContent.suggestedTitle ?: "",
                    description = sharedContent.suggestedDescription ?: "",
                    pendingAttachmentUris = sharedContent.fileUris,
                    pendingAttachmentMimeType = sharedContent.mimeType,
                )
            }
        }
    }

    private suspend fun resolveActiveProjectId(requestedProjectId: Long?): Long {
        val activeProjects = projectRepository.getAll().first()
        val activeProjectIds = activeProjects.mapTo(mutableSetOf()) { it.id }
        val inboxProjectId = authManager.getInboxProjectId()
        return requestedProjectId?.takeIf { it in activeProjectIds }
            ?: inboxProjectId?.takeIf { it in activeProjectIds }
            ?: activeProjects.firstOrNull()?.id
            ?: 0L
    }

    fun removePendingAttachment(index: Int) {
        _uiState.update {
            it.copy(
                pendingAttachmentUris = it.pendingAttachmentUris.toMutableList().apply {
                    removeAt(index)
                },
            )
        }
    }

    /** Stage a pasted image: append `[[image-pending:uuid]]` to description and remember the URI. */
    fun stagePendingImage(uri: String) {
        if (_uiState.value.editingTemplate != null) {
            appMessages.post(UiText.Res(Res.string.taskentry_template_no_images))
            return
        }
        val uuid = randomUuid().take(8)
        _uiState.update { state ->
            val (text, refs) = ImageTokens.parseValue(state.description)
            val newRefs = refs + ImageTokens.ImageRef.Pending(uuid)
            state.copy(
                description = ImageTokens.buildValue(text, newRefs),
                pendingImages = state.pendingImages + (uuid to uri),
            )
        }
    }

    fun removePendingImage(uuid: String) {
        _uiState.update { it.copy(pendingImages = it.pendingImages - uuid) }
    }

    fun setTitle(title: String) {
        if (title.isNotEmpty()) forgetClearedDraft()
        _uiState.update { state ->
            // Auto-lift stale suppressions: if the raw text no longer appears in input
            val activeSuppressed = state.suppressedTypes.filter { type ->
                if (type in pinnedTypes) return@filter true
                val texts = suppressedRawTexts[type] ?: return@filter false
                texts.any { title.contains(it) }
            }.toSet()
            if (activeSuppressed != state.suppressedTypes) {
                suppressedRawTexts = suppressedRawTexts.filterKeys { it in activeSuppressed }
            }

            val config = state.parserConfig.copy(suppressTypes = activeSuppressed)
            // A template's title is taken as typed (section 18.3).
            val parseResult = if (title.isNotBlank() && state.editingTemplate == null) {
                parse(title, config, state.places, state.proCapture)
            } else {
                null
            }
            state.copy(
                title = title,
                parseResult = parseResult,
                suppressedTypes = activeSuppressed,
                parserConfig = config,
                // A tap on the place chip holds while the title names a place.
                placeTrigger = state.placeTrigger.takeIf { parseResult?.place != null },
            )
        }
    }

    fun suppressType(type: TokenType) {
        _uiState.update { state ->
            val result = state.parseResult ?: return@update state
            // Store raw texts for the tokens being suppressed
            val rawTexts = result.tokens.filter { it.type == type }.map { it.raw }
            suppressedRawTexts = suppressedRawTexts + (type to rawTexts)
            val newSuppressed = state.suppressedTypes + type
            val config = state.parserConfig.copy(suppressTypes = newSuppressed)
            val newResult = if (state.title.isNotBlank()) {
                parse(state.title, config, state.places, state.proCapture)
            } else {
                null
            }
            state.copy(
                parseResult = newResult,
                suppressedTypes = newSuppressed,
                parserConfig = config,
            )
        }
    }

    fun setDescription(description: String) {
        _uiState.update { it.copy(description = description) }
    }

    /** The promise's words, shown while the title names a person. */
    fun setPromiseWords(words: String) {
        _uiState.update { it.copy(promiseWords = words) }
    }

    fun setPromiseDoneWhen(doneWhen: String) {
        _uiState.update { it.copy(promiseDoneWhen = doneWhen) }
    }

    /** Stops the parser reading [type]: the user set it with its own control (see [pinnedTypes]). */
    private fun pin(type: TokenType) {
        pinnedTypes = pinnedTypes + type
        _uiState.update { state ->
            val suppressed = state.suppressedTypes + type
            val config = state.parserConfig.copy(suppressTypes = suppressed)
            state.copy(
                suppressedTypes = suppressed,
                parserConfig = config,
                parseResult = if (state.title.isNotBlank()) parse(state.title, config, state.places, state.proCapture) else null,
            )
        }
    }

    fun setDueDate(dueDate: String) {
        _uiState.update { it.copy(dueDate = dueDate, dueDateIsManual = true) }
        pin(TokenType.DATE)
    }

    fun clearDueDate() {
        _uiState.update { it.copy(dueDate = Constants.NULL_DATE_STRING, dueDateIsManual = true) }
        pin(TokenType.DATE)
    }

    fun setPriority(priority: Int) {
        _uiState.update { it.copy(priority = priority, priorityIsManual = true) }
        pin(TokenType.PRIORITY)
    }

    fun setRecurrence(recurrence: RecurrenceValue) = setRecurrence(RecurrenceChange(recurrence))

    /**
     * The repeat picked with its control. Set days put the due date on the first of them. The day a
     * typed "every weekday" gave stays, although its words are no longer read.
     */
    fun setRecurrence(change: RecurrenceChange) {
        val state = _uiState.value
        val parsed = state.parseResult
        val fields = resolveEntryFields(state, dayClock.day.value.zone)
        val fromPhrase = fields.dueSource == FieldSource.TEXT && parsed?.recurrence != null &&
            parsed.tokens.none { it.type == TokenType.DATE }
        _uiState.update { it.copy(manualRecurrence = change.value) }
        pin(TokenType.RECURRENCE)
        (change.dueDate ?: fields.dueDate.takeIf { fromPhrase })?.let(::setDueDate)
    }

    fun setProjectId(projectId: Long) {
        _uiState.update { it.copy(projectId = projectId, projectIsManual = true) }
        pin(TokenType.PROJECT)
    }

    /** The place chip: "when I get home" becomes "when I leave home", and back. */
    fun togglePlaceTrigger() {
        _uiState.update { state ->
            state.pickedPlace?.let { picked ->
                val flipped = if (picked.trigger == LocationTrigger.ARRIVE) LocationTrigger.LEAVE else LocationTrigger.ARRIVE
                return@update state.copy(pickedPlace = picked.copy(trigger = flipped))
            }
            val match = state.placeMatch ?: return@update state
            val flipped = if (match.trigger == LocationTrigger.ARRIVE) LocationTrigger.LEAVE else LocationTrigger.ARRIVE
            state.copy(placeTrigger = flipped)
        }
    }

    /** The Remind tray's place: the task will remind there; the title's own place words stay text. */
    fun setPlaceReminder(place: SavedPlace, trigger: LocationTrigger) {
        _uiState.update { it.copy(pickedPlace = PlacePick(place, trigger)) }
        pin(TokenType.PLACE)
    }

    /** No location reminder, picked or read from the title. */
    fun clearPlaceReminder() {
        _uiState.update { it.copy(pickedPlace = null) }
        pin(TokenType.PLACE)
    }

    fun addSubtask(title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        _uiState.update { it.copy(subtasks = it.subtasks + trimmed) }
    }

    fun removeSubtask(index: Int) {
        _uiState.update { state ->
            state.copy(subtasks = state.subtasks.filterIndexed { i, _ -> i != index })
        }
    }

    fun toggleLabel(labelId: Long) {
        _uiState.update {
            val newSet = if (labelId in it.selectedLabelIds) {
                it.selectedLabelIds - labelId
            } else {
                it.selectedLabelIds + labelId
            }
            it.copy(selectedLabelIds = newSet)
        }
    }

    /** The Tags chip's clear button: no labels picked and none read from the text. */
    fun clearLabels() {
        _uiState.update { it.copy(selectedLabelIds = emptySet()) }
        pin(TokenType.LABEL)
    }

    /** Create a brand-new label inline and select it (mirrors the detail sheet). */
    fun createAndAddLabel(name: String, hexColor: String) {
        viewModelScope.launch {
            when (val res = labelRepository.create(Label(id = 0L, title = name, hexColor = hexColor))) {
                is NetworkResult.Success ->
                    _uiState.update { it.copy(selectedLabelIds = it.selectedLabelIds + res.data.id) }
                is NetworkResult.Error ->
                    _uiState.update { it.copy(error = res.shown) }
                is NetworkResult.Loading -> {}
            }
        }
    }

    /** The title that will actually be saved (NLP tokens stripped). Used to gate the Save button. */
    fun effectiveTitle(): String {
        val state = _uiState.value
        return if (state.parserConfig.enabled && state.parseResult != null) {
            state.parseResult.title
        } else {
            state.title.trim()
        }
    }

    fun addReminder(reminder: TaskReminder) {
        _uiState.update { it.copy(reminders = it.reminders + reminder) }
    }

    fun removeReminder(index: Int) {
        _uiState.update {
            it.copy(reminders = it.reminders.toMutableList().apply { removeAt(index) })
        }
    }

    fun editReminder(index: Int, reminder: TaskReminder) {
        _uiState.update {
            it.copy(reminders = it.reminders.toMutableList().apply { set(index, reminder) })
        }
    }

    /** Makes a task from [template] (section 18.2); the sheet then closes and opens it. */
    fun useTemplate(template: TaskTemplate) {
        val store = templateStore ?: return
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val fallback = _uiState.value.projectId.takeIf { it != 0L } ?: resolveActiveProjectId(null)
            when (val made = store.make(template, fallback)) {
                is NetworkResult.Success -> {
                    if (!made.data.complete) appMessages.post(UiText.Res(Res.string.taskentry_template_partial))
                    _uiState.update { it.copy(isSaving = false, madeFromTemplateId = made.data.task.id) }
                }
                is NetworkResult.Error -> _uiState.update { it.copy(isSaving = false, error = made.shown) }
                is NetworkResult.Loading -> _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun onMadeFromTemplateHandled() {
        _uiState.update { it.copy(madeFromTemplateId = null) }
    }

    /** Removes [template], with Undo. */
    fun removeTemplate(template: TaskTemplate) {
        val store = templateStore ?: return
        viewModelScope.launch {
            store.remove(template)
            appMessages.post(UiText.Res(Res.string.taskentry_template_removed, template.title), UiText.Res(Res.string.common_undo)) {
                viewModelScope.launch { store.put(template) }
            }
        }
    }

    /** Fills the sheet with the template [id], keeping the draft for when the edit ends. */
    fun startEditingTemplate(id: String) {
        isInitialized = true
        val store = templateStore ?: return
        viewModelScope.launch {
            val template = store.templates.first().firstOrNull { it.id == id } ?: return@launch
            val before = _uiState.value
            if (before.editingTemplate != null) return@launch
            draftBeforeEdit = ClearedDraft(before, suppressedRawTexts, pinnedTypes)
            clearedDraft = null
            suppressedRawTexts = emptyMap()
            pinnedTypes = emptySet()
            val day = dayClock.day.value
            val fallback = before.projectId.takeIf { it != 0L } ?: resolveActiveProjectId(null)
            _uiState.update {
                it.copy(
                    editingTemplate = template,
                    canUndoClear = false,
                    title = template.title,
                    parseResult = null,
                    description = template.notes,
                    dueDate = TaskTemplates.dueDateOf(template.due, day.date, day.zone),
                    dueDateIsManual = true,
                    priority = template.priority,
                    priorityIsManual = true,
                    projectId = template.projectId ?: fallback,
                    projectIsManual = true,
                    selectedLabelIds = template.labels.toSet(),
                    reminders = template.reminders.map { r -> TaskReminder(relativePeriod = r.relativePeriod, relativeTo = r.relativeTo) },
                    manualRecurrence = RecurrenceValue(template.repeatAfter, template.repeatMode, TaskTemplates.patternOf(template)),
                    placeTrigger = null,
                    pickedPlace = null,
                    subtasks = template.subtasks.map { s -> s.title },
                    pendingAttachmentUris = emptyList(),
                    pendingAttachmentMimeType = null,
                    pendingImages = emptyMap(),
                    isSaving = false,
                    error = null,
                )
            }
        }
    }

    /** Writes what the sheet holds to the template being edited. */
    fun saveTemplateEdit() {
        val store = templateStore ?: return
        val state = _uiState.value
        val template = state.editingTemplate ?: return
        val title = state.title.trim()
        if (title.isBlank()) return
        val day = dayClock.day.value
        val due = TaskTemplates.dueOf(state.dueDate, day.date, day.zone)
        val recurrence = state.manualRecurrence
        val edited = template.copy(
            title = title,
            notes = state.description,
            labels = state.selectedLabelIds.toList(),
            priority = state.priority,
            due = due,
            projectId = state.projectId,
            repeatAfter = recurrence?.repeatAfter ?: 0,
            repeatMode = recurrence?.repeatMode ?: 0,
            repeatPattern = recurrence?.pattern?.let(RepeatPatterns::write),
            reminders = if (due == null) emptyList() else TaskTemplates.relativeReminders(state.reminders),
            subtasks = TaskTemplates.withSubtaskTitles(template.subtasks, state.subtasks),
        )
        viewModelScope.launch {
            if (!store.put(edited)) appMessages.post(UiText.Res(Res.string.taskentry_template_too_long))
        }
    }

    /** The edit is over, saved or not: the draft from before it comes back. */
    fun endTemplateEdit() {
        if (_uiState.value.editingTemplate == null) return
        val before = draftBeforeEdit
        draftBeforeEdit = null
        reset()
        if (before != null) {
            suppressedRawTexts = before.suppressedRawTexts
            pinnedTypes = before.pinnedTypes
            _uiState.update { now ->
                before.state.copy(
                    allProjects = now.allProjects,
                    allLabels = now.allLabels,
                    places = now.places,
                    proCapture = now.proCapture,
                    templates = now.templates,
                    parserConfig = now.parserConfig.copy(suppressTypes = before.state.parserConfig.suppressTypes),
                    inboxProjectId = now.inboxProjectId,
                    keepEntryOpen = now.keepEntryOpen,
                    chipLayout = now.chipLayout,
                    isSaving = false,
                    savedTaskId = null,
                    error = null,
                    editingTemplate = null,
                    madeFromTemplateId = null,
                )
            }
        }
    }

    fun save() {
        val state = _uiState.value
        val config = state.parserConfig
        val parseResult = state.parseResult

        // Determine title
        var title = if (config.enabled && parseResult != null) {
            parseResult.title
        } else {
            state.title.trim()
        }
        if (title.isBlank()) return

        // What the sheet shows is what is saved: a field the user set with its own control wins
        // over the text, otherwise the text, otherwise what the screen gave (TaskEntryFields.kt).
        val day = dayClock.day.value
        val fields = resolveEntryFields(state, day.zone)
        val manualDueDate = fields.dueSource == FieldSource.CHIP
        var dueDate = fields.dueDate
        val priority = fields.priority
        val projectId = fields.projectId

        // Manual label selections; parsed @label tokens are resolved inside the coroutine
        // below (so unknown labels can be auto-created via the repository).
        val manualLabelIds = state.selectedLabelIds.toMutableSet()

        val recurrence = fields.recurrence

        // Bang-today fallback (works even when parser disabled; skipped when the user
        // dismissed the Today chip — DATE is then in suppressTypes). A date picked by hand or typed
        // as a date phrase wins over it; a seeded date does not.
        val typedDate = fields.dueSource == FieldSource.TEXT
        var bangApplied = false
        if (config.bangToday && TokenType.DATE !in config.suppressTypes && !manualDueDate && !typedDate) {
            val bang = extractBangToday(title)
            if (bang.dueDate != null) {
                title = bang.title
                bangApplied = true
                // The "!" shortcut is today, date-only, in every entry point.
                dueDate = DueDates.bang(day.date, day.zone).toString()
            }
        }

        if (title.isBlank()) return

        _uiState.update { it.copy(isSaving = true, error = null) }

        val placeReminder = state.placeReminder
        val subtasks = state.subtasks
        val pendingUris = state.pendingAttachmentUris
        val pendingImages = state.pendingImages
        val descriptionAtSave = state.description

        viewModelScope.launch {
            try {
                // Resolve parsed @label tokens: attach existing labels by case-insensitive
                // title match; auto-create any that don't exist. Best-effort — a failed
                // create is logged and dropped so the task itself still saves.
                val resolvedLabelIds = manualLabelIds
                if (config.enabled && parseResult != null) {
                    resolvedLabelIds += resolveParsedLabels(parseResult.labels, state.allLabels, labelRepository)
                }
                // Pro on: `Jan:` adds that person's label, `starts monday` and `!flag` set their fields.
                var proParsed = parseResult.takeIf { config.enabled }
                var proCapture = state.proCapture
                var personNotice = false
                // `$Lalith` naming nobody yet (contract 21.5): the person is made first; without the
                // server the phrase goes back into the title and the user is told.
                proCapture.newPersonOf(proParsed)?.let { name ->
                    val person = proParsed?.person
                    val made = proCaptureSource?.makePerson(name) ?: NetworkResult.Error("Pro is off", text = UiText.Res(Res.string.entry_pro_off))
                    if (made is NetworkResult.Success && person != null) {
                        proCapture = proCapture.withPerson(made.data)
                        proParsed = proParsed?.copy(person = person.copy(id = made.data.id, name = null))
                    } else {
                        val withoutPerson = parse(
                            state.title,
                            config.copy(suppressTypes = config.suppressTypes + TokenType.PERSON),
                            state.places,
                            proCapture,
                        )
                        title = withoutPerson.title
                        if (bangApplied) title = extractBangToday(title).title
                        proParsed = proParsed?.copy(person = null, title = title)
                        appMessages.post(personNotMade(name, (made as? NetworkResult.Error)?.shown))
                        personNotice = true
                    }
                }
                // Who it was promised to (`for $Priya`, contract 5.5), when that names nobody yet:
                // made a person too; when that fails the name is kept in words (21.6, `to.text`).
                // The requester is never one of the task's labels.
                proCapture.newRequesterOf(proParsed)?.let { name ->
                    val made = proCaptureSource?.makePerson(name)
                    if (made is NetworkResult.Success) {
                        proCapture = proCapture.withPerson(made.data)
                        proParsed = proParsed?.copy(requester = proParsed?.requester?.copy(id = made.data.id, name = null))
                    }
                }
                proCapture.personLabelOf(proParsed)?.let { resolvedLabelIds += it }

                val plainTask = Task(
                    id = 0,
                    title = title,
                    description = descriptionAtSave,
                    dueDate = dueDate,
                    startDate = fields.blockStart,
                    endDate = fields.blockEnd,
                    priority = priority,
                    projectId = projectId,
                    reminders = state.reminders,
                    repeatAfter = recurrence.repeatAfter,
                    repeatMode = recurrence.repeatMode,
                )
                val task = proCapture.applyToNew(plainTask, proParsed, day.zone)
                // Work mode (contract 22.6): the work label goes with the create like any label the task names.
                workMode?.labelIdForNewTask(task.projectId, resolvedLabelIds)?.let { resolvedLabelIds += it }
                val subtaskWorkLabel = if (subtasks.isEmpty()) null else workMode?.labelIdForNewTask(task.projectId, emptyList(), announce = false)

                // Synthesize a default reminder when the user set a due date but no
                // manual reminder (desktop parity).
                val prefs = notificationPrefsStore.getPrefs().first()
                val taskToCreate = if (task.reminders.isEmpty()) {
                    val synthesized = DefaultReminder.build(
                        dueDate = task.dueDate,
                        offsetSeconds = prefs.defaultReminderOffset,
                        relativeTo = prefs.defaultReminderRelativeTo,
                        blockStart = task.startDate,
                        blockEnd = task.endDate,
                    )
                    if (synthesized != null) task.copy(reminders = listOf(synthesized)) else task
                } else {
                    task
                }

                when (val result = taskRepository.create(taskToCreate)) {
                    is NetworkResult.Success -> {
                        val createdTask = result.data
                        recurrence.pattern?.let { repeatPatterns?.set(createdTask.id, it) }
                        for (labelId in resolvedLabelIds) {
                            labelRepository.addToTask(createdTask.id, labelId)
                        }
                        // Pro on: `Jan:` makes the task that person's promise, `~45m` gives its estimate.
                        proLedger?.recordCapture(
                            createdTask.id,
                            proCapture.promiseOf(proParsed, state.promiseWords, state.promiseDoneWhen, resolvedLabelIds),
                            proCapture.estimateOf(proParsed),
                        )
                        // A newer message replaces the one on screen: what the user must act on or
                        // know about keeps the snackbar instead of the confirmation.
                        var somethingToSay = placeReminder != null && setLocationReminder(createdTask.id, placeReminder)
                        if (personNotice) somethingToSay = true
                        // The checklist, in its order; one that fails is reported and the rest go on.
                        for (subtask in subtasks) {
                            val made = taskRepository.createSubtask(
                                createdTask.id,
                                Task(id = 0, title = subtask, projectId = createdTask.projectId),
                            )
                            (made as? NetworkResult.Success)?.data?.id?.let { subtaskId ->
                                subtaskWorkLabel?.let { labelRepository.addToTask(subtaskId, it) }
                            }
                            if (made is NetworkResult.Error) {
                                appMessages.post(made.message)
                                somethingToSay = true
                            }
                        }
                        // Files that will wait for the server are named in the confirmation (issue 104).
                        val filesWaiting = (pendingUris.size + pendingImages.size)
                            .takeIf { it > 0 && attachmentRepository.waitsForServer(createdTask.id) } ?: 0
                        if (!somethingToSay && !state.keepEntryOpen) {
                            confirmCreated(createdTask, state, filesWaiting)
                        } else if (!somethingToSay && filesWaiting > 0) {
                            appMessages.post(WaitingUploadText.queuedCount(filesWaiting))
                        }
                        if (pendingUris.isNotEmpty()) {
                            uploadPendingAttachments(createdTask.id, pendingUris)
                        }
                        // Upload pasted images, swap `[[image-pending:uuid]]` → `[[image:N]]`,
                        // then update the task with the new description.
                        if (pendingImages.isNotEmpty()) {
                            uploadPendingImagesAndUpdateDescription(createdTask, pendingImages)
                        }
                        // The repository stored the server's answer for the new task, and adding
                        // labels and uploading files refresh that one task, so nothing else
                        // needs to be downloaded here: the next screen or sync refresh is
                        // incremental anyway.
                        _uiState.update {
                            it.copy(isSaving = false, savedTaskId = createdTask.id)
                        }
                    }
                    is NetworkResult.Error -> {
                        _uiState.update {
                            it.copy(isSaving = false, error = result.shown)
                        }
                    }
                    is NetworkResult.Loading -> {}
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, error = e.message?.let(AppSentences::shown) ?: UiText.Res(Res.string.task_entry_save_failed))
                }
            }
        }
    }

    /**
     * The sheet has closed: the snackbar says a task was added, with Open and Undo, as the other adds
     * do. It names the project only when that is not the one the sheet opened with.
     */
    private fun confirmCreated(created: Task, state: TaskEntryUiState, filesWaiting: Int = 0) {
        val elsewhere = TextTaskCreator.elsewhereText(created.projectId, entryProjectId, state.inboxProjectId, state.allProjects)
        val confirmation = TextTaskCreator.notice(elsewhere)
        // The confirmation is a phrase without a full stop; the files get a sentence of their own.
        val text = TextTaskCreator.withNote(confirmation, WaitingUploadText.queuedCount(filesWaiting).takeIf { filesWaiting > 0 })
        appMessages.post(text, UiText.Res(Res.string.common_undo), openTaskId = created.id) {
            viewModelScope.launch { appMessages.postIfRefused(taskRepository.delete(created.id), Res.string.refused_undo_task) }
        }
    }

    /**
     * "When I get home" in the title: the reminder, and a word when this phone cannot remind there
     * (the place was saved on another device, or location access is not Always). Returns whether it
     * said anything.
     */
    private suspend fun setLocationReminder(taskId: Long, match: PlacePick): Boolean {
        locations.setReminder(locations.reminderAt(taskId, match.place, match.trigger))
        locationPermission.refresh()
        return when {
            match.place.position == null -> {
                appMessages.post(TextTaskCreator.notLocated(match.place.name))
                true
            }
            locationPermission.access.value != LocationAccess.ALWAYS -> {
                appMessages.post(NEEDS_ALWAYS, UiText.Res(Res.string.common_settings)) { locationPermission.openSettings() }
                true
            }
            else -> false
        }
    }

    private suspend fun uploadPendingImagesAndUpdateDescription(
        task: Task,
        pendingImages: Map<String, String>,
    ) {
        val mapping = mutableMapOf<String, Long>()
        for ((uuid, uri) in pendingImages) {
            when (val uploadResult = attachmentRepository.attachPicked(task.id, uri, intoNotes = true)) {
                is AttachResult.Uploaded -> mapping[uuid] = uploadResult.attachment.id
                // Kept for later: it goes to the end of the notes once uploaded.
                is AttachResult.Queued -> Unit
                is AttachResult.Refused -> appMessages.post(uploadResult.shown)
            }
        }
        // A placeholder never reaches the server's notes: the uploaded ones become images, the
        // rest go (a queued image is added when it is uploaded).
        val newDescription = ImageTokens.removePendingTokens(ImageTokens.replacePendingTokens(task.description, mapping))
        if (newDescription != task.description) {
            // The base is the notes the create just stored.
            taskRepository.updateWithNotesBase(task.copy(description = newDescription), task.description)
        }
    }

    private fun uploadPendingAttachments(taskId: Long, uris: List<String>) {
        viewModelScope.launch {
            for (uri in uris) {
                // Too large or unreadable files are reported, so one bad file does not hide the rest.
                val result = attachmentRepository.attachPicked(taskId, uri)
                if (result is AttachResult.Refused) appMessages.post(result.shown)
            }
            if (taskId > 0) attachmentRepository.refreshForTask(taskId)
        }
    }

    /**
     * The draft for the instance state (see [TaskEntrySavedDraft]), or null when there is nothing
     * to keep: no draft, a template being edited (it is opened again from the template), or a save
     * already under way.
     */
    fun currentDraftJson(): String? {
        val state = _uiState.value
        if (!isInitialized || !state.hasDraft || state.editingTemplate != null || state.isSaving) return null
        return TaskEntrySavedDraftCodec.encode(
            TaskEntrySavedDraft(
                title = state.title,
                description = state.description,
                pendingImages = state.pendingImages,
                pendingAttachmentUris = state.pendingAttachmentUris,
                pendingAttachmentMimeType = state.pendingAttachmentMimeType,
                dueDate = state.dueDate,
                dueDateIsManual = state.dueDateIsManual,
                priority = state.priority,
                priorityIsManual = state.priorityIsManual,
                projectId = state.projectId,
                projectIsManual = state.projectIsManual,
                labelIds = state.selectedLabelIds.toList(),
                reminders = state.reminders,
                repeatAfter = state.manualRecurrence?.repeatAfter,
                repeatMode = state.manualRecurrence?.repeatMode,
                repeatPattern = state.manualRecurrence?.pattern?.let(RepeatPatterns::write),
                subtasks = state.subtasks,
                promiseWords = state.promiseWords,
                promiseDoneWhen = state.promiseDoneWhen,
                suppressedTypes = state.suppressedTypes.map { it.name },
                pinnedTypes = pinnedTypes.map { it.name },
                suppressedRawTexts = suppressedRawTexts.mapKeys { it.key.name },
                entryProjectId = entryProjectId,
                seedDueDate = seedDueDate,
            ),
        )
    }

    /**
     * Puts back a draft from the instance state after process death and marks the view model
     * initialised, so the sheet does not start a new draft over it. Returns false (and changes
     * nothing) when there is none or it does not read.
     */
    fun restoreDraft(json: String?): Boolean {
        val draft = TaskEntrySavedDraftCodec.decode(json) ?: return false
        fun types(names: List<String>) = names.mapNotNull { name -> TokenType.entries.firstOrNull { it.name == name } }.toSet()
        isInitialized = true
        entryProjectId = draft.entryProjectId
        seedDueDate = draft.seedDueDate
        pinnedTypes = types(draft.pinnedTypes)
        suppressedRawTexts = draft.suppressedRawTexts.mapNotNull { (name, texts) ->
            TokenType.entries.firstOrNull { it.name == name }?.let { it to texts }
        }.toMap()
        val suppressed = types(draft.suppressedTypes)
        _uiState.update {
            it.copy(
                description = draft.description,
                pendingImages = draft.pendingImages,
                pendingAttachmentUris = draft.pendingAttachmentUris,
                pendingAttachmentMimeType = draft.pendingAttachmentMimeType,
                dueDate = draft.dueDate,
                dueDateIsManual = draft.dueDateIsManual,
                priority = draft.priority,
                priorityIsManual = draft.priorityIsManual,
                projectId = draft.projectId,
                projectIsManual = draft.projectIsManual,
                selectedLabelIds = draft.labelIds.toSet(),
                reminders = draft.reminders,
                manualRecurrence = draft.repeatAfter?.let { after ->
                    RecurrenceValue(after, draft.repeatMode ?: 0, RepeatPatterns.read(draft.repeatPattern))
                },
                subtasks = draft.subtasks,
                promiseWords = draft.promiseWords,
                promiseDoneWhen = draft.promiseDoneWhen,
                suppressedTypes = suppressed,
                parserConfig = it.parserConfig.copy(suppressTypes = suppressed),
            )
        }
        // The title last: it is parsed again with the suppressions in place.
        setTitle(draft.title)
        return true
    }

    /** The draft's clear button: everything goes, as after a save, and Undo can bring it back. */
    fun clearDraft() {
        val before = _uiState.value
        if (!before.hasDraft) return
        val cleared = ClearedDraft(before, suppressedRawTexts, pinnedTypes)
        reset()
        clearedDraft = cleared
        _uiState.update { it.copy(canUndoClear = true) }
    }

    fun undoClearDraft() {
        val cleared = clearedDraft ?: return
        clearedDraft = null
        suppressedRawTexts = cleared.suppressedRawTexts
        pinnedTypes = cleared.pinnedTypes
        _uiState.update { now ->
            // The draft's own fields; what the app knows (projects, labels, settings) stays current.
            cleared.state.copy(
                allProjects = now.allProjects,
                allLabels = now.allLabels,
                places = now.places,
                proCapture = now.proCapture,
                templates = now.templates,
                parserConfig = now.parserConfig.copy(suppressTypes = cleared.state.parserConfig.suppressTypes),
                inboxProjectId = now.inboxProjectId,
                keepEntryOpen = now.keepEntryOpen,
                chipLayout = now.chipLayout,
                isSaving = false,
                savedTaskId = null,
                error = null,
                canUndoClear = false,
            )
        }
    }

    private fun forgetClearedDraft() {
        if (clearedDraft == null) return
        clearedDraft = null
        _uiState.update { it.copy(canUndoClear = false) }
    }

    /**
     * The chip layout as stored, for the sheet's first frame: whether it opens at full height is
     * decided before the state has caught up with the setting.
     */
    suspend fun chipLayoutNow(): EntryChipLayout = behaviorPrefsStore.getPrefs().first().entryChips

    fun reset() {
        clearedDraft = null
        suppressedRawTexts = emptyMap()
        pinnedTypes = emptySet()
        _uiState.update {
            it.copy(
                editingTemplate = null,
                madeFromTemplateId = null,
                canUndoClear = false,
                title = "",
                description = "",
                dueDate = seedDueDate ?: "",
                dueDateIsManual = false,
                priority = 0,
                priorityIsManual = false,
                projectIsManual = false,
                selectedLabelIds = seedLabelIds,
                reminders = emptyList(),
                manualRecurrence = null,
                placeTrigger = null,
                pickedPlace = null,
                subtasks = emptyList(),
                isSaving = false,
                savedTaskId = null,
                error = null,
                parseResult = null,
                suppressedTypes = emptySet(),
                pendingAttachmentUris = emptyList(),
                pendingAttachmentMimeType = null,
                pendingImages = emptyMap(),
            )
        }
    }

    internal companion object {
        val NEEDS_ALWAYS: UiText = UiText.Res(Res.string.entry_needs_always)

        /** `$Lalith` could not become a person (contract 21.5): the task was saved with the name in its title. */
        fun personNotMade(name: String, reason: UiText?): UiText {
            val why = when (reason) {
                is UiText.Raw -> reason.value.trim().trimEnd('.').takeIf { it.isNotEmpty() }?.let(UiText::Raw)
                else -> reason
            }
            return if (why == null) {
                UiText.Res(Res.string.entry_person_not_made, name)
            } else {
                UiText.Res(Res.string.entry_person_not_made_because, name, why)
            }
        }
    }
}
