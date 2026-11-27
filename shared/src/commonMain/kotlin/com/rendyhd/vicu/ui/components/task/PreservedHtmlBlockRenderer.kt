package com.rendyhd.vicu.ui.components.task

import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_remove
import com.rendyhd.vicu.resources.editor_preserved
import com.rendyhd.vicu.resources.editor_preserved_keep
import com.rendyhd.vicu.resources.editor_preserved_remove_block
import com.rendyhd.vicu.resources.editor_preserved_remove_button
import com.rendyhd.vicu.resources.editor_preserved_remove_tag
import com.rendyhd.vicu.resources.editor_preserved_remove_title
import com.rendyhd.vicu.resources.editor_preserved_tag
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.ui.SentenceCapitalizationInput
import io.github.linreal.cascade.editor.core.Block
import io.github.linreal.cascade.editor.core.BlockContent
import io.github.linreal.cascade.editor.core.BlockType
import io.github.linreal.cascade.editor.registry.BlockCallbacks
import io.github.linreal.cascade.editor.registry.BlockRenderScope
import io.github.linreal.cascade.editor.registry.BlockRegistry
import io.github.linreal.cascade.editor.registry.BlockRenderer
import io.github.linreal.cascade.editor.registry.ScopedBlockRenderer
import io.github.linreal.cascade.editor.ui.createEditorRegistry

internal fun createVikunjaDescriptionEditorRegistry(): BlockRegistry =
    createEditorRegistry().apply {
        withSentenceCapitalization()
        registerRenderer(
            VikunjaDescriptionHtmlProfile.PRESERVED_HTML_TYPE_ID,
            PreservedHtmlBlockRenderer,
        )
    }

@Suppress("UNCHECKED_CAST")
private fun BlockRegistry.withSentenceCapitalization() {
    getAllDescriptors().map { it.typeId }.distinct().forEach { typeId ->
        val renderer = getRenderer(typeId) as? BlockRenderer<BlockType> ?: return@forEach
        registerRenderer(typeId, SentenceCapitalizationBlockRenderer(renderer))
    }
}

private class SentenceCapitalizationBlockRenderer(
    private val delegate: BlockRenderer<BlockType>,
) : ScopedBlockRenderer<BlockType> {
    override val handlesSelectionVisual: Boolean get() = delegate.handlesSelectionVisual
    override val supportsDragPreview: Boolean get() = delegate.supportsDragPreview

    @Composable
    override fun Render(
        block: Block,
        isSelected: Boolean,
        isFocused: Boolean,
        modifier: Modifier,
        callbacks: BlockCallbacks,
        scope: BlockRenderScope,
    ) {
        SentenceCapitalizationInput(enabled = block.type.supportsText && block.type !is BlockType.Code) {
            if (delegate is ScopedBlockRenderer<BlockType>) {
                delegate.Render(block, isSelected, isFocused, modifier, callbacks, scope)
            } else {
                delegate.Render(block, isSelected, isFocused, modifier, callbacks)
            }
        }
    }
}

internal object PreservedHtmlBlockRenderer : ScopedBlockRenderer<BlockType> {
    @Composable
    override fun Render(
        block: Block,
        isSelected: Boolean,
        isFocused: Boolean,
        modifier: Modifier,
        callbacks: BlockCallbacks,
        scope: BlockRenderScope,
    ) {
        val tagName = ((block.content as? BlockContent.Custom)?.data?.get("tagName") as? String)
            ?.takeIf { it.isNotBlank() }
        var confirmingRemoval by remember { mutableStateOf(false) }
        if (confirmingRemoval) {
            // The block holds HTML the editor cannot show (a table, say); removing it loses that
            // content for good, so it takes a second step.
            AlertDialog(
                onDismissRequest = { confirmingRemoval = false },
                title = { Text(stringResource(Res.string.editor_preserved_remove_title)) },
                text = {
                    Text(
                        if (tagName != null) {
                            stringResource(Res.string.editor_preserved_remove_tag, tagName)
                        } else {
                            stringResource(Res.string.editor_preserved_remove_block)
                        },
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmingRemoval = false
                            scope.deleteBlock(block.id)
                        },
                    ) { Text(stringResource(Res.string.common_remove), color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmingRemoval = false }) { Text(stringResource(Res.string.editor_preserved_keep)) }
                },
            )
        }
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.Code,
                    contentDescription = null,
                )
                Text(
                    text = if (tagName != null) {
                        stringResource(Res.string.editor_preserved_tag, tagName)
                    } else {
                        stringResource(Res.string.editor_preserved)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                )
                IconButton(
                    onClick = { confirmingRemoval = true },
                    enabled = scope.canEditBlockStructure,
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(Res.string.editor_preserved_remove_button),
                    )
                }
            }
        }
    }
}
