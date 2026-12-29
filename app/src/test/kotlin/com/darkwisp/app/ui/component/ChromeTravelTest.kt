package com.darkwisp.app.ui.component

import org.junit.Assert.*
import org.junit.Test

class ChromeTravelTest {
    @Test fun thresholdAndReversal() {
        val travel = ChromeTravel()
        assertNull(travel.move(-111f, false))
        assertEquals(false, travel.move(-1f, false))
        assertNull(travel.move(71f, false))
        assertNull(travel.move(-1f, false))
        assertNull(travel.move(1f, false))
        assertEquals(true, travel.move(71f, false))
    }

    @Test fun horizontalAndStart() {
        val travel = ChromeTravel()
        assertEquals(false, travel.move(-200f, false))
        assertNull(travel.move(0f, false))
        assertEquals(true, travel.move(0f, true))
        assertNull(travel.move(-100f, false))
    }
}
