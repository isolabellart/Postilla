package com.darkwisp.app.nostr
import org.junit.Assert.*
import org.junit.Test
class SchedulerPolicyTest {
    @Test fun exactProtocolBounds() {
        val now = 100000L
        assertFalse(SchedulerPolicy.validTime(now + 59, now))
        assertTrue(SchedulerPolicy.validTime(now + 60, now))
        assertTrue(SchedulerPolicy.validTime(now + 90 * 86400, now))
        assertFalse(SchedulerPolicy.validTime(now + 90 * 86400 + 1, now))
    }
    @Test fun zeroCancellationIsNotSuccess() {
        assertFalse(SchedulerPolicy.cancelled("cancelled 0 scheduled event(s)"))
        assertTrue(SchedulerPolicy.cancelled("cancelled 1 scheduled event(s)"))
    }
}
