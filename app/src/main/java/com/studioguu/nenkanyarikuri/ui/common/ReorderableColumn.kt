package com.studioguu.nenkanyarikuri.ui.common

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.Rules

private val SCROLL_EDGE = 72.dp
private val SCROLL_PER_FRAME = 10.dp

/**
 * A short list whose rows are moved by holding one and dragging it. For screen readers each row
 * also offers "up" and "down". The rows themselves must not be clickable as a whole (their buttons
 * may be), or the click and the long press would get in each other's way. Inside a
 * [ScrollingPage], dragging to its top or bottom edge scrolls it.
 */
@Composable
fun <T> ReorderableColumn(
    items: List<T>,
    id: (T) -> Long,
    onReorder: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
    /** Given the row that was tapped; the tap is taken here, since the row's own click would take the long press too. */
    onTap: ((T) -> Unit)? = null,
    row: @Composable (T) -> Unit,
) {
    // The order shown: the saved one, except while (and just after) a row is moved.
    var order by remember(items) { mutableStateOf(items) }
    var dragged by remember(items) { mutableStateOf<Long?>(null) }
    var offset by remember(items) { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<Long, Int>() }
    val reorder by rememberUpdatedState(onReorder)
    val up = stringResource(R.string.action_move_up)
    val down = stringResource(R.string.action_move_down)

    fun step(from: Int, to: Int) {
        order = Rules.move(order, from, to)
    }

    // Past the middle of a neighbour, the dragged row and it change places.
    fun settle(itemId: Long) {
        var at = order.indexOfFirst { id(it) == itemId }
        while (at < order.lastIndex) {
            val height = heights[id(order[at + 1])] ?: break
            if (offset <= height / 2f) break
            step(at, at + 1)
            offset -= height
            at++
        }
        while (at > 0) {
            val height = heights[id(order[at - 1])] ?: break
            if (offset >= -height / 2f) break
            step(at, at - 1)
            offset += height
            at--
        }
    }

    // Held at an edge of the page, the dragged row makes the page scroll under it.
    val page = LocalDragScroll.current
    var finger by remember { mutableFloatStateOf(0f) }
    val edge = with(LocalDensity.current) { SCROLL_EDGE.toPx() }
    val speed = with(LocalDensity.current) { SCROLL_PER_FRAME.toPx() }
    fun scrollStep(): Float =
        if (page == null || dragged == null) 0f
        else autoScrollStep(finger, page.top, page.bottom, edge, speed)
    val atEdge by remember(items, page) { derivedStateOf { scrollStep() != 0f } }
    LaunchedEffect(items, atEdge) {
        val itemId = dragged ?: return@LaunchedEffect
        while (atEdge && page != null) {
            withFrameNanos { }
            // The row stays under the finger: what the page moved is added to its offset.
            val moved = page.state.scrollBy(scrollStep())
            if (moved != 0f) {
                offset += moved
                settle(itemId)
            }
        }
    }

    Column(modifier) {
        order.forEachIndexed { index, item ->
            val itemId = id(item)
            key(itemId) {
                val isDragged = dragged == itemId
                var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
                Box(
                    Modifier
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer { translationY = if (dragged == itemId) offset else 0f }
                        .onSizeChanged { heights[itemId] = it.height }
                        .onGloballyPositioned { coordinates = it }
                        .semantics {
                            customActions = buildList {
                                fun moveAction(label: String, to: Int) = add(
                                    CustomAccessibilityAction(label) {
                                        step(index, to)
                                        reorder(order.map(id))
                                        true
                                    },
                                )
                                if (index > 0) moveAction(up, index - 1)
                                if (index < order.lastIndex) moveAction(down, index + 1)
                            }
                        }
                        .then(
                            if (onTap == null) Modifier
                            else Modifier.pointerInput(itemId, items) { detectTapGestures(onTap = { onTap(item) }) },
                        )
                        .pointerInput(itemId, items) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { start ->
                                    finger = coordinates?.localToWindow(start)?.y ?: 0f
                                    dragged = itemId
                                    offset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    finger += amount.y
                                    offset += amount.y
                                    settle(itemId)
                                },
                                onDragEnd = {
                                    dragged = null
                                    offset = 0f
                                    if (order.map(id) != items.map(id)) reorder(order.map(id))
                                },
                                onDragCancel = {
                                    dragged = null
                                    offset = 0f
                                    order = items
                                },
                            )
                        },
                ) {
                    // Lifted a little while it is held; flat otherwise, on the page's own ground.
                    Surface(
                        shadowElevation = if (isDragged) 6.dp else 0.dp,
                        color = if (isDragged) MaterialTheme.colorScheme.surface else Color.Transparent,
                    ) { row(item) }
                }
            }
        }
    }
}
