package com.darkwisp.app

import com.darkwisp.app.nostr.*
import com.darkwisp.app.repo.DeferredInbox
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
        val queue = DeferredInbox<NostrEvent>(2)
        queue.offer(event.id, event, 1, 1)
        queue.offer(event.id, event, 1, 1)
        assertTrue(queue.containsKey(event.id))
        assertEquals(listOf(event), queue.drain())
        assertTrue(queue.drain().isEmpty())
        queue.offer(event.id, event, 1, 1)
        queue.clear()
        queue.offer(event.id, event, 1, 2)
        assertTrue(queue.drain().isEmpty())
    }

    @Test fun deferredQueueIsBounded() {
        val queue = DeferredInbox<Int>(2)
        for (i in 1..3) queue.offer(i.toString(), i, 1, 1)
        assertEquals(listOf(2, 3), queue.drain())
    }

    @Test fun oldGenerationCannotRequeueAfterRoundTrip() {
        val queue = DeferredInbox<Int>()
        queue.offer("late", 1, 1, 3)
        queue.offer("current", 2, 3, 3)
        assertEquals(listOf(2), queue.drain())
        assertTrue(queue.drain().isEmpty())
    }
}
