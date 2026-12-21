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
    "Home" -> R.drawable.forma_home
    "AccountBalanceWallet" -> R.drawable.forma_wallet
    "Storefront" -> R.drawable.forma_store
    "Forum" -> R.drawable.forma_chat
    "ChatBubbleOutline" -> R.drawable.forma_chat
    "Notifications" -> R.drawable.forma_bell
    "Search" -> R.drawable.forma_search
    "FilterList" -> R.drawable.forma_filter
    "Hub" -> R.drawable.forma_relays
    "People" -> R.drawable.forma_people
    "Person" -> R.drawable.forma_person
    "PersonAdd" -> R.drawable.forma_person_add
    "PersonRemove" -> R.drawable.forma_person_remove
    "GridView" -> R.drawable.forma_grid
    "MoreVert" -> R.drawable.forma_more
    "ArrowBack" -> R.drawable.forma_back
    "Close" -> R.drawable.forma_close
    "Add" -> R.drawable.forma_add
    "Check" -> R.drawable.forma_check
    "KeyboardArrowDown" -> R.drawable.forma_down
    "ExpandMore" -> R.drawable.forma_down
    "KeyboardArrowUp" -> R.drawable.forma_up
    "ExpandLess" -> R.drawable.forma_up
    "KeyboardArrowRight" -> R.drawable.forma_right
    "KeyboardArrowLeft" -> R.drawable.forma_left
    "Warning" -> R.drawable.forma_warning
    "ReportProblem" -> R.drawable.forma_warning
    "Report" -> R.drawable.forma_warning
    "Block" -> R.drawable.forma_block
    "VolumeOff" -> R.drawable.forma_mute
    "PlaylistAdd" -> R.drawable.forma_list_add
    "AddPhotoAlternate" -> R.drawable.forma_story
    "PushPin" -> R.drawable.forma_pin
    "Podcasts" -> R.drawable.forma_broadcast
    "WifiTethering" -> R.drawable.forma_broadcast
    "Share" -> R.drawable.forma_share
    "Link" -> R.drawable.forma_link
    "ContentCopy" -> R.drawable.forma_copy
    "DataObject" -> R.drawable.forma_json
    "Translate" -> R.drawable.forma_translate
    "Delete" -> R.drawable.forma_trash
    "DeleteOutline" -> R.drawable.forma_trash
    "Edit" -> R.drawable.forma_edit
    "Visibility" -> R.drawable.forma_eye
    "VisibilityOff" -> R.drawable.forma_eye_off
    "BookmarkBorder" -> R.drawable.forma_bookmark
    "Schedule" -> R.drawable.forma_clock
    "Settings" -> R.drawable.forma_settings
    "Tune" -> R.drawable.forma_tune
    "Cloud" -> R.drawable.forma_cloud
    "Key" -> R.drawable.forma_key
    "Shield" -> R.drawable.forma_shield
    "Lock" -> R.drawable.forma_lock
    "Article" -> R.drawable.forma_article
    "MenuBook" -> R.drawable.forma_book
    "Image" -> R.drawable.forma_photo
    "Photo" -> R.drawable.forma_photo
    "LiveTv" -> R.drawable.forma_video
    "HowToVote" -> R.drawable.forma_poll
    "Bolt" -> R.drawable.forma_lightning
    "Send" -> R.drawable.forma_send
    "Reply" -> R.drawable.forma_reply
    "Repeat" -> R.drawable.forma_repeat
    "FavoriteBorder" -> R.drawable.forma_heart
    "MailOutline" -> R.drawable.forma_mail
    "QrCode" -> R.drawable.forma_qr
    "QrCodeScanner" -> R.drawable.forma_qr
    "Tag" -> R.drawable.forma_tag
    "ExitToApp" -> R.drawable.forma_logout
    "Refresh" -> R.drawable.forma_refresh
    "DarkMode" -> R.drawable.forma_moon
    "LightMode" -> R.drawable.forma_sun
    "FileUpload" -> R.drawable.forma_upload
    "CloudUpload" -> R.drawable.forma_upload
    "CloudDownload" -> R.drawable.forma_download
    "LocationOn" -> R.drawable.forma_location
    "EmojiEmotions" -> R.drawable.forma_smile
    "CurrencyBitcoin" -> R.drawable.forma_bitcoin
    "TrackChanges" -> R.drawable.forma_target
    "Router" -> R.drawable.forma_router
    "BugReport" -> R.drawable.forma_bug
    "FormatListBulleted" -> R.drawable.forma_list
    "PhotoLibrary" -> R.drawable.forma_photos
    "Category" -> R.drawable.forma_category
    "GroupAdd" -> R.drawable.forma_group_add
    "NotificationsOff" -> R.drawable.forma_bell_off
    "BarChart" -> R.drawable.forma_chart
    "AlternateEmail" -> R.drawable.forma_at
    "UnfoldMore" -> R.drawable.forma_unfold_more
    "UnfoldLess" -> R.drawable.forma_unfold_less
    "VolumeUp" -> R.drawable.forma_volume
    "AddReaction" -> R.drawable.forma_reaction
    "FormatQuote" -> R.drawable.forma_quote
    "PlayArrow" -> R.drawable.forma_play
    "ArrowDropDown" -> R.drawable.forma_triangle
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
