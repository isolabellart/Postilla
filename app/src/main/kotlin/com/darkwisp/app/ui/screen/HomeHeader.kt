package com.darkwisp.app.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

// Keep the v2.0.42 artwork at 32 + 10 + 23 * 530/122 dp whenever it fits.
internal fun homeBrandScale(width: Float): Float = ((width - 204f) / 142f).coerceIn(0f, 1f)

@Composable
internal fun HomeCounter(
    count: Int, compact: Boolean, active: Boolean, description: String,
    onClick: () -> Unit, icon: @Composable (Color) -> Unit
) {
    val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val target = Modifier.size(if (compact) 48.dp else 54.dp, 48.dp)
        .clickable(role = Role.Button, onClick = onClick)
        .clearAndSetSemantics { contentDescription = description }
    val number: @Composable () -> Unit = {
        Text(if (count > 99) "99+" else count.toString(), color = MaterialTheme.colorScheme.primary,
            fontSize = 11.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false)
    }
    if (compact) {
        Column(target, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            icon(tint)
            number()
        }
    } else {
        Row(target, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            icon(tint)
            Spacer(Modifier.width(2.dp))
            number()
        }
    }
}

@Composable
internal fun HeaderOverlay(onClose: () -> Unit, content: @Composable () -> Unit) {
    val y = with(LocalDensity.current) { 48.dp.roundToPx() }
    val limit = (LocalConfiguration.current.screenHeightDp / 2).dp
    Popup(alignment = Alignment.TopStart, offset = IntOffset(0, y),
        onDismissRequest = onClose, properties = PopupProperties(focusable = true)) {
        val entrance = remember { Animatable(0f) }
        LaunchedEffect(Unit) { entrance.animateTo(1f, tween(190)) }
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = limit).graphicsLayer {
                translationY = (entrance.value - 1f) * size.height
                alpha = entrance.value
            },
            shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
            color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp,
            content = content
        )
    }
}
