package com.studioguu.nenkanyarikuri.ui.year

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.ScrollState
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A move is taken over as a drag of the table when its sideways part is at least this share of its
 * up-and-down part: steeper than that is an ordinary scroll of the list, and is left to it.
 */
const val TABLE_DRAG_SIDEWAYS_SHARE = 0.6f

/** Whether a move of [dx], [dy] is one the table takes over (sideways, or slanting enough). */
fun isTableDrag(dx: Float, dy: Float): Boolean = abs(dx) >= abs(dy) * TABLE_DRAG_SIDEWAYS_SHARE

/**
 * Lets a finger move the yearly table sideways and up and down at once. Each row scrolls sideways
 * by itself (all sharing [across]) inside a list that scrolls up and down, and two scrollables
 * crossing each other decide on one axis from the first movement, so a slanting move often went
 * only up and down and the table seemed stuck. Here the movement is watched before the rows see
 * it (the initial pass): a tap passes untouched, a mostly vertical move is left to the list, and
 * any other move drags both axes, then flings.
 */
@Composable
fun Modifier.tableDrag(across: ScrollState, down: LazyListState): Modifier {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val decay = remember(density) { splineBasedDecay<Float>(density) }
    return pointerInput(across, down) {
        var flings: List<Job> = emptyList()
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // A finger put down stops the table still moving from the last throw.
            flings.forEach { it.cancel() }
            val velocity = VelocityTracker()
            velocity.addPosition(first.uptimeMillis, first.position)
            var total = Offset.Zero
            var taken = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == first.id } ?: return@awaitEachGesture
                if (!change.pressed) break
                var step = change.positionChange()
                if (!taken) {
                    if (change.isConsumed) return@awaitEachGesture
                    total += step
                    if (total.getDistance() <= viewConfiguration.touchSlop) continue
                    // Steeper than a table drag: the list's own scroll takes it from here.
                    if (!isTableDrag(total.x, total.y)) return@awaitEachGesture
                    taken = true
                    step = total
                }
                velocity.addPosition(change.uptimeMillis, change.position)
                across.dispatchRawDelta(-step.x)
                down.dispatchRawDelta(-step.y)
                change.consume()
            }
            if (taken) {
                val speed = velocity.calculateVelocity()
                flings = listOf(
                    scope.launch { across.flingBy(-speed.x, decay) },
                    scope.launch { down.flingBy(-speed.y, decay) },
                )
            }
        }
    }
}

private suspend fun ScrollableState.flingBy(velocity: Float, decay: DecayAnimationSpec<Float>) {
    if (abs(velocity) < 1f) return
    scroll {
        var last = 0f
        AnimationState(0f, velocity).animateDecay(decay) {
            val consumed = scrollBy(value - last)
            // Stopped by an end of the table.
            if (abs(value - last - consumed) > 0.5f) cancelAnimation()
            last = value
        }
    }
}
