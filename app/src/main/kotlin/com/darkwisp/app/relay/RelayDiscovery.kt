package com.darkwisp.app.relay

import android.content.SharedPreferences
import com.darkwisp.app.nostr.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Account-bound, expiring routing suggestions. No search terms or message content. */
internal class DiscoveryCache(private val prefs: SharedPreferences?, private val now: () -> Long = System::currentTimeMillis) {
    private val rows = linkedMapOf<String, Pair<Long, String>>()
    private var loaded = false
    private fun load() {
        if (loaded) return
        loaded = true
        prefs?.getStringSet("srd1", null).orEmpty().take(192).forEach { line ->
            val parts = line.split(' ', limit = 3)
            if (parts.size != 3) return@forEach
            val time = parts[0].toLongOrNull() ?: return@forEach
            val url = DiscoveryPolicy.url(parts[2]) ?: return@forEach
            if (now() - time in 0L..86_400_000L) rows[parts[1]] = time to url
        }
    }
    @Synchronized fun hints(key: String): List<String> {
        load()
        val ttl = if (key == "market") 21_600_000L else 86_400_000L
        return rows.asSequence().filter { it.key.startsWith("$key:") && now() - it.value.first in 0..ttl }
            .sortedByDescending { it.value.first }.map { it.value.second }.take(3).toList()
    }
    @Synchronized fun remember(event: NostrEvent, url: String) {
        load()
        val time = now()
        val keys = mutableListOf("a" + event.pubkey, "e" + event.id)
        if (event.kind == Nip99.KIND_LISTING) keys.add("market")
        for (key in keys) {
            val k = "$key:" + url.hashCode()
            rows.remove(k)
            rows[k] = time to url
        }
        while (rows.size > 192) rows.remove(rows.keys.first())
    }
    @Synchronized fun flush() {
        if (loaded) prefs?.edit()?.putStringSet("srd1", rows.map { (k, v) -> "${v.first} $k ${v.second}" }.toSet())?.apply()
    }
}

/** Scoped public reads on the existing pool. No registration as a publisher, signer or DM relay. */
internal class RelayDiscovery(
    private val pool: RelayPool, prefs: SharedPreferences?,
    private val existing: (String) -> Relay?,
    private val verify: suspend (NostrEvent) -> Boolean
) {
    val cache = DiscoveryCache(prefs)
    private val slots = Semaphore(6)
    private val failures = linkedMapOf<String, Long>()
    private val info = linkedMapOf<String, Pair<Long, RelayInfo?>>()
    private class Lease(val relay: Relay, var count: Int = 1)
    private val leased = mutableMapOf<String, Lease>()
    @Volatile private var closed = false

    @Synchronized fun shutdown() {
        closed = true
        leased.values.forEach { it.relay.forceDisconnect() }
        leased.clear()
    }

    @Synchronized private fun acquire(url: String): Relay? {
        if (closed || pool.getBlockedUrls().any { DiscoveryPolicy.url(it) == url }) return null
        existing(url)?.let { return it }
        leased[url]?.let { it.count++; return it.relay }
        if ((failures[url] ?: 0L) > System.currentTimeMillis()) return null
        val relay = Relay(RelayConfig(url, read = true, write = false, auth = false),
            { DiscoveryPolicy.client(HttpClientFactory.getRelayClient()) }, scopedRead = true)
        relay.autoReconnect = false
        relay.reconnectEnabled = false
        leased[url] = Lease(relay)
        relay.connect()
        return relay
    }

    @Synchronized private fun release(url: String, relay: Relay, failed: Boolean) {
        val lease = leased[url] ?: return
        if (lease.relay !== relay) return
        if (failed) {
            failures[url] = System.currentTimeMillis() + 30_000
            if (failures.size > 64) failures.remove(failures.keys.first())
        }
        if (--lease.count == 0) {
            leased.remove(url)
            relay.forceDisconnect()
        }
    }

    suspend fun capabilities(url: String): RelayInfo? = withContext(Dispatchers.IO) {
        if (closed || DiscoveryPolicy.url(url) != url || pool.getBlockedUrls().any { DiscoveryPolicy.url(it) == url }) return@withContext null
        val now = System.currentTimeMillis()
        val previous = synchronized(info) { info[url] }
        if (previous != null && now - previous.first in 0L..3_600_000L) return@withContext previous.second
        val client = DiscoveryPolicy.client(HttpClientFactory.getGeneralClient()).newBuilder()
            .callTimeout(1800, TimeUnit.MILLISECONDS).build()
        val result = Nip11.fetchRelayInfo(url, client)
        synchronized(info) {
            info[url] = now to result
            if (info.size > 32) info.remove(info.keys.first())
        }
        result
    }

    suspend fun read(
        url: String, filter: Filter, timeout: Long = 9_000,
        accept: (NostrEvent) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        if (DiscoveryPolicy.url(url) != url) return@withContext false
        slots.withPermit {
            val relay = acquire(url) ?: return@withPermit false
            val id = "srd-" + UUID.randomUUID()
            var sent = false
            var completed = false
            var cancelled = false
            try {
                completed = withTimeoutOrNull(timeout) {
                    if (!relay.awaitConnected(timeout) || closed || url in pool.getBlockedUrls() ||
                        !pool.subscriptionTracker.hasCapacity(url, id)) return@withTimeoutOrNull false
                    pool.subscriptionTracker.track(url, id)
                    var remaining = (filter.limit ?: 20).coerceIn(1, 250)
                    val end = async(start = CoroutineStart.UNDISPATCHED) {
                        relay.messages.first { msg ->
                            if (closed || url in pool.getBlockedUrls()) return@first true
                            when (msg) {
                                is RelayMessage.EventMsg -> {
                                    if (msg.subscriptionId != id) return@first false
                                    if (--remaining < 0) return@first true
                                    val event = msg.event
                                    if (DiscoveryPolicy.accepts(event, filter, System.currentTimeMillis() / 1000)
                                        && verify(event) && !closed) accept(event)
                                    false
                                }
                                is RelayMessage.Eose -> msg.subscriptionId == id
                                is RelayMessage.Closed -> msg.subscriptionId == id
                                else -> false
                            }
                        }
                    }
                    sent = relay.send(ClientMessage.req(id, filter), false)
                    if (!sent) { end.cancel(); false } else end.await() is RelayMessage.Eose && !closed
                } == true
                completed
            } catch (e: CancellationException) {
                cancelled = true
                throw e
            } finally {
                if (sent) relay.send(ClientMessage.close(id), false)
                pool.subscriptionTracker.untrackAll(id)
                release(url, relay, !completed && !cancelled)
            }
        }
    }

    // Hints start immediately. Query the author's latest signed write list alongside them.
    suspend fun resolve(
        target: SearchTarget, fallback: List<String> = emptyList(),
        receive: (NostrEvent, String) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val filter = target.filter() ?: return@withContext false
        val (author, hints) = when (target) {
            is SearchTarget.Event -> target.author to (target.relays + cache.hints("e" + target.id))
            is SearchTarget.Profile -> target.pubkey to target.relays
            is SearchTarget.Address -> target.author to target.relays
            else -> return@withContext false
        }
        val market = target is SearchTarget.Address && Nip99.isMarketplaceKind(target.kind)
        val known = author?.let { cache.hints("a$it") }.orEmpty()
        val reads = pool.getReadRelayUrls().take(5)
        val sources = (hints.mapNotNull(DiscoveryPolicy::url).distinct().take(4) + known +
            (if (market) listOf(DiscoveryPolicy.SCRUPLE) + cache.hints("market") else emptyList()) +
            reads + fallback.take(4)).mapNotNull(DiscoveryPolicy::url).distinct().take(12)
        val attempted = ConcurrentHashMap.newKeySet<String>()
        val seen = ConcurrentHashMap.newKeySet<String>()
        val done = ConcurrentHashMap.newKeySet<String>()
        suspend fun query(url: String) {
            if (!attempted.add(url)) return
            if (read(url, filter) { event ->
                if (target.matches(event)) {
                    cache.remember(event, url)
                    if (seen.add(event.id)) receive(event, url)
                }
            }) done.add(url)
        }
        try {
            val finished = withTimeoutOrNull(12_000) {
                sources.take(3).forEach { launch(start = CoroutineStart.UNDISPATCHED) { query(it) } }
                if (author != null && !(target is SearchTarget.Address && target.kind == 10002)) launch {
                    val lists = java.util.concurrent.ConcurrentLinkedQueue<NostrEvent>()
                    val discovery = Filter(kinds = listOf(10002), authors = listOf(author), limit = 1)
                    coroutineScope {
                        (reads.take(1) + RelayConfig.DEFAULT_INDEXER_RELAYS.take(2)).distinct().forEach { url ->
                            launch { read(url, discovery, 7000) { lists.add(it) } }
                        }
                    }
                    Nip01EventOrder.newest(lists)?.let { event ->
                        Nip65.parseRelayList(event).filter { it.write }.mapNotNull { DiscoveryPolicy.url(it.url) }
                            .distinct().take(3).forEach { launch { query(it) } }
                    }
                }
                sources.drop(3).forEach { launch { query(it) } }
                true
            }
            finished == true && done.isNotEmpty() && done.containsAll(attempted) && done.containsAll(sources)
        } finally {
            cache.flush()
        }
    }
}
