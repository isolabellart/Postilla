package com.darkwisp.app.ui.screen

import org.junit.Assert.*
import org.junit.Test

class R1NavigationTest {
    @Test fun leaveSystemGesturesAtBothEdges() {
        for (width in listOf(320f, 390f, 1024f)) {
            assertTrue(profileEdge(16f, width))
            assertTrue(profileEdge(width - 16f, width))
            assertFalse(profileEdge(17f, width))
            assertFalse(profileEdge(width / 2, width))
        }
    }

    @Test fun verticalAndTentativeMotionNeverAcquireHorizontalLock() {
        assertEquals(-1, profileAxis(12f, 12f))
        assertEquals(-1, profileAxis(-11f, 18f))
        assertEquals(0, profileAxis(9f, 1f))
        assertEquals(0, profileAxis(11f, 10f))
        assertEquals(1, profileAxis(-12f, 10f))
    }

    @Test fun releaseMustExceedR1Threshold() {
        for (sign in listOf(1f, -1f)) {
            assertEquals(3, profileTarget(3, 7, sign * .28f, true))
            assertEquals(3, profileTarget(3, 7, sign, false))
            assertEquals(3 + sign.toInt(), profileTarget(3, 7, sign * .281f, true))
        }
    }

    @Test fun oneGestureMovesAtMostOnePageWithoutWrapping() {
        assertEquals(0, profileTarget(0, 7, -1f, true))
        assertEquals(6, profileTarget(6, 7, 1f, true))
        for (i in 0..5) {
            assertEquals(i + 1, profileTarget(i, 7, 2f, true))
            assertEquals(i, profileTarget(i + 1, 7, -2f, true))
        }
    }

    @Test fun listPositionExcludesHeaderAndTabs() {
        assertEquals(0, profileNoteIndex(0, false, 0, 8))
        assertEquals(1, profileNoteIndex(0, true, 3, 8))
        assertEquals(3, profileNoteIndex(2, true, 3, 8))
        assertEquals(4, profileNoteIndex(0, false, 3, 8))
        assertEquals(6, profileNoteIndex(2, false, 3, 8))
        assertEquals(8, profileNoteIndex(-1, true, 3, 8))
    }

    @Test fun everyCategoryIsExclusiveAndReversible() {
        assertEquals(8, R1Group.entries.size)
        R1Group.entries.forEach { group ->
            val name = group.name
            assertEquals(name, nextGroup(null, name))
            assertNull(nextGroup(name, name))
            R1Group.entries.filter { it != group }.forEach {
                assertEquals(it.name, nextGroup(name, it.name))
            }
        }
    }
}
