package com.darkwisp.app.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.darkwisp.app.R
import com.darkwisp.app.ui.theme.FormaTokens

/** Static local pigment, extracted from the approved Dark / Light art reference.
 * Decorative only, not a clickable surface or an image loaded from the network. */
@Composable
fun BoxScope.FormaHeaderPigment(background: Color = MaterialTheme.colorScheme.background,
    alpha: Float = FormaTokens.HeaderPigmentAlpha
) {
    val dark = background.luminance() < 0.5f
    Image(
        painter = painterResource(if (dark) R.drawable.forma_pigment_dark else R.drawable.forma_pigment_light),
        contentDescription = null,
        modifier = Modifier.align(Alignment.BottomEnd).size(width = 116.dp, height = 60.dp),
        contentScale = ContentScale.FillBounds,
        alpha = alpha
    )
}

internal fun pigmentEdge(t: Float, y: Float): Float {
    val pressure = t * t * (3f - 2f * t)
    val bristles = 0.014f * kotlin.math.sin(y * 137f) + 0.009f * kotlin.math.sin(y * 61f)
    return (1.38f * (0.62f * t + 0.38f * pressure) - 0.04f - 0.30f * y + bristles)
        .coerceIn(0f, 1f)
}

/** Startup decoration has its own bounds. The ordinary toolbar stays at 116 × 60. */
@Composable
internal fun StartupPigment(progress: () -> Float = { 1f }) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val ratio = 124f / 70f
        val width = minOf(145.dp, maxWidth * 0.45f, maxHeight * 0.23f * ratio)
        Image(
            painter = painterResource(if (dark) R.drawable.forma_pigment_dark else R.drawable.forma_pigment_light),
            contentDescription = null,
            modifier = Modifier.align(AbsoluteAlignment.TopRight).width(width).aspectRatio(ratio)
                .graphicsLayer { alpha = FormaTokens.HeaderPigmentAlpha }
                .drawWithContent {
                    val t = progress().coerceIn(0f, 1f)
                    if (t == 0f) return@drawWithContent
                    if (t == 1f) {
                        drawContent()
                        return@drawWithContent
                    }
                    // Reveal the diagonal bristle tips first. The lighter upper stroke
                    // leads the copper one. Only the clip edge moves, never the bitmap.
                    val mask = Path().apply {
                        moveTo(0f, 0f)
                        for (i in 0..64) {
                            val y = i / 64f
                            lineTo(size.width * pigmentEdge(t, y), y * size.height)
                        }
                        lineTo(0f, size.height)
                        close()
                    }
                    clipPath(mask) { this@drawWithContent.drawContent() }
                },
            contentScale = ContentScale.Fit
        )
    }
}

/** Keeps setup controls below the decoration, including when scrolled. */
@Composable
internal fun SetupColumn(
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        StartupPigment()
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                Modifier.fillMaxSize().padding(top = minOf(82.dp, maxHeight * 0.23f)).then(modifier),
                horizontalAlignment = horizontalAlignment,
                content = content
            )
        }
    }
}

/** Existing Material app-bar arrangement, insets and callbacks remain unchanged.
 * The art is behind title and buttons, so it never consumes a touch or obscures text by painting over it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormaTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: (@Composable RowScope.() -> Unit)? = null,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors()
) {
    val background = colors.containerColor
    Box(modifier.fillMaxWidth().background(background)) {
        FormaHeaderPigment(background, if (actions == null) FormaTokens.HeaderPigmentAlpha else FormaTokens.HeaderActionPigmentAlpha)
        TopAppBar(
            title = title,
            navigationIcon = navigationIcon,
            actions = { actions?.invoke(this) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                navigationIconContentColor = colors.navigationIconContentColor,
                titleContentColor = colors.titleContentColor,
                actionIconContentColor = colors.actionIconContentColor
            )
        )
    }
}
