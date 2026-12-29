package com.darkwisp.app.ui.screen

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.darkwisp.app.ui.component.HapticHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
internal fun r1Accent() = if (MaterialTheme.colorScheme.background.luminance() < .5f)
    Color(0xFFDF9D78) else Color(0xFF914725)

@Composable
internal fun R1Heading(icon: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, Modifier.size(22.dp), MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onBackground)
    }
}

internal fun profileEdge(x: Float, width: Float) = x < 17f || x > width - 17f

internal fun profileAxis(x: Float, y: Float): Int = when {
    abs(y) > 9 && abs(y) >= abs(x) -> -1
    abs(x) >= 10 && abs(x) >= 1.18f * abs(y) -> 1
    else -> 0
}

internal fun profileTarget(index: Int, count: Int, distance: Float, released: Boolean): Int =
    when {
        !released || abs(distance) <= .28f -> index
        distance > 0 -> index + 1
        else -> index - 1
    }.coerceIn(0, count - 1)

internal fun profileNoteIndex(index: Int, pinned: Boolean, pins: Int, fallback: Int): Int =
    if (index < 0) fallback else index + when {
        pinned -> 1
        pins > 0 -> 1 + pins
        else -> 0
    }

/** A single vertical header and a bounded viewport. Only the two participants
 * of a horizontal transition are composed, each with its own list state. */
@Composable
internal fun ProfileSections(
    modifier: Modifier, labels: List<String>, selected: Int, select: (Int) -> Unit,
    header: @Composable ((Int) -> Unit) -> Unit, page: @Composable (Int) -> Unit
) {
    val headerScroll = rememberScrollState()
    val connection = remember(headerScroll) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y >= 0 || !headerScroll.canScrollForward) return Offset.Zero
                return Offset(0f, -headerScroll.dispatchRawDelta(-available.y))
            }
        }
    }
    val scope = rememberCoroutineScope()
    var animation by remember { mutableStateOf<Job?>(null) }
    var neighbor by remember { mutableIntStateOf(-1) }
    var progress by remember { mutableFloatStateOf(0f) }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val change by rememberUpdatedState(select)
    fun settle(target: Int) {
        animation?.cancel()
        if (target != selected && target != neighbor) {
            neighbor = target
            progress = 0f
        }
        if (neighbor == -1) return
        val finish = if (target == selected) 0f else 1f
        animation = scope.launch {
            animate(progress, finish, animationSpec = tween(240, easing = CubicBezierEasing(.2f, .74f, .23f, 1f))) { value, _ ->
                progress = value
            }
            if (target != selected) {
                change(target)
                HapticHelper.tap()
            }
            progress = 0f
            neighbor = -1
        }
    }
    val go: (Int) -> Unit = { settle(it) }
    val latestGo by rememberUpdatedState(go)
    BoxWithConstraints(modifier) {
        val viewport = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(headerScroll)) {
            header(go)
            Column(Modifier.fillMaxWidth().height(viewport).nestedScroll(connection)) {
                ProfileTabs(labels, selected, neighbor, { progress }, go)
                Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()
                    .pointerInput(selected, direction, labels.size) {
                        awaitEachGesture {
                            val start = awaitFirstDown(requireUnconsumed = false)
                            if (animation?.isActive == true || profileEdge(start.position.x / density, size.width / density)) return@awaitEachGesture
                            var locked = false
                            var released = false
                            var distance = 0f
                            while (true) {
                                val move = awaitPointerEvent().changes.singleOrNull() ?: break
                                if (move.id != start.id || move.isConsumed) break
                                if (!move.pressed) {
                                    released = true
                                    break
                                }
                                val delta = move.position - start.position
                                if (!locked) {
                                    when (profileAxis(delta.x / density, delta.y / density)) {
                                        -1 -> break
                                        0 -> continue
                                    }
                                    locked = true
                                }
                                move.consume()
                                distance = (-delta.x * direction / size.width.coerceAtLeast(1)).coerceIn(-1f, 1f)
                                val next = selected + if (distance > 0) 1 else -1
                                neighbor = if (next in labels.indices) next else -1
                                progress = if (neighbor >= 0) abs(distance) else 0f
                            }
                            if (locked) latestGo(profileTarget(selected, labels.size, distance, released))
                        }
                    }
                ) {
                    for (index in labels.indices) {
                        if (index != selected && index != neighbor) continue
                        key(index) {
                            val sign = neighbor.compareTo(selected) * direction
                            Box(Modifier.fillMaxSize().graphicsLayer {
                                translationX = size.width * sign * ((if (index == selected) 0f else 1f) - progress)
                            }.then(if (index == selected) Modifier else Modifier.clearAndSetSemantics {})) {
                                page(index)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTabs(
    labels: List<String>, selected: Int, neighbor: Int, progress: () -> Float, go: (Int) -> Unit
) {
    val scroll = rememberScrollState()
    val widths = remember(labels) { mutableStateMapOf<Int, Int>() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var viewport by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val gap = with(density) { 7.dp.roundToPx() }
    val edge = with(density) { 10.dp.roundToPx() }
    fun center(i: Int) = edge + (0 until i).sumOf { (widths[it] ?: 0) + gap } + (widths[i] ?: 0) / 2f
    LaunchedEffect(selected, viewport, widths.size, center(selected)) {
        if (viewport > 0 && widths.size == labels.size)
            scroll.animateScrollTo((center(selected).toInt() - viewport / 2).coerceIn(0, scroll.maxValue))
    }
    Row(Modifier.fillMaxWidth().onSizeChanged { viewport = it.width }
        .drawBehind {
            val x = center(selected) + (center(neighbor.coerceAtLeast(0)) - center(selected)) * progress() - scroll.value
            drawLine(Color(0x44817C70), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            val cx = if (rtl) size.width - x else x
            val y = size.height - 5.dp.toPx()
            val start = widths[selected] ?: 0
            val end = widths[neighbor] ?: start
            val half = (start + (end - start) * progress() - 14.dp.toPx()).coerceAtLeast(0f) / 2f
            drawLine(Color(0xFFB8734F), Offset(cx - half, y), Offset(cx + half, y), 2.dp.toPx())
        }.horizontalScroll(scroll).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { i, label ->
            Box(Modifier.onSizeChanged { widths[i] = it.width }.heightIn(min = 48.dp)
                .selectable(selected == i, role = Role.Tab, onClick = { go(i) })
                .padding(horizontal = 7.dp, vertical = 9.dp), contentAlignment = Alignment.Center) {
                Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                    fontWeight = if (selected == i) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected == i) r1Accent() else MaterialTheme.colorScheme.onBackground)
            }
        }
    }
}
