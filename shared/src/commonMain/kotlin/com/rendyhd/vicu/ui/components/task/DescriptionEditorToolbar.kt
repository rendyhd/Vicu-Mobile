package com.rendyhd.vicu.ui.components.task

import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_remove
import com.rendyhd.vicu.resources.editor_link_add
import com.rendyhd.vicu.resources.editor_link_blank
import com.rendyhd.vicu.resources.editor_link_edit
import com.rendyhd.vicu.resources.editor_link_invalid
import com.rendyhd.vicu.resources.editor_link_text
import com.rendyhd.vicu.resources.editor_link_url
import com.rendyhd.vicu.resources.editor_toolbar_bold
import com.rendyhd.vicu.resources.editor_toolbar_bullet_list
import com.rendyhd.vicu.resources.editor_toolbar_checklist
import com.rendyhd.vicu.resources.editor_toolbar_hide_keyboard
import com.rendyhd.vicu.resources.editor_toolbar_indent_decrease
import com.rendyhd.vicu.resources.editor_toolbar_indent_increase
import com.rendyhd.vicu.resources.editor_toolbar_inline_code
import com.rendyhd.vicu.resources.editor_toolbar_italic
import com.rendyhd.vicu.resources.editor_toolbar_link
import com.rendyhd.vicu.resources.editor_toolbar_mixed
import com.rendyhd.vicu.resources.editor_toolbar_move_down
import com.rendyhd.vicu.resources.editor_toolbar_move_up
import com.rendyhd.vicu.resources.editor_toolbar_numbered_list
import com.rendyhd.vicu.resources.editor_toolbar_off
import com.rendyhd.vicu.resources.editor_toolbar_on
import com.rendyhd.vicu.resources.editor_toolbar_redo
import com.rendyhd.vicu.resources.editor_toolbar_strikethrough
import com.rendyhd.vicu.resources.editor_toolbar_underline
import com.rendyhd.vicu.resources.editor_toolbar_undo
import com.rendyhd.vicu.resources.common_apply
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.StrikethroughS
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.linreal.cascade.editor.action.ConvertBlockType
import io.github.linreal.cascade.editor.action.MoveBlocks
import io.github.linreal.cascade.editor.core.BlockType
import io.github.linreal.cascade.editor.core.SpanStyle
import io.github.linreal.cascade.editor.registry.BlockCallbacks
import io.github.linreal.cascade.editor.richtext.LinkActions
import io.github.linreal.cascade.editor.richtext.LinkState
import io.github.linreal.cascade.editor.richtext.LinkTarget
import io.github.linreal.cascade.editor.richtext.LinkValidationError
import io.github.linreal.cascade.editor.richtext.LinkValidationResult
import io.github.linreal.cascade.editor.richtext.StyleStatus
import io.github.linreal.cascade.editor.state.EditorStateHolder
import io.github.linreal.cascade.editor.ui.CascadeEditorToolbarController
import org.jetbrains.compose.resources.StringResource

private val ToolbarShape = RoundedCornerShape(12.dp)

private data class FormattingButton(
    val icon: ImageVector,
    val label: StringResource,
    val style: SpanStyle,
)

private val FormattingButtons = listOf(
    FormattingButton(Icons.Default.FormatBold, Res.string.editor_toolbar_bold, SpanStyle.Bold),
    FormattingButton(Icons.Default.FormatItalic, Res.string.editor_toolbar_italic, SpanStyle.Italic),
    FormattingButton(Icons.Default.FormatUnderlined, Res.string.editor_toolbar_underline, SpanStyle.Underline),
    FormattingButton(Icons.Default.StrikethroughS, Res.string.editor_toolbar_strikethrough, SpanStyle.StrikeThrough),
    FormattingButton(Icons.Default.Code, Res.string.editor_toolbar_inline_code, SpanStyle.InlineCode),
)

private data class BlockTypeButton(
    val icon: ImageVector,
    val label: StringResource,
    val type: BlockType,
)

// The list buttons open the toolbar: they work on whole lines, and on a narrow phone the end of
// the row is out of view (the desktop's list row under the notes has the same order).
private val BlockTypeButtons = listOf(
    BlockTypeButton(Icons.Default.Checklist, Res.string.editor_toolbar_checklist, BlockType.Todo()),
    BlockTypeButton(Icons.AutoMirrored.Filled.FormatListBulleted, Res.string.editor_toolbar_bullet_list, BlockType.BulletList),
    BlockTypeButton(Icons.Default.FormatListNumbered, Res.string.editor_toolbar_numbered_list, BlockType.NumberedList()),
)

@Composable
internal fun DescriptionEditorToolbar(
    controller: CascadeEditorToolbarController,
    editorState: EditorStateHolder,
    callbacks: BlockCallbacks,
    /** Moves a line through the history, so the toolbar's Undo puts it back. */
    onMoveBlock: (MoveBlocks) -> Unit,
    onHideKeyboard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatting = controller.formattingState.value
    val indentation = controller.indentationState.value
    val link = controller.linkState.value
    val focusedType = editorState.state.focusedBlock?.type
    val canConvert = !editorState.state.hasSelection &&
        editorState.state.dragState == null &&
        focusedType?.isConvertible == true
    val linkEditor = remember { DescriptionLinkEditorState() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, ToolbarShape),
        shape = ToolbarShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BlockTypeButtons.forEach { button ->
                    ToolbarButton(
                        icon = button.icon,
                        label = button.label,
                        status = focusedType.listStatus(button.type),
                        enabled = canConvert,
                        onClick = {
                            toggleFocusedBlockType(
                                editorState = editorState,
                                callbacks = callbacks,
                                requestedType = button.type,
                            )
                        },
                    )
                }

                ToolbarDivider()

                ToolbarButton(
                    icon = Icons.AutoMirrored.Filled.FormatIndentDecrease,
                    label = Res.string.editor_toolbar_indent_decrease,
                    enabled = indentation.canIndentBackward,
                    onClick = controller.indentationActions::indentBackward,
                )
                ToolbarButton(
                    icon = Icons.AutoMirrored.Filled.FormatIndentIncrease,
                    label = Res.string.editor_toolbar_indent_increase,
                    enabled = indentation.canIndentForward,
                    onClick = controller.indentationActions::indentForward,
                )

                ToolbarDivider()

                FormattingButtons.forEach { button ->
                    ToolbarButton(
                        icon = button.icon,
                        label = button.label,
                        status = formatting.styleStatusOf(button.style),
                        enabled = formatting.canFormat,
                        onClick = { controller.formattingActions.toggleStyle(button.style) },
                    )
                }

                // Reordering is for lists: a plain line shows no extra buttons. They follow the
                // formatting, so Bold and Italic stay in view on a list line too.
                if (focusedType.isListLine() && !editorState.state.hasSelection) {
                    val focusedId = editorState.state.focusedBlockId
                    val blocks = editorState.state.blocks
                    val focusedIndex = blocks.indexOfFirst { it.id == focusedId }
                    ToolbarDivider()
                    ToolbarButton(
                        icon = Icons.Default.ArrowUpward,
                        label = Res.string.editor_toolbar_move_up,
                        enabled = focusedIndex > 0,
                        onClick = { focusedId?.let { onMoveBlock(MoveBlocks(setOf(it), focusedIndex - 1)) } },
                    )
                    ToolbarButton(
                        icon = Icons.Default.ArrowDownward,
                        label = Res.string.editor_toolbar_move_down,
                        enabled = focusedIndex in 0 until blocks.lastIndex,
                        onClick = { focusedId?.let { onMoveBlock(MoveBlocks(setOf(it), focusedIndex + 1)) } },
                    )
                }

                ToolbarDivider()

                ToolbarButton(
                    icon = Icons.Default.Link,
                    label = Res.string.editor_toolbar_link,
                    status = when {
                        link.existingUrl != null -> StyleStatus.FullyActive
                        link.intersectsLink -> StyleStatus.Partial
                        else -> StyleStatus.Absent
                    },
                    enabled = link.canLink && link.target != null,
                    onClick = { linkEditor.open(link) },
                )
                ToolbarButton(
                    icon = Icons.AutoMirrored.Filled.Undo,
                    label = Res.string.editor_toolbar_undo,
                    enabled = editorState.canUndo,
                    onClick = editorState::undo,
                )
                ToolbarButton(
                    icon = Icons.AutoMirrored.Filled.Redo,
                    label = Res.string.editor_toolbar_redo,
                    enabled = editorState.canRedo,
                    onClick = editorState::redo,
                )
            }
            ToolbarDivider()
            ToolbarButton(
                icon = Icons.Default.KeyboardHide,
                label = Res.string.editor_toolbar_hide_keyboard,
                enabled = editorState.state.focusedBlockId != null,
                onClick = onHideKeyboard,
            )
        }
    }

    if (linkEditor.visible) {
        DescriptionLinkDialog(
            state = linkEditor,
            linkActions = controller.linkActions,
        )
    }
}

@Composable
private fun ToolbarButton(
    icon: ImageVector,
    label: StringResource,
    enabled: Boolean,
    onClick: () -> Unit,
    status: StyleStatus? = null,
) {
    val colors = MaterialTheme.colorScheme
    val labelText = stringResource(label)
    val stateOn = stringResource(Res.string.editor_toolbar_on)
    val stateMixed = stringResource(Res.string.editor_toolbar_mixed)
    val stateOff = stringResource(Res.string.editor_toolbar_off)
    val background = when (status) {
        StyleStatus.FullyActive -> colors.primaryContainer
        StyleStatus.Partial -> colors.secondaryContainer
        StyleStatus.Absent, null -> Color.Transparent
    }
    val tint = when {
        !enabled -> colors.onSurface.copy(alpha = 0.38f)
        status == StyleStatus.FullyActive -> colors.onPrimaryContainer
        status == StyleStatus.Partial -> colors.onSecondaryContainer
        else -> colors.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .padding(4.dp)
            .background(background, RoundedCornerShape(8.dp))
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .focusProperties { canFocus = false }
            .semantics {
                contentDescription = labelText
                role = Role.Button
                if (status != null) {
                    if (status != StyleStatus.Partial) {
                        selected = status == StyleStatus.FullyActive
                    }
                    stateDescription = when (status) {
                        StyleStatus.FullyActive -> stateOn
                        StyleStatus.Partial -> stateMixed
                        StyleStatus.Absent -> stateOff
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun ToolbarDivider() {
    Spacer(modifier = Modifier.width(3.dp))
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(24.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
    Spacer(modifier = Modifier.width(3.dp))
}

private fun toggleFocusedBlockType(
    editorState: EditorStateHolder,
    callbacks: BlockCallbacks,
    requestedType: BlockType,
) {
    val state = editorState.state
    if (state.hasSelection || state.dragState != null) return
    val block = state.focusedBlock ?: return
    if (!block.type.isConvertible) return

    val target = if (block.type.matchesToolbarType(requestedType)) {
        BlockType.Paragraph
    } else {
        requestedType
    }
    callbacks.dispatch(ConvertBlockType(block.id, target))
}

private fun BlockType?.listStatus(requestedType: BlockType): StyleStatus =
    if (this?.matchesToolbarType(requestedType) == true) {
        StyleStatus.FullyActive
    } else {
        StyleStatus.Absent
    }

private fun BlockType?.isListLine(): Boolean =
    this == BlockType.BulletList || this is BlockType.NumberedList || this is BlockType.Todo

private fun BlockType.matchesToolbarType(other: BlockType): Boolean =
    (this == BlockType.BulletList && other == BlockType.BulletList) ||
        (this is BlockType.NumberedList && other is BlockType.NumberedList) ||
        (this is BlockType.Todo && other is BlockType.Todo)

@Stable
private class DescriptionLinkEditorState {
    var visible by mutableStateOf(false)
        private set
    var url by mutableStateOf("")
    var title by mutableStateOf("")
    var validationError by mutableStateOf<StringResource?>(null)
        private set
    var canRemove by mutableStateOf(false)
        private set
    private var target by mutableStateOf<LinkTarget?>(null)

    fun open(linkState: LinkState) {
        val editingExistingLink =
            linkState.selectionCollapsed && linkState.existingLinkRange != null
        target = if (editingExistingLink) {
            linkState.existingLinkRange
        } else {
            linkState.target
        }
        url = linkState.existingUrl
            ?: normalizeDescriptionHref(linkState.targetText)
            ?: ""
        title = if (editingExistingLink) {
            linkState.existingLinkText ?: linkState.targetText
        } else {
            linkState.targetText
        }
        canRemove = linkState.existingUrl != null || linkState.intersectsLink
        validationError = null
        visible = target != null
    }

    fun apply(linkActions: LinkActions) {
        val capturedTarget = target ?: return dismiss()
        val normalizedUrl = normalizeDescriptionHref(url)
        if (normalizedUrl == null) {
            validationError = Res.string.editor_link_invalid
            return
        }
        when (
            val result = linkActions.applyLink(
                target = capturedTarget,
                url = normalizedUrl,
                title = title.takeIf { it.isNotBlank() },
            )
        ) {
            is LinkValidationResult.Valid -> dismiss()
            is LinkValidationResult.Invalid -> {
                validationError = when (result.error) {
                    LinkValidationError.Blank -> Res.string.editor_link_blank
                }
            }
        }
    }

    fun updateUrl(value: String) {
        url = value
        validationError = null
    }

    fun remove(linkActions: LinkActions) {
        target?.let(linkActions::removeLink)
        dismiss()
    }

    fun dismiss() {
        target = null
        validationError = null
        visible = false
    }
}

@Composable
private fun DescriptionLinkDialog(
    state: DescriptionLinkEditorState,
    linkActions: LinkActions,
) {
    AlertDialog(
        onDismissRequest = state::dismiss,
        title = { Text(stringResource(if (state.canRemove) Res.string.editor_link_edit else Res.string.editor_link_add)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = state.url,
                    onValueChange = state::updateUrl,
                    label = { Text(stringResource(Res.string.editor_link_url)) },
                    placeholder = { Text("https://example.com") }, // i18n-ignore: a format example
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = state.validationError != null,
                    supportingText = state.validationError?.let {
                        {
                            Text(stringResource(it))
                        }
                    },
                )
                OutlinedTextField(
                    value = state.title,
                    onValueChange = { state.title = it },
                    label = { Text(stringResource(Res.string.editor_link_text)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { state.apply(linkActions) }) {
                Text(stringResource(Res.string.common_apply))
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.canRemove) {
                    TextButton(onClick = { state.remove(linkActions) }) {
                        Text(stringResource(Res.string.common_remove))
                    }
                }
                TextButton(onClick = state::dismiss) {
                    Text(stringResource(Res.string.common_cancel))
                }
            }
        },
    )
}
