package com.rendyhd.vicu.ui.screens.taskdetail

import com.rendyhd.vicu.i18n.labelText
import com.rendyhd.vicu.i18n.RuleText
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.common_add
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_clear
import com.rendyhd.vicu.resources.common_close
import com.rendyhd.vicu.resources.common_complete
import com.rendyhd.vicu.resources.common_delete
import com.rendyhd.vicu.resources.common_move_down
import com.rendyhd.vicu.resources.common_move_up
import com.rendyhd.vicu.resources.common_none
import com.rendyhd.vicu.resources.editor_add_file
import com.rendyhd.vicu.resources.editor_add_subtask
import com.rendyhd.vicu.resources.editor_arrive_named
import com.rendyhd.vicu.resources.editor_assign
import com.rendyhd.vicu.resources.editor_attach_description
import com.rendyhd.vicu.resources.editor_comments
import com.rendyhd.vicu.resources.editor_comments_description
import com.rendyhd.vicu.resources.editor_comments_description_new
import com.rendyhd.vicu.resources.editor_complete_confirm_body
import com.rendyhd.vicu.resources.editor_complete_task
import com.rendyhd.vicu.resources.editor_delete_attachment_body
import com.rendyhd.vicu.resources.editor_delete_attachment_title
import com.rendyhd.vicu.resources.editor_files_count
import com.rendyhd.vicu.resources.editor_footer
import com.rendyhd.vicu.resources.editor_footer_created
import com.rendyhd.vicu.resources.editor_menu_add_relation
import com.rendyhd.vicu.resources.task_attach_make_subtask_of
import com.rendyhd.vicu.resources.task_attach_remove_from_parent
import com.rendyhd.vicu.resources.editor_menu_break_into_steps
import com.rendyhd.vicu.resources.editor_menu_copy_notes
import com.rendyhd.vicu.resources.editor_menu_delete
import com.rendyhd.vicu.resources.editor_menu_duplicate
import com.rendyhd.vicu.resources.editor_menu_save_template
import com.rendyhd.vicu.resources.editor_more
import com.rendyhd.vicu.resources.editor_no_project
import com.rendyhd.vicu.resources.editor_open_named
import com.rendyhd.vicu.resources.editor_open_subtask
import com.rendyhd.vicu.resources.editor_place_chip
import com.rendyhd.vicu.resources.editor_pro_after
import com.rendyhd.vicu.resources.editor_pro_estimate
import com.rendyhd.vicu.resources.editor_pro_flag
import com.rendyhd.vicu.resources.editor_pro_flag_description
import com.rendyhd.vicu.resources.editor_pro_flagged
import com.rendyhd.vicu.resources.editor_pro_promise
import com.rendyhd.vicu.resources.editor_pro_start
import com.rendyhd.vicu.resources.editor_pro_start_date
import com.rendyhd.vicu.resources.editor_pro_starts
import com.rendyhd.vicu.resources.editor_pro_waits_on
import com.rendyhd.vicu.resources.editor_pro_waits_on_nothing
import com.rendyhd.vicu.resources.editor_add_description_relation
import com.rendyhd.vicu.resources.editor_relation
import com.rendyhd.vicu.resources.editor_relations
import com.rendyhd.vicu.resources.editor_relations_tasks
import com.rendyhd.vicu.resources.editor_reopen
import com.rendyhd.vicu.resources.editor_row_none_never
import com.rendyhd.vicu.resources.editor_save_named
import com.rendyhd.vicu.resources.editor_share_named
import com.rendyhd.vicu.resources.editor_subtask_title
import com.rendyhd.vicu.resources.editor_subtasks_description
import com.rendyhd.vicu.resources.editor_title_placeholder
import com.rendyhd.vicu.resources.editor_view_named
import com.rendyhd.vicu.resources.entry_attachments
import com.rendyhd.vicu.resources.picker_priority_title
import com.rendyhd.vicu.resources.entry_chip_project
import com.rendyhd.vicu.resources.entry_chip_remind
import com.rendyhd.vicu.resources.entry_chip_when
import com.rendyhd.vicu.resources.entry_chips_labels
import com.rendyhd.vicu.resources.entry_chips_repeat
import com.rendyhd.vicu.resources.entry_row_description
import com.rendyhd.vicu.resources.entry_row_none
import com.rendyhd.vicu.resources.entry_subtasks
import com.rendyhd.vicu.resources.entry_tray_pick_date
import com.rendyhd.vicu.resources.entry_tray_pick_time
import com.rendyhd.vicu.resources.entry_tray_remove_reminder
import com.rendyhd.vicu.resources.picker_reminders_remove_location
import com.rendyhd.vicu.resources.picker_reminders_title
import com.rendyhd.vicu.resources.task_complete_confirm_all
import com.rendyhd.vicu.resources.task_complete_confirm_title
import org.jetbrains.compose.resources.pluralStringResource
import com.rendyhd.vicu.ui.components.shared.LocalWhenChoices
import com.rendyhd.vicu.util.WhenChoices
import kotlinx.datetime.toLocalDateTime
import com.rendyhd.vicu.util.WhenValue
import com.rendyhd.vicu.util.DueDates
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.rendyhd.vicu.ui.components.shared.DragClickGuard
import com.rendyhd.vicu.ui.components.shared.dragClickGuardPresses
import com.rendyhd.vicu.ui.components.shared.listScrollbar
import com.rendyhd.vicu.location.LocationReminder
import com.rendyhd.vicu.ui.components.location.LocationDisclosureSheet
import com.rendyhd.vicu.ui.components.task.DeleteTaskDialog
import com.rendyhd.vicu.ui.components.task.PriorityMark
import com.rendyhd.vicu.util.RecurrenceValue
import com.rendyhd.vicu.util.RepeatPatterns
import com.rendyhd.vicu.util.SystemTimeSource
import com.rendyhd.vicu.util.WhenLogic
import com.rendyhd.vicu.util.WhenQuickChoice
import com.rendyhd.vicu.ui.rememberCameraCapture
import com.rendyhd.vicu.ui.rememberImagePicker
import com.rendyhd.vicu.ui.rememberFilePicker
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import com.rendyhd.vicu.ui.components.shared.VicuDragHandleBar
import com.rendyhd.vicu.ui.theme.rememberReduceMotion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.rendyhd.vicu.ui.components.task.LabelChip
import com.rendyhd.vicu.ui.components.task.subtaskProgressLabel
import com.rendyhd.vicu.util.subtaskProgress
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.rendyhd.vicu.ui.components.task.UploadingFileRow
import com.rendyhd.vicu.ui.components.task.WaitingUploadRow
import com.rendyhd.vicu.domain.model.Attachment
import com.rendyhd.vicu.domain.model.isViewableImage
import com.rendyhd.vicu.ui.components.task.ImageViewerDialog
import com.rendyhd.vicu.domain.model.toCollabUser
import com.rendyhd.vicu.ui.components.collab.AssignSheet
import com.rendyhd.vicu.ui.components.collab.AvatarStack
import com.rendyhd.vicu.ui.components.collab.CommentIcon
import com.rendyhd.vicu.ui.components.collab.LocalCollab
import com.rendyhd.vicu.util.Collaboration
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Timer
import com.rendyhd.vicu.data.repository.ProWorld
import com.rendyhd.vicu.ui.components.pro.LocalPro
import com.rendyhd.vicu.util.RelationPicking
import com.rendyhd.vicu.ui.components.pro.ProAfterSheet
import com.rendyhd.vicu.ui.components.pro.ProEstimateSheet
import com.rendyhd.vicu.ui.components.pro.ProPromiseSheet
import com.rendyhd.vicu.ui.components.pro.ProStartSheet
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.PlannerTimeline
import com.rendyhd.vicu.util.RelationKind
import com.rendyhd.vicu.util.pro.ProScreens
import com.rendyhd.vicu.util.pro.StartDates
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.JsonPrimitive
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.util.TimeBlocks
import androidx.compose.material3.LocalContentColor
import com.rendyhd.vicu.ui.components.picker.LabelPickerDialog
import com.rendyhd.vicu.ui.components.picker.PriorityPickerDialog
import com.rendyhd.vicu.ui.components.picker.ProjectPickerDialog
import com.rendyhd.vicu.ui.components.picker.RelationAddSheet
import com.rendyhd.vicu.ui.components.picker.SubtaskParentPicker
import com.rendyhd.vicu.ui.components.picker.ReminderPickerDialog
import com.rendyhd.vicu.ui.components.picker.RecurrencePickerSheet
import com.rendyhd.vicu.ui.components.picker.formatRecurrenceChipLabel
import com.rendyhd.vicu.ui.components.picker.WhenSheet
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.ui.components.shared.copyPlainText
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalClipboard
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.task.AnimatedCheckbox
import com.rendyhd.vicu.ui.components.task.DescriptionField
import com.rendyhd.vicu.ui.components.task.PlainNotesState
import com.rendyhd.vicu.ui.components.task.clearDescriptionEditorFocusOnHostTap
import com.rendyhd.vicu.ui.components.task.rememberDescriptionEditorController
import com.rendyhd.vicu.ui.components.task.NlpAutocompleteDropdown
import com.rendyhd.vicu.ui.components.task.NlpVisualTransformation
import com.rendyhd.vicu.ui.components.task.ParseChipRow
import com.rendyhd.vicu.permission.NotificationPermissionCoordinator
import org.koin.compose.koinInject
import com.rendyhd.vicu.ai.AiSettings
import com.rendyhd.vicu.ai.AiSettingsStore
import com.rendyhd.vicu.ai.AiText
import com.rendyhd.vicu.ai.dictation.DictationController
import com.rendyhd.vicu.voice.TaskDefaults
import org.koin.compose.viewmodel.koinViewModel
import com.rendyhd.vicu.location.label
import com.rendyhd.vicu.ui.components.location.LocationReminderDialog
import com.rendyhd.vicu.ui.components.location.PlacesViewModel
import com.rendyhd.vicu.util.Constants
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateUtils
import com.rendyhd.vicu.util.descendantsDepthFirst
import com.rendyhd.vicu.util.unfinishedDescendants
import com.rendyhd.vicu.util.ImageTokens
import com.rendyhd.vicu.util.ReminderFormat
import com.rendyhd.vicu.util.parseHexColor
import com.rendyhd.vicu.util.parser.getPrefixes
import sh.calvin.reorderable.ReorderableItem
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.rendyhd.vicu.resources.editor_subtask_added_by
import com.rendyhd.vicu.resources.editor_subtask_options
import com.rendyhd.vicu.util.SubtaskOrder
import sh.calvin.reorderable.rememberReorderableLazyListState
import sh.calvin.reorderable.rememberScroller
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.when_choices_move_by_step
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.ui.components.picker.labelText
import com.rendyhd.vicu.resources.editor_add_description_after
import com.rendyhd.vicu.resources.editor_add_description_assign
import com.rendyhd.vicu.resources.editor_add_description_comments
import com.rendyhd.vicu.resources.editor_add_description_estimate
import com.rendyhd.vicu.resources.editor_add_description_file
import com.rendyhd.vicu.resources.editor_add_description_flag
import com.rendyhd.vicu.resources.editor_add_description_labels
import com.rendyhd.vicu.resources.editor_add_description_priority
import com.rendyhd.vicu.resources.editor_add_description_promise
import com.rendyhd.vicu.resources.editor_add_description_remind
import com.rendyhd.vicu.resources.editor_add_description_repeat
import com.rendyhd.vicu.resources.editor_add_description_start
import com.rendyhd.vicu.resources.editor_add_description_subtasks
import com.rendyhd.vicu.resources.editor_add_description_when
import com.rendyhd.vicu.ui.components.collab.assignChipText
import com.rendyhd.vicu.ui.components.collab.collabNameList
import com.rendyhd.vicu.resources.editor_notes_clip_label

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDetailScreen(
    taskId: Long,
    onDismiss: () -> Unit,
    viewModel: TaskDetailViewModel,
    /** Opens another task (a subtask) in this screen; edits made here are saved first. */
    onOpenTask: (Long) -> Unit = {},
    /** The back gesture progress shared with [EditorOverlay]; null when the screen is shown without it. */
    backState: EditorBackState? = null,
    /** False while this editor is on its way out, so a second back goes on to the screen below. */
    backEnabled: Boolean = true,
    /** Edit in the answer to Save as template. */
    onEditTemplate: (String) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var showProjectPicker by remember { mutableStateOf(false) }
    var showAssignSheet by remember { mutableStateOf(false) }
    // Pro's sheet that is open (promise, start, estimate, after), by name so a rotation keeps it.
    var proSheet by rememberSaveable { mutableStateOf<String?>(null) }
    var showLabelPicker by remember { mutableStateOf(false) }
    var showReminderPicker by remember { mutableStateOf(false) }
    val notificationPermission: NotificationPermissionCoordinator = koinInject()
    val dictation: DictationController = koinInject()
    val aiSettings by koinInject<AiSettingsStore>().settings.collectAsStateWithLifecycle(initialValue = AiSettings())
    // The location reminder lives on this device only, apart from the task (PlacesViewModel).
    val placesViewModel: PlacesViewModel = koinViewModel()
    val editorTaskId = state.task?.id ?: taskId
    // Outside the list: the notes item is disposed when it scrolls away and must come back as it was.
    val plainNotes = remember(editorTaskId) { PlainNotesState() }
    val locationReminder by remember(editorTaskId) { placesViewModel.reminderFor(editorTaskId) }
        .collectAsStateWithLifecycle(initialValue = null)
    var showLocationDialog by remember { mutableStateOf(false) }
    var showPriorityPicker by remember { mutableStateOf(false) }
    var showRecurrencePicker by remember { mutableStateOf(false) }
    var subtaskInput by remember { mutableStateOf("") }
    var showSubtaskInput by remember { mutableStateOf(false) }
    var subtaskFieldFocused by remember { mutableStateOf(false) }
    // Armed by Done in the add field: the next new row brings the field back into view, once.
    var keepAddFieldInView by remember { mutableStateOf(false) }
    // The subtask whose menu is open (long press, 19.4).
    var subtaskMenuFor by remember { mutableStateOf<Long?>(null) }
    val collabUi = LocalCollab.current
    var showRelationPicker by remember { mutableStateOf(false) }
    // The kind the add sheet starts on: Blocked by, or the kind of the heading whose + opened it.
    var relationAddKind by remember { mutableStateOf(com.rendyhd.vicu.util.RelationKind.BLOCKED) }
    val openRelationAdd: (String) -> Unit = { kind ->
        relationAddKind = kind
        viewModel.setRelationSearchQuery("")
        showRelationPicker = true
    }
    // The relations the editor lists (3.10): by kind, without Blocked by while Pro's After holds it.
    val proAfterField = LocalPro.current.world.availabilityOn
    val relationGroups = remember(state.relations, proAfterField) {
        RelationPicking.groups(state.relations, leaveOut = if (proAfterField) setOf(com.rendyhd.vicu.util.RelationKind.BLOCKED) else emptySet())
    }
    val relationCount = relationGroups.sumOf { it.second.size }
    var showParentPicker by remember { mutableStateOf(false) }
    // The property whose presets are open in place ("date", "priority", "reminder", "repeat").
    var openRow by rememberSaveable(taskId) { mutableStateOf<String?>(null) }
    var titleFocused by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    // A held subtask can be let go over a drop zone at the bottom of the sheet to take it out of its
    // parent (section 24.6). Over the zone the finger is past the end of the list, where the list
    // would scroll on its own: it stands still there, and nothing reorders.
    var subtaskDragOut by remember { mutableStateOf<Task?>(null) }
    var overDropOut by remember { mutableStateOf(false) }
    var sheetCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var dropOutCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val subtaskScroller = rememberScroller(
        scrollableState = listState,
        // The library's own amount (a twentieth of the list's height every 100 ms), none over the zone.
        pixelAmountProvider = { if (overDropOut) 0f else listState.layoutInfo.viewportSize.height * 0.05f },
    )
    val subtaskReorder = rememberReorderableLazyListState(listState, scroller = subtaskScroller) { from, to ->
        if (overDropOut || !state.canMoveSubtasks) return@rememberReorderableLazyListState
        val fromId = (from.key as? String)?.removePrefix("subtask_")?.toLongOrNull() ?: return@rememberReorderableLazyListState
        val toId = (to.key as? String)?.removePrefix("subtask_")?.toLongOrNull() ?: return@rememberReorderableLazyListState
        viewModel.moveSubtask(fromId, toId)
        // Moving past another row: the long press became a drag, so its menu goes.
        subtaskMenuFor = null
    }
    var listHeightPx by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val notesClipLabel = stringResource(Res.string.editor_notes_clip_label)
    val relationSearchResults by viewModel.relationSearchResults.collectAsStateWithLifecycle()
    val isDarkTheme = isSystemInDarkTheme()
    var titleFieldValue by remember(taskId) {
        mutableStateOf(TextFieldValue(state.task?.title.orEmpty()))
    }
    // A task a template just made opens with its title selected, ready to be typed over.
    val titleFocus = remember { FocusRequester() }
    val titleKeyboard = LocalSoftwareKeyboardController.current
    val loadedTitle = state.task?.title
    LaunchedEffect(taskId, loadedTitle != null) {
        if (loadedTitle != null && viewModel.consumeSelectTitle(taskId)) {
            titleFieldValue = TextFieldValue(loadedTitle, TextRange(0, loadedTitle.length))
            // The title is an item of the list, composed after this runs; and the quick add sheet
            // that made the task has just put its keyboard away.
            delay(TITLE_KEYBOARD_DELAY_MS)
            titleFocus.requestFocus()
            titleKeyboard?.show()
        }
    }
    val descriptionEditorController = rememberDescriptionEditorController()
    val focusManager = LocalFocusManager.current
    val clipboard = LocalClipboard.current
    val openSubtask: (Long) -> Unit = { subtaskId ->
        // The description is typed into the editor, not yet into the view model: hand it over so
        // opening the subtask saves it with the rest.
        descriptionEditorController.flush()
        onOpenTask(subtaskId)
    }
    // Set when the editor is dismissed. From then on its state belongs to the save already started:
    // the exit animation only plays the visuals, and the view model may load another task before the
    // screen leaves composition, so nothing of this editor is read back into it.
    var dismissed by remember { mutableStateOf(false) }
    val dismissEditor = {
        descriptionEditorController.flush()
        // The save starts now, not when the exit animation ends and the screen is disposed.
        viewModel.saveIfChanged()
        dismissed = true
        onDismiss()
    }
    // Duplicate made its copy, or its Undo goes back to the original.
    LaunchedEffect(state.switchToTaskId) {
        state.switchToTaskId?.let { if (!dismissed) openSubtask(it) }
    }

    var attachmentPendingDelete by remember { mutableStateOf<Attachment?>(null) }
    var viewingAttachmentId by rememberSaveable { mutableStateOf<Long?>(null) }

    val filePickerLauncher = rememberFilePicker(viewModel::uploadAttachment)
    val imagePickerLauncher = rememberImagePicker(viewModel::addImageAttachment)
    val cameraLauncher = rememberCameraCapture(viewModel::addImageAttachment)

    LaunchedEffect(state.task?.title) {
        val title = state.task?.title ?: return@LaunchedEffect
        if (titleFieldValue.text != title) {
            titleFieldValue = titleFieldValue.copy(text = title)
        }
    }

    // Adding several subtasks in a row: each new row pushes the field down, so it is brought back
    // to just above the keyboard. Only for the row Done just added (armed there, used up here): a
    // count that changes for another reason (a sync, the server's id for a new row, someone else's
    // subtask) must not pull the list back to the field while the person is reading further up.
    LaunchedEffect(state.subtasks.size) {
        if (keepAddFieldInView) {
            keepAddFieldInView = false
            if (subtaskFieldFocused) listState.keepItemInView(ADD_SUBTASK_KEY, addSubtaskItemIndex(state.subtaskMain.size))
        }
    }

    // The person scrolls the list themselves: the add field lets go of the focus and the keyboard,
    // or Compose would keep bringing the focused field back into view (issue 119). Only a finger on
    // the list starts a drag interaction; the scrolls above are programmatic.
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start && subtaskFieldFocused) {
                keepAddFieldInView = false
                focusManager.clearFocus()
                titleKeyboard?.hide()
            }
        }
    }

    // The open list is read again every 15 s while the editor is on screen and the app in front
    // (19.5); coming back to the foreground starts the loop again, which reads at once.
    val lifecycleOwner = LocalLifecycleOwner.current
    val editorBusy by rememberUpdatedState(subtaskInput.isNotBlank() || descriptionEditorController.isEditorFocused)
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.keepSubtasksFresh { editorBusy }
        }
    }

    LaunchedEffect(state.isDeleted) {
        if (state.isDeleted) { dismissed = true; onDismiss() }
    }

    // The view model also saves on its own shortly after the last edit. These two are the final
    // saves: going to the background (the process can be killed there without the screen ever
    // leaving composition) and closing the screen.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (!dismissed) descriptionEditorController.flush()
        viewModel.saveIfChanged()
    }

    // Closing the screen (back, the close icon, or state.isDeleted) leaves composition and fires
    // this exactly once.
    DisposableEffect(Unit) {
        onDispose {
            // A dismissed editor was flushed and saved at the moment of dismissal; flushing it now
            // could write its text into whatever task the view model has loaded since.
            if (!dismissed) descriptionEditorController.flush()
            viewModel.saveIfChanged()
        }
    }

    // Predictive back: the editor follows the gesture (EditorOverlay scales and fades it by
    // backState.progress); a cancelled gesture springs back. Without a gesture (a button press,
    // three-button navigation) the editor just closes.
    EditorBackHandler(enabled = backEnabled, backState = backState) {
        dismissEditor()
    }

    // Pulling the sheet down (by its header, or past the top of the list) closes it once let go far
    // enough or with a flick; otherwise it springs back.
    val pull = remember { EditorPullState() }
    val density = LocalDensity.current
    val reduceMotion = rememberReduceMotion()
    val releasePull by rememberUpdatedState { velocity: Float ->
        if (editorPullCloses(pull.offset, velocity, density)) dismissEditor()
        if (dismissed) {
            pull.slideOut(scope, velocity, reduceMotion)
        } else {
            pull.springBack(scope, velocity, reduceMotion)
        }
    }
    val pullConnection = remember(pull) { EditorPullConnection(pull) { releasePull(it) } }

    // A sheet over the list (design concept 4): the list stays in view above it, under a scrim that
    // closes the editor when tapped. Not a ModalBottomSheet: its anchored drag has a nested-scroll
    // bug (issuetracker.google.com/issues/486562294, fixed only in alpha Compose) that made a
    // scrollable child shake on drag, so the pull down is the editor's own (EditorPull.kt): the
    // sheet only moves by what the list does not scroll. It also closes with the chevron, the scrim
    // or back (predictive: EditorOverlay scales and fades it by backState.progress).
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = editorPullScrimFraction(pull.offset, pull.sheetHeight) }
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = EDITOR_SCRIM_ALPHA))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = stringResource(Res.string.common_close),
                    onClick = dismissEditor,
                ),
        )
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = EDITOR_SHEET_TOP_GAP)
                .onSizeChanged { pull.sheetHeight = it.height.toFloat() }
                .graphicsLayer { translationY = pull.offset }
                .clearDescriptionEditorFocusOnHostTap(descriptionEditorController),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
                    .nestedScroll(pullConnection)
                    .onGloballyPositioned { sheetCoords = it }
                    // Whether the finger holding a subtask is over the drop zone (section 24.6).
                    // A finger coming up keeps the last answer: this reads before the held row, whose
                    // drag end decides with it and then clears it.
                    .followFinger { finger ->
                        if (finger == null) return@followFinger
                        val sheet = sheetCoords
                        val zone = dropOutCoords
                        val over = subtaskDragOut != null && sheet != null && zone != null &&
                            sheet.isAttached && zone.isAttached && sheet.localBoundingBoxOf(zone).contains(finger)
                        if (over && !overDropOut) haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        overDropOut = over
                    },
            ) {
            EditorHeader(
                modifier = Modifier.draggable(
                    state = rememberDraggableState { pull.dragBy(it) },
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity -> releasePull(velocity) },
                ),
                onClose = dismissEditor,
                onAddRelation = { openRelationAdd(com.rendyhd.vicu.util.RelationKind.BLOCKED) },
                onDelete = viewModel::requestDeleteTask,
                onDuplicate = {
                    descriptionEditorController.flush()
                    viewModel.duplicateTask()
                },
                // Make subtask of... (cross-app semantics 24.6): puts the task under another task.
                onMakeSubtask = if (viewModel.canAttachSubtask) {
                    { showParentPicker = true }
                } else {
                    null
                },
                onSaveAsTemplate = {
                    // The answer offers Edit on the snackbar, which the keyboard would cover.
                    focusManager.clearFocus()
                    descriptionEditorController.flush()
                    viewModel.saveAsTemplate(onEditTemplate)
                },
                menuEnabled = state.task != null,
                // Each line of the notes is its own field, so a selection cannot cross lines.
                onCopyNotes = state.task?.takeIf { AiText.hasNotes(it.description) }?.let {
                    {
                        descriptionEditorController.flush()
                        val notes = viewModel.uiState.value.task?.description
                        val text = AiText.htmlToPlain(ImageTokens.parseValue(notes.orEmpty()).first)
                        if (text.isNotEmpty()) scope.launch { clipboard.copyPlainText(notesClipLabel, text) }
                    }
                },
                // Break into steps (docs/ai-assistant-v1.md, section 4): the model's tasks become subtasks.
                onBreakIntoSteps = state.task?.takeIf { aiSettings.dictationReady && !it.done }?.let { task ->
                    {
                        val notes = AiText.htmlToPlain(task.description)
                        dictation.start(
                            transcript = if (notes.isEmpty()) task.title else task.title + "\n\n" + notes,
                            defaults = TaskDefaults(projectId = task.projectId),
                            parentTaskId = task.id,
                        )
                    }
                },
            )
            val task = state.task

            if (state.isLoading || task == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
                return@Column
            }

            val imageTokenIds = remember(task.description) {
                ImageTokens.findImageRefs(task.description)
                    .filterIsInstance<ImageTokens.ImageRef.Image>()
                    .map { it.attachmentId }
                    .toSet()
            }
            val visibleAttachments = state.attachments.filter {
                it.id !in imageTokenIds && it.id !in state.deletingAttachmentIds
            }
            val viewerImages = state.attachments.filter {
                it.isViewableImage && it.id !in state.deletingAttachmentIds
            }
            val viewerIndex = viewerImages.indexOfFirst { it.id == viewingAttachmentId }
            if (viewerIndex >= 0) {
                ImageViewerDialog(
                    taskId = task.id,
                    images = viewerImages.map { ImageTokens.ImageRef.Image(it.id) },
                    initialIndex = viewerIndex,
                    onDismiss = { viewingAttachmentId = null },
                    onSave = { id, report -> viewerImages.firstOrNull { it.id == id }?.let { viewModel.saveAttachment(it, report) } },
                    onShare = { id, report -> viewerImages.firstOrNull { it.id == id }?.let { viewModel.shareAttachment(it, report) } },
                    busyIds = state.downloadingAttachmentIds,
                )
            }

            // The notes' toolbar (Hide keyboard among it) sits under the list, on top of the keyboard,
            // while the notes are being edited: under a tall note it would be behind the keyboard.
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // The tallest it has been: the keyboard must not change where long notes fold.
                    .onSizeChanged { listHeightPx = maxOf(listHeightPx, it.height) }
                    .listScrollbar(listState)
                    .closeMenuWhenFingerMoves(menuOpen = { subtaskMenuFor != null }, close = { subtaskMenuFor = null })
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
            // The headline: the title reads as the task, not as a form field.
            item(key = "title") {
                var fieldSize by remember { mutableStateOf(IntSize.Zero) }
                Column {
                    Row(verticalAlignment = Alignment.Top) {
                        // Completes or reopens the task itself (not only its subtasks). Its 48 dp box
                        // and the title's first line share a centre 24 dp from the top.
                        AnimatedCheckbox(
                            done = task.done,
                            onToggle = viewModel::requestToggleDone,
                            contentDescription = stringResource(Res.string.editor_complete_task),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            BasicTextField(
                                value = titleFieldValue,
                                onValueChange = { newValue ->
                                    // One line: Enter must not insert a break, and pasted text loses its.
                                    val clean = newValue.text.withoutLineBreaks()
                                    titleFieldValue = if (clean == newValue.text) {
                                        newValue
                                    } else {
                                        newValue.copy(
                                            text = clean,
                                            selection = TextRange(
                                                newValue.selection.start.coerceAtMost(clean.length),
                                                newValue.selection.end.coerceAtMost(clean.length),
                                            ),
                                        )
                                    }
                                    viewModel.updateTitle(clean)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 6.dp)
                                    .focusRequester(titleFocus)
                                    .onSizeChanged { fieldSize = it }
                                    .onFocusChanged { titleFocused = it.isFocused },
                                textStyle = editorTitleStyle(),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                maxLines = 3,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                visualTransformation = NlpVisualTransformation(
                                    tokens = state.parseResult?.tokens ?: emptyList(),
                                    isDarkTheme = isDarkTheme,
                                ),
                                decorationBox = { inner ->
                                    Box {
                                        if (titleFieldValue.text.isEmpty()) {
                                            Text(
                                                text = stringResource(Res.string.editor_title_placeholder),
                                                style = editorTitleStyle(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        inner()
                                    }
                                },
                            )

                            NlpAutocompleteDropdown(
                                inputValue = titleFieldValue.text,
                                cursorPosition = titleFieldValue.selection.start,
                                prefixes = getPrefixes(state.parserConfig.syntaxMode),
                                projects = state.allProjects,
                                labels = state.allLabels,
                                enabled = state.parserConfig.enabled,
                                onSelect = { newText, newCursor ->
                                    titleFieldValue = TextFieldValue(
                                        text = newText,
                                        selection = TextRange(newCursor),
                                    )
                                    viewModel.updateTitle(newText)
                                },
                                anchorSize = fieldSize,
                            )
                        }
                    }

                    // What the title says that is not applied yet (it is applied when the task is saved).
                    val parseResult = state.parseResult
                    if (parseResult != null && parseResult.tokens.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ParseChipRow(
                            parseResult = parseResult,
                            isDarkTheme = isDarkTheme,
                            onDismiss = viewModel::suppressType,
                        )
                    }
                }
            }

            // Notes, as plain text under the headline
            item(key = "description") {
                DescriptionField(
                    value = task.description,
                    onValueChange = viewModel::updateDescription,
                    taskId = task.id,
                    isUploadingImage = state.isUploadingImage,
                    onAddImageClick = imagePickerLauncher,
                    onTakePhotoClick = cameraLauncher,
                    onRemoveImageAttachment = viewModel::deleteAttachment,
                    onImagePasted = viewModel::addImageAttachment,
                    editorController = descriptionEditorController,
                    plain = true,
                    hostedToolbar = true,
                    notesFoldHeight = with(density) { (listHeightPx / 2).toDp() }.coerceAtLeast(MIN_NOTES_FOLD),
                    plainNotesState = plainNotes,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // The likely next move as buttons: Today, Tomorrow, This weekend, Next week, without the
            // day the task is already due (quickMoves). Always an item, so the indexes after it stay put.
            item(key = "quick_moves") {
                val clockDay = LocalClockDay.current
                val moves = remember(task.dueDate, clockDay) { quickMoves(task.dueDate, clockDay.date, clockDay.zone, clockDay.weekStart) }
                if (!task.done && moves.isNotEmpty()) {
                    QuickMoveRow(moves = moves, onMove = viewModel::moveDue)
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            // The properties as rows, in the order of the desktop card bar (design-system-v1.md
            // section 4.1): date, priority, labels, subtasks, reminders, repeat, project, assign,
            // attachments, comments (assign and comments only on shared projects). A set property is
            // a row; an unset one waits in the Add row, in the same order. When, Priority, Remind and
            // Repeat open their presets in place; the others open their picker.
            item(key = "task_actions") {
                val clockDay = LocalClockDay.current
                val dateFormat = LocalDateFormat.current
                val hasDueDate = task.dueDate.isNotBlank() && !DateUtils.isNullDate(task.dueDate)
                val dueDateLabel = if (hasDueDate) {
                    DateDisplay.formatDue(DateContext.CHIP, task.dueDate, clockDay.date, clockDay.zone, dateFormat)
                } else {
                    null
                }
                val overdue = hasDueDate && DateUtils.isOverdue(task.dueDate, clockDay.date, clockDay.zone)
                val priorityLabel = priorityName(task.priority)
                val recurrence = RecurrenceValue(task.repeatAfter, task.repeatMode, RepeatPatterns.of(state.repeatPattern, task))
                val proWorld = LocalPro.current.world
                val repeatRule = proWorld.repeatRuleOf(task.id)
                val recurrenceLabel = formatRecurrenceChipLabel(recurrence, repeatRule, proWorld.availabilityOn)
                val locationLabel = locationReminder?.labelText()
                val hasReminder = task.reminders.isNotEmpty() || locationLabel != null
                val reminderText = RuleText.reminderSummary(task.reminders, dateFormat, locationLabel)?.text().orEmpty()
                val projectName = state.allProjects.find { it.id == task.projectId }?.title ?: stringResource(Res.string.editor_no_project)
                val (doneSubtasks, totalSubtasks) = remember(task.relatedTasks) { task.subtaskProgress() }
                val collab = LocalCollab.current
                val access = collab.access(task.projectId)
                val assignees = if (access.shared) collab.assignees(task) else emptyList()
                val signal = collab.signal(task)
                val places by placesViewModel.places.collectAsStateWithLifecycle()

                fun toggle(key: String) {
                    openRow = if (openRow == key) null else key
                }
                val openSubtasks: () -> Unit = {
                    showSubtaskInput = true
                    scope.launch { listState.animateScrollToItem(SUBTASKS_ITEM_INDEX) }
                }

                val entries = listOf(
                    EditorEntry("date", set = hasDueDate, addLabel = Res.string.entry_chip_when, addDescription = Res.string.editor_add_description_when, addIcon = Icons.Outlined.CalendarMonth, onAdd = { toggle("date") }) {
                        PropertyRow(
                            icon = Icons.Outlined.CalendarMonth,
                            name = stringResource(Res.string.entry_chip_when),
                            value = dueDateLabel,
                            description = stringResource(Res.string.entry_row_description, stringResource(Res.string.entry_chip_when), dueDateLabel ?: stringResource(Res.string.entry_row_none)),
                            onClick = { toggle("date") },
                            expandable = true,
                            open = openRow == "date",
                            emphasis = overdue,
                        )
                        RowPresets(visible = openRow == "date") {
                            // The account's day choices, then Move by for a task with a date (section 23).
                            val choices = LocalWhenChoices.current
                            val dueValue = WhenLogic.valueOfDue(task.dueDate, clockDay.zone)
                            val now = SystemTimeSource.now().toLocalDateTime(clockDay.zone)
                            WhenChoices.days(choices.days, now, choices.times, clockDay.weekStart)
                                .distinctBy { it.date to it.time }
                                .forEach { choice ->
                                    PresetChip(
                                        label = choice.id.labelText().text(),
                                        selected = dueValue.date == choice.date && (choice.time == null || choice.time == dueValue.time),
                                        onClick = {
                                            val due = choice.time?.let { WhenLogic.dueOf(WhenValue(choice.date, it), clockDay.zone)?.toString() }
                                                ?: movedDue(task.dueDate, choice.date, clockDay.zone)
                                            viewModel.setDueDate(due)
                                            openRow = null
                                        },
                                    )
                                }
                            val due = DateUtils.parseIsoDate(task.dueDate)
                            if (hasDueDate && due != null) {
                                choices.moveBy.forEach { step ->
                                    val day = WhenChoices.moveDay(DueDates.localDateOf(due, clockDay.zone), step, clockDay.date)
                                    PresetChip(
                                        label = stringResource(Res.string.when_choices_move_by_step, step.labelText().text(), DateDisplay.formatWeekdayDay(day, LocalDateFormat.current)),
                                        onClick = {
                                            viewModel.setDueDate(WhenChoices.moveBy(due, step, clockDay.date, clockDay.zone).toString())
                                            openRow = null
                                        },
                                    )
                                }
                            }
                            PresetChip(label = stringResource(Res.string.entry_tray_pick_date), onClick = { showDatePicker = true })
                            if (hasDueDate) {
                                PresetChip(label = stringResource(Res.string.common_clear), danger = true, onClick = {
                                    viewModel.clearDueDate()
                                    openRow = null
                                })
                            }
                        }
                    },
                    EditorEntry("priority", set = priorityLabel != null, addLabel = Res.string.picker_priority_title, addDescription = Res.string.editor_add_description_priority, addIcon = Icons.Outlined.Flag, onAdd = { toggle("priority") }) {
                        PropertyRow(
                            icon = Icons.Outlined.Flag,
                            name = stringResource(Res.string.picker_priority_title),
                            value = priorityLabel,
                            description = stringResource(Res.string.entry_row_description, stringResource(Res.string.picker_priority_title), priorityLabel ?: stringResource(Res.string.entry_row_none)),
                            onClick = { toggle("priority") },
                            expandable = true,
                            open = openRow == "priority",
                            trailing = {
                                PriorityMark(task.priority)
                                Text(priorityLabel.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                            },
                        )
                        RowPresets(visible = openRow == "priority") {
                            (1..4).forEach { level ->
                                PresetChip(
                                    label = priorityName(level).orEmpty(),
                                    selected = task.priority == level,
                                    onClick = {
                                        viewModel.setPriority(level)
                                        openRow = null
                                    },
                                )
                            }
                            if (priorityLabel != null) {
                                PresetChip(label = stringResource(Res.string.common_none), onClick = {
                                    viewModel.setPriority(0)
                                    openRow = null
                                })
                            }
                        }
                    },
                    EditorEntry("label", set = task.labels.isNotEmpty(), addLabel = Res.string.entry_chips_labels, addDescription = Res.string.editor_add_description_labels, addIcon = Icons.AutoMirrored.Outlined.Label, onAdd = { showLabelPicker = true }) {
                        LabelsPropertyRow(
                            icon = Icons.AutoMirrored.Outlined.Label,
                            name = stringResource(Res.string.entry_chips_labels),
                            description = stringResource(Res.string.entry_row_description, stringResource(Res.string.entry_chips_labels), task.labels.joinToString(", ") { it.title }),
                            onClick = { showLabelPicker = true },
                        ) {
                            task.labels.forEach { label ->
                                LabelChip(title = label.title, hexColor = label.hexColor)
                            }
                        }
                    },
                    EditorEntry("subtasks", set = totalSubtasks > 0, addLabel = Res.string.entry_subtasks, addDescription = Res.string.editor_add_description_subtasks, addIcon = Icons.Outlined.Checklist, onAdd = openSubtasks) {
                        PropertyRow(
                            icon = Icons.Outlined.Checklist,
                            name = stringResource(Res.string.entry_subtasks),
                            value = subtaskProgressLabel(doneSubtasks, totalSubtasks).text(),
                            description = stringResource(Res.string.editor_subtasks_description, doneSubtasks, totalSubtasks),
                            onClick = openSubtasks,
                        )
                    },
                    EditorEntry(
                        "relations",
                        set = relationCount > 0,
                        addLabel = Res.string.editor_relation,
                        addDescription = Res.string.editor_add_description_relation,
                        addIcon = Icons.Outlined.Link,
                        onAdd = { openRelationAdd(com.rendyhd.vicu.util.RelationKind.BLOCKED) },
                    ) {
                        val count = pluralStringResource(Res.plurals.editor_relations_tasks, relationCount, relationCount)
                        PropertyRow(
                            icon = Icons.Outlined.Link,
                            name = stringResource(Res.string.editor_relations),
                            value = count,
                            description = stringResource(Res.string.entry_row_description, stringResource(Res.string.editor_relations), count),
                            onClick = { openRelationAdd(com.rendyhd.vicu.util.RelationKind.BLOCKED) },
                        )
                    },
                    EditorEntry("reminder", set = hasReminder, addLabel = Res.string.entry_chip_remind, addDescription = Res.string.editor_add_description_remind, addIcon = Icons.Outlined.Notifications, onAdd = { toggle("reminder") }) {
                        PropertyRow(
                            icon = Icons.Outlined.Notifications,
                            name = stringResource(Res.string.entry_chip_remind),
                            value = reminderText.ifEmpty { null },
                            description = stringResource(Res.string.entry_row_description, stringResource(Res.string.picker_reminders_title), reminderText.ifEmpty { stringResource(Res.string.entry_row_none) }),
                            onClick = { toggle("reminder") },
                            expandable = true,
                            open = openRow == "reminder",
                        )
                        RowPresets(visible = openRow == "reminder") {
                            task.reminders.forEachIndexed { index, reminder ->
                                val text = RuleText.reminder(reminder, dateFormat).text()
                                PresetChip(
                                    label = text,
                                    selected = true,
                                    icon = Icons.Outlined.Notifications,
                                    onClick = { showReminderPicker = true },
                                    onRemove = { viewModel.removeReminder(index) },
                                    removeDescription = stringResource(Res.string.entry_tray_remove_reminder, text),
                                )
                            }
                            locationReminder?.let { location ->
                                PresetChip(
                                    label = location.labelText().text(),
                                    selected = true,
                                    icon = Icons.Outlined.Place,
                                    onClick = { showLocationDialog = true },
                                    onRemove = { placesViewModel.removeReminder(editorTaskId) },
                                    removeDescription = stringResource(Res.string.picker_reminders_remove_location),
                                )
                            }
                            // The times are read when the row opens, so "In 1 hour" means from now.
                            val presets = remember(openRow, task.dueDate, dateFormat) {
                                reminderPresets(task.dueDate, SystemTimeSource.now(), clockDay.zone, dateFormat)
                            }
                            presets.forEach { preset ->
                                PresetChip(label = preset.label.text(), onClick = {
                                    viewModel.addReminder(preset.reminder)
                                    // A reminder needs notifications: ask now if the permission is missing.
                                    notificationPermission.onFeatureEnabled()
                                    openRow = null
                                })
                            }
                            if (locationReminder == null) {
                                places.take(MAX_PLACE_PRESETS).forEach { place ->
                                    PresetChip(label = stringResource(Res.string.editor_arrive_named, place.name), icon = Icons.Outlined.Place, onClick = {
                                        placesViewModel.saveReminder(
                                            LocationReminder(
                                                taskId = editorTaskId,
                                                placeId = place.id,
                                                placeName = place.name,
                                                // A place saved on another phone has no position here yet;
                                                // the reminder syncs by place id and is watched once it is located.
                                                latitude = place.position?.latitude ?: 0.0,
                                                longitude = place.position?.longitude ?: 0.0,
                                            ),
                                        )
                                        // Explains and asks for Always when the app does not have it yet.
                                        placesViewModel.askForAccess()
                                        notificationPermission.onFeatureEnabled()
                                        openRow = null
                                    })
                                }
                                PresetChip(label = stringResource(Res.string.editor_place_chip), icon = Icons.Outlined.Place, onClick = { showLocationDialog = true })
                            }
                            PresetChip(label = stringResource(Res.string.entry_tray_pick_time), onClick = { showReminderPicker = true })
                        }
                    },
                    EditorEntry("repeat", set = recurrence.isRecurring, addLabel = Res.string.entry_chips_repeat, addDescription = Res.string.editor_add_description_repeat, addIcon = Icons.Outlined.Repeat, onAdd = { showRecurrencePicker = true }) {
                        PropertyRow(
                            icon = Icons.Outlined.Repeat,
                            name = stringResource(Res.string.entry_chips_repeat),
                            value = recurrenceLabel.ifBlank { null },
                            description = stringResource(Res.string.entry_row_description, stringResource(Res.string.entry_chips_repeat), recurrenceLabel.ifBlank { stringResource(Res.string.editor_row_none_never) }),
                            onClick = { showRecurrencePicker = true },
                        )
                    },
                    // A task always has a project, so this one is always a row.
                    EditorEntry("project", set = true) {
                        PropertyRow(
                            icon = Icons.Outlined.Folder,
                            name = stringResource(Res.string.entry_chip_project),
                            value = projectName,
                            description = stringResource(Res.string.entry_row_description, stringResource(Res.string.entry_chip_project), projectName),
                            onClick = { showProjectPicker = true },
                        )
                    },
                    EditorEntry(
                        "assign",
                        set = assignees.isNotEmpty(),
                        present = access.shared,
                        addLabel = Res.string.editor_assign, addDescription = Res.string.editor_add_description_assign,
                        addIcon = Icons.Outlined.Person,
                        addable = access.canWrite,
                        onAdd = { showAssignSheet = true },
                    ) {
                        // With read-only access the row shows the assignees and does not open.
                        PropertyRow(
                            icon = Icons.Outlined.Person,
                            name = stringResource(Res.string.editor_assign),
                            value = collabNameList(assignees, collab.state.me),
                            description = assignChipText(assignees, collab.state.me),
                            onClick = { showAssignSheet = true },
                            enabled = access.canWrite,
                            trailing = {
                                AvatarStack(people = assignees, size = 20.dp, ringColor = MaterialTheme.colorScheme.surfaceContainer, max = 3)
                                Text(
                                    text = collabNameList(assignees, collab.state.me),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    },
                    EditorEntry("attachments", set = state.attachments.isNotEmpty() || state.waitingUploads.isNotEmpty() || state.uploadingFiles.isNotEmpty(), addLabel = Res.string.editor_add_file, addDescription = Res.string.editor_add_description_file, addIcon = Icons.Outlined.AttachFile, onAdd = filePickerLauncher) {
                        val count = state.attachments.size + state.waitingUploads.size + state.uploadingFiles.size
                        PropertyRow(
                            icon = Icons.Outlined.AttachFile,
                            name = stringResource(Res.string.entry_attachments),
                            value = pluralStringResource(Res.plurals.editor_files_count, count, count),
                            description = pluralStringResource(Res.plurals.editor_attach_description, count, count),
                            onClick = filePickerLauncher,
                        )
                    },
                    EditorEntry(
                        "comments",
                        set = signal.commentCount > 0,
                        addLabel = Res.string.editor_comments, addDescription = Res.string.editor_add_description_comments,
                        addIcon = Icons.Outlined.ChatBubbleOutline,
                        onAdd = { collab.openComments(task.id) },
                    ) {
                        val count = signal.commentCount
                        PropertyRow(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            name = stringResource(Res.string.editor_comments),
                            value = count.toString(),
                            description = if (signal.isUnread) stringResource(Res.string.editor_comments_description_new, count) else stringResource(Res.string.editor_comments_description, count),
                            onClick = { collab.openComments(task.id) },
                            trailing = {
                                CommentIcon(
                                    unread = signal.isUnread,
                                    iconSize = 18.dp,
                                    tint = LocalContentColor.current,
                                    ringColor = MaterialTheme.colorScheme.surfaceContainer,
                                )
                                Text(text = count.toString(), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                            },
                        )
                    },
                ).plus(
                    // Pro's properties (contract 21.2 to 21.6); none while Pro is off.
                    proEditorEntries(
                        task = task,
                        world = LocalPro.current.world,
                        zone = LocalClockDay.current.zone,
                        fmt = LocalDateFormat.current,
                        openSheet = { proSheet = it },
                        setFlag = viewModel::setFlag,
                    ),
                ).filter { it.present }

                val rows = entries.filter { it.set || it.key == openRow }
                val unset = entries.filter { !it.set && it.key != openRow && it.addable }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PropertyGroup {
                        rows.forEachIndexed { index, entry ->
                            if (index > 0) PropertyDivider()
                            entry.row()
                        }
                    }
                    if (unset.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(Res.string.common_add),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, end = 2.dp),
                            )
                            unset.forEach { entry ->
                                val addName = stringResource(entry.addLabel)
                                AddPropertyChip(
                                    label = addName,
                                    icon = entry.addIcon,
                                    description = stringResource(entry.addDescription),
                                    onClick = entry.onAdd,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Subtasks (cross-app semantics 19): listed when there are some, or once "+ Subtasks" asked for the input
            if (state.subtasks.isNotEmpty() || showSubtaskInput) {
                item(key = "divider_subtasks") {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    SubtaskHeading(
                        done = state.subtasks.count { it.done },
                        total = state.subtasks.size,
                        canSort = state.canMoveSubtasks,
                        canChooseDone = state.subtasks.isNotEmpty() && task.id > 0L,
                        doneSetting = state.subtaskDone,
                        onSortAToZ = viewModel::sortSubtasksAToZ,
                        onDoneToEnd = viewModel::moveDoneSubtasksToEnd,
                        onDoneSetting = viewModel::setSubtaskDone,
                    )
                }

                // A row: press and hold for its menu, keep holding and move to drag it (19.4).
                val subtaskRow: @Composable LazyItemScope.(Task) -> Unit = { subtask ->
                    // Held, it reorders, or it is let go over the drop zone to leave the parent (24.6).
                    val canDragOut = state.canChangeSubtasks && viewModel.canAttachSubtask && subtask.id > 0L && task.id > 0L
                    val canDrag = state.canMoveSubtasks || canDragOut
                    ReorderableItem(subtaskReorder, key = "subtask_${subtask.id}", enabled = canDrag) { isDragging ->
                        val clickGuard = remember { DragClickGuard() }
                        val moveUpLabel = stringResource(Res.string.common_move_up)
                        val moveDownLabel = stringResource(Res.string.common_move_down)
                        val optionsLabel = stringResource(Res.string.editor_subtask_options)
                        val elevation by animateDpAsState(if (isDragging) 4.dp else 0.dp, label = "subtaskDragElevation") // i18n-ignore: animation name
                        val openMenu = {
                            subtaskMenuFor = subtask.id
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        val arrival = state.subtaskArrivals[subtask.id]
                            ?.takeIf { collabUi.access(task.projectId).shared && it.id != collabUi.state.me }
                            ?.let { person -> person.name.trim().ifEmpty { person.username } }
                        Box {
                            Surface(
                                modifier = Modifier.dragClickGuardPresses(clickGuard),
                                shadowElevation = elevation,
                                color = if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (canDrag) {
                                                Modifier
                                                    .longPressDraggableHandle(
                                                        onDragStarted = {
                                                            clickGuard.dragStarted()
                                                            viewModel.onSubtaskDragStarted(subtask.id)
                                                            overDropOut = false
                                                            if (canDragOut) subtaskDragOut = subtask
                                                            openMenu()
                                                        },
                                                        onDragStopped = {
                                                            val out = overDropOut && subtaskDragOut?.id == subtask.id
                                                            subtaskDragOut = null
                                                            overDropOut = false
                                                            if (out) {
                                                                subtaskMenuFor = null
                                                                viewModel.onSubtaskDraggedOut(subtask)
                                                            } else {
                                                                viewModel.onSubtaskDragStopped()
                                                            }
                                                        },
                                                    )
                                                    .clickable(onClickLabel = stringResource(Res.string.editor_open_subtask), onClick = clickGuard.guarded { openSubtask(subtask.id) })
                                            } else {
                                                Modifier.combinedClickable(
                                                    onClickLabel = stringResource(Res.string.editor_open_subtask),
                                                    onLongClickLabel = optionsLabel,
                                                    onLongClick = openMenu,
                                                    onClick = { openSubtask(subtask.id) },
                                                )
                                            },
                                        )
                                        .semantics {
                                            customActions = buildList {
                                                if (viewModel.canMoveSubtask(subtask.id, -1)) {
                                                    add(CustomAccessibilityAction(moveUpLabel) { viewModel.moveSubtaskBy(subtask.id, -1); true })
                                                }
                                                if (viewModel.canMoveSubtask(subtask.id, 1)) {
                                                    add(CustomAccessibilityAction(moveDownLabel) { viewModel.moveSubtaskBy(subtask.id, 1); true })
                                                }
                                                add(CustomAccessibilityAction(optionsLabel) { subtaskMenuFor = subtask.id; true })
                                            }
                                        }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = subtask.done,
                                        onCheckedChange = { viewModel.requestToggleSubtaskDone(subtask) },
                                        modifier = Modifier.semantics { contentDescription = subtask.title },
                                    )
                                    Text(
                                        text = subtask.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textDecoration = if (subtask.done) TextDecoration.LineThrough else null,
                                        color = if (subtask.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = arrival == null),
                                    )
                                    // Someone else added it while the task was open (19.5): their name, until the editor is left.
                                    if (arrival != null) {
                                        val addedBy = stringResource(Res.string.editor_subtask_added_by, arrival)
                                        Text(
                                            text = arrival,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .widthIn(max = 160.dp)
                                                .padding(start = 8.dp, end = 8.dp)
                                                .semantics { contentDescription = addedBy },
                                        )
                                    }
                                }
                            }
                            SubtaskRowMenu(
                                expanded = subtaskMenuFor == subtask.id,
                                onDismiss = { if (subtaskMenuFor == subtask.id) subtaskMenuFor = null },
                                actions = SubtaskMenuActions(
                                    moveToTop = { viewModel.moveSubtaskToTop(subtask.id) }
                                        .takeIf { viewModel.canMoveSubtask(subtask.id, TaskDetailViewModel.MOVE_TO_TOP) },
                                    moveToBottom = { viewModel.moveSubtaskToBottom(subtask.id) }
                                        .takeIf { viewModel.canMoveSubtask(subtask.id, TaskDetailViewModel.MOVE_TO_BOTTOM) },
                                    duplicate = { viewModel.duplicateSubtask(subtask) }
                                        .takeIf { state.canChangeSubtasks && subtask.id > 0L },
                                    open = { openSubtask(subtask.id) },
                                    removeFromParent = { viewModel.removeSubtaskFromParent(subtask) }
                                        .takeIf { state.canChangeSubtasks && viewModel.canAttachSubtask && subtask.id > 0L },
                                    delete = { viewModel.requestDeleteSubtask(subtask) }.takeIf { state.canChangeSubtasks },
                                ),
                            )
                        }
                    }
                }

                items(state.subtaskMain, key = { "subtask_${it.id}" }, contentType = { "subtask" }) { subtaskRow(this, it) }

                // Add subtask; while it has text it also finds subtasks (19.3)
                item(key = ADD_SUBTASK_KEY) {
                    if (showSubtaskInput) {
                        OutlinedTextField(
                            value = subtaskInput,
                            onValueChange = { subtaskInput = it },
                            placeholder = { Text(stringResource(Res.string.editor_subtask_title)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged {
                                    subtaskFieldFocused = it.isFocused
                                    if (!it.isFocused) keepAddFieldInView = false
                                },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (subtaskInput.isNotBlank()) {
                                        viewModel.createSubtask(subtaskInput.trim())
                                        subtaskInput = ""
                                        // The new row pushes the field down: it is brought back once, for this row only.
                                        keepAddFieldInView = true
                                    }
                                },
                            ),
                            trailingIcon = {
                                IconButton(onClick = {
                                    showSubtaskInput = false
                                    subtaskInput = ""
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.common_cancel))
                                }
                            },
                        )
                    } else {
                        TextButton(onClick = { showSubtaskInput = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(Res.string.editor_add_subtask))
                        }
                    }
                }
                if (showSubtaskInput) {
                    val byId = state.subtasks.associateBy { it.id }
                    val matches = SubtaskOrder.findSubtasks(
                        state.subtasks.map { SubtaskOrder.FindItem(it.id, it.title, it.done) },
                        subtaskInput,
                    ).mapNotNull(byId::get)
                    items(matches, key = { "subtask_match_${it.id}" }, contentType = { "subtask_match" }) { match ->
                        SubtaskMatchRow(match) {
                            viewModel.requestToggleSubtaskDone(match)
                            subtaskInput = ""
                        }
                    }
                }

                // Done subtasks after the open ones (19.2): under a heading, or behind a line.
                if (state.subtaskRest.isNotEmpty()) {
                    val hidden = state.subtaskDone == SubtaskOrder.SubtaskDoneSetting.HIDE && !state.showHiddenDone
                    if (hidden) {
                        item(key = "subtask_hidden_done") {
                            SubtaskHiddenDoneLine(state.subtaskRest.size, viewModel::showHiddenDoneSubtasks)
                        }
                    } else {
                        if (state.subtaskDone == SubtaskOrder.SubtaskDoneSetting.END) {
                            item(key = "subtask_done_heading") { SubtaskDoneHeading() }
                        }
                        items(state.subtaskRest, key = { "subtask_${it.id}" }, contentType = { "subtask" }) { subtaskRow(this, it) }
                    }
                }
            }

            // Relations (cross-app semantics 3.10): by kind, each kind the sheet offers with its own +.
            if (relationGroups.isNotEmpty()) {
                item(key = "divider_relations") {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        stringResource(Res.string.editor_relations),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                relationGroups.forEach { (kind, tasks) ->
                    item(key = "relation_header_$kind") {
                        RelationGroupHeader(
                            kind = kind,
                            onAdd = if (kind in RelationPicking.KINDS) ({ openRelationAdd(kind) }) else null,
                        )
                    }
                    items(tasks, key = { "relation_${kind}_${it.id}" }, contentType = { "relation" }) { related ->
                        val onRemove: (() -> Unit)? = when {
                            kind != com.rendyhd.vicu.util.RelationKind.PARENTTASK -> ({ viewModel.removeRelation(kind, related.id) })
                            // Remove from parent (cross-app semantics 24.4): the task stays where it is.
                            viewModel.canAttachSubtask -> ({ viewModel.removeFromParent(related.id) })
                            else -> null
                        }
                        RelationTaskRow(
                            related = related,
                            ownProjectId = state.task?.projectId,
                            projectTitleOf = { id -> state.allProjects.firstOrNull { it.id == id }?.title },
                            onOpen = { onOpenTask(related.id) },
                            onRemove = onRemove,
                            removeIsFromParent = kind == com.rendyhd.vicu.util.RelationKind.PARENTTASK,
                        )
                    }
                }
            }
            if (visibleAttachments.isNotEmpty() || state.waitingUploads.isNotEmpty() || state.uploadingFiles.isNotEmpty()) {
                item(key = "divider_attachments") {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(stringResource(Res.string.entry_attachments), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // "plan.pdf attached" for a screen reader, while the upload row turns into the file's own.
                    state.uploadNotice?.let { notice ->
                        val noticeText = notice.text()
                        Box(
                            modifier = Modifier.size(1.dp).semantics {
                                contentDescription = noticeText
                                liveRegion = LiveRegionMode.Polite
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                // Image-token-referenced attachments are hidden here — they render
                // as thumbnails inside DescriptionField instead.
                items(visibleAttachments, key = { "att_${it.id}" }, contentType = { "attachment" }) { attachment ->
                    // An image that cannot be drawn (offline, not really an image) is a file like any other.
                    var thumbnailFailed by remember(attachment.id) { mutableStateOf(false) }
                    val showsImage = attachment.isViewableImage && !thumbnailFailed
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                enabled = attachment.id !in state.downloadingAttachmentIds,
                                onClickLabel = stringResource(if (showsImage) Res.string.editor_view_named else Res.string.editor_open_named, attachment.fileName),
                            ) {
                                if (showsImage) viewingAttachmentId = attachment.id else viewModel.openAttachment(attachment)
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showsImage) {
                            AsyncImage(
                                // VikunjaImages rewrites the placeholder host to the server and adds the sign-in.
                                model = "http://localhost/tasks/${task.id}/attachments/${attachment.id}?preview_size=md",
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                onError = { thumbnailFailed = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                            )
                        } else {
                            Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(if (showsImage) 12.dp else 8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = attachment.fileName,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            if (attachment.fileSize > 0) {
                                val sizeStr = when {
                                    attachment.fileSize > 1_048_576 -> "${attachment.fileSize / 1_048_576} MB"
                                    attachment.fileSize > 1024 -> "${attachment.fileSize / 1024} KB"
                                    else -> "${attachment.fileSize} B"
                                }
                                Text(
                                    text = sizeStr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (attachment.id in state.downloadingAttachmentIds) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            IconButton(onClick = { viewModel.saveAttachment(attachment) }) {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = stringResource(Res.string.editor_save_named, attachment.fileName),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = { viewModel.shareAttachment(attachment) }) {
                                Icon(
                                    Icons.Default.Share,
                                    contentDescription = stringResource(Res.string.editor_share_named, attachment.fileName),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        IconButton(onClick = { attachmentPendingDelete = attachment }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(Res.string.common_delete),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                // Files on their way now, where their own rows will be once they are listed.
                items(state.uploadingFiles, key = { "up_${it.key}" }, contentType = { "uploading_file" }) { file ->
                    UploadingFileRow(file = file)
                }
                // Files attached while the server could not be reached, after the uploaded ones.
                items(state.waitingUploads, key = { "wait_${it.id}" }, contentType = { "waiting_upload" }) { upload ->
                    WaitingUploadRow(
                        upload = upload,
                        onRetry = { viewModel.retryWaitingUpload(upload.id) },
                        onRemove = { viewModel.removeWaitingUpload(upload.id) },
                    )
                }
            }

            // The footer: when it was made, and that nothing needs saving.
            item(key = "footer") {
                Spacer(modifier = Modifier.height(16.dp))
                val footer = if (DateUtils.isNullDate(task.created)) {
                    stringResource(Res.string.editor_footer)
                } else {
                    stringResource(
                        Res.string.editor_footer_created,
                        DateDisplay.formatDayMonthYear(task.created, LocalClockDay.current.zone, LocalDateFormat.current),
                    )
                }
                Text(
                    text = footer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(24.dp))
            }


            // Error display
            if (state.error != null) {
                item(key = "error") {
                    Text(
                        text = state.error?.text().orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
            val draggedOut = subtaskDragOut
            if (draggedOut != null) {
                // While a subtask is held: let go here to take it out of this task (section 24.6).
                SubtaskDropOutZone(
                    parentTitle = task.title,
                    active = overDropOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .heightIn(min = 48.dp)
                        .onGloballyPositioned { dropOutCoords = it },
                )
            } else if (descriptionEditorController.isEditorFocused) {
                descriptionEditorController.hostedToolbar?.invoke(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                )
            } else if (!titleFocused && !subtaskFieldFocused) {
                // Complete (or Reopen) in thumb reach; it steps aside while the keyboard types.
                FilledTonalButton(
                    onClick = viewModel::requestToggleDone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(if (task.done) Res.string.editor_reopen else Res.string.common_complete))
                }
            }
            }
        }
    }

    attachmentPendingDelete?.let { attachment ->
        AlertDialog(
            onDismissRequest = { attachmentPendingDelete = null },
            title = { Text(stringResource(Res.string.editor_delete_attachment_title)) },
            text = { Text(stringResource(Res.string.editor_delete_attachment_body, attachment.fileName)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        attachmentPendingDelete = null
                        viewModel.deleteAttachment(attachment.id)
                    },
                ) { Text(stringResource(Res.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { attachmentPendingDelete = null }) { Text(stringResource(Res.string.common_cancel)) } },
        )
    }

    // Delete confirmation dialog
    if (state.showDeleteConfirmation) {
        val descendantCount = state.task?.descendantsDepthFirst()?.size
            ?.takeIf { it > 0 }
            ?: state.subtasks.size
        DeleteTaskDialog(
            descendantCount = descendantCount,
            onDelete = { deleteSubtasks -> viewModel.deleteTask(deleteSubtasks = deleteSubtasks) },
            onDismiss = viewModel::dismissDeleteConfirmation,
        )
    }

    if (state.showCompleteConfirmation) {
        val count = state.task?.unfinishedDescendants()?.size ?: 0
        AlertDialog(
            onDismissRequest = viewModel::dismissCompletion,
            title = { Text(stringResource(Res.string.task_complete_confirm_title)) },
            text = {
                Text(pluralStringResource(Res.plurals.editor_complete_confirm_body, count, count))
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmCompletion) { Text(stringResource(Res.string.task_complete_confirm_all)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissCompletion) { Text(stringResource(Res.string.common_cancel)) }
            },
        )
    }

    state.pendingSubtaskDelete?.let { subtask ->
        DeleteTaskDialog(
            descendantCount = subtask.descendantsDepthFirst().size,
            onDelete = { deleteSubtasks -> viewModel.confirmDeleteSubtask(deleteSubtasks) },
            onDismiss = viewModel::dismissDeleteSubtask,
        )
    }

    state.pendingSubtaskCompletion?.let { subtask ->
        val count = subtask.descendantsDepthFirst().count { !it.done }
        AlertDialog(
            onDismissRequest = viewModel::dismissSubtaskCompletion,
            title = { Text(stringResource(Res.string.task_complete_confirm_title)) },
            text = {
                Text(pluralStringResource(Res.plurals.editor_complete_confirm_body, count, count))
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmSubtaskCompletion) { Text(stringResource(Res.string.task_complete_confirm_all)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissSubtaskCompletion) { Text(stringResource(Res.string.common_cancel)) }
            },
        )
    }

    // Picker dialogs
    if (showDatePicker) {
        WhenSheet(
            currentDate = state.task?.dueDate,
            onDateSelected = viewModel::setDueDate,
            onClearDate = viewModel::clearDueDate,
            onDismiss = { showDatePicker = false },
        )
    }

    val proTask = state.task
    val pro = LocalPro.current
    if (proSheet != null && proTask != null && pro.world.on) {
        val closeSheet = { proSheet = null }
        val zone = LocalClockDay.current.zone
        when (proSheet) {
            PRO_PROMISE -> ProPromiseSheet(
                task = proTask,
                world = pro.world,
                onSave = { value, retitle ->
                    viewModel.markManuallyEdited(com.rendyhd.vicu.util.parser.TokenType.PERSON)
                    pro.actions?.setPromise(proTask, value)
                    if (retitle != null) viewModel.updateTitle(retitle)
                },
                onRemove = {
                    viewModel.markManuallyEdited(com.rendyhd.vicu.util.parser.TokenType.PERSON)
                    pro.actions?.setPromise(proTask, null)
                },
                onDismiss = closeSheet,
            )
            PRO_START -> ProStartSheet(
                current = StartDates.startDayOf(proTask, zone),
                onSet = { day ->
                    viewModel.setStartDate(day)
                    closeSheet()
                },
                onDismiss = closeSheet,
            )
            PRO_ESTIMATE -> ProEstimateSheet(
                current = pro.world.estimateOf(proTask.id),
                onSet = { minutes ->
                    viewModel.markManuallyEdited(com.rendyhd.vicu.util.parser.TokenType.ESTIMATE)
                    pro.actions?.setEstimate(proTask.id, minutes)
                    closeSheet()
                },
                onDismiss = closeSheet,
            )
            PRO_AFTER -> ProAfterSheet(
                task = proTask,
                world = pro.world,
                onAdd = { other -> pro.actions?.setAfter(proTask, other, add = true) },
                onRemove = { other -> pro.actions?.setAfter(proTask, other, add = false) },
                onDismiss = closeSheet,
            )
        }
    }

    if (showAssignSheet) {
        state.task?.let { current ->
            AssignSheet(
                task = current,
                projectTitle = state.allProjects.find { it.id == current.projectId }?.title.orEmpty(),
                onDismiss = { showAssignSheet = false },
            )
        }
    }

    if (showProjectPicker) {
        ProjectPickerDialog(
            projects = state.allProjects,
            selectedProjectId = state.task?.projectId,
            onProjectSelected = viewModel::setProject,
            onDismiss = { showProjectPicker = false },
            inboxProjectId = state.inboxProjectId,
        )
    }

    if (showLabelPicker) {
        val currentLabels = state.task?.labels ?: emptyList()
        LabelPickerDialog(
            allLabels = state.allLabels,
            selectedLabelIds = currentLabels.map { it.id }.toSet(),
            onToggleLabel = { labelId ->
                if (currentLabels.any { it.id == labelId }) {
                    viewModel.removeLabel(labelId)
                } else {
                    viewModel.addLabel(labelId)
                }
            },
            onCreateLabel = viewModel::createAndAddLabel,
            onDismiss = { showLabelPicker = false },
        )
    }

    if (showReminderPicker) {
        ReminderPickerDialog(
            reminders = state.task?.reminders ?: emptyList(),
            onAddReminder = { reminder ->
                viewModel.addReminder(reminder)
                // A reminder needs notifications: ask now if the permission is missing.
                notificationPermission.onFeatureEnabled()
            },
            onRemoveReminder = viewModel::removeReminder,
            onDismiss = { showReminderPicker = false },
            onEditReminder = viewModel::editReminder,
            dueDate = state.task?.dueDate ?: "",
            locationReminder = locationReminder,
            onLocationClick = {
                showReminderPicker = false
                showLocationDialog = true
            },
            onRemoveLocation = { placesViewModel.removeReminder(editorTaskId) },
        )
    }

    // The permission explanation for the "Arrive: Home" presets; the location dialog hosts its own.
    if (!showLocationDialog) LocationDisclosureSheet(placesViewModel)

    if (showLocationDialog) {
        LocationReminderDialog(
            taskId = editorTaskId,
            existing = locationReminder,
            viewModel = placesViewModel,
            onSaved = {
                showLocationDialog = false
                // A location reminder is a notification too.
                notificationPermission.onFeatureEnabled()
            },
            onDismiss = { showLocationDialog = false },
        )
    }

    if (showPriorityPicker) {
        PriorityPickerDialog(
            current = state.task?.priority ?: 0,
            onPick = viewModel::setPriority,
            onDismiss = { showPriorityPicker = false },
        )
    }

    if (showRecurrencePicker) {
        val activeTask = state.task
        val proAvailable = pro.world.availabilityOn && activeTask != null && activeTask.id > 0L
        RecurrencePickerSheet(
            current = activeTask?.let {
                RecurrenceValue(it.repeatAfter, it.repeatMode, RepeatPatterns.of(state.repeatPattern, it))
            } ?: RecurrenceValue.NONE,
            dueDate = activeTask?.dueDate.orEmpty(),
            proEnabled = proAvailable,
            repeatRule = if (proAvailable) pro.world.repeatRuleOf(activeTask.id) else null,
            onSave = { change, rule ->
                viewModel.setRecurrence(change)
                if (proAvailable) {
                    pro.actions?.setRepeatRule(activeTask.id, rule)
                }
            },
            onDismiss = { showRecurrencePicker = false },
        )
    }

    if (showParentPicker) {
        state.task?.let { task ->
            SubtaskParentPicker(
                attaching = listOf(task.id),
                onPick = { parentId ->
                    showParentPicker = false
                    viewModel.attachTo(parentId)
                },
                onDismiss = { showParentPicker = false },
            )
        }
    }

    if (showRelationPicker) {
        val projectTitles = remember(state.allProjects) { state.allProjects.associate { it.id to it.title } }
        val editing = state.task
        if (editing != null) {
            RelationAddSheet(
                task = editing,
                candidates = relationSearchResults,
                initialKind = relationAddKind,
                projectTitleOf = projectTitles::get,
                onQueryChange = { viewModel.setRelationSearchQuery(it) },
                onPick = { otherId, kind ->
                    viewModel.addRelation(otherId, kind)
                    showRelationPicker = false
                },
                onDismiss = { showRelationPicker = false },
            )
        }
    }
}

/** Where the subtasks section starts in the editor's list: after the headline, the notes, the quick moves and the properties. */
private const val TITLE_KEYBOARD_DELAY_MS = 300L
private const val SUBTASKS_ITEM_INDEX = 4

private const val ADD_SUBTASK_KEY = "add_subtask"

/** The add-subtask field's place in the list: after the section's heading and its [subtasks] rows. */
private fun addSubtaskItemIndex(subtasks: Int): Int = SUBTASKS_ITEM_INDEX + 1 + subtasks

/**
 * Scrolls by what it takes to show the whole item [key] at the bottom of the list. An item that is
 * already in view stays put; one past the end is first brought into the viewport.
 */
private suspend fun LazyListState.keepItemInView(key: Any, index: Int) {
    withFrameNanos { } // The new row is laid out by then.
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.key == key }
    if (item == null) {
        animateScrollToItem(index, scrollOffset = -info.viewportEndOffset / 2)
        return
    }
    val overflow = item.offset + item.size - info.viewportEndOffset
    if (overflow > 0) animateScrollBy(overflow.toFloat())
}

/** Long notes fold at about half of what is visible, never lower than this. */
private val MIN_NOTES_FOLD = 200.dp

/** How many saved places the Remind row offers as "Arrive: Home" presets. */
private const val MAX_PLACE_PRESETS = 3

/** The scrim over the list behind the editor. */
private const val EDITOR_SCRIM_ALPHA = 0.32f

/** The gap between the status bar and the editor sheet, where the list stays in view. */
private val EDITOR_SHEET_TOP_GAP = 12.dp

/** The headline: the title reads as the task, semibold, a step under the page title. */
@Composable
internal fun editorTitleStyle(): TextStyle =
    MaterialTheme.typography.titleLarge.copy(
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )

/**
 * A property of the editor: [row] draws it when [set] (or while its presets are open); otherwise it
 * waits in the Add row as [addLabel]. [present] is false where the property does not exist (assign
 * and comments outside shared projects); [addable] false keeps it out of the Add row.
 */
private class EditorEntry(
    val key: String,
    val set: Boolean,
    val present: Boolean = true,
    val addLabel: StringResource = Res.string.common_add,
    /** What a screen reader says for the chip in the Add row: "Add when". */
    val addDescription: StringResource = Res.string.common_add,
    val addIcon: ImageVector = Icons.Outlined.Add,
    val addable: Boolean = true,
    val onAdd: () -> Unit = {},
    val row: @Composable () -> Unit,
)

/**
 * The top of the editor sheet: close on the left, the handle that says it pulls down, the task menu
 * (relation, delete) on the right.
 */
@Composable
private fun EditorHeader(
    onClose: () -> Unit,
    onAddRelation: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onSaveAsTemplate: () -> Unit,
    onMakeSubtask: (() -> Unit)? = null,
    menuEnabled: Boolean,
    modifier: Modifier = Modifier,
    onBreakIntoSteps: (() -> Unit)? = null,
    onCopyNotes: (() -> Unit)? = null,
) {
    var showMore by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = stringResource(Res.string.common_close))
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            VicuDragHandleBar()
        }
        Box {
            IconButton(onClick = { showMore = true }, enabled = menuEnabled) {
                Icon(Icons.Default.MoreHoriz, contentDescription = stringResource(Res.string.editor_more))
            }
            DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.editor_menu_add_relation)) },
                    onClick = {
                        showMore = false
                        onAddRelation()
                    },
                )
                if (onMakeSubtask != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.task_attach_make_subtask_of)) },
                        onClick = {
                            showMore = false
                            onMakeSubtask()
                        },
                    )
                }
                if (onBreakIntoSteps != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.editor_menu_break_into_steps)) },
                        onClick = {
                            showMore = false
                            onBreakIntoSteps()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.editor_menu_duplicate)) },
                    onClick = {
                        showMore = false
                        onDuplicate()
                    },
                )
                if (onCopyNotes != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.editor_menu_copy_notes)) },
                        onClick = {
                            showMore = false
                            onCopyNotes()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.editor_menu_save_template)) },
                    onClick = {
                        showMore = false
                        onSaveAsTemplate()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.editor_menu_delete), color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        showMore = false
                        onDelete()
                    },
                )
            }
        }
    }
}

/** The quick moves: tonal buttons that scroll sideways when they do not fit. */
@Composable
private fun QuickMoveRow(moves: List<WhenQuickChoice>, onMove: (WhenQuickChoice) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        moves.forEach { move ->
            FilledTonalButton(
                onClick = { onMove(move) },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
                modifier = Modifier.heightIn(min = 40.dp),
            ) {
                Icon(quickMoveIcon(move.id), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(quickMoveName(move).text())
            }
        }
    }
}

private fun quickMoveIcon(id: WhenQuickChoice.Id): ImageVector = when (id) {
    WhenQuickChoice.Id.TODAY -> Icons.Outlined.WbSunny
    WhenQuickChoice.Id.TOMORROW -> Icons.Outlined.Today
    WhenQuickChoice.Id.WEEKEND -> Icons.Outlined.Weekend
    WhenQuickChoice.Id.NEXT_WEEK -> Icons.Outlined.DateRange
}

private const val PRO_PROMISE = "promise"
private const val PRO_START = "start"
private const val PRO_ESTIMATE = "estimate"
private const val PRO_AFTER = "after"

/**
 * Pro's properties of the editor (contract 21.2 to 21.6, the desktop's card chips): the promise
 * while the promises layer is on; the start date (not while the task has a time block, which holds
 * the start), the estimate, after and the flag while the availability layer is on.
 */
private fun proEditorEntries(
    task: Task,
    world: ProWorld,
    zone: TimeZone,
    fmt: DateDisplayFormat,
    openSheet: (String) -> Unit,
    setFlag: (Boolean) -> Unit,
): List<EditorEntry> {
    if (!world.on) return emptyList()
    val start = StartDates.startDayOf(task, zone)
    val estimate = world.estimateOf(task.id)
    val blockers = (world.openById[task.id] ?: task).relatedTasks[RelationKind.BLOCKED].orEmpty()
    val afterText = RuleText.afterValue(blockers.map { it.title })
    val promise = world.promiseFor(task)
    // Who it is from and who it was made to (contract 21.6): "From Jan, for Leadership team".
    val promiseText = world.promiseLine(promise)
    return listOf(
        EditorEntry(
            "pro_promise",
            set = promiseText != null,
            present = world.promisesOn,
            addLabel = Res.string.editor_pro_promise, addDescription = Res.string.editor_add_description_promise,
            addIcon = Icons.Outlined.Handshake,
            onAdd = { openSheet(PRO_PROMISE) },
        ) {
            PropertyRow(
                icon = Icons.Outlined.Handshake,
                name = stringResource(Res.string.editor_pro_promise),
                value = promiseText?.text(),
                description = stringResource(Res.string.entry_row_description, stringResource(Res.string.editor_pro_promise), promiseText?.text() ?: stringResource(Res.string.entry_row_none)),
                onClick = { openSheet(PRO_PROMISE) },
            )
        },
        EditorEntry(
            "pro_start",
            set = start != null,
            present = world.availabilityOn && TimeBlocks.blockOf(task, zone) == null,
            addLabel = Res.string.editor_pro_start, addDescription = Res.string.editor_add_description_start,
            addIcon = Icons.Outlined.EventAvailable,
            onAdd = { openSheet(PRO_START) },
        ) {
            val startText = start?.let {
                stringResource(
                    Res.string.editor_pro_starts,
                    com.rendyhd.vicu.util.DateDisplay.formatWeekdayDate(it, world.today, fmt),
                )
            }
            PropertyRow(
                icon = Icons.Outlined.EventAvailable,
                name = stringResource(Res.string.editor_pro_start),
                value = startText,
                description = stringResource(Res.string.entry_row_description, stringResource(Res.string.editor_pro_start_date), startText ?: stringResource(Res.string.entry_row_none)),
                onClick = { openSheet(PRO_START) },
            )
        },
        EditorEntry(
            "pro_estimate",
            set = estimate != null,
            present = world.availabilityOn,
            addLabel = Res.string.editor_pro_estimate, addDescription = Res.string.editor_add_description_estimate,
            addIcon = Icons.Outlined.Timer,
            onAdd = { openSheet(PRO_ESTIMATE) },
        ) {
            val text = estimate?.let(PlannerTimeline::formatLength)
            PropertyRow(
                icon = Icons.Outlined.Timer,
                name = stringResource(Res.string.editor_pro_estimate),
                value = text,
                description = stringResource(Res.string.entry_row_description, stringResource(Res.string.editor_pro_estimate), text ?: stringResource(Res.string.entry_row_none)),
                onClick = { openSheet(PRO_ESTIMATE) },
            )
        },
        EditorEntry(
            "pro_after",
            set = afterText != null,
            present = world.availabilityOn,
            addLabel = Res.string.editor_pro_after, addDescription = Res.string.editor_add_description_after,
            addIcon = Icons.Outlined.Link,
            onAdd = { openSheet(PRO_AFTER) },
        ) {
            PropertyRow(
                icon = Icons.Outlined.Link,
                name = stringResource(Res.string.editor_pro_after),
                value = afterText?.text(),
                description = stringResource(Res.string.editor_pro_waits_on, afterText?.text() ?: stringResource(Res.string.editor_pro_waits_on_nothing)),
                onClick = { openSheet(PRO_AFTER) },
            )
        },
        EditorEntry(
            "pro_flag",
            set = task.isFavorite,
            present = world.availabilityOn,
            addLabel = Res.string.editor_pro_flag, addDescription = Res.string.editor_add_description_flag,
            addIcon = Icons.Filled.Flag,
            onAdd = { setFlag(true) },
        ) {
            PropertyRow(
                icon = Icons.Filled.Flag,
                name = stringResource(Res.string.editor_pro_flag),
                value = stringResource(Res.string.editor_pro_flagged),
                description = stringResource(Res.string.editor_pro_flag_description),
                onClick = { setFlag(false) },
            )
        },
    )
}
