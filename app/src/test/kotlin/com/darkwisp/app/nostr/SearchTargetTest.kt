package com.darkwisp.app.nostr

import org.junit.Assert.*
import org.junit.Test

class SearchTargetTest {
    private val author = "a1d770d6329338156befb90158277ce9683c66cb2901e860844e330f70a92efc"
    private val profile = "nprofile1qqs2r4ms6cefxwq4d0hmjq2cya7wj6puvm9jjq0gvzzyuvc0wz5jalqpr4mhxue69uhkummnw3ezucnfw33k76twv4ezuum0vd5kzmp0qy5hwumn8ghj7cnfw33k76twv4ezuum0vd5kzmp0vehhsarjda6z6unpwejkutt9vd5x7qghwaehxw309aexjcn09ehx7um5wf5kztnpwpcz7sxmp9z"
    private val address = "naddr1qqgxckngxfnkvmrwgfcy2a3kvet52qghwaehxw309aex2mrp0yh8qunfd4skctnwv46z7q3q58thp43jjvup26l0hyq4sfmua95rcekt9yq7scyyfces7u9f9m7qxpqqqp65wak9yty"
    private val withoutHint = "naddr1qqgxckngxfnkvmrwgfcy2a3kvet52q3q58thp43jjvup26l0hyq4sfmua95rcekt9yq7scyyfces7u9f9m7qxpqqqp65wy40l6u"

    @Test fun profileUsesExactPublicKeyNotText() {
        val result = SearchTarget.parse("nostr:$profile", false) as SearchTarget.Profile
        assertEquals(author, result.pubkey)
        assertTrue(result.relays.isNotEmpty())
        assertEquals(listOf(author), result.filter()?.authors)
        assertEquals(SearchTarget.Profile(author, emptyList()), SearchTarget.parse(author.uppercase(), true))
    }

    @Test fun bothArticleLinksResolveSameCoordinate() {
        val first = SearchTarget.parse("nostr:$address", true) as SearchTarget.Address
        val second = SearchTarget.parse(withoutHint, false) as SearchTarget.Address
        assertEquals(30023, first.kind)
        assertEquals(author, first.author)
        assertEquals(first.d, second.d)
        assertEquals(first.filter(), second.filter())
        assertEquals(listOf("wss://relay.primal.net/"), first.relays)
        assertEquals(emptyList<String>(), second.relays)
    }

    @Test fun invalidReferencesNeverBecomeTextQueries() {
        assertEquals(SearchTarget.Invalid, SearchTarget.parse(profile.dropLast(1) + "q", true))
        assertEquals(SearchTarget.Invalid, SearchTarget.parse("nsec1secret", true))
        assertEquals(SearchTarget.Invalid, SearchTarget.parse("NOSTR:npub1bad", true))
        assertEquals(SearchTarget.Text("oil painting"), SearchTarget.parse("oil painting", false))
    }

    @Test fun nip05IsNotSentAsFullText() {
        assertEquals(SearchTarget.Nip05("alice", "example.org"), SearchTarget.parse("Alice@example.org", false))
    }
}
