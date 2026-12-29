package com.darkwisp.app.ui.component

import org.junit.Assert.*
import org.junit.Test

class HorizontalSectionSwipeTest {
    @Test fun diagonalScrollIsNotAPageChange() {
        assertFalse(horizontalIntent(40f, 40f))
        assertFalse(horizontalIntent(30f, -56f))
        assertTrue(horizontalIntent(-64f, 24f))
    }

    @Test fun incompleteOrEdgeSwipesStayOnPage() {
        assertNull(sectionTarget(2, 4, 71f, 72f))
        assertNull(sectionTarget(0, 4, 120f, 72f))
        assertNull(sectionTarget(3, 4, -120f, 72f))
        assertNull(sectionTarget(0, 1, -200f, 72f))
        assertEquals(2, sectionTarget(1, 4, -480f, 72f))
        assertEquals(0, sectionTarget(1, 4, 72f, 72f))
    }
}
