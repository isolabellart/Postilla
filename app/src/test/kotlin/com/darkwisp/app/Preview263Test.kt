package com.darkwisp.app

import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.nostr.ProfileData
import com.darkwisp.app.ui.screen.welcomeFade
import com.darkwisp.app.viewmodel.QuickFollow
import org.junit.Assert.*
import org.junit.Test

class Preview263Test {
    private val me = "1".repeat(64)
    private val other = "2".repeat(64)
    private val target = "3".repeat(64)
    private val base = NostrEvent("id", me, 4, 3, listOf(
        listOf("p", other, "wss://example.org", "name", "extra"), listOf("t", "art")
    ), "opaque", "sig")
    private val profile = ProfileData(target, "nick", null, null, "https://example.org/a",
        null, null, null, updatedAt = 3L)

    @Test fun followPreservesEveryTagInOrder() {
        val tags = QuickFollow.append(base, me, target, 5)!!
        assertEquals(base.tags, tags.dropLast(1))
        assertEquals(listOf("p", target), tags.last())
        assertEquals(2, base.tags.size)
    }

    @Test fun noToggleAndNoSelfFollow() {
        for (key in listOf(other, me, "bad", "")) assertNull(QuickFollow.append(base, me, key, 5))
    }

    @Test fun rejectWrongOwnerKindOrTime() {
        assertNull(QuickFollow.append(base, other, target, 5))
        assertNull(QuickFollow.append(base.copy(kind = 0), me, target, 5))
        assertNull(QuickFollow.append(base, me, target, 4))
        assertNull(QuickFollow.append(base, me, target, 3))
    }

    @Test fun suppressSelfExcludedAndDuplicateSuggestions() {
        val found = QuickFollow.candidates(listOf(profile, profile.copy(pubkey = other),
            profile.copy(pubkey = me), profile.copy(displayName = " New ", updatedAt = 4)), me, setOf(other))
        assertEquals("New", found.single().name)
        assertEquals(target, found.single().pubkey)
    }

    @Test fun noDummyAvatarOrNamelessSuggestion() {
        for (item in listOf(profile.copy(name = " "), profile.copy(picture = null),
            profile.copy(picture = "file:///local"), profile.copy(pubkey = "bad"))) {
            assertTrue(QuickFollow.candidates(listOf(item), me, emptySet()).isEmpty())
        }
    }

    @Test fun welcomeTimingDoesNotHideFinalContent() {
        for ((start, end) in listOf(0 to 350, 250 to 550, 450 to 950, 850 to 1100)) {
            assertEquals(0f, welcomeFade(start.toFloat(), start, end), 0f)
            assertTrue(welcomeFade((start + end) / 2f, start, end) in 0.01f..0.99f)
            assertEquals(1f, welcomeFade(1100f, start, end), 0f)
        }
    }
}
