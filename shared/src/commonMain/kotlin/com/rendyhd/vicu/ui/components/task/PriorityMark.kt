package com.rendyhd.vicu.ui.components.task

import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.ui.theme.LocalVicuColors

// The priority mark of docs/design-system-v1.md, section 3: a dot in the colour of the level, the
// same size for every level (`priority` in test-fixtures/design-tokens-v1.json; the desktop's is
// src/shared/priority-mark-svg.ts). The name for assistive technology comes from priorityDescription.

/** The dot's diameter. */
internal val PriorityDotSize = 8.dp

/** The dot's edge, drawn inside it. */
internal val PriorityDotRim = 1.dp

/** The place the dot stands in the middle of. */
internal val PriorityDotSlot = 10.dp

/** The space before the slot in a task row. */
internal val PriorityDotGap = 2.dp

/** From the end of the slot to the edge of a task row. */
internal val PriorityDotEdge = 11.dp

/** What a task row keeps free for the dot, with or without a priority, so a priority never moves a date. */
internal val PriorityMarkRoom = PriorityDotSlot + PriorityDotGap

/** The priority of a task as a dot, spoken as its description ("High priority"); nothing for no priority. */
@Composable
internal fun PriorityMark(priority: Int, modifier: Modifier = Modifier) {
    val dot = LocalVicuColors.current.priorityDot(priority) ?: return
    val description = stringResource(priorityDescription(priority) ?: return)
    Canvas(modifier.size(PriorityDotSlot).clearAndSetSemantics { contentDescription = description }) {
        val radius = PriorityDotSize.toPx() / 2
        val rim = PriorityDotRim.toPx()
        drawCircle(dot.fill, radius)
        drawCircle(dot.rim, radius - rim / 2, style = Stroke(rim))
    }
}
