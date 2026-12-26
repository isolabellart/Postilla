package com.darkwisp.app.nostr

import org.junit.Assert.*
import org.junit.Test

class StorySourceTest {
    private val note = NostrEvent("id", "author", 20, 1, emptyList(), "public", "")
    @Test fun denyUnclassifiedPrivateFutureAndExpired() {
        for (kind in listOf(4, 13, 14, 15, 1059, 1311, 30311, 31234, 23194, 23195, 99999))
            assertFalse(StorySource.eligible(note.copy(kind = kind), 21))
        for (tag in listOf("private", "h", "encrypted", "-", "expiration"))
            assertFalse(StorySource.eligible(note.copy(tags = listOf(listOf(tag, "21"))), 21))
        assertFalse(StorySource.eligible(note, 19))
        assertFalse(StorySource.eligible(note.copy(content = "nostr+walletconnect:example"), 21))
        assertFalse(StorySource.eligible(note.copy(kind = 1418), 20 + Stories.WINDOW_SECONDS))
    }

    @Test fun publicKindsRemainEligibleBeforeVerification() {
        for (kind in listOf(1, 20, 21, 22, 1111, 1068, 30023, 34235, 34236, 31922, 31923))
            assertTrue(StorySource.eligible(note.copy(kind = kind), 21))
    }
}
