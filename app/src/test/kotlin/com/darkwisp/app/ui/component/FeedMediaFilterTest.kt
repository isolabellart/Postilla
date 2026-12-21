package com.darkwisp.app.ui.component

import com.darkwisp.app.viewmodel.FeedContentFilter
import org.junit.Assert.*
import org.junit.Test

class FeedMediaFilterTest {
    @Test fun explicitGalleryKindsAreRecognized() {
        assertTrue(matchesMediaFilter(20, "", emptyList(), FeedContentFilter.PHOTOS_ONLY))
        assertTrue(matchesMediaFilter(34235, "", emptyList(), FeedContentFilter.VIDEOS_ONLY))
        assertFalse(matchesMediaFilter(20, "", emptyList(), FeedContentFilter.AUDIO_ONLY))
    }

    @Test fun noMediaOrNetworkRequestForPlainText() {
        assertFalse(matchesMediaFilter(1, "ciao #arte", emptyList(), FeedContentFilter.LINKS_ONLY))
        assertFalse(matchesMediaFilter(1, "ciao", emptyList(), FeedContentFilter.PHOTOS_ONLY))
        assertTrue(matchesMediaFilter(1, "ciao", emptyList(), FeedContentFilter.ALL))
    }

    @Test fun publicContentTypesRemainDistinct() {
        assertTrue(matchesMediaFilter(1, "https://example.com/picture.jpg", emptyList(), FeedContentFilter.PHOTOS_ONLY))
        assertFalse(matchesMediaFilter(1, "https://example.com/picture.jpg", emptyList(), FeedContentFilter.LINKS_ONLY))
        assertTrue(matchesMediaFilter(1, "https://example.com/music.mp3", emptyList(), FeedContentFilter.AUDIO_ONLY))
    }
}
