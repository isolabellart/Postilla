package com.darkwisp.app.ui.component

import com.darkwisp.app.ui.screen.homeBrandScale
import org.junit.Assert.*
import org.junit.Test

class Preview55Test {
    @Test fun centredBrandFitsBetweenCountersAndMirrorMargin() {
        for (width in 280..800) {
            val scale = homeBrandScale(width.toFloat())
            val left = (width - 142f * scale) / 2f
            assertTrue(left >= if (width < 372) 100f else 112f)
            if (width >= 346) assertEquals(1f, scale, 0.001f)
        }
    }

    @Test fun swipeIndicatorMovesInBothDirectionsWithoutSkipping() {
        assertEquals(0.5f, swipeFraction(-36f, 72f, true), 0f)
        assertEquals(-0.5f, swipeFraction(36f, 72f, true), 0f)
        assertEquals(1f, swipeFraction(-480f, 72f, true), 0f)
        assertEquals(-1f, swipeFraction(480f, 72f, true), 0f)
        assertEquals(0f, swipeFraction(-90f, 72f, false), 0f)
        assertEquals(0f, swipeFraction(1f, 0f, true), 0f)
    }
}
