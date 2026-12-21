package com.darkwisp.app.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.CurrencyBitcoin
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.darkwisp.app.viewmodel.FeedContentFilter
import com.darkwisp.app.ui.component.FormaIcon as Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.darkwisp.app.R
import com.darkwisp.app.Routes

enum class BottomTab(
    val route: String,
    val labelResId: Int,
    val selectedIcon: ImageVector?,
    val unselectedIcon: ImageVector?,
    val selectedIconRes: Int? = null,
    val unselectedIconRes: Int? = null
) {
    HOME(Routes.FEED, R.string.nav_home, Icons.Outlined.Home, Icons.Outlined.Home),
    WALLET(Routes.WALLET, R.string.nav_wallet, null, null, R.drawable.forma_wallet, R.drawable.forma_wallet),
    MARKETPLACE(Routes.MARKETPLACE, R.string.marketplace_title, Icons.Outlined.Storefront, Icons.Outlined.Storefront),
    MESSAGES(Routes.DM_LIST, R.string.nav_messages, Icons.Outlined.Forum, Icons.Outlined.Forum),
    NOTIFICATIONS(Routes.NOTIFICATIONS, R.string.nav_notifications, Icons.Outlined.Notifications, Icons.Outlined.Notifications)
}

@Composable
fun WispBottomBar(
    currentRoute: String?,
    hasUnreadHome: Boolean,
    hasUnreadMessages: Boolean,
    hasUnreadNotifications: Boolean,
    isZapAnimating: Boolean = false,
    isReplyAnimating: Boolean = false,
    notifSoundEnabled: Boolean = true,
    hiddenTabs: Set<BottomTab> = emptySet(),
    onTabSelected: (BottomTab) -> Unit,
    avatarUrl: String? = null,
    selectedFilter: FeedContentFilter = FeedContentFilter.ALL,
    allowSectionFilters: Boolean = true,
    onFilterSelected: (FeedContentFilter) -> Unit = {},
    onAvatarClick: () -> Unit = {}
) {
    val capsuleShape = RoundedCornerShape(50)
    NavigationBar(
        // A quiet floating capsule: the existing tab items and their
        // navigation logic stay untouched; only the surrounding surface
        // gains a restrained translucent treatment.
        containerColor = Color.Transparent,
        modifier = Modifier
            .windowInsetsPadding(NavigationBarDefaults.windowInsets)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .shadow(elevation = 10.dp, shape = capsuleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = com.darkwisp.app.ui.theme.FormaTokens.FloatingSurfaceAlpha), shape = capsuleShape)
            .border(
                BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
                ),
                shape = capsuleShape
            )
            .height(64.dp),
        windowInsets = WindowInsets(0)
    ) {
        BottomTab.entries.forEach { tab ->
            if (tab == BottomTab.WALLET || tab in hiddenTabs) return@forEach
            val selected = currentRoute == tab.route
            val hasUnread = when (tab) {
                BottomTab.HOME -> hasUnreadHome && currentRoute != Routes.FEED
                BottomTab.WALLET -> false
                BottomTab.MARKETPLACE -> false
                BottomTab.MESSAGES -> hasUnreadMessages
                BottomTab.NOTIFICATIONS -> hasUnreadNotifications
            }

            NavigationBarItem(
                selected = selected,
                // Reuse the bar's capsule geometry for the selected destination surface.
                modifier = Modifier
                    .padding(horizontal = 1.dp, vertical = 2.dp)
                    .clip(capsuleShape),
                onClick = { HapticHelper.blip(); onTabSelected(tab) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    // The selected background is drawn by the item modifier using the bar's exact shape.
                    indicatorColor = Color.Transparent
                ),
                icon = {
                    Box(
                        modifier = Modifier.requiredSize(40.dp).background(
                            if (selected) com.darkwisp.app.ui.theme.PostillaPalette.Pigment.copy(alpha = com.darkwisp.app.ui.theme.FormaTokens.SelectionAlpha) else Color.Transparent,
                            CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val zapTint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        if (tab == BottomTab.NOTIFICATIONS && isZapAnimating) {
                            Icon(
                                painter = painterResource(R.drawable.forma_lightning),
                                contentDescription = stringResource(tab.labelResId),
                                modifier = Modifier.size(24.dp),
                                tint = zapTint
                            )
                        } else {
                            val iconResource = if (selected) tab.selectedIconRes else tab.unselectedIconRes
                            if (iconResource != null) {
                                Icon(
                                    painter = painterResource(iconResource),
                                    contentDescription = stringResource(tab.labelResId),
                                    modifier = Modifier.size(24.dp),
                                    tint = zapTint
                                )
                            } else {
                                val icon = if (tab == BottomTab.NOTIFICATIONS && isZapAnimating) {
                                    Icons.Outlined.CurrencyBitcoin
                                } else if (selected) {
                                    tab.selectedIcon
                                } else {
                                    tab.unselectedIcon
                                }
                                Icon(
                                    imageVector = icon!!,
                                    contentDescription = stringResource(tab.labelResId),
                                    modifier = Modifier.size(24.dp),
                                    tint = zapTint
                                )
                            }
                        }
                        if (hasUnread) {
                            val pulse = remember { Animatable(1f) }
                            LaunchedEffect(tab) {
                                if (tab == BottomTab.NOTIFICATIONS) repeat(3) {
                                    pulse.animateTo(0.45f, tween(180))
                                    pulse.animateTo(1f, tween(180))
                                }
                            }
                            // Unread state is a small orange punctuation mark in Postilla.
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .alpha(pulse.value)
                                    .align(Alignment.TopEnd)
                                    .offset(x = 2.dp, y = (-2).dp)
                                    .background(
                                        color = com.darkwisp.app.ui.theme.PostillaPalette.Orange,
                                        shape = CircleShape
                                    )
                            )
                        }
                        if (tab == BottomTab.NOTIFICATIONS) {
                            val zeroFootprintModifier = Modifier
                                .size(120.dp)
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(
                                        constraints.copy(
                                            minWidth = 0,
                                            minHeight = 0
                                        )
                                    )
                                    layout(0, 0) {
                                        placeable.place(
                                            -placeable.width / 2,
                                            -placeable.height / 2
                                        )
                                    }
                                }
                            ZapBurstEffect(
                                isActive = isZapAnimating,
                                modifier = zeroFootprintModifier,
                                soundEnabled = notifSoundEnabled
                            )
                            IcqFlowerBurstEffect(
                                isActive = isReplyAnimating,
                                modifier = zeroFootprintModifier,
                                soundEnabled = notifSoundEnabled
                            )
                        }
                    }
                },
                label = null,
                alwaysShowLabel = false
            )
        }

        var filterOpen by remember { mutableStateOf(false) }
        NavigationBarItem(
            selected = selectedFilter != FeedContentFilter.ALL,
            onClick = { HapticHelper.blip(); filterOpen = true },
            colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
            icon = {
                Box {
                    Icon(Icons.Default.ArrowDropUp, contentDescription = stringResource(R.string.tab_filters),
                        modifier = Modifier.size(24.dp))
                    PostillaDropdownMenu(expanded = filterOpen, onDismissRequest = { filterOpen = false }) {
                        val filters = listOf(
                            FeedContentFilter.ALL to R.string.tab_all,
                            FeedContentFilter.ARTICLES_ONLY to R.string.tab_articles,
                            FeedContentFilter.TEXT_ONLY to R.string.tab_text,
                            FeedContentFilter.PHOTOS_ONLY to R.string.profile_gallery_photos,
                            FeedContentFilter.VIDEOS_ONLY to R.string.media_category_videos,
                            FeedContentFilter.AUDIO_ONLY to R.string.media_category_audio,
                            FeedContentFilter.LINKS_ONLY to R.string.forma_filter_links,
                            FeedContentFilter.GALLERY_ONLY to R.string.tab_gallery,
                            FeedContentFilter.POLLS_ONLY to R.string.tab_polls,
                            FeedContentFilter.MARKETPLACE_ONLY to R.string.tab_marketplace,
                            FeedContentFilter.STORIES_ONLY to R.string.tab_stories,
                            FeedContentFilter.LIVE_STREAMS_ONLY to R.string.tab_live
                        )
                        filters.filter { allowSectionFilters || it.first in setOf(FeedContentFilter.ALL, FeedContentFilter.TEXT_ONLY) }
                            .forEach { (filter, label) ->
                                DropdownMenuItem(text = { Text(stringResource(label), color =
                                    if (selectedFilter == filter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) },
                                    onClick = { filterOpen = false; onFilterSelected(filter) })
                            }
                    }
                }
            },
            label = null, alwaysShowLabel = false
        )
        NavigationBarItem(
            selected = false,
            onClick = { HapticHelper.blip(); onAvatarClick() },
            colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
            icon = {
                val description = stringResource(R.string.drawer_settings)
                ProfilePicture(url = avatarUrl, size = 32, modifier = Modifier.semantics { contentDescription = description })
            },
            label = null, alwaysShowLabel = false
        )
    }
}
