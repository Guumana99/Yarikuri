package com.studioguu.nenkanyarikuri.ui.common

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.Rules

/**
 * A short list whose rows are moved by holding one and dragging it. For screen readers each row
 * also offers "up" and "down". The rows themselves must not be clickable as a whole (their buttons
 * may be), or the click and the long press would get in each other's way.
 */
@Composable
fun <T> ReorderableColumn(
    items: List<T>,
    id: (T) -> Long,
    onReorder: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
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

    Column(modifier) {
        order.forEachIndexed { index, item ->
            val itemId = id(item)
            key(itemId) {
                val isDragged = dragged == itemId
                Box(
                    Modifier
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer { translationY = if (dragged == itemId) offset else 0f }
                        .onSizeChanged { heights[itemId] = it.height }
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
                        .pointerInput(itemId, items) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    dragged = itemId
                                    offset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    offset += amount.y
                                    var at = order.indexOfFirst { id(it) == itemId }
                                    // Past the middle of a neighbour, the two change places.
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
                    Surface(
                        shadowElevation = if (isDragged) 6.dp else 0.dp,
                        color = MaterialTheme.colorScheme.surface,
                    ) { row(item) }
                }
            }
        }
    }
}
