package com.darkwisp.app.ui.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest

// A tap is transient. Returning to a saved list must never replay another tab's tap.
internal val LocalSectionTaps = staticCompositionLocalOf<SharedFlow<BottomTab>?> { null }

@Composable
internal fun OnSectionReselected(tab: BottomTab, scroll: suspend () -> Unit) {
    val taps = LocalSectionTaps.current
    val owner = LocalLifecycleOwner.current
    val latest by rememberUpdatedState(scroll)
    LaunchedEffect(taps, tab, owner) {
        taps?.collectLatest { selected ->
            if (selected == tab && owner.lifecycle.currentState == Lifecycle.State.RESUMED) latest()
        }
    }
}

@Composable
internal fun sectionListState(tab: BottomTab): LazyListState {
    val state = rememberLazyListState()
    OnSectionReselected(tab) { state.animateScrollToItem(0) }
    return state
}

@Composable
internal fun walletScrollState(): ScrollState {
    val state = rememberScrollState()
    OnSectionReselected(BottomTab.WALLET) { state.animateScrollTo(0) }
    return state
}

internal class ChromeTravel {
    private var distance = 0f
    fun move(deltaDp: Float, atStart: Boolean): Boolean? {
        if (atStart) {
            distance = 0f
            return true
        }
        if (deltaDp == 0f) return null
        if (distance * deltaDp < 0f) distance = 0f
        distance = (distance + deltaDp).coerceIn(-112f, 72f)
        return when {
            distance <= -112f -> false
            distance >= 72f -> true
            else -> null
        }
    }
}

internal class SectionChromeScroll(
    private val density: Density,
    private val visible: (Boolean) -> Unit
) : NestedScrollConnection {
    private val travel = ChromeTravel()

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        // Ignore horizontal pagers. Never consume a pixel from the destination.
        travel.move(consumed.y / density.density, available.y > 0f)?.let(visible)
        return Offset.Zero
    }
}
