package com.darkwisp.app.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DmRelayLookupCacheTest {
    @Test
    fun `uses the shared kind 10050 cache when it has a recipient event`() {
        val sharedRelays = listOf("wss://seller-inbox.example")

        val selected = DmRelayLookup.selectCachedDmRelaySet(
            relayListHasEvent = true,
            relayListUrls = sharedRelays,
            dmCachedUrls = listOf("wss://stale-cache.example")
        )

        assertEquals(sharedRelays, selected)
    }

    @Test
    fun `an explicitly empty kind 10050 event overrides an older cached list`() {
        val selected = DmRelayLookup.selectCachedDmRelaySet(
            relayListHasEvent = true,
            relayListUrls = null,
            dmCachedUrls = listOf("wss://stale-cache.example")
        )

        assertEquals(emptyList<String>(), selected)
    }

    @Test
    fun `uses lookup cache when the shared relay repository has no event`() {
        val cached = listOf("wss://cached-inbox.example")

        val selected = DmRelayLookup.selectCachedDmRelaySet(
            relayListHasEvent = false,
            relayListUrls = null,
            dmCachedUrls = cached
        )

        assertEquals(cached, selected)
    }

    @Test
    fun `returns no cached set when neither repository knows the recipient`() {
        val selected = DmRelayLookup.selectCachedDmRelaySet(
            relayListHasEvent = false,
            relayListUrls = null,
            dmCachedUrls = null
        )

        assertNull(selected)
    }

    @Test fun relayTagsAreSpecificToTheEventKind() {
        val event = com.darkwisp.app.nostr.NostrEvent("11".repeat(32), "aa".repeat(32), 6L, 10050,
            listOf(listOf("r", "wss://legacy.example"), listOf("relay", "wss://dm.example")), "", "")
        assertEquals(listOf("wss://dm.example"), com.darkwisp.app.nostr.Nip51.parseRelaySet(event))
        assertEquals(2, com.darkwisp.app.nostr.Nip51.parseRelaySet(event.copy(kind = 10007)).size)
    }

    @Test fun lookupRequiresPeerAndKindAndRetainsLatestRevocation() {
        val peer = "aa".repeat(32)
        val old = com.darkwisp.app.nostr.NostrEvent("ff".repeat(32), peer, 5L, 10050,
            listOf(listOf("relay", "wss://inbox.example")), "", "")
        val clear = old.copy(id = "11".repeat(32), created_at = 6L, tags = emptyList())
        assertNull(DmRelayLookup.selectInboxEvent(peer, null, old.copy(kind = 10002)))
        assertNull(DmRelayLookup.selectInboxEvent(peer, null, old.copy(pubkey = "bb".repeat(32))))
        assertEquals(clear, DmRelayLookup.selectInboxEvent(peer, old, clear))
        assertEquals(clear, DmRelayLookup.selectInboxEvent(peer, clear, old))
        assertEquals(clear, DmRelayLookup.selectInboxEvent(peer, old.copy(created_at = 6L), clear))
    }
}
