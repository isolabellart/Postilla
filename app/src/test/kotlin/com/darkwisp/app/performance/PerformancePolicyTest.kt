package com.darkwisp.app.performance

import org.junit.Assert.*
import org.junit.Test

class PerformancePolicyTest {
    @Test fun saveAndSystemRestrictionAlwaysDisableSpeculation() {
        for (mode in Mode.entries) {
            assertFalse(PerformancePolicy.allowSpeculativePrefetch(mode, true, false, true, true))
        }
        assertFalse(PerformancePolicy.allowSpeculativePrefetch(Mode.SAVE, false, false, true, true))
    }
    @Test fun smartAvoidsMeteredSpeculationAndFastHonorsExplicitPermission() {
        assertFalse(PerformancePolicy.allowSpeculativePrefetch(Mode.SMART, false, true, false, true))
        assertFalse(PerformancePolicy.allowSpeculativePrefetch(Mode.FAST, false, true, false, false))
        assertTrue(PerformancePolicy.allowSpeculativePrefetch(Mode.FAST, false, true, false, true))
        assertFalse(PerformancePolicy.allowSpeculativePrefetch(Mode.FAST, false, true, true, true))
        assertTrue(PerformancePolicy.allowSpeculativePrefetch(Mode.SMART, false, false, true, false))
    }
    @Test fun fastUsesShorterDelay() {
        assertEquals(90L, PerformancePolicy.prefetchDelayMillis(Mode.FAST))
        assertEquals(180L, PerformancePolicy.prefetchDelayMillis(Mode.SMART))
    }
}
