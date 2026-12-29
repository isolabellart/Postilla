package com.darkwisp.app

import org.junit.Assert.*
import org.junit.Test

class HashtagNavigationTest {
    @Test fun preservesCaseAndUnicode() {
        assertEquals("ArteÈ", normalizeHashtag(" #ArteÈ "))
        assertEquals("日本語", normalizeHashtag("#日本語"))
    }

    @Test fun rejectsEmpty() {
        assertNull(normalizeHashtag(" # "))
        assertNull(normalizeHashtag(""))
    }

    @Test fun encodesExactlyOneRouteSegment() {
        val tag = "ArteÈ/日本語+%?"
        val route = hashtagRoute(tag)
        assertTrue(route.startsWith("hashtag/"))
        assertEquals(2, route.split("/").size)
        assertEquals(tag, java.net.URLDecoder.decode(route.substringAfter('/'), "UTF-8"))
    }
}
