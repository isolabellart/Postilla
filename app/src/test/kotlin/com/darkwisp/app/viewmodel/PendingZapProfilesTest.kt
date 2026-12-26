package com.darkwisp.app.viewmodel

import com.darkwisp.app.nostr.NostrEvent
import org.junit.Assert.*
import org.junit.Test

class PendingZapProfilesTest {
    private var now = 0L
    private val pending = PendingZapProfiles { now }
    private fun add(id: String, text: String = "") {
        val event = NostrEvent(id, "provider", 1L, 9735, emptyList(), text, "")
        pending.offer("recipient", event, "relay", "thread-reactions", "account", 1L)
    }

    @Test fun metadataReleasesOnceOnlyForTheRightProfile() {
        add("a")
        add("a")
        assertTrue(pending.take("unrelated", "account", 1L).isEmpty())
        assertEquals("a", pending.take("recipient", "account", 1L).single().event.id)
        assertTrue(pending.take("recipient", "account", 1L).isEmpty())
    }

    @Test fun expirationSwitchResetAndBounds() {
        add("old")
        now += 60_000_000_000L
        assertTrue(pending.take("recipient", "account", 1L).isEmpty())
        add("beforeSwitch")
        assertTrue(pending.take("recipient", "account", 2L).isEmpty())
        add("logout")
        pending.clear()
        add("oversize", "x".repeat(4097))
        assertTrue(pending.take("recipient", "account", 1L).isEmpty())
        repeat(129) { add(it.toString()) }
        val batch = pending.take("recipient", "account", 1L)
        assertEquals(128, batch.size)
        assertEquals("1", batch.first().event.id)
    }
}
