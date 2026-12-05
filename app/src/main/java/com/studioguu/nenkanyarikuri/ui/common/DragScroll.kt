package com.studioguu.nenkanyarikuri.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/** The scrolling page a reorderable list lies in, so that a drag to its edge can scroll it. */
@Stable
class DragScroll(val state: ScrollState) {
    /** The visible part of the page, in window pixels. */
    var top = 0f
    var bottom = 0f
}

val LocalDragScroll = staticCompositionLocalOf<DragScroll?> { null }

/** A column that scrolls, and that the [ReorderableColumn]s inside it scroll while dragging. */
@Composable
fun ScrollingPage(
    modifier: Modifier = Modifier,
    state: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = remember(state) { DragScroll(state) }
    CompositionLocalProvider(LocalDragScroll provides scroll) {
        Column(
            modifier
                .onGloballyPositioned {
                    val bounds = it.boundsInWindow()
                    scroll.top = bounds.top
                    scroll.bottom = bounds.bottom
                }
                .verticalScroll(state),
            content = content,
        )
    }
}

/**
 * How far to scroll in one frame while the finger is at [y]: nothing in the middle, faster the
 * deeper into the [edge] at the top (negative) or bottom, up to [max], also beyond the page.
 */
fun autoScrollStep(y: Float, top: Float, bottom: Float, edge: Float, max: Float): Float {
    // A page lower than two edges keeps a still middle.
    val zone = minOf(edge, (bottom - top) / 3f)
    if (zone <= 0f) return 0f
    return when {
        y < top + zone -> -max * ((top + zone - y) / zone).coerceAtMost(1f)
        y > bottom - zone -> max * ((y - (bottom - zone)) / zone).coerceAtMost(1f)
        else -> 0f
    }
}
