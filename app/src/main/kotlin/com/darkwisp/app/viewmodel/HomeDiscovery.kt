package com.darkwisp.app.viewmodel

internal data class HomeDiscovery(val stories: Boolean, val live: Boolean)

internal fun homeDiscovery(
    type: FeedType,
    filter: FeedContentFilter,
    storiesHidden: Boolean,
    liveHidden: Boolean
): HomeDiscovery = when (filter) {
    FeedContentFilter.ALL -> HomeDiscovery(!storiesHidden && type != FeedType.TRENDING, !liveHidden)
    FeedContentFilter.STORIES_ONLY -> HomeDiscovery(type != FeedType.WITH_REPLIES, false)
    FeedContentFilter.LIVE_STREAMS_ONLY -> HomeDiscovery(false, type != FeedType.WITH_REPLIES)
    else -> HomeDiscovery(false, false)
}
