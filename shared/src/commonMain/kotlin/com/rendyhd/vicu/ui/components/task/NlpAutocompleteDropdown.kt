package com.rendyhd.vicu.ui.components.task

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.util.parser.SyntaxPrefixes

private const val MAX_SUGGESTIONS = 8

/** The tallest the list gets; more matches scroll. */
private val LIST_MAX_HEIGHT = 200.dp

/** Less room than this on both sides of the field is no room: about two rows. */
private val LIST_MIN_ROOM = 88.dp

/** Pro's people (contract 5.5): `$` in both syntax modes. */
internal const val PERSON_PREFIX = "$"

data class AutocompleteItem(
    val display: String,
    val replacement: String,
    val prefix: String,
)

@Composable
fun NlpAutocompleteDropdown(
    inputValue: String,
    cursorPosition: Int,
    prefixes: SyntaxPrefixes,
    projects: List<Project>,
    labels: List<Label>,
    enabled: Boolean,
    onSelect: (newText: String, newCursor: Int) -> Unit,
    anchorSize: IntSize = IntSize.Zero,
    /** Pro's people offered after `$` (their names); empty while Pro's promises are off. */
    people: List<String> = emptyList(),
) {
    if (!enabled) return

    val suggestions by remember(inputValue, cursorPosition, prefixes, projects, labels, people) {
        derivedStateOf {
            computeSuggestions(inputValue, cursorPosition, prefixes, projects, labels, people)
        }
    }

    if (suggestions.isEmpty()) return

    // Under the field where the whole list fits above the keyboard, else above the field
    // ([placeSuggestions]). The list's window takes no focus, so Android draws it over the keyboard:
    // under a title that sits on the keyboard (quick add) it covered the chips and the keys.
    // The insets are read here, after the returns above, so only an open list follows the keyboard.
    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val top = WindowInsets.statusBars.getTop(density)
    val bottom = windowHeight - maxOf(WindowInsets.ime.getBottom(density), WindowInsets.navigationBars.getBottom(density))
    val wanted = with(density) { LIST_MAX_HEIGHT.roundToPx() }
    val minimum = with(density) { LIST_MIN_ROOM.roundToPx() }
    // The room on the side the list opens on, when that is less than its full height.
    var maxHeight by remember { mutableIntStateOf(wanted) }
    val position = remember(top, bottom, wanted, minimum) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val placement = placeSuggestions(
                    fieldTop = anchorBounds.top,
                    fieldBottom = anchorBounds.bottom,
                    top = top,
                    bottom = bottom,
                    wanted = wanted,
                    minimum = minimum,
                    height = popupContentSize.height,
                )
                maxHeight = placement.maxHeight
                return IntOffset(anchorBounds.left, placement.y)
            }
        }
    }
    Popup(
        popupPositionProvider = position,
        properties = PopupProperties(focusable = false),
    ) {
        Surface(
            shadowElevation = 4.dp,
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
        ) {
            LazyColumn(
                modifier = Modifier
                    .then(
                        if (anchorSize.width > 0) {
                            Modifier.width(with(density) { anchorSize.width.toDp() })
                        } else {
                            Modifier.fillMaxWidth()
                        },
                    )
                    .heightIn(max = with(density) { maxHeight.toDp() }),
            ) {
                items(suggestions) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val (newText, newCursor) = buildReplacement(
                                    inputValue, cursorPosition, item,
                                )
                                onSelect(newText, newCursor)
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = item.display,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

/** Where the list goes: its top edge in the window, and the most height it may take. */
internal data class SuggestionPlacement(val y: Int, val maxHeight: Int, val above: Boolean)

/**
 * Places the suggestion list beside the field being typed in, in window pixels. [top] and [bottom]
 * are the edges of the room it may use: under the status bar, above the keyboard.
 *
 * Under the field when the whole list ([wanted], its full height) fits there, else above it. The
 * side is chosen by the full height, not by the [height] the list has now, so it does not change
 * sides as typing narrows the matches. Where neither side has the full height, the side with more
 * room, with the list no taller than that room. Where neither has even [minimum] (a phone on its
 * side), under the field at full height: over the keyboard, but there.
 */
internal fun placeSuggestions(
    fieldTop: Int,
    fieldBottom: Int,
    top: Int,
    bottom: Int,
    wanted: Int,
    minimum: Int,
    height: Int,
): SuggestionPlacement {
    val roomBelow = bottom - fieldBottom
    val roomAbove = fieldTop - top
    if (roomBelow >= wanted) return SuggestionPlacement(fieldBottom, wanted, above = false)
    if (maxOf(roomBelow, roomAbove) < minimum) return SuggestionPlacement(fieldBottom, wanted, above = false)
    if (roomBelow >= roomAbove) return SuggestionPlacement(fieldBottom, roomBelow, above = false)
    val maxHeight = minOf(wanted, roomAbove)
    return SuggestionPlacement(fieldTop - minOf(height, maxHeight), maxHeight, above = true)
}

internal fun computeSuggestions(
    input: String,
    cursor: Int,
    prefixes: SyntaxPrefixes,
    projects: List<Project>,
    labels: List<Label>,
    people: List<String> = emptyList(),
): List<AutocompleteItem> {
    if (input.isEmpty() || cursor <= 0) return emptyList()

    // Find the trigger prefix by scanning backwards from cursor
    val textBefore = input.substring(0, cursor.coerceAtMost(input.length))

    // Find last prefix occurrence that's at start or after whitespace
    val projectPrefix = prefixes.project
    val labelPrefix = prefixes.label

    data class TriggerMatch(val prefix: String, val prefixPos: Int, val query: String)

    fun findTrigger(prefix: String): TriggerMatch? {
        val lastIdx = textBefore.lastIndexOf(prefix)
        if (lastIdx < 0) return null
        // Must be at start or after whitespace
        if (lastIdx > 0 && !textBefore[lastIdx - 1].isWhitespace()) return null
        val query = textBefore.substring(lastIdx + prefix.length)
        // Query should not contain spaces (unless quoted, which we skip for autocomplete)
        if (query.contains(' ')) return null
        return TriggerMatch(prefix, lastIdx, query)
    }

    // `$Jan`, or `$"Jan de` for a quoted name, which may hold spaces until its closing quote.
    fun findPersonTrigger(): TriggerMatch? {
        if (people.isEmpty()) return null
        val lastIdx = textBefore.lastIndexOf(PERSON_PREFIX)
        if (lastIdx < 0) return null
        if (lastIdx > 0 && !textBefore[lastIdx - 1].isWhitespace()) return null
        val typed = textBefore.substring(lastIdx + PERSON_PREFIX.length)
        val query = if (typed.startsWith('"')) {
            typed.substring(1).takeIf { '"' !in it } ?: return null
        } else {
            typed.takeIf { ' ' !in it } ?: return null
        }
        return TriggerMatch(PERSON_PREFIX, lastIdx, query)
    }

    // The trigger nearest the cursor wins.
    val personTrigger = findPersonTrigger()
    val projectAt = findTrigger(projectPrefix)?.prefixPos ?: -1
    val labelAt = findTrigger(labelPrefix)?.prefixPos ?: -1
    if (personTrigger != null && personTrigger.prefixPos > projectAt && personTrigger.prefixPos > labelAt) {
        return people
            .filter { it.contains(personTrigger.query, ignoreCase = true) }
            .take(MAX_SUGGESTIONS)
            .map { name ->
                val replacement = if (name.contains(' ')) "$PERSON_PREFIX\"$name\" " else "$PERSON_PREFIX$name "
                AutocompleteItem(display = name, replacement = replacement, prefix = PERSON_PREFIX)
            }
    }

    // Check project trigger
    val projectTrigger = findTrigger(projectPrefix)
    if (projectTrigger != null) {
        return projects
            .filter { it.title.contains(projectTrigger.query, ignoreCase = true) }
            .take(MAX_SUGGESTIONS)
            .map { project ->
                val replacement = if (project.title.contains(' ')) {
                    """${projectPrefix}"${project.title}" """
                } else {
                    "${projectPrefix}${project.title} "
                }
                AutocompleteItem(
                    display = project.title,
                    replacement = replacement,
                    prefix = projectPrefix,
                )
            }
    }

    // Check label trigger
    val labelTrigger = findTrigger(labelPrefix)
    if (labelTrigger != null) {
        return labels
            .filter { it.title.contains(labelTrigger.query, ignoreCase = true) }
            .take(MAX_SUGGESTIONS)
            .map { label ->
                val replacement = if (label.title.contains(' ')) {
                    """${labelPrefix}"${label.title}" """
                } else {
                    "${labelPrefix}${label.title} "
                }
                AutocompleteItem(
                    display = label.title,
                    replacement = replacement,
                    prefix = labelPrefix,
                )
            }
    }

    return emptyList()
}

internal fun buildReplacement(
    input: String,
    cursor: Int,
    item: AutocompleteItem,
): Pair<String, Int> {
    val textBefore = input.substring(0, cursor.coerceAtMost(input.length))
    val lastIdx = textBefore.lastIndexOf(item.prefix)
    if (lastIdx < 0) return input to cursor

    val before = input.substring(0, lastIdx)
    val after = input.substring(cursor.coerceAtMost(input.length))
    val newText = before + item.replacement + after
    val newCursor = before.length + item.replacement.length
    return newText to newCursor
}
