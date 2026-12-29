package com.darkwisp.app

import com.darkwisp.app.nostr.*
import com.darkwisp.app.ui.screen.profileTarget
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class Preview261Test {
    private val event = NostrEvent("one", "author", 10, 30023, listOf(listOf("d", "post")), "", "")

    @Test fun articlesBelongToThisAuthorAndCoordinate() {
        val latest = event.copy(id = "b", created_at = 20)
        val tie = latest.copy(id = "a")
        val blank = event.copy(id = "blank", tags = listOf(listOf("d", "")))
        val events = listOf(event, latest, latest, tie, blank, blank.copy(id = "older", created_at = 5),
            event.copy(pubkey = "another", created_at = 50), event.copy(kind = 30024), event.copy(kind = 1))
        assertEquals(listOf(tie, blank), Nip23.byAuthor(events, "author"))
        assertEquals(listOf(tie, blank), Nip23.byAuthor(events.reversed(), "author"))
        assertTrue(Nip23.byAuthor(events, "missing").isEmpty())
    }

    @Test fun eightPagesBothWaysAndInterruptedSwipe() {
        for (index in 0..7) {
            assertEquals(index, profileTarget(index, 8, .8f, false))
            assertEquals((index + 1).coerceAtMost(7), profileTarget(index, 8, .8f, true))
            assertEquals((index - 1).coerceAtLeast(0), profileTarget(index, 8, -.8f, true))
        }
    }

    @Test fun siteAndLegacyShopStayDistinct() {
        fun parse(value: String) = requireNotNull(ProfileData.fromEvent(event.copy(kind = 0, content = value)))
        val url = "https://shop.example/page?ref=1#listing"
        val site = parse("""{"website":"$url"}""")
        assertEquals(url, site.website)
        assertNull(site.bancarella)
        val shop = parse("""{"bancarella":"$url"}""")
        assertEquals(url, shop.bancarella)
        assertNull(shop.website)
        assertNull(parse("{}").bancarella)
        assertNull(parse("""{"website":"javascript:void(0)"}""").website)
    }

    @Test fun genericLoginAndWrongOriginCannotClaimCompatibility() {
        val origin = "https://shop.example"
        val me = buildJsonObject { put("pubkey", ""); put("isOwner", false) }
        val proof = buildJsonObject { put("domain", "shop.example"); put("challenge", "ab".repeat(32)) }
        assertTrue(catalogProtocol(origin, me, proof))
        assertFalse(catalogProtocol("https://other.example", me, proof))
        assertFalse(catalogProtocol(origin, buildJsonObject { put("pubkey", "") }, proof))
        assertFalse(catalogProtocol(origin, me, buildJsonObject { put("domain", "shop.example"); put("challenge", "bad") }))
        assertFalse(catalogProtocol(origin, me, buildJsonObject { put("login", true) }))
    }
}
