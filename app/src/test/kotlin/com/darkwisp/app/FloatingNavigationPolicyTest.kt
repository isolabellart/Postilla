package com.darkwisp.app

import org.junit.Assert.*
import org.junit.Test

class FloatingNavigationPolicyTest {
    @Test fun keyboardAndExcludedRoutesAlwaysWin() {
        for (home in listOf(false, true)) for (chrome in listOf(false, true)) {
            assertFalse(shouldShowFloatingNavigation(true, home, chrome, true))
            assertFalse(shouldShowFloatingNavigation(false, home, chrome, false))
        }
    }
    @Test fun allVisibilityCombinationsMatchPolicy() {
        for (allowed in listOf(false, true)) for (home in listOf(false, true))
            for (visible in listOf(false, true)) for (ime in listOf(false, true))
                assertEquals(allowed && !ime && (!home || visible), shouldShowFloatingNavigation(allowed, home, visible, ime))
    }
    @Test fun feedAutohideDoesNotHideNavigationOnOtherRoutes() {
        assertFalse(shouldShowFloatingNavigation(true, true, false, false))
        assertTrue(shouldShowFloatingNavigation(true, true, true, false))
        assertTrue(shouldShowFloatingNavigation(true, false, false, false))
    }
}
