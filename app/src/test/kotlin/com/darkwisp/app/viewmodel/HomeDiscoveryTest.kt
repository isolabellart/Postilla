package com.darkwisp.app.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeDiscoveryTest {
    @Test fun honorsAllFourCombinations() {
        for (stories in listOf(true, false)) for (live in listOf(true, false)) {
            assertEquals(HomeDiscovery(!stories, !live),
                homeDiscovery(FeedType.FOLLOWS, FeedContentFilter.ALL, stories, live))
        }
    }

    @Test fun explicitRequestDoesNotActivateTheOtherStream() {
        assertEquals(HomeDiscovery(true, false),
            homeDiscovery(FeedType.FOR_YOU, FeedContentFilter.STORIES_ONLY, true, false))
        assertEquals(HomeDiscovery(false, true),
            homeDiscovery(FeedType.FOR_YOU, FeedContentFilter.LIVE_STREAMS_ONLY, false, true))
        assertEquals(HomeDiscovery(false, false),
            homeDiscovery(FeedType.WITH_REPLIES, FeedContentFilter.STORIES_ONLY, false, false))
        assertEquals(HomeDiscovery(false, false),
            homeDiscovery(FeedType.FOLLOWS, FeedContentFilter.PHOTOS_ONLY, false, false))
        assertEquals(HomeDiscovery(false, true),
            homeDiscovery(FeedType.TRENDING, FeedContentFilter.ALL, false, false))
    }
}
