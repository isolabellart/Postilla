package com.darkwisp.app.ui.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.darkwisp.app.R
import com.darkwisp.app.ui.theme.FormaTokens

/**
 * One geometric family for navigation and menu actions. Existing content/status glyphs
 * which have no approved equivalent retain their semantics (including filled states).
 * Explicit sizes remain possible for noninteractive inline indicators and artwork.
 */
private fun formaResource(name: String): Int? = when (name.substringAfterLast('.')) {
    "Home" -> R.drawable.studio01_i001
    "AccountBalanceWallet" -> R.drawable.studio01_i029
    "Storefront" -> R.drawable.studio01_i002
    "Forum" -> R.drawable.forma_chat
    "ChatBubbleOutline" -> R.drawable.studio01_i040
    "Notifications" -> R.drawable.studio01_i004
    "Search" -> R.drawable.studio01_i008
    "FilterList" -> R.drawable.studio01_i104
    "Hub" -> R.drawable.forma_relays
    "People" -> R.drawable.forma_people
    "Person" -> R.drawable.forma_person
    "PersonAdd" -> R.drawable.forma_person_add
    "PersonRemove" -> R.drawable.forma_person_remove
    "GridView" -> R.drawable.forma_grid
    "MoreVert" -> R.drawable.studio01_i050
    "ArrowBack" -> R.drawable.studio01_i100
    "Close" -> R.drawable.forma_close
    "Add" -> R.drawable.studio01_i056
    "Check" -> R.drawable.forma_check
    "KeyboardArrowDown" -> R.drawable.studio01_i013
    "ExpandMore" -> R.drawable.studio01_i013
    "KeyboardArrowUp" -> R.drawable.forma_up
    "ExpandLess" -> R.drawable.forma_up
    "KeyboardArrowRight" -> R.drawable.forma_right
    "KeyboardArrowLeft" -> R.drawable.forma_left
    "Warning" -> R.drawable.forma_warning
    "ReportProblem" -> R.drawable.forma_warning
    "Report" -> R.drawable.studio01_i051
    "Block" -> R.drawable.studio01_i053
    "VolumeOff" -> R.drawable.forma_mute
    "PlaylistAdd" -> R.drawable.forma_list_add
    "AddPhotoAlternate" -> R.drawable.forma_story
    "PushPin" -> R.drawable.forma_pin
    "Podcasts" -> R.drawable.forma_broadcast
    "WifiTethering" -> R.drawable.forma_broadcast
    "Share" -> R.drawable.studio01_i044
    "Link" -> R.drawable.studio01_i024
    "ContentCopy" -> R.drawable.studio01_i048
    "DataObject" -> R.drawable.forma_json
    "Translate" -> R.drawable.studio01_i046
    "Delete" -> R.drawable.studio01_i054
    "DeleteOutline" -> R.drawable.studio01_i054
    "Edit" -> R.drawable.studio01_i072
    "Visibility" -> R.drawable.studio01_i062
    "VisibilityOff" -> R.drawable.studio01_i063
    "BookmarkBorder" -> R.drawable.studio01_i030
    "Schedule" -> R.drawable.forma_clock
    "Settings" -> R.drawable.studio01_i012
    "Tune" -> R.drawable.forma_tune
    "Cloud" -> R.drawable.forma_cloud
    "Key" -> R.drawable.studio01_i084
    "Shield" -> R.drawable.studio01_i085
    "Lock" -> R.drawable.studio01_i086
    "Article" -> R.drawable.studio01_i018
    "MenuBook" -> R.drawable.forma_book
    "Image" -> R.drawable.studio01_i021
    "Photo" -> R.drawable.studio01_i021
    "LiveTv" -> R.drawable.forma_video
    "HowToVote" -> R.drawable.studio01_i020
    "Bolt" -> R.drawable.studio01_i043
    "Send" -> R.drawable.studio01_i057
    "Reply" -> R.drawable.studio01_i040
    "Repeat" -> R.drawable.studio01_i041
    "FavoriteBorder" -> R.drawable.studio01_i039
    "MailOutline" -> R.drawable.studio01_i003
    "QrCode" -> R.drawable.studio01_i083
    "QrCodeScanner" -> R.drawable.studio01_i083
    "Tag" -> R.drawable.forma_tag
    "ExitToApp" -> R.drawable.studio01_i037
    "Refresh" -> R.drawable.studio01_i011
    "DarkMode" -> R.drawable.studio01_i096
    "LightMode" -> R.drawable.studio01_i095
    "FileUpload" -> R.drawable.studio01_i091
    "CloudUpload" -> R.drawable.studio01_i091
    "CloudDownload" -> R.drawable.studio01_i090
    "LocationOn" -> R.drawable.studio01_i066
    "EmojiEmotions" -> R.drawable.forma_smile
    "CurrencyBitcoin" -> R.drawable.studio01_i077
    "TrackChanges" -> R.drawable.forma_target
    "Router" -> R.drawable.forma_router
    "BugReport" -> R.drawable.forma_bug
    "FormatListBulleted" -> R.drawable.forma_list
    "PhotoLibrary" -> R.drawable.studio01_i019
    "Category" -> R.drawable.forma_category
    "GroupAdd" -> R.drawable.forma_group_add
    "NotificationsOff" -> R.drawable.forma_bell_off
    "BarChart" -> R.drawable.forma_chart
    "AlternateEmail" -> R.drawable.studio01_i065
    "UnfoldMore" -> R.drawable.forma_unfold_more
    "UnfoldLess" -> R.drawable.forma_unfold_less
    "VolumeUp" -> R.drawable.studio01_i092
    "AddReaction" -> R.drawable.forma_reaction
    "FormatQuote" -> R.drawable.studio01_i042
    "PlayArrow" -> R.drawable.studio01_i087
    "ArrowDropDown" -> R.drawable.studio01_i013
    "AttachFile" -> R.drawable.studio01_i058
    "Pause" -> R.drawable.studio01_i088
    "Fullscreen" -> R.drawable.studio01_i089
    "Download" -> R.drawable.studio01_i090
    "Language" -> R.drawable.studio01_i097
    "Info" -> R.drawable.studio01_i036
    "HelpOutline" -> R.drawable.studio01_i038
    "CameraAlt" -> R.drawable.studio01_i059
    "Mic" -> R.drawable.studio01_i061
    "Videocam" -> R.drawable.studio01_i060
    "Menu" -> R.drawable.studio01_i009
    else -> null
}

@Composable
fun FormaIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    val resource = formaResource(imageVector.name)
    if (resource != null) {
        Icon(painterResource(resource), contentDescription, modifier.size(FormaTokens.IconDp.dp), tint)
    } else {
        Icon(imageVector, contentDescription, modifier.size(FormaTokens.IconDp.dp), tint)
    }
}

@Composable
fun FormaIcon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    Icon(painter, contentDescription, modifier.size(FormaTokens.IconDp.dp), tint)
}

@Composable
fun FormaIcon(
    bitmap: ImageBitmap,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    Icon(bitmap, contentDescription, modifier.size(FormaTokens.IconDp.dp), tint)
}

@Composable
fun FormaIconButton(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = LocalContentColor.current
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(FormaTokens.TouchDp.dp)) {
        FormaIcon(imageVector, contentDescription, tint = tint)
    }
}
