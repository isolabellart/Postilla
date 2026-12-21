package com.darkwisp.app.performance

import org.junit.Assert.*
import org.junit.Test

class StartupReadinessTest {
    private fun ready(same: Boolean = true, switching: Boolean = false, feed: Boolean = false,
        stable: Long = 0, sinceFeed: Long = 0, elapsed: Long = 0, done: Boolean = false,
        offline: Boolean = false) =
        StartupReadiness.canRevealFeed(same, switching, feed, stable, sinceFeed, elapsed, done, offline)

    @Test fun neverRevealAnotherAccount() {
        assertFalse(ready(same = false, feed = true, stable = 9999, elapsed = 9999))
        assertFalse(ready(switching = true, done = true, elapsed = 9999))
    }
    @Test fun usefulLocalHeadDoesNotWaitForRelayQuorum() {
        assertFalse(ready(feed = true, stable = 119))
        assertTrue(ready(feed = true, stable = 120, offline = true))
        assertTrue(ready(feed = true, sinceFeed = 600))
    }
    @Test fun emptyCacheIsBoundedEvenIfNoRelayEverAnswers() {
        assertFalse(ready(elapsed = 1499, offline = true))
        assertTrue(ready(elapsed = 1500, offline = true))
        assertFalse(ready(elapsed = 5999))
        assertTrue(ready(elapsed = 6000))
        assertTrue(ready(done = true))
    }
}
