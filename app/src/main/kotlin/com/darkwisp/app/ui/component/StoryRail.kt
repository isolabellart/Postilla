package com.darkwisp.app.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import coil3.compose.AsyncImage
import com.darkwisp.app.repo.LiveStream
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.darkwisp.app.repo.EventRepository
import com.darkwisp.app.repo.StoryAuthorGroup
import com.darkwisp.app.repo.StoryCleanupStatus
import com.darkwisp.app.repo.TrackedOwnStory
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.darkwisp.app.R

@Composable
fun StoryRingAvatar(
    imageUrl: String?,
    size: Dp = 60.dp,
    hasStories: Boolean = true,
    hasUnseen: Boolean = true,
    showAddBadge: Boolean = false,
    onClick: () -> Unit
) {
    // Postilla identity: one solid orange accent, no gradients and no new hues.
    val unseenColor = com.darkwisp.app.ui.theme.PostillaPalette.Orange
    val seenColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .size(size + 8.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = 2.6.dp.toPx()
            val inset = strokePx / 2f
            val diameter = this.size.minDimension - strokePx
            when {
                hasStories && hasUnseen -> {
                    drawArc(
                        color = unseenColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(diameter, diameter),
                        style = Stroke(width = strokePx)
                    )
                }
                hasStories -> {
                    drawArc(
                        color = seenColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(diameter, diameter),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
                else -> {
                    drawArc(
                        color = primaryColor.copy(alpha = 0.65f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(diameter, diameter),
                        style = Stroke(
                            width = 1.8.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    )
                }
            }
        }

        ProfilePicture(
            url = imageUrl,
            size = (size.value - 2f).toInt().coerceAtLeast(32)
        )

        if (showAddBadge) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.story_new),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StoryRail(
    storyGroups: List<StoryAuthorGroup>,
    trackedOwnStories: List<TrackedOwnStory>,
    currentUserPubkey: String?,
    eventRepo: EventRepository,
    onOpenGroup: (StoryAuthorGroup) -> Unit,
    onAddStory: () -> Unit,
    onOpenManager: () -> Unit,
    showStories: Boolean = true,
    liveStreams: List<LiveStream> = emptyList(),
    onStreamClick: ((String, String, String?) -> Unit)? = null
) {
    val groups = if (showStories) storyGroups else emptyList()
    val myVersion = currentUserPubkey?.let { pk ->
        remember(pk) { eventRepo.profileVersionFor(pk) }.collectAsState(initial = 0).value
    } ?: 0
    val myProfile = remember(currentUserPubkey, myVersion) {
        currentUserPubkey?.let { eventRepo.getProfileData(it) }
    }

    if ((!showStories || (currentUserPubkey == null && groups.isEmpty())) && liveStreams.isEmpty()) return
    val railState = rememberLazyListState()
    var liveTarget by remember { mutableStateOf<LiveStream?>(null) }
    liveTarget?.let { stream ->
        val activity = stream.activity
        AlertDialog(onDismissRequest = { liveTarget = null },
            title = { Text(activity.title ?: stringResource(R.string.tab_live)) },
            text = { Text(eventRepo.getProfileData(activity.streamerPubkey ?: activity.hostPubkey)?.displayString ?: activity.hostPubkey.take(8)) },
            confirmButton = { TextButton(onClick = {
                liveTarget = null
                onStreamClick?.invoke(activity.hostPubkey, activity.dTag, activity.relayHints.firstOrNull())
            }) { Text(stringResource(R.string.tab_live)) } },
            dismissButton = { TextButton(onClick = { liveTarget = null }) { Text(stringResource(R.string.btn_close)) } })
    }
    val timeline = remember(groups, liveStreams) { homeTimeline(groups, liveStreams) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        // This action belongs to the account and stays outside the scrolling timeline.
        if (showStories && currentUserPubkey != null) {
            val description = stringResource(R.string.story_new)
            Box(Modifier.padding(start = 12.dp).size(58.dp)
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onAddStory)) {
                ProfilePicture(url = myProfile?.picture, size = 52, modifier = Modifier.align(Alignment.Center))
                Box(Modifier.align(Alignment.TopEnd).size(24.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape).padding(2.dp)
                    .background(com.darkwisp.app.ui.theme.PostillaPalette.Pigment, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, contentDescription = description, modifier = Modifier.size(16.dp),
                        tint = androidx.compose.ui.graphics.Color.White)
                }
            }
        }
        LazyRow(
            state = railState,
            modifier = Modifier.weight(1f).heightIn(min = 58.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(timeline, key = { it.key }) { entry ->
                val group = entry.group
                val stream = entry.stream
                val pubkey = group?.pubkey ?: stream?.activity?.streamerPubkey
                    ?: stream?.activity?.hostPubkey ?: return@items
                val version by remember(pubkey) { eventRepo.profileVersionFor(pubkey) }.collectAsState(initial = 0)
                val profile = remember(pubkey, version) { eventRepo.getProfileData(pubkey) }
                val label = if (group != null && pubkey == currentUserPubkey)
                    stringResource(R.string.story_rail_yours) else profile?.displayString ?: pubkey.take(8)
                Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (stream != null) {
                        AtelierStoryTile(stream.activity.image, profile?.picture, unseen = true, live = true,
                            onClick = { liveTarget = stream }, description = stringResource(R.string.tab_live) + " · " + label)
                    } else if (group != null) {
                        val media = group.stories.lastOrNull()?.media
                        AtelierStoryTile(media?.let { if (it.isVideo) it.previewUrl else it.url }, profile?.picture,
                            group.hasUnseen, false, { onOpenGroup(group) }, description = label)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                }
            }

            if (showStories && trackedOwnStories.isNotEmpty()) {
                item(key = "story-manager") {
                    val dueCount = trackedOwnStories.count { it.status == StoryCleanupStatus.WAITING }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenManager)
                            ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.History,
                                    contentDescription = stringResource(R.string.story_manage),
                                    tint = if (dueCount > 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (dueCount > 0) stringResource(R.string.story_rail_cleanup_count, dueCount) else stringResource(R.string.story_rail_archive),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryManagementSheet(
    trackedStories: List<TrackedOwnStory>,
    autoDeleteDefault: Boolean,
    onToggleAutoDeleteDefault: (Boolean) -> Unit,
    onSetKeepOverride: (storyId: String, keep: Boolean?) -> Unit,
    onDeleteNow: suspend (storyId: String) -> Result<Boolean>,
    onCleanAllExpired: suspend () -> Boolean,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    val cleanupDoneText = stringResource(R.string.story_cleanup_done)
    val cleanupPartialText = stringResource(R.string.story_cleanup_partial)
    val deletedAllText = stringResource(R.string.story_deleted_all)
    val deletedPartialText = stringResource(R.string.story_deleted_partial)
    val deleteFailedText = stringResource(R.string.story_delete_failed)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.story_manager_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        stringResource(R.string.story_manager_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.story_auto_delete_title), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.story_auto_delete_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoDeleteDefault,
                    onCheckedChange = onToggleAutoDeleteDefault
                )
            }

            val dueCount = trackedStories.count { it.status == StoryCleanupStatus.WAITING }
            if (dueCount > 0) {
                Button(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            val allCleaned = onCleanAllExpired()
                            busy = false
                            statusBanner = if (allCleaned) cleanupDoneText else cleanupPartialText
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (busy) stringResource(R.string.story_cleanup_running) else pluralStringResource(R.plurals.story_cleanup_now, dueCount, dueCount))
                }
            }

            statusBanner?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }

            if (trackedStories.isEmpty()) {
                Text(
                    stringResource(R.string.story_manager_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(320.dp)
                ) {
                    items(trackedStories, key = { it.story.id }) { tracked ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val label = tracked.story.title
                                        ?: tracked.story.caption.takeIf { it.isNotBlank() }
                                        ?: if (tracked.story.media.isVideo) stringResource(R.string.story_label_video) else stringResource(R.string.story_label_photo)
                                    Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val stateText = when (tracked.status) {
                                        StoryCleanupStatus.LIVE -> stringResource(R.string.story_status_live, formatRemainingShort(tracked.story.remainingSeconds()))
                                        StoryCleanupStatus.WAITING -> stringResource(R.string.story_status_waiting)
                                        StoryCleanupStatus.KEPT -> stringResource(R.string.story_status_kept)
                                        StoryCleanupStatus.DELETED -> stringResource(R.string.story_status_deleted)
                                        StoryCleanupStatus.FAILED -> stringResource(R.string.story_status_failed, tracked.remainingHosts.joinToString())
                                    }
                                    Text(
                                        stateText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (tracked.status == StoryCleanupStatus.FAILED) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (tracked.status != StoryCleanupStatus.DELETED) {
                                    val kept = tracked.status == StoryCleanupStatus.KEPT
                                    IconButton(
                                        enabled = !busy,
                                        onClick = { onSetKeepOverride(tracked.story.id, !kept) }
                                    ) {
                                        Icon(
                                            Icons.Outlined.Bookmark,
                                            contentDescription = if (kept) stringResource(R.string.story_keep_stop) else stringResource(R.string.story_keep),
                                            tint = if (kept) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        enabled = !busy,
                                        onClick = {
                                            scope.launch {
                                                busy = true
                                                onDeleteNow(tracked.story.id)
                                                    .onSuccess { statusBanner = if (it) deletedAllText else deletedPartialText }
                                                    .onFailure { statusBanner = deleteFailedText }
                                                busy = false
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.story_delete),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun formatRemainingShort(seconds: Long): String = when {
    seconds <= 0L -> "0m"
    seconds >= 3600L -> "${seconds / 3600L}h"
    else -> "${(seconds / 60L).coerceAtLeast(1L)}m"
}
// Corner removed from image itself, rather than a colored overlay.
private val AtelierCutCorner = GenericShape { size, _ ->
    // Follow the vertical, rounded and horizontal inner edges of the official tab.
    val unit = size.width / 48f
    val edge = size.width - 19f * unit
    moveTo(0f, 0f)
    lineTo(edge, 0f)
    lineTo(edge, 12f * unit)
    quadraticTo(edge, 19f * unit, edge + 7f * unit, 19f * unit)
    lineTo(size.width, 19f * unit)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}

/** Shape from signal 03, gold from 05. The dot and waves remain fully opaque. */
@Composable
private fun LiveSignal(modifier: Modifier) {
    val gold = com.darkwisp.app.ui.theme.PostillaPalette.Gold
    val halo by rememberInfiniteTransition(label = "live-signal").animateFloat(
        initialValue = 0.04f, targetValue = 0.19f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "live-halo"
    )
    Canvas(modifier) {
        val unit = size.minDimension / 54f
        drawCircle(gold, radius = 26f * unit, alpha = halo)
        drawCircle(gold, radius = 5.22f * unit)
        val stroke = Stroke(width = 5.3f * unit, cap = StrokeCap.Round)
        for (index in 0..1) {
            val radius = (if (index == 0) 13.24f else 23.93f) * unit
            val origin = Offset(center.x - radius, center.y - radius)
            val bounds = Size(radius * 2f, radius * 2f)
            drawArc(gold, -44.3f, 88.6f, false, origin, bounds, style = stroke)
            drawArc(gold, 135.7f, 88.6f, false, origin, bounds, style = stroke)
        }
    }
}

@Composable
private fun AtelierStoryTile(imageUrl: String?, avatarUrl: String?, unseen: Boolean, live: Boolean, onClick: () -> Unit,
    description: String? = null) {
    val surface = MaterialTheme.colorScheme.surface
    val palette = com.darkwisp.app.ui.theme.PostillaPalette
    Box(Modifier.size(58.dp).clickable(onClick = onClick, onClickLabel = description)) {
        Box(Modifier.align(Alignment.TopEnd).size(48.dp, 54.dp)
            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = if (unseen) 0.dp else 8.dp,
                bottomStart = 2.dp, bottomEnd = 8.dp))
            .then(if (unseen) Modifier.clip(AtelierCutCorner) else Modifier)
            .background(palette.Ivory)) {
            (imageUrl ?: avatarUrl)?.let { url ->
                AsyncImage(model = com.darkwisp.app.images.displayModel(url, 128),
                    contentDescription = description, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            }
        }
        if (live) {
            LiveSignal(Modifier.align(Alignment.TopEnd).size(17.dp))
        } else if (unseen) {
            Image(painterResource(R.drawable.forma_story_tab), null,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(palette.Pigment),
                modifier = Modifier.align(Alignment.TopEnd).size(17.dp))
        }
        Box(Modifier.align(Alignment.BottomStart).size(23.dp).background(surface, CircleShape), contentAlignment = Alignment.Center) {
            ProfilePicture(url = avatarUrl, size = 20)
        }
    }
}
