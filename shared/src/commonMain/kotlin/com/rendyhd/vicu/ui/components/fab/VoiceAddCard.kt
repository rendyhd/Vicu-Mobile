package com.rendyhd.vicu.ui.components.fab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.ui.theme.rememberReduceMotion
import com.rendyhd.vicu.voice.VoiceAddState
import com.rendyhd.vicu.voice.VoicePhase
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_done
import com.rendyhd.vicu.resources.fab_listening
import com.rendyhd.vicu.resources.fab_say_a_task
import com.rendyhd.vicu.resources.fab_turning_into_text
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.ui.theme.LocalVicuColors
import com.rendyhd.vicu.voice.AssistantCardState
import com.rendyhd.vicu.resources.assistant_added_to
import com.rendyhd.vicu.resources.assistant_nothing_added
import com.rendyhd.vicu.resources.common_close
import com.rendyhd.vicu.resources.common_open
import com.rendyhd.vicu.resources.common_undo
import com.rendyhd.vicu.resources.fab_not_caught
import com.rendyhd.vicu.resources.fab_try_again
import org.jetbrains.compose.resources.stringResource

/**
 * The card a widget's mic shows over the home screen while local speech hears a task
 * ([com.rendyhd.vicu.voice.VoiceAddSession]): the words as they are transcribed, Cancel and Done.
 * A tap beside the card cancels.
 */
@Composable
fun VoiceAddCard(state: VoiceAddState, onDone: () -> Unit, onCancel: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val listening = state.phase == VoicePhase.LISTENING
    VoiceCardFrame(onOutsideTap = onCancel) {
        Row(verticalAlignment = Alignment.Top) {
            MicPulse(level = state.level, listening = listening, reduceMotion = rememberReduceMotion())
            Spacer(Modifier.size(16.dp))
            Text(
                text = state.text.ifBlank {
                    stringResource(if (listening) Res.string.fab_listening else Res.string.fab_turning_into_text)
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (state.text.isBlank()) scheme.onSurfaceVariant else scheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text(stringResource(Res.string.common_cancel)) }
            Spacer(Modifier.size(8.dp))
            Button(onClick = onDone, enabled = listening) { Text(stringResource(Res.string.common_done)) }
        }
    }
}

/**
 * The card of the assistant button (Vicu as the digital assistant app), also over the lock screen:
 * listening, then what was added and where with Undo (and Open while [unlocked]), or "Didn't catch
 * that" with Try again. It shows only what was just said and where it went.
 */
@Composable
fun AssistantCard(
    state: AssistantCardState,
    unlocked: Boolean,
    onDone: () -> Unit,
    onCancel: () -> Unit,
    onUndo: () -> Unit,
    onOpen: () -> Unit,
    onTryAgain: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    VoiceCardFrame(onOutsideTap = onCancel) {
        when (state) {
            is AssistantCardState.Listening -> {
                val voice = state.voice
                val listening = voice.phase == VoicePhase.LISTENING
                CardLines(
                    mark = { MicPulse(level = voice.level, listening = listening, reduceMotion = rememberReduceMotion()) },
                    title = stringResource(if (listening) Res.string.fab_listening else Res.string.fab_turning_into_text),
                    body = voice.text.takeIf { it.isNotBlank() },
                )
                Buttons {
                    TextButton(onClick = onCancel) { Text(stringResource(Res.string.common_cancel)) }
                    Button(onClick = onDone, enabled = listening) { Text(stringResource(Res.string.common_done)) }
                }
            }
            is AssistantCardState.Added -> {
                val done = LocalVicuColors.current.done
                CardLines(
                    mark = { RoundMark(Icons.Default.Check, done.color, done.onColor) },
                    title = stringResource(Res.string.assistant_added_to, state.place.text()),
                    body = state.title,
                )
                state.due?.let { due ->
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.padding(start = 64.dp)) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = scheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, scheme.outlineVariant),
                        ) {
                            Text(
                                due,
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                Buttons {
                    TextButton(onClick = onUndo) { Text(stringResource(Res.string.common_undo)) }
                    // Opening the task would need an unlock, so the lock screen offers only Undo.
                    if (unlocked) TextButton(onClick = onOpen) { Text(stringResource(Res.string.common_open)) }
                }
            }
            AssistantCardState.NotCaught -> {
                CardLines(
                    mark = { RoundMark(Icons.Default.Mic, scheme.onSurfaceVariant, scheme.surfaceContainerHigh) },
                    title = stringResource(Res.string.fab_not_caught),
                    body = stringResource(Res.string.assistant_nothing_added),
                    bodyMuted = true,
                )
                Buttons { TextButton(onClick = onTryAgain) { Text(stringResource(Res.string.fab_try_again)) } }
            }
            is AssistantCardState.Failed -> {
                CardLines(
                    mark = { RoundMark(Icons.Default.Mic, scheme.onSurfaceVariant, scheme.surfaceContainerHigh) },
                    title = state.message.text(),
                    body = stringResource(Res.string.assistant_nothing_added),
                    bodyMuted = true,
                )
                Buttons { TextButton(onClick = onCancel) { Text(stringResource(Res.string.common_close)) } }
            }
        }
    }
}

@Composable
private fun CardLines(mark: @Composable () -> Unit, title: String, body: String?, bodyMuted: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        mark()
        Spacer(Modifier.size(16.dp))
        Column(Modifier.weight(1f).padding(top = 2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (body != null) {
                Text(
                    body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (bodyMuted) scheme.onSurfaceVariant else scheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun Buttons(content: @Composable () -> Unit) {
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) { content() }
}

/** A filled round mark the size of the listening microphone: the check after an add, the quiet mic after nothing. */
@Composable
private fun RoundMark(icon: ImageVector, background: Color, tint: Color) {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(40.dp).background(background, CircleShape), contentAlignment = Alignment.Center) {
            // The card's title says what happened.
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}

/** The scrim and the card at the bottom: a tap beside the card is [onOutsideTap]. */
@Composable
private fun VoiceCardFrame(onOutsideTap: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val cardTitle = stringResource(Res.string.fab_say_a_task)
    Box(
        Modifier
            .fillMaxSize()
            .background(scheme.scrim.copy(alpha = 0.32f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onOutsideTap)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                // Taps on the card stay on it.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .semantics { paneTitle = cardTitle },
            shape = MaterialTheme.shapes.extraLarge,
            color = scheme.surfaceContainerHigh,
            contentColor = scheme.onSurface,
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
        ) {
            Column(Modifier.padding(20.dp), content = content)
        }
    }
}
