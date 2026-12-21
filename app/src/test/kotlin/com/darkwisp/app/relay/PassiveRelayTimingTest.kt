package com.darkwisp.app.relay

import org.junit.Assert.*
import org.junit.Test

class PassiveRelayTimingTest {
    @Test fun onlyMatchingPublicFeedEoseCompletesSample() {
        val timer = PassiveRelayTiming()
        timer.begin("dm-private", 100)
        assertFalse(timer.completed("dm-private", 150))
        timer.begin("feed-a", 200)
        assertFalse(timer.completed("feed-other", 250))
        assertTrue(timer.completed("feed-a", 320))
        assertEquals(120L, timer.millis)
    }
    @Test fun cooldownAndReconnectDoNotCarryOldSample() {
        val timer = PassiveRelayTiming()
        timer.begin("feed-a", 0)
        assertTrue(timer.completed("feed-a", 100))
        timer.begin("feed-b", 200)
        assertFalse(timer.completed("feed-b", 300))
        timer.reset()
        assertNull(timer.millis)
        timer.begin("feed-b", 400)
        assertTrue(timer.completed("feed-b", 500))
    }
    @Test fun failedOrExpiredSamplesAreNotReported() {
        val timer = PassiveRelayTiming()
        timer.begin("feed-a", 0)
        timer.failed("feed-a")
        assertFalse(timer.completed("feed-a", 50))
        timer.begin("feed-b", 100)
        assertFalse(timer.completed("feed-b", 31_000))
        assertNull(timer.millis)
    }
}
