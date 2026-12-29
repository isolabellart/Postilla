package com.darkwisp.app

import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.relay.OutboxRouter
import com.darkwisp.app.repo.DittoTrendingQuery
import com.darkwisp.app.repo.DittoTrendingSort
import com.darkwisp.app.repo.ZapLedger
import com.darkwisp.app.repo.ZapTarget
import org.junit.Assert.*
import org.junit.Test

class Preview262Test {
    private fun article(id: String, time: Long, d: String = "") =
        NostrEvent(id, "writer", time, 30023, listOf(listOf("d", d)), "", "")
    private fun receipt(vararg links: List<String>) =
        NostrEvent("receipt", "provider", 4, 9735, listOf(listOf("p", "writer")) + links.toList(), "", "")

    @Test fun sameArticleFromEventAddressAndBoth() {
        val post = article("old", 1, "a:b")
        val key = "30023:writer:a:b"
        val e = listOf("e", "old")
        val a = listOf("a", key)
        assertEquals(key, ZapTarget.target(receipt(e), post) { null })
        assertEquals(key, ZapTarget.target(receipt(a), null) { null })
        assertEquals(key, ZapTarget.target(receipt(e, a), post) { null })
        assertEquals(key, ZapTarget.key(article("new", 2, "a:b")))
        assertEquals("30023:writer:", ZapTarget.key(article("other", 3)))
    }

    @Test fun rejectConflictingArticleAndRecipient() {
        val e = listOf("e", "id")
        val post = article("id", 1)
        assertNull(ZapTarget.target(receipt(e, listOf("a", "30023:writer:x")), post) { "wrong" })
        assertNull(ZapTarget.target(receipt(listOf("a", "30023:someone:")), null) { "wrong" })
        assertEquals("id", ZapTarget.target(receipt(e), post.copy(kind = 1)) { null })
    }

    @Test fun earlyReceiptAndCoordinateMergeOnlyDistinctPayments() {
        val ledger = ZapLedger(8)
        val key = ZapTarget.key(article("old", 1))
        ledger.record("old", "one", 1500, null, false)
        ledger.record("old", "two", 1500, null, true)
        ledger.record(key, "one", 1500, null, false)
        assertTrue(ledger.bind("old", key))
        assertFalse(ledger.bind("old", key))
        assertTrue(ledger.hasOwn(key))
        assertEquals(3L, ledger.sats(ZapTarget.key(article("new", 2))))
        assertEquals(0L, ledger.sats("old"))
    }

    @Test fun independentReceiptHistoryFilters() {
        val filters = OutboxRouter.engagementFilters(listOf("a", "n", "a"), 50L, mapOf("a" to "30023:writer:"))
        assertEquals(3, filters.size)
        assertEquals(50L, filters.first().since)
        assertFalse(9735 in filters.first().kinds.orEmpty())
        assertTrue(filters.drop(1).all { it.kinds == listOf(9735) && it.since == null })
        assertEquals(listOf("a", "n"), filters[1].eTags)
        assertNull(filters[1].aTags)
        assertEquals(listOf("30023:writer:"), filters[2].aTags)
        assertNull(filters[2].eTags)
    }

    @Test fun trendsKeepNotesAndOnlyCurrentArticles() {
        for (sort in DittoTrendingSort.values()) {
            val notes = DittoTrendingQuery.buildFilter(10, sort)
            val articles = DittoTrendingQuery.articleFilter(10, sort)
            assertEquals(listOf(1), notes.kinds)
            assertEquals(listOf(30023), articles.kinds)
            assertEquals(notes.search, articles.search)
            assertEquals(notes.since, articles.since)
        }
        val latest = article("a", 2)
        val second = article("s", 3, "other")
        val batch = listOf(article("old", 1), article("b", 2), latest, latest.copy(kind = 1), second)
        assertEquals(listOf(latest, second), DittoTrendingQuery.currentArticles(batch))
    }

    @Test fun namesAndMissingMetadata() {
        assertEquals("Eva Luna", NoticeIdentity.name("  Eva\n  Luna ", "eva"))
        assertEquals("eva", NoticeIdentity.name("null", "eva"))
        assertNull(NoticeIdentity.name(" ", null))
    }

    @Test fun boundedRelayFallbackDoesNotExposePrivateContacts() {
        val reads = listOf("down", "b", "c", "d")
        val connected = setOf("a", "b", "c", "d")
        assertEquals(listOf("a", "b", "c"), NoticeIdentity.relays("a", 1, reads, connected))
        for (kind in listOf(1059, 4, 9)) {
            assertEquals(listOf("a"), NoticeIdentity.relays("a", kind, reads, connected))
            assertTrue(NoticeIdentity.relays("down", kind, reads, connected).isEmpty())
        }
    }
}
