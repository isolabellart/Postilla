package com.darkwisp.app

import com.darkwisp.app.nostr.*
import com.darkwisp.app.relay.DiscoveryPolicy
import com.darkwisp.app.relay.DiscoveryCache
import com.darkwisp.app.ui.component.pigmentEdge
import com.darkwisp.app.ui.screen.welcomeFade
import com.darkwisp.app.viewmodel.QuickFollow
import com.darkwisp.app.viewmodel.mergeMarketplaceRevision
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress

class Preview264Test {
    private val key = "e2ccf7cf20403f3f2a4a55b328f0de3be38558a7d5f33632fdaaefc726c1c8eb"
    private val ref = "naddr1qqwxuanfv35kzttjw3uz6ves8ycz67n0w3skxtt8v9kkjmn8qy38wumn8ghj7mtpwf4k2arsd3skxefwwd3hyatsd3jjumt0dejhjtmhwvpzpckv7l8jqspl8u4y54dn9rcduwlrs4v2040nxce0m2h0cunvrj8tqvzqqqrkcgxudcgz"
    private val listing = NostrEvent.fromJsonObject(Json.parseToJsonElement(
        """{"kind":30402,"created_at":1798524773,"tags":[["d","nvidia-rtx-3090-zotac-gaming"],["title","Nvidia RTX 3090 - Zotac Gaming"],["summary","The perfect GPU for local AI"],["published_at","1798523264"],["type","physical"],["category","hardware-electronics"],["price","500","XSL"],["price_grains","50000000000"],["rail","xsl-l1"],["status","active"],["stock","1"],["condition","used"],["location","Ontario, Canada"],["image","https://marketplace.scruple.money/media/cd9a0184f1b0f4c0842971010d371415140949b787e5005b3c47a73580ee60f6.jpg"],["shipping","domestic-tracked","Domestic Tracked","1000000000","Canada & USA","3–5 business days"],["shipping","international-courier","International Courier","2500000000","EU,Worldwide","7–14 business days"],["stall","default"],["t","hardware"],["t","scruple"],["t","tracked-shipping"],["t","gpu"],["t","3090"],["t","nvidia"],["t","rtx"],["client","scruple-marketplace"]],"content":"Selling one of my personal 3090s, in great condition. Comes in the original box.","pubkey":"e2ccf7cf20403f3f2a4a55b328f0de3be38558a7d5f33632fdaaefc726c1c8eb","id":"ccfe84f068c8841a1b26c0015fc46fffdc5650370d930ed68431c9ca721e0ab9","sig":"69407687a909b8fedcc50f087607dfce6cdd846be5d429fa3691c7cf1718974915ea43e9d579a5acaabb316862126985ad65126a4926114a0882ec58b6b66af3"}"""
    ).jsonObject)

    @Test fun originalAndSixAddedIdentities() {
        val roster = QuickFollow.roster(null)
        assertEquals(8, roster.map { it.pubkey }.distinct().size)
        assertEquals(key, roster.first().pubkey)
        assertEquals("3bf0c63fcb93463407af97a5e5ee64fa883d107ef9e558472c4eb9aaaefa459d", roster[1].pubkey)
        assertEquals(listOf(
            "npub17nd4yu9anyd3004pumgrtazaacujjxwzj36thtqsxskjy0r5urgqf6950x",
            "npub13tuks0zcdp6fesazvxswqphn75lyh6s24q0nru8syltgfelscryqvkcd0r",
            "npub158thp43jjvup26l0hyq4sfmua95rcekt9yq7scyyfces7u9f9m7qtxsyt2",
            "npub1derek7jkw86c57jaqnkwmvqvzdzm3yv2378zwrwgqlwm9qvdhg5qama4zl",
            "npub1aeh2zw4elewy5682lxc6xnlqzjnxksq303gwu2npfaxd49vmde6qcq4nwx",
            "npub1ty8ptvutuptqxzws9nua6gpukttpmpe89hts3teatgg9ymefl6uspn6fgn",
        ), roster.drop(2).map { Nip19.npubEncode(it.pubkey.hexToByteArray()) })
        for (item in roster) assertEquals(roster - item, QuickFollow.roster(item.pubkey))
    }

    @Test fun brushStartsEmptyEndsFullAndNeverMovesBackwards() {
        for (i in 0..64) {
            val y = i / 64f
            assertEquals(0f, pigmentEdge(0f, y), 0f)
            assertEquals(1f, pigmentEdge(1f, y), 0f)
            for (j in 0..69) assertTrue(pigmentEdge(j / 70f, y) <= pigmentEdge((j + 1) / 70f, y))
        }
        assertEquals(0f, welcomeFade(500f, 500, 1000), 0f)
        assertEquals(1f, welcomeFade(1500f, 800, 1500), 0f)
    }

    @Test fun realSignedListingAndExactRelayPath() {
        val address = SearchTarget.parse("nostr:$ref", false) as SearchTarget.Address
        assertEquals(listOf(DiscoveryPolicy.SCRUPLE), address.relays)
        assertEquals(30402, address.kind)
        assertEquals(key, address.author)
        assertEquals("nvidia-rtx-3090-zotac-gaming", address.d)
        assertTrue(address.matches(listing))
        assertTrue(listing.verifySignature())
        val wrongKind = Nip19.bech32Encode("nevent",
            byteArrayOf(0, 32) + listing.id.hexToByteArray() + byteArrayOf(3, 4, 0, 0, 0, 1))
        assertFalse(SearchTarget.parse(wrongKind, false).matches(listing))
        assertFalse(listing.copy(content = "altered").verifySignature())
        assertEquals("500 XSL", Nip99.priceLabel(listing))
        assertFalse("XSL" in MarketplaceCurrencies.ALL)
        assertFalse(DiscoveryPolicy.SCRUPLE in MarketplaceRelays.WRITE)
        assertEquals(SearchTarget.Invalid, SearchTarget.parse(ref.dropLast(1) + "q", false))
    }

    @Test fun filterBeforeCachingAndNoPrivateKinds() {
        val exact = SearchTarget.parse(ref, false).filter()!!
        val now = listing.created_at
        assertTrue(DiscoveryPolicy.accepts(listing, exact, now))
        for (other in listOf(listing.copy(kind = 30403), listing.copy(pubkey = "0".repeat(64)),
            listing.copy(tags = listOf(listOf("d", "wrong"))), listing.copy(created_at = now + 31))) {
            assertFalse(DiscoveryPolicy.accepts(other, exact, now))
        }
        assertFalse(DiscoveryPolicy.accepts(listing.copy(kind = 1059), Filter(ids = listOf(listing.id)), now))
        val cache = linkedMapOf<String, NostrEvent>()
        assertTrue(mergeMarketplaceRevision(cache, listing, 3))
        assertFalse(mergeMarketplaceRevision(cache, listing, 3))
        assertFalse(mergeMarketplaceRevision(cache, listing.copy(created_at = now - 1), 3))
    }

    @Test fun temporaryDestinationsAndScopedCache() {
        var time = 100L
        val a = DiscoveryCache(null) { time }
        val b = DiscoveryCache(null) { time }
        a.remember(listing, DiscoveryPolicy.SCRUPLE)
        assertEquals(DiscoveryPolicy.SCRUPLE, a.hints("market").single())
        assertTrue(b.hints("market").isEmpty())
        time += 21_600_001
        assertTrue(a.hints("market").isEmpty())
        assertEquals(DiscoveryPolicy.SCRUPLE, a.hints("a$key").single())
        time += 86_400_000
        assertTrue(a.hints("e" + listing.id).isEmpty())
    }

    @Test fun dnsAndUrlRestrictions() {
        for (ip in listOf("127.0.0.1", "0.0.0.0", "192.168.1.1", "10.0.0.1", "100.64.0.1",
            "169.254.169.254", "198.18.0.1", "192.0.2.4", "::1", "fd00::1", "2001:db8::1",
            "fe80::1", "::ffff:127.0.0.1", "2002:7f00:1::")) {
            assertFalse(ip, DiscoveryPolicy.routable(InetAddress.getByName(ip)))
        }
        for (bad in listOf("ws://relay.example.org", "wss://127.0.0.1", "wss://[::1]",
            "wss://u@relay.example.org", "wss://my.local", "wss://relay.example.org/path?token=1",
            "wss://example.org/../ws", "wss://example.org/a/./ws", "wss://example.org/%2e%2e/ws",
            "wss://localhost", "wss://relay.example.org:44")) {
            assertNull(bad, DiscoveryPolicy.url(bad))
        }
        assertEquals(DiscoveryPolicy.SCRUPLE, DiscoveryPolicy.url(DiscoveryPolicy.SCRUPLE))
    }

    @Test fun queryAndNip65Boundaries() {
        assertEquals("Nvidia RTX 3090", DiscoveryPolicy.searchText(" Nvidia RTX 3090 "))
        for (value in listOf(ref, "nostr:$ref", "nsec1example", key, "ab", "token=one"))
            assertNull(DiscoveryPolicy.searchText(value))
        val event = listing.copy(kind = 10002, tags = listOf(
            listOf("r", "wss://reader.example.org", "read"),
            listOf("r", "wss://writer.example.org", "write"), listOf("r", DiscoveryPolicy.SCRUPLE)))
        assertEquals(listOf("wss://writer.example.org", DiscoveryPolicy.SCRUPLE),
            Nip65.parseRelayList(event).filter { it.write }.map { it.url })
    }
}
