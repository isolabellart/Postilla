package com.darkwisp.app.repo

import com.darkwisp.app.nostr.ClientMessage
import com.darkwisp.app.nostr.Filter
import com.darkwisp.app.nostr.Nip51
import com.darkwisp.app.relay.RelayConfig
import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.relay.RelayPool
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * Fetch a peer's kind 10050 DM relays from indexer relays + the connected pool.
 *
 * The collector is started undispatched BEFORE sending REQ: relayEvents is a
 * non-replaying SharedFlow, so a fast relay response would otherwise be lost.
 * A failed/empty refresh preserves the last known list; an actual newest kind
 * 10050 event with no relay tags is cached as an explicit empty list.
 */
object DmRelayLookup {
    private val requestSequence = AtomicLong()

    suspend fun fetch(
        pubkey: String,
        relayPool: RelayPool,
        dmRepo: DmRepository,
        forceRefresh: Boolean = false,
        relayListRepo: RelayListRepository? = null
    ): List<String> {
        val dmCached = dmRepo.getCachedDmRelays(pubkey)
        val relayListCached = relayListRepo?.getDmRelays(pubkey)
        val relayListHasEvent = relayListCached != null
        val cached = selectCachedDmRelaySet(relayListHasEvent, relayListCached, dmCached)

        // EventRouter persists kind 10050 in RelayListRepository. A one-off Story
        // sender can have a fresh DmRepository instance, so seed its cache from the
        // shared relay-list cache before doing the strict recipient-only lookup.
        if (relayListHasEvent) dmRepo.cacheDmRelays(pubkey, cached.orEmpty())
        if (!forceRefresh && cached != null) return cached

        val subId = "dm_relay_${pubkey.take(8)}_${requestSequence.incrementAndGet()}"
        val filter = Filter(
            kinds = listOf(Nip51.KIND_DM_RELAYS),
            authors = listOf(pubkey),
            limit = 1
        )
        val reqMsg = ClientMessage.req(subId, filter)
        var newest: NostrEvent? = null

        coroutineScope {
            // SharedFlow has no replay: subscribe before the first REQ can be sent.
            val collector = launch(start = CoroutineStart.UNDISPATCHED) {
                relayPool.relayEvents
                    .filter { it.subscriptionId == subId }
                    .collect { newest = selectInboxEvent(pubkey, newest, it.event) }
            }
            try {
                for (url in RelayConfig.DEFAULT_INDEXER_RELAYS) {
                    relayPool.sendToRelayOrEphemeral(url, reqMsg, skipBadCheck = true)
                }
                relayPool.sendToAll(reqMsg)

                // Keep the collection window so we can choose the freshest response
                // across indexers and already-connected relays.
                delay(4000L)
            } finally {
                // Always close even if the calling account scope has been cancelled.
                collector.cancel()
                val closeMsg = ClientMessage.close(subId)
                for (url in RelayConfig.DEFAULT_INDEXER_RELAYS) {
                    relayPool.sendToRelay(url, closeMsg)
                }
                relayPool.sendToAll(closeMsg)
                collector.join()
            }
        }

        // The shared directory rejects older timestamps. Re-read it even when the
        // request timed out, as an explicit revocation may have arrived in parallel.
        val best = newest
        if (best != null) relayListRepo?.updateDmRelaysFromEvent(best)
        val urls = when {
            relayListRepo != null -> relayListRepo.getDmRelays(pubkey) ?: return cached.orEmpty()
            best != null -> Nip51.parseRelaySet(best).distinct()
            else -> return cached.orEmpty()
        }
        dmRepo.cacheDmRelays(pubkey, urls)
        return urls
    }

    // RelayPool authenticates each event before delivery, including bypass subscriptions.
    // The subscription id alone does not establish that the event matches our filter.
    internal fun selectInboxEvent(peer: String, current: NostrEvent?, next: NostrEvent): NostrEvent? {
        if (next.kind != Nip51.KIND_DM_RELAYS || next.pubkey != peer) return current
        return if (current == null || next.created_at > current.created_at ||
            (next.created_at == current.created_at && next.id < current.id)) next else current
    }

    /**
     * Prefer a known kind-10050 event from RelayListRepository, including an
     * explicitly empty event; otherwise retain the DmRepository lookup cache.
     */
    internal fun selectCachedDmRelaySet(
        relayListHasEvent: Boolean,
        relayListUrls: List<String>?,
        dmCachedUrls: List<String>?
    ): List<String>? = if (relayListHasEvent) relayListUrls.orEmpty() else dmCachedUrls
}
