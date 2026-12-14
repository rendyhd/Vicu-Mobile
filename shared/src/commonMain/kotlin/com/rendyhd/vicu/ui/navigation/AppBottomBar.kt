package com.rendyhd.vicu.ui.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.bottom_bar_show_first_row
import com.rendyhd.vicu.resources.bottom_bar_show_second_row
import com.rendyhd.vicu.ui.BottomNavItem
import com.rendyhd.vicu.ui.theme.LocalVicuColors
import com.rendyhd.vicu.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The bottom bar: the Inbox, then the first row of three slots. With a second row
 * ([secondRow] not empty) a sideways swipe on the three slots, or a hold on the Inbox, slides to
 * the other row; the Inbox stays put. The bar shows the row that holds the screen on show
 * ([currentRoute]), else the row the user left it on ([savedRow], kept through restarts by
 * [onRowShown]). Without a second row the bar is the plain Material bar it always was.
 */
@Composable
internal fun AppBottomBar(
    inbox: BottomNavItem,
    firstRow: List<BottomNavItem>,
    secondRow: List<BottomNavItem>,
    currentRoute: String?,
    savedRow: Int?,
    onRowShown: (Int) -> Unit,
    onNavigate: (BottomNavItem) -> Unit,
) {
    if (secondRow.isEmpty()) {
        NavigationBar {
            BarItem(inbox, currentRoute, onNavigate)
            firstRow.forEach { BarItem(it, currentRoute, onNavigate) }
        }
        return
    }

    // The row that holds the screen on show, if one does: opening a list of the other row from the
    // drawer or a widget brings its row up.
    val initialRow = bottomBarRowForRoute(firstRow, secondRow, currentRoute, savedRow ?: 0) ?: savedRow ?: 0
    val pager = rememberPagerState(initialPage = initialRow) { ROW_COUNT }
    val routeRow = bottomBarRowForRoute(firstRow, secondRow, currentRoute, pager.currentPage)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val reduceMotion = rememberReduceMotion()
    val onShown by rememberUpdatedState(onRowShown)

    LaunchedEffect(currentRoute, routeRow) {
        if (routeRow != null && routeRow != pager.currentPage && !pager.isScrollInProgress) pager.scrollToPage(routeRow)
    }
    // The row left last, once it has been read, unless the screen on show belongs to a row. Only
    // at the start: afterwards the bar itself is what moves the row.
    var restored by remember { mutableStateOf(savedRow != null) }
    LaunchedEffect(savedRow) {
        if (restored || savedRow == null) return@LaunchedEffect
        restored = true
        if (routeRow == null && savedRow != pager.currentPage) pager.scrollToPage(savedRow)
    }
    // Every row the bar settles on is remembered; a swipe the finger made ticks once. A drag that
    // snaps back to the same row clears the flag so a later jump does not tick.
    LaunchedEffect(pager) {
        var dragged = false
        var lastSettled = pager.settledPage
        launch {
            pager.interactionSource.interactions.collect { if (it is DragInteraction.Start) dragged = true }
        }
        snapshotFlow { pager.settledPage to pager.isScrollInProgress }.collect { (row, scrolling) ->
            if (row != lastSettled) {
                lastSettled = row
                if (dragged) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                dragged = false
                onShown(row)
            } else if (!scrolling) {
                dragged = false
            }
        }
    }

    val otherRow = 1 - pager.currentPage
    val switchLabel = stringResource(
        if (otherRow == 1) Res.string.bottom_bar_show_second_row else Res.string.bottom_bar_show_first_row,
    )
    fun switchRow() {
        // The row on show now, not when the bar last recomposed.
        val target = 1 - pager.currentPage
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            if (reduceMotion) pager.scrollToPage(target) else pager.animateScrollToPage(target)
        }
    }
    val hold = rememberUpdatedState(::switchRow)

    NavigationBar {
        // Give Inbox and each slot inside the pager the exact same width a single-row bar gives them.
        Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BarItem(
                        inbox,
                        currentRoute,
                        onNavigate,
                        modifier = Modifier
                            .onHold(hold)
                            // TalkBack offers the other row as the Inbox's long-press action.
                            .semantics { onLongClick(switchLabel) { switchRow(); true } },
                    )
                }
                HorizontalPager(
                    state = pager,
                    // No fillMaxHeight: the bar is measured with the whole screen's height on offer.
                    verticalAlignment = Alignment.CenterVertically,
                ) { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        // As NavigationBar spaces its own items, so the slots line up with the Inbox.
                        horizontalArrangement = Arrangement.spacedBy(ITEM_SPACING),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        (if (row == 0) firstRow else secondRow).forEach { BarItem(it, currentRoute, onNavigate) }
                    }
                }
            },
        ) { measurables, constraints ->
            val gap = ITEM_SPACING.roundToPx()
            val slotCount = maxOf(firstRow.size, secondRow.size, 1)
            val width = constraints.maxWidth
            val (inboxWidth, pagerWidth) = bottomBarSplitWidths(width, gap, slotCount)
            val childConstraints = constraints.copy(minHeight = 0)
            val inboxPlaceable = measurables[0].measure(
                childConstraints.copy(minWidth = inboxWidth, maxWidth = inboxWidth),
            )
            val pagerPlaceable = measurables[1].measure(
                childConstraints.copy(minWidth = pagerWidth, maxWidth = pagerWidth),
            )
            val height = maxOf(inboxPlaceable.height, pagerPlaceable.height)
            layout(width, height) {
                inboxPlaceable.placeRelative(0, (height - inboxPlaceable.height) / 2)
                pagerPlaceable.placeRelative(inboxWidth + gap, (height - pagerPlaceable.height) / 2)
            }
        }
    }
}

@Composable
private fun RowScope.BarItem(
    item: BottomNavItem,
    currentRoute: String?,
    onNavigate: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = currentRoute == item.routeName
    NavigationBarItem(
        icon = {
            val scale by animateFloatAsState(
                targetValue = if (selected) 1.15f else 1f,
                label = "navIconScale", // i18n-ignore: an animation name
            )
            // contentDescription = null: the label Text already announces
            // the destination, so this avoids a double TalkBack announcement.
            Icon(
                item.icon,
                contentDescription = null,
                modifier = Modifier.scale(scale),
                // A smart list's icon is drawn in its identity colour (design-system-v1,
                // section 8), a project or list slot in the colour chosen for it.
                tint = item.identity?.color(LocalVicuColors.current.identity)
                    ?: item.color
                    ?: LocalContentColor.current,
            )
        },
        label = {
            Text(
                item.label.text(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        selected = selected,
        onClick = {
            // Ignore taps on the already-selected destination so we don't
            // re-navigate onto the current screen. Inbox is the start
            // destination and would otherwise be re-created (replaying its
            // loading state) on every re-tap — see issue #6.
            if (!selected) onNavigate(item)
        },
        modifier = modifier,
    )
}

/**
 * Calls [onHold] when the finger stays down, without moving, for the long-press time, and then
 * eats the rest of the touch so the item's own tap does not also fire. Read before the item's
 * tap handling ([PointerEventPass.Initial]); a tap or a move leaves the touch to the item.
 */
private fun Modifier.onHold(onHold: State<() -> Unit>): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val endedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { endsBeforeHold(down) }
        if (endedEarly == null) {
            onHold.value()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach(PointerInputChange::consume)
            } while (event.changes.any { it.pressed })
        }
    }
}

/** Waits until the finger lifts or moves past the touch slop; returns true then. */
private suspend fun AwaitPointerEventScope.endsBeforeHold(down: PointerInputChange): Boolean {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == down.id } ?: return true
        if (!change.pressed || change.isConsumed) return true
        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return true
    }
}

/**
 * The row that holds [currentRoute], or null when neither does (Inbox, drawer-only screens). When
 * both rows hold the same destination, [shownRow] stays put instead of snapping back to the first.
 */
internal fun bottomBarRowForRoute(
    firstRow: List<BottomNavItem>,
    secondRow: List<BottomNavItem>,
    currentRoute: String?,
    shownRow: Int,
): Int? {
    if (currentRoute == null) return null
    val onFirst = firstRow.any { it.routeName == currentRoute }
    val onSecond = secondRow.any { it.routeName == currentRoute }
    return when {
        onFirst && onSecond -> shownRow.coerceIn(0, 1)
        onFirst -> 0
        onSecond -> 1
        else -> null
    }
}

/**
 * Splits [totalWidth] between Inbox and the paged row of [slotCount] slots separated by [gap],
 * so Inbox and every slot inside the pager receive the same width as a flat NavigationBar.
 */
internal fun bottomBarSplitWidths(totalWidth: Int, gap: Int, slotCount: Int): Pair<Int, Int> {
    val totalItems = 1 + slotCount.coerceAtLeast(1)
    val itemWidth = ((totalWidth - gap * (totalItems - 1)).coerceAtLeast(0)) / totalItems
    val pagerWidth = (totalWidth - itemWidth - gap).coerceAtLeast(0)
    return itemWidth to pagerWidth
}

private const val ROW_COUNT = 2
private val ITEM_SPACING = 8.dp
