package com.darkwisp.app

import com.darkwisp.app.nostr.*
import com.darkwisp.app.repo.DmRepository
import org.junit.Assert.*
import org.junit.Test

class CatalogAndInboxTest {
    private val event = NostrEvent("id", "sender", 1L, 1059, emptyList(), "", "")

    @Test fun catalogIsOptionalAndPublicHttpsOnly() {
        val link = "https://example.org/gallery#/item"
        val profile = event.copy(kind = 0, content = """{"bancarella":"$link"}""")
        assertEquals(link, ProfileData.fromEvent(profile)?.bancarella)
        assertNull(ProfileData.fromEvent(profile.copy(content = "{}"))?.bancarella)
        for (bad in listOf("", "http://example.org", "javascript:void(0)", "https://a@b.org",
            "https://127.0.0.1", "https://localhost", "https://example.org\\@evil.org")) {
            assertNull(catalogUrl(bad))
        }
    }

    @Test fun retryIsExplicitDeduplicatedAndAccountScoped() {
        val repo = DmRepository(pubkeyHex = "alice")
        val generation = requireNotNull(repo.inboxGeneration("alice"))
        repo.addPendingGiftWrap(event, "")
        val pending = requireNotNull(repo.takeNextPendingGiftWrap())
        repo.deferWrap(pending, generation)
        repo.addPendingGiftWrap(event, "")
        assertEquals(0, repo.pendingDecryptCount.value)
        repo.retryDeferred(generation)
        repo.retryDeferred(generation)
        assertEquals(1, repo.pendingDecryptCount.value)
        assertEquals(pending, repo.takeNextPendingGiftWrap())
        repo.deferWrap(pending, generation)
        repo.reload("bob")
        repo.deferWrap(pending, generation)
        repo.retryDeferred(requireNotNull(repo.inboxGeneration("bob")))
        assertNull(repo.takeNextPendingGiftWrap())
    }
}
