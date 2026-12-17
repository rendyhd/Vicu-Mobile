package com.rendyhd.vicu.ui.components.task

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.roundToInt

/** The least space between the title's last line and the trailing cluster (`rowDates.gap` in design-tokens-v1.json). */
internal val RowClusterGap = 6.dp

/** Between the pieces of the trailing cluster. */
private val ClusterSpacing = 6.dp

/** Between the title and the flag of a flagged task. */
private val FlagGap = 6.dp

/** Between the title and the notes line. */
private val NotesTop = 2.dp

private const val CHECKBOX = 0
private const val TITLE = 1
private const val FLAG = 2
private const val NOTES = 3
private const val META = 4
private const val CLUSTER = 5
private const val MARK = 6

/**
 * Where the lines of a row's title ended up. The title's `Text` reports to [onLayout] while it is
 * measured, and [TaskRowLayout] reads the answer in the same pass, so a row is right in its first frame.
 */
@Stable
internal class RowTitleLines {
    private var result: TextLayoutResult? = null

    val onLayout: (TextLayoutResult) -> Unit = { result = it }

    /** The lines the title takes, one more than [maxLines] when it is cut off there. */
    fun count(maxLines: Int): Int {
        val layout = result ?: return maxLines + 1
        return if (layout.hasVisualOverflow) maxLines + 1 else layout.lineCount
    }

    /** How far the last line reaches from the side the title starts at. */
    fun lastEnd(direction: LayoutDirection): Int {
        val layout = result ?: return 0
        val last = layout.lineCount - 1
        val end = if (direction == LayoutDirection.Ltr) layout.getLineRight(last) else layout.size.width - layout.getLineLeft(last)
        return ceil(end).toInt()
    }

    /**
     * The middle of the text of the last line, from the top of the title. The space above the first
     * line and under the last one is trimmed, so a line's own top and bottom are not around its text:
     * the height above the baseline is read from the first line and the one under it from the last.
     */
    fun lastMiddle(titleHeight: Int): Int {
        val layout = result ?: return titleHeight / 2
        val last = layout.lineCount - 1
        val baseline = layout.getLineBaseline(last)
        val above = layout.getLineBaseline(0) - layout.getLineTop(0)
        val under = layout.getLineBottom(last) - baseline
        return (baseline + (under - above) / 2).roundToInt()
    }
}

/**
 * A task row: the checkbox; the body with the [title], the [notes] line and the [meta] line; the
 * trailing [cluster]; and the priority [mark] in its own slot ([markRoom]), which is kept free on
 * every row so that a priority never moves a date.
 *
 * The cluster is right aligned on the title's last line, or on the line under the title when it does
 * not fit there ([clusterPlace], design system 4). [titleMaxLines] is the row density's limit and
 * [shortCluster] says the cluster holds no more than a day or a time. The [title] must hand its text
 * layout to [titleLines].
 *
 * A top-level row is laid out from the top, a subtask row is [centered].
 */
@Composable
internal fun TaskRowLayout(
    titleLines: RowTitleLines,
    titleMaxLines: Int,
    shortCluster: Boolean,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    /** Between the checkbox and the body. */
    spacing: Dp = 0.dp,
    /** Above the title. */
    titleTop: Dp = 0.dp,
    /** Above the meta line. */
    metaTop: Dp = 2.dp,
    /** Under the body. */
    bottomPadding: Dp = 0.dp,
    /** What the mark takes at the end of the row: its slot and the space before it. */
    markRoom: Dp = PriorityMarkRoom,
    checkbox: @Composable () -> Unit = {},
    title: @Composable () -> Unit,
    flag: @Composable () -> Unit = {},
    notes: @Composable () -> Unit = {},
    meta: @Composable () -> Unit = {},
    cluster: @Composable RowScope.() -> Unit,
    mark: @Composable () -> Unit = {},
) {
    val policy = remember(titleLines, titleMaxLines, shortCluster, centered, spacing, titleTop, metaTop, bottomPadding, markRoom) {
        MeasurePolicy { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val gap = RowClusterGap.roundToPx()
            val check = measurables[CHECKBOX].measure(loose)
            val markPart = measurables[MARK].measure(loose)
            val flagPart = measurables[FLAG].measure(loose)
            val flagRoom = if (flagPart.width > 0) flagPart.width + FlagGap.roundToPx() else 0
            val bodyX = check.width + spacing.roundToPx()
            val ends = bodyX + markRoom.roundToPx()

            // The lines of the body: the title, the notes and the meta line all end before the mark.
            val titleSlot = measurables[TITLE]
            val line = if (constraints.hasBoundedWidth) {
                (constraints.maxWidth - ends).coerceAtLeast(0)
            } else {
                titleSlot.maxIntrinsicWidth(Constraints.Infinity) + flagRoom + gap +
                    measurables[CLUSTER].maxIntrinsicWidth(Constraints.Infinity)
            }
            val clusterPart = measurables[CLUSTER].measure(loose.copy(maxWidth = line))
            val clusterRoom = if (clusterPart.width > 0) clusterPart.width + gap else 0

            fun placeFor(lines: Int, last: Int) =
                clusterPlace(titleMaxLines, lines, last + flagRoom, line, clusterPart.width, gap, shortCluster)
            fun measureTitle(room: Int) = titleSlot.measure(loose.copy(maxWidth = (line - flagRoom - room).coerceAtLeast(0)))
            val place: ClusterPlace
            val titlePart = if (titleMaxLines == 1) {
                // One line: whether the cluster cuts it off is settled before the title is measured.
                val full = if (clusterPart.width > 0) titleSlot.maxIntrinsicWidth(Constraints.Infinity) else 0
                place = placeFor(1, full)
                measureTitle(if (place == ClusterPlace.TITLE) clusterRoom else 0)
            } else {
                measureTitle(0).also { place = placeFor(titleLines.count(titleMaxLines), titleLines.lastEnd(layoutDirection)) }
            }
            val lastEnd = if (titleMaxLines == 1) titlePart.width else titleLines.lastEnd(layoutDirection)

            // Under the title the cluster takes its room from the notes line, else from the meta line.
            val under = place == ClusterPlace.NEXT
            fun underTitle(room: Boolean) = loose.copy(maxWidth = (line - if (room) clusterRoom else 0).coerceAtLeast(0))
            val notesPart = measurables[NOTES].measure(underTitle(under))
            val hasNotes = notesPart.width > 0
            val metaPart = measurables[META].measure(underTitle(under && !hasNotes))

            // From the top of the body down. The cluster's height counts in the line it stands on.
            val titleY = titleTop.roundToPx()
            val titleMiddle = titleY + titleLines.lastMiddle(titlePart.height)
            var bottom = titleY + titlePart.height
            var clusterMiddle = titleMiddle
            val notesHeight = if (hasNotes) maxOf(notesPart.height, if (under) clusterPart.height else 0) else 0
            val notesY = bottom + if (hasNotes) NotesTop.roundToPx() else 0
            if (hasNotes) bottom = notesY + notesHeight
            if (under && hasNotes) clusterMiddle = notesY + notesHeight / 2
            val metaHeight = maxOf(metaPart.height, if (under && !hasNotes) clusterPart.height else 0)
            val metaY = bottom + if (metaPart.height > 0) metaTop.roundToPx() else 0
            if (metaHeight > 0) bottom = metaY + metaHeight
            if (under && !hasNotes) clusterMiddle = metaY + metaHeight / 2

            val clusterY = clusterMiddle - clusterPart.height / 2
            val over = if (clusterPart.width > 0) minOf(0, clusterY) else 0
            val contentHeight = maxOf(bottom + bottomPadding.roundToPx(), if (clusterPart.width > 0) clusterY + clusterPart.height else 0) - over
            val width = if (constraints.hasBoundedWidth) constraints.maxWidth else (ends + line).coerceAtLeast(constraints.minWidth)
            val height = maxOf(check.height, contentHeight).coerceIn(constraints.minHeight, constraints.maxHeight)

            layout(width, height) {
                val top = (if (centered) (height - contentHeight) / 2 else 0) - over
                check.placeRelative(0, if (centered) (height - check.height) / 2 else 0)
                titlePart.placeRelative(bodyX, top + titleY)
                if (flagPart.width > 0) {
                    flagPart.placeRelative(bodyX + lastEnd + FlagGap.roundToPx(), top + titleMiddle - flagPart.height / 2)
                }
                if (hasNotes) notesPart.placeRelative(bodyX, top + notesY + (notesHeight - notesPart.height) / 2)
                metaPart.placeRelative(bodyX, top + metaY + (metaHeight - metaPart.height) / 2)
                clusterPart.placeRelative(bodyX + line - clusterPart.width, top + clusterY)
                markPart.placeRelative(width - markPart.width, top + clusterMiddle - markPart.height / 2)
            }
        }
    }
    Layout(
        content = {
            Box { checkbox() }
            Box { title() }
            Box { flag() }
            Box { notes() }
            Box { meta() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ClusterSpacing),
                content = cluster,
            )
            Box { mark() }
        },
        modifier = modifier,
        measurePolicy = policy,
    )
}

/**
 * The lines of one row's title. Another [title] gets another holder, which has the row measured again
 * even when the new title is as large as the old one.
 */
@Composable
internal fun rememberRowTitleLines(title: String): RowTitleLines = remember(title) { RowTitleLines() }
