package com.darkwisp.app.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Shared icon-and-caption navigation surface used by Postilla's main sections.
 * The selected state deliberately mirrors the Marketplace tab treatment.
 */
@Composable
fun PostillaNavigationTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    value: String? = null,
    isAction: Boolean = false,
    showLabel: Boolean = true,
    forcePrimary: Boolean = false,
    dotIndicator: Boolean = false,
    onClick: () -> Unit,
    circleIndicator: Boolean = false,
    sharedIndicator: Boolean = false,
    icon: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val selectedColor = MaterialTheme.colorScheme.primary
    val contentColor = if (forcePrimary || selected) selectedColor else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .then(if (!showLabel) Modifier.semantics { contentDescription = label } else Modifier)
            .background(
                color = if (selected && !dotIndicator && !circleIndicator) com.darkwisp.app.ui.theme.PostillaPalette.Pigment.copy(alpha = com.darkwisp.app.ui.theme.FormaTokens.SelectionAlpha) else androidx.compose.ui.graphics.Color.Transparent,
                shape = shape
            )
            .then(
                if (isAction) {
                    Modifier.clickable(role = Role.Button, onClick = { HapticHelper.blip(); onClick() })
                } else {
                    Modifier.selectable(selected = selected, role = Role.Tab, onClick = { HapticHelper.blip(); onClick() })
                }
            )
            .padding(horizontal = 2.dp, vertical = if (circleIndicator) 4.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = if (circleIndicator) Modifier.size(40.dp).background(
                if (selected && !sharedIndicator) com.darkwisp.app.ui.theme.PostillaPalette.Pigment.copy(
                    alpha = com.darkwisp.app.ui.theme.FormaTokens.SelectionAlpha
                ) else androidx.compose.ui.graphics.Color.Transparent,
                CircleShape
            ) else Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        if (dotIndicator) {
            Box(Modifier.size(4.dp).background(if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent, CircleShape))
        }
        if (showLabel) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
