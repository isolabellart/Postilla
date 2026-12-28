package com.darkwisp.app.ui.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.darkwisp.app.R

/** Keep the current menu, its safe-area constraints and its scroll state. */
@Composable
internal fun NoteCopyMenu(eventId: String, open: Boolean, entries: @Composable () -> Unit) {
    var expanded by remember(eventId, open) { mutableStateOf(false) }
    DropdownMenuItem(
        text = { Text(stringResource(R.string.btn_copy)) },
        leadingIcon = { FormaIcon(Icons.Outlined.ContentCopy, null) },
        trailingIcon = { FormaIcon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null) },
        onClick = { expanded = !expanded }
    )
    if (expanded) androidx.compose.foundation.layout.Column(Modifier.padding(start = 12.dp)) { entries() }
}
