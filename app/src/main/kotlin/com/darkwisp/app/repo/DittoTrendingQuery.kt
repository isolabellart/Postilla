package com.darkwisp.app.repo

import com.darkwisp.app.nostr.Filter
import com.darkwisp.app.nostr.Nip01EventOrder
import com.darkwisp.app.nostr.Nip23
import com.darkwisp.app.nostr.NostrEvent

/** NIP-50 sorting modes documented by the public Ditto relay. */
internal enum class DittoTrendingSort(val queryToken: String) {
    HOT("sort:hot protocol:nostr"),
    RISING("sort:rising protocol:nostr"),
    ZAPS("sort:zaps protocol:nostr")
}

/** Builds bounded, time-scoped NIP-50 filters for Ditto's public trends index. */
internal object DittoTrendingQuery {
    // Keep the note query independent for relays that index only kind 1.
    fun articleFilter(since: Long, sort: DittoTrendingSort): Filter {
        require(since > 0)
        return Filter(kinds = listOf(Nip23.KIND_LONG_FORM), since = since, search = sort.queryToken, limit = 40)
    }

    fun currentArticles(events: List<NostrEvent>): List<NostrEvent> {
        val result = linkedMapOf<Pair<String, String>, NostrEvent>()
        for (event in events) {
            if (event.kind != Nip23.KIND_LONG_FORM) continue
            val key = event.pubkey to Nip23.dTag(event)
            val old = result[key]
            if (old == null || Nip01EventOrder.isNewer(event, old)) result[key] = event
        }
        return result.values.toList()
    }

    fun buildFilter(since: Long, sort: DittoTrendingSort, limit: Int = 200): Filter {
        require(since > 0L) { "since must be a positive Unix timestamp" }
        require(limit in 1..200) { "limit must be between 1 and 200" }
        return Filter(
            kinds = listOf(1),
            since = since,
            search = sort.queryToken,
            limit = limit
        )
    }
}
