package com.rendyhd.vicu.ui.components.task

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The space between the date phrases and the rest of the meta line once they step down. */
private val META_GAP = 8.dp

private const val CHECKBOX = 0
private const val TITLE = 1
private const val META = 2
private const val LEAD = 3
private const val DATES = 4
private const val TAIL = 5

/**
 * How many lines [title] takes in [style] at a width in pixels, without any limit on its lines.
 * [reserved] is room on the title's line that something else takes (the flag of a flagged task).
 */
@Composable
internal fun rememberTitleLines(title: String, style: TextStyle, reserved: Dp = 0.dp): (Int) -> Int {
    val measurer = rememberTextMeasurer(cacheSize = 2)
    val merged = LocalTextStyle.current.merge(style)
    val reservedPx = with(LocalDensity.current) { reserved.roundToPx() }
    return remember(title, merged, measurer, reservedPx) {
        { maxWidth: Int ->
            val width = (maxWidth - reservedPx).coerceAtLeast(0)
            measurer.measure(title, merged, constraints = Constraints(maxWidth = width)).lineCount
        }
    }
}

/**
 * A task row: the checkbox, the body (the [title] block and under it the [meta] line) and the
 * trailing cluster ([lead], the [dates], [tail]).
 *
 * It decides where the date phrases go (design system 4): beside the title, unless that gives the
 * title more lines than it takes with the rest of the trailing cluster alone ([titleLines], asked
 * for both widths). Then they start the meta line, which shows even when [meta] is empty. The
 * decision is made while measuring, from the sizes the pieces really have, so a row is right in
 * its first frame.
 *
 * A top-level row is laid out from the top with [trailingMinHeight] keeping the trailing cluster
 * level with the title's first line; a subtask row is [centered].
 */
@Composable
internal fun TaskRowLayout(
    titleLines: (maxWidth: Int) -> Int,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    /** Between the checkbox, the body and the trailing cluster. */
    spacing: Dp = 0.dp,
    /** Between the pieces of the trailing cluster. */
    trailingGap: Dp = 6.dp,
    trailingMinHeight: Dp = 0.dp,
    /** Above the meta line. */
    metaTop: Dp = 2.dp,
    /** Under the body. */
    bottomPadding: Dp = 0.dp,
    checkbox: @Composable () -> Unit,
    title: @Composable () -> Unit,
    meta: @Composable () -> Unit,
    lead: @Composable RowScope.() -> Unit,
    dates: @Composable () -> Unit,
    tail: @Composable RowScope.() -> Unit,
) {
    val policy = remember(titleLines, centered, spacing, trailingGap, trailingMinHeight, metaTop, bottomPadding) {
        MeasurePolicy { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val check = measurables[CHECKBOX].measure(loose)
            val leadPart = measurables[LEAD].measure(loose)
            val datesPart = measurables[DATES].measure(loose)
            val tailPart = measurables[TAIL].measure(loose)
            val gap = trailingGap.roundToPx()
            val space = spacing.roundToPx()

            // The trailing cluster's width with the space before it, with or without the dates.
            fun trailing(withDates: Boolean): Int {
                var total = 0
                var parts = 0
                if (leadPart.width > 0) { total += leadPart.width; parts++ }
                if (withDates && datesPart.width > 0) { total += datesPart.width; parts++ }
                if (tailPart.width > 0) { total += tailPart.width; parts++ }
                return if (parts == 0) 0 else total + gap * (parts - 1) + space
            }
            val bounded = constraints.hasBoundedWidth
            fun bodyWidth(withDates: Boolean): Int =
                (constraints.maxWidth - check.width - space - trailing(withDates)).coerceAtLeast(0)

            val below = bounded && datesPart.width > 0 && run {
                val beside = titleLines(bodyWidth(withDates = true))
                // One line beside the dates cannot be more than the title takes without them.
                beside > 1 && datesStepDown(beside, titleLines(bodyWidth(withDates = false)))
            }

            val trailingWidth = trailing(withDates = !below)
            val titlePart = measurables[TITLE].measure(
                if (bounded) loose.copy(minWidth = bodyWidth(!below), maxWidth = bodyWidth(!below)) else loose,
            )
            val datesRoom = if (below) datesPart.width + META_GAP.roundToPx() else 0
            val metaPart = measurables[META].measure(
                loose.copy(maxWidth = (titlePart.width - datesRoom).coerceAtLeast(0)),
            )
            val lineHeight = maxOf(metaPart.height, if (below) datesPart.height else 0)
            val lineTop = if (lineHeight > 0) metaTop.roundToPx() else 0
            val bodyHeight = titlePart.height + lineTop + lineHeight + bottomPadding.roundToPx()
            val trailingHeight = maxOf(
                trailingMinHeight.roundToPx(),
                leadPart.height,
                tailPart.height,
                if (below) 0 else datesPart.height,
            )
            val width = if (bounded) {
                constraints.maxWidth
            } else {
                (check.width + space + titlePart.width + trailingWidth).coerceAtLeast(constraints.minWidth)
            }
            val height = maxOf(check.height, bodyHeight, trailingHeight)
                .coerceIn(constraints.minHeight, constraints.maxHeight)

            layout(width, height) {
                fun top(partHeight: Int) = if (centered) (height - partHeight) / 2 else 0
                check.placeRelative(0, top(check.height))
                val bodyX = check.width + space
                val bodyY = top(bodyHeight)
                titlePart.placeRelative(bodyX, bodyY)
                val lineY = bodyY + titlePart.height + lineTop
                if (below) datesPart.placeRelative(bodyX, lineY + (lineHeight - datesPart.height) / 2)
                metaPart.placeRelative(bodyX + datesRoom, lineY + (lineHeight - metaPart.height) / 2)

                var x = width - trailingWidth + if (trailingWidth > 0) space else 0
                val trailingY = top(trailingHeight)
                fun placeTrailing(part: Placeable) {
                    if (part.width == 0) return
                    part.placeRelative(x, trailingY + (trailingHeight - part.height) / 2)
                    x += part.width + gap
                }
                placeTrailing(leadPart)
                if (!below) placeTrailing(datesPart)
                placeTrailing(tailPart)
            }
        }
    }
    Layout(
        content = {
            Box { checkbox() }
            Box(propagateMinConstraints = true) { title() }
            Box { meta() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(trailingGap),
                content = lead,
            )
            Box { dates() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(trailingGap),
                content = tail,
            )
        },
        modifier = modifier,
        measurePolicy = policy,
    )
}
