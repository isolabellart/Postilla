package com.darkwisp.app.ui.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal fun horizontalIntent(dx: Float, dy: Float): Boolean = abs(dx) > abs(dy) * 1.35f

internal fun sectionTarget(index: Int, count: Int, travel: Float, threshold: Float): Int? {
    if (index !in 0 until count || abs(travel) < threshold || travel == 0f) return null
    return (index + if (travel < 0f) 1 else -1).takeIf { it in 0 until count }
}

/** One gesture changes at most one section. No offscreen relay queries or duplicate player. */
fun Modifier.horizontalSectionSwipe(
    selectedIndex: Int,
    itemCount: Int,
    onSelectionChanged: (Int) -> Unit,
    onHaptic: () -> Unit,
    thresholdDp: Float = 72f
): Modifier = composed {
    val changeSection by rememberUpdatedState(onSelectionChanged)
    val haptic by rememberUpdatedState(onHaptic)
    val scope = rememberCoroutineScope()
    var offset by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf<Job?>(null) }
    var expected by remember { mutableStateOf<Int?>(null) }

    fun settle(start: Float) {
        settling?.cancel()
        offset = start
        settling = scope.launch {
            animate(start, 0f, animationSpec = tween(220, easing = FastOutSlowInEasing)) { value, _ ->
                offset = value
            }
        }
    }

    LaunchedEffect(selectedIndex, itemCount) {
        // Only enter from the opposite edge on a confirmed change by the section owner.
        if (expected == selectedIndex) settle(-offset) else if (offset != 0f) settle(offset)
        expected = null
    }

    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    this.clipToBounds()
        .pointerInput(selectedIndex, itemCount, thresholdDp, direction) {
            if (itemCount < 2) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var dx = 0f
                var dy = 0f
                var locked = false
                var released = false
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.singleOrNull() ?: break
                    if (change.id != down.id || change.isConsumed) break
                    if (!change.pressed) {
                        released = true
                        break
                    }
                    val delta = change.positionChange()
                    dx += delta.x
                    dy += delta.y
                    if (!locked) {
                        if (maxOf(abs(dx), abs(dy)) < viewConfiguration.touchSlop) continue
                        if (!horizontalIntent(dx, dy)) break
                        locked = true
                        settling?.cancel()
                        expected = null
                    }
                    change.consume()
                    val available = sectionTarget(selectedIndex, itemCount, dx * direction, 0f) != null
                    val extent = size.width * if (available) 0.38f else 0.07f
                    offset = if (extent > 0f) dx / (1f + abs(dx) / extent) else 0f
                }
                if (locked) {
                    val target = if (released) sectionTarget(selectedIndex, itemCount, dx * direction,
                        minOf(thresholdDp * density, size.width * 0.28f)) else null
                    expected = target
                    settle(offset)
                    if (target != null) {
                        changeSection(target)
                        if (HapticHelper.isFeedbackEnabled()) haptic()
                    }
                }
            }
        }
        .graphicsLayer { translationX = offset }
}
