package com.darkwisp.app.repo

import org.junit.Assert.assertEquals
import org.junit.Test
import com.darkwisp.app.repo.InterfacePreferences.HomeMediaStripMode

class HomeMediaVisibilityTest {
    @Test fun legacyPreferencesArePreserved() {
        assertEquals(HomeMediaVisibility(false, true), resolveHomeMediaVisibility(HomeMediaStripMode.STORIES, null, null))
        assertEquals(HomeMediaVisibility(true, false), resolveHomeMediaVisibility(HomeMediaStripMode.LIVE_STREAMS, null, null))
        assertEquals(HomeMediaVisibility(true, true), resolveHomeMediaVisibility(HomeMediaStripMode.NONE, null, null))
    }
    @Test fun everyExplicitCombinationOverridesLegacy() {
        for (legacy in HomeMediaStripMode.entries) for (stories in listOf(true, false)) for (live in listOf(true, false)) {
            assertEquals(HomeMediaVisibility(stories, live), resolveHomeMediaVisibility(legacy, stories, live))
        }
    }
    @Test fun partialMigrationPreservesTheOtherChoice() {
        assertEquals(HomeMediaVisibility(false, false), resolveHomeMediaVisibility(HomeMediaStripMode.LIVE_STREAMS, false, null))
        assertEquals(HomeMediaVisibility(false, false), resolveHomeMediaVisibility(HomeMediaStripMode.STORIES, null, false))
    }
}
