package com.darkwisp.app.repo

import com.darkwisp.app.nostr.ClientMessage
import com.darkwisp.app.nostr.SearchTarget
import com.darkwisp.app.relay.DiscoveryPolicy
import com.darkwisp.app.nostr.Filter
import com.darkwisp.app.nostr.Nip19
import com.darkwisp.app.nostr.MarketplaceRelays
import com.darkwisp.app.nostr.Nip22
import com.darkwisp.app.nostr.Nip99
import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.nostr.NostrUriData
import com.darkwisp.app.relay.OutboxRouter
import com.darkwisp.app.relay.RelayPool
import com.darkwisp.app.relay.SubscriptionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.CoroutineContext
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.ConcurrentHashMap

/**
 * Handles batched fetching of profiles, reply counts, zap counts, and quoted events.
 * Extracted from FeedViewModel to reduce its size.
 */
class MetadataFetcher(
    private val relayPool: RelayPool,
    private val outboxRouter: OutboxRouter,
    private val subManager: SubscriptionManager,
    private val profileRepo: ProfileRepository,
    private val eventRepo: EventRepository,
    private val relayListRepo: RelayListRepository,
    private val scope: CoroutineScope,
    private val processingContext: CoroutineContext
) {
    // Batched profile fetching
    private val pendingProfilePubkeys = mutableSetOf<String>()
    private val pendingProfileRelayHints = mutableMapOf<String, List<String>>()
    private val inFlightProfiles = mutableSetOf<String>() // currently being fetched, prevents re-queueing
    private var profileBatchJob: Job? = null
    private var metaBatchCounter = 0
    private val profileAttempts = mutableMapOf<String, Int>()

    // Batched reply count fetching
    private val pendingReplyCountIds = mutableSetOf<String>()
    private var replyCountBatchJob: Job? = null
    private var replyCountBatchCounter = 0

    // Batched zap count fetching
    private val pendingZapCountIds = mutableSetOf<String>()
    private var zapCountBatchJob: Job? = null
    private var zapCountBatchCounter = 0

    // Quoted event fetching
    private val scannedQuoteEvents = mutableSetOf<String>()
    private val failedQuoteFetches = mutableMapOf<String, Long>() // eventId -> timestamp of failure
    private val nostrNoteUriRegex = Regex("""nostr:(note1|nevent1|naddr1)[a-z0-9]+""")
    private val validHexId = Regex("""^[0-9a-f]{64}$""")

    // Pubkeys that have been attempted MAX times and never found — stop fetching from feeds.
    // Only cleared on account switch. Profile page bypasses this via forceProfileFetch().
    private val exhaustedProfiles = mutableSetOf<String>()

    companion object {
        private const val MAX_PROFILE_ATTEMPTS = 2
        private const val QUOTE_RETRY_MS = 30_000L // retry failed quotes after 30s
        private const val ADDRESSABLE_HISTORY_PAGE_EOSE_TIMEOUT_MS = 5_000L
        private const val ADDRESSABLE_HISTORY_TOTAL_TIMEOUT_MS = 25_000L
    }

    // Batched quote fetching (unified queue for inline + on-demand)
    private val pendingOnDemandQuotes = mutableSetOf<String>()
    private val inFlightQuotes = mutableSetOf<String>() // currently being fetched, prevents re-queueing
    private val pendingRelayHints = mutableMapOf<String, List<String>>()
    private var onDemandQuoteBatchJob: Job? = null
    private var onDemandQuoteBatchCounter = 0

    // Addressable event fetching
    private val inFlightAddressables = mutableSetOf<String>()

    // Poll vote fetching for quoted polls
    private val fetchedPollVotes = mutableSetOf<String>()
    private var pollVoteBatchCounter = 0

    // Zap poll vote fetching for quoted zap polls
    private val fetchedZapPollVotes = mutableSetOf<String>()
    private var zapPollVoteBatchCounter = 0

    /** Returns URLs of the top relays by author coverage for quote lookups. Set by FeedViewModel. */
    var quoteRelayProvider: (() -> List<String>)? = null

    fun clear() {
        profileBatchJob?.cancel()
        replyCountBatchJob?.cancel()
        zapCountBatchJob?.cancel()
        onDemandQuoteBatchJob?.cancel()
        synchronized(pendingProfilePubkeys) {
            pendingProfilePubkeys.clear()
            pendingProfileRelayHints.clear()
            inFlightProfiles.clear()
        }
        synchronized(pendingReplyCountIds) { pendingReplyCountIds.clear() }
        synchronized(pendingZapCountIds) { pendingZapCountIds.clear() }
        synchronized(pendingOnDemandQuotes) {
            pendingOnDemandQuotes.clear()
            inFlightQuotes.clear()
            pendingRelayHints.clear()
            inFlightAddressables.clear()
        }
        profileAttempts.clear()
        exhaustedProfiles.clear()
        scannedQuoteEvents.clear()
        failedQuoteFetches.clear()
        synchronized(fetchedPollVotes) { fetchedPollVotes.clear() }
        synchronized(fetchedZapPollVotes) { fetchedZapPollVotes.clear() }
        metaBatchCounter = 0
        replyCountBatchCounter = 0
        zapCountBatchCounter = 0
        onDemandQuoteBatchCounter = 0
    }

    fun queueProfileFetch(pubkey: String) = addToPendingProfiles(pubkey)

    /**
     * Force-fetch a profile even if it was previously exhausted. Used by profile pages
     * where the user explicitly navigated to a profile and expects to see data.
     */
    fun forceProfileFetch(pubkey: String) {
        synchronized(pendingProfilePubkeys) {
            if (profileRepo.has(pubkey)) return
            exhaustedProfiles.remove(pubkey)
            profileAttempts.remove(pubkey)
        }
        addToPendingProfiles(pubkey)
    }

    fun addToPendingProfiles(pubkey: String, relayHints: List<String> = emptyList()) {
        synchronized(pendingProfilePubkeys) {
            if (profileRepo.has(pubkey)) return
            if (pubkey in exhaustedProfiles) return
            if (pubkey in inFlightProfiles) return
            val attempts = profileAttempts[pubkey] ?: 0
            if (attempts >= MAX_PROFILE_ATTEMPTS) {
                exhaustedProfiles.add(pubkey)
                return
            }
            if (pubkey in pendingProfilePubkeys) return
            pendingProfilePubkeys.add(pubkey)
            if (relayHints.isNotEmpty()) pendingProfileRelayHints[pubkey] = relayHints
            val shouldFlushNow = pendingProfilePubkeys.size >= 200
            if (shouldFlushNow) {
                profileBatchJob?.cancel()
                flushProfileBatch()
            } else if (profileBatchJob == null || profileBatchJob?.isActive != true) {
                profileBatchJob = scope.launch(processingContext) {
                    delay(100)
                    synchronized(pendingProfilePubkeys) { flushProfileBatch() }
                }
            }
        }
    }

    fun addToPendingReplyCounts(eventId: String) {
        synchronized(pendingReplyCountIds) {
            pendingReplyCountIds.add(eventId)
            val shouldFlushNow = pendingReplyCountIds.size >= 150
            if (shouldFlushNow) {
                replyCountBatchJob?.cancel()
                flushReplyCountBatch()
            } else if (replyCountBatchJob == null || replyCountBatchJob?.isActive != true) {
                replyCountBatchJob = scope.launch(processingContext) {
                    delay(500)
                    synchronized(pendingReplyCountIds) { flushReplyCountBatch() }
                }
            }
        }
    }

    fun addToPendingZapCounts(eventId: String) {
        synchronized(pendingZapCountIds) {
            pendingZapCountIds.add(eventId)
            val shouldFlushNow = pendingZapCountIds.size >= 150
            if (shouldFlushNow) {
                zapCountBatchJob?.cancel()
                flushZapCountBatch()
            } else if (zapCountBatchJob == null || zapCountBatchJob?.isActive != true) {
                zapCountBatchJob = scope.launch(processingContext) {
                    delay(500)
                    synchronized(pendingZapCountIds) { flushZapCountBatch() }
                }
            }
        }
    }

    fun requestQuotedEvent(eventId: String, relayHints: List<String> = emptyList()) {
        synchronized(pendingOnDemandQuotes) {
            if (eventRepo.getEvent(eventId) != null) return
            if (eventId in inFlightQuotes) return
            val failedAt = failedQuoteFetches[eventId]
            if (relayHints.isEmpty() && failedAt != null && System.currentTimeMillis() - failedAt < QUOTE_RETRY_MS) return
            if (eventId in pendingOnDemandQuotes) return
            // Clear old failure so this attempt is fresh
            if (failedAt != null) failedQuoteFetches.remove(eventId)
            pendingOnDemandQuotes.add(eventId)
            if (relayHints.isNotEmpty()) {
                pendingRelayHints[eventId] = relayHints
            }
            val shouldFlushNow = pendingOnDemandQuotes.size >= 200
            if (shouldFlushNow) {
                onDemandQuoteBatchJob?.cancel()
                flushOnDemandQuoteBatch()
            } else if (onDemandQuoteBatchJob == null || onDemandQuoteBatchJob?.isActive != true) {
                onDemandQuoteBatchJob = scope.launch(processingContext) {
                    delay(300)
                    synchronized(pendingOnDemandQuotes) { flushOnDemandQuoteBatch() }
                }
            }
        }
    }

    /**
     * Fetch an event expected to live on our own write/read relays.
     * Sends a single-event REQ directly — no batching or ephemeral connections needed.
     */
    fun requestOwnEvent(eventId: String) {
        if (eventRepo.getEvent(eventId) != null) return
        val subId = "own-${onDemandQuoteBatchCounter++}"
        val msg = ClientMessage.req(subId, Filter(ids = listOf(eventId)))
        relayPool.sendToWriteRelays(msg)
        relayPool.sendToReadRelays(msg)
        scope.launch {
            subManager.awaitEoseWithTimeout(subId, timeoutMs = 5_000)
            subManager.closeSubscription(subId)
        }
    }

    /**
     * Fetch kind 1018 poll responses for a quoted poll event.
     * Sends a REQ to top relays so the PollSection can render results.
     */
    fun requestPollVotes(pollEventId: String) {
        synchronized(fetchedPollVotes) {
            if (!fetchedPollVotes.add(pollEventId)) return
        }
        val subId = "qpoll-${pollVoteBatchCounter++}"
        val filter = Filter(kinds = listOf(com.darkwisp.app.nostr.Nip88.KIND_POLL_RESPONSE), eTags = listOf(pollEventId))
        val msg = ClientMessage.req(subId, filter)
        relayPool.sendToAllRelays(msg)
        // Also try poll-specified relays
        val pollEvent = eventRepo.getEvent(pollEventId)
        if (pollEvent != null) {
            val sentUrls = relayPool.getReadRelayUrls().toSet() + relayPool.getWriteRelayUrls().toSet()
            for (url in com.darkwisp.app.nostr.Nip88.parsePollRelays(pollEvent)) {
                if (url !in sentUrls) relayPool.sendToRelayOrEphemeral(url, msg)
            }
        }
        scope.launch {
            subManager.awaitEoseWithTimeout(subId, timeoutMs = 8_000)
            subManager.closeSubscription(subId)
        }
    }

    /**
     * Fetch kind 9735 zap receipts for a quoted zap poll event.
     * Sends a REQ to top relays so the ZapPollSection can render results.
     */
    fun requestZapPollVotes(pollEventId: String) {
        synchronized(fetchedZapPollVotes) {
            if (!fetchedZapPollVotes.add(pollEventId)) return
        }
        val subId = "qzpoll-${zapPollVoteBatchCounter++}"
        val filter = Filter(kinds = listOf(9735), eTags = listOf(pollEventId))
        val msg = ClientMessage.req(subId, filter)
        relayPool.sendToAllRelays(msg)
        // Also try poll-specified relays
        val pollEvent = eventRepo.getEvent(pollEventId)
        if (pollEvent != null) {
            val sentUrls = relayPool.getReadRelayUrls().toSet() + relayPool.getWriteRelayUrls().toSet()
            for (url in com.darkwisp.app.nostr.Nip69.parseZapPollRelays(pollEvent)) {
                if (url !in sentUrls) relayPool.sendToRelayOrEphemeral(url, msg)
            }
        }
        scope.launch {
            subManager.awaitEoseWithTimeout(subId, timeoutMs = 8_000)
            subManager.closeSubscription(subId)
        }
    }

    fun requestAddressableEvent(kind: Int, author: String, dTag: String, relayHints: List<String> = emptyList()) {
        if (isOrdinaryReplaceableKind(kind) && dTag.isNotEmpty()) return
        val key = "$kind:$author:$dTag"
        synchronized(pendingOnDemandQuotes) {
            if (!inFlightAddressables.add(key)) return
        }
        scope.launch(processingContext) {
            try {
                resolveAddress(kind, author, dTag, relayHints)
            } finally {
                synchronized(pendingOnDemandQuotes) { inFlightAddressables.remove(key) }
            }
        }
    }

    // Called directly by search/detail so cancellation releases the request with the screen.
    internal suspend fun resolveAddress(kind: Int, author: String, dTag: String, hints: List<String>): Boolean =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            if (!validHexId.matches(author) || (if (isOrdinaryReplaceableKind(kind)) dTag.isNotEmpty()
                else kind !in 30000..39999)) return@withContext false
            val public = relayPool.discovery
            val market = Nip99.isMarketplaceKind(kind)
            val writers = relayListRepo.getWriteRelays(author).orEmpty()
            val extra = (writers + if (market) DiscoveryPolicy.markets else quoteRelayProvider?.invoke().orEmpty())
                .mapNotNull(DiscoveryPolicy::url).distinct()
            if (market && eventRepo.findAddressableEvent(kind, author, dTag) == null) {
                eventRepo.findPersistedMarketplaceListing(kind, author, dTag)?.let(eventRepo::cacheEvent)
            }
            val found = java.util.concurrent.atomic.AtomicBoolean()
            val complete = public.resolve(SearchTarget.Address(kind, author, dTag, hints), extra) { event, url ->
                if (eventRepo.isEventVisibleToUser(event)) {
                    eventRepo.cacheEvent(event)
                    eventRepo.addEventRelay(event.id, url)
                    found.set(true)
                }
            }
            if (market && !found.get() && public === relayPool.discovery) {
                val targets = (hints + extra + MarketplaceRelays.READ).mapNotNull(DiscoveryPolicy::url)
                    .distinct().take(6)
                val history = fetchAddressableEventHistoryPages(author, dTag, targets, kind)
                return@withContext complete && !history.timedOut && history.respondingRelays == targets.size
            }
            complete
        }

    private data class AddressableSellerPage(
        val events: List<NostrEvent>,
        val completed: Boolean
    )

    /**
     * Fallback for relays that ignore or inconsistently implement #d.
     * Each relay maintains its own timestamp cursor, so a busy relay cannot make
     * a quieter relay jump over older seller listings. Page requests run in parallel.
     */
    private suspend fun fetchAddressableEventHistoryPages(
        author: String,
        dTag: String,
        targetUrls: List<String>,
        kind: Int
    ): AddressableFetchOutcome = kotlinx.coroutines.coroutineScope {
        val targets = targetUrls.distinct()
        if (targets.isEmpty()) {
            return@coroutineScope AddressableFetchOutcome(
                matched = false,
                matchingEventCount = 0,
                respondingRelays = 0,
                targetRelayCount = 0,
                timedOut = false
            )
        }

        val found = kotlinx.coroutines.CompletableDeferred<NostrEvent?>()
        val remaining = AtomicInteger(targets.size)
        val respondingRelays = ConcurrentHashMap.newKeySet<String>()
        val pagesFetched = AtomicLong(0L)

        val workers = targets.map { relayUrl ->
            launch(Dispatchers.IO) {
                try {
                    var until: Long? = null
                    repeat(NIP99_STOREFRONT_MAX_PAGES) {
                        if (found.isCompleted) return@launch
                        val page = fetchAddressableSellerPage(relayUrl, author, until, kind)
                        pagesFetched.incrementAndGet()
                        if (page.completed) respondingRelays.add(relayUrl)

                        val match = page.events
                            .asSequence()
                            .filter { matchesAddressableEventCoordinate(it, kind, author, dTag) }
                            .maxWithOrNull(compareBy<NostrEvent> { it.created_at }.thenByDescending { it.id })
                        if (match != null) {
                            found.complete(match)
                            return@launch
                        }

                        if (!page.completed) return@launch
                        val nextUntil = nextAddressableStorefrontPageUntil(
                            receivedCreatedAt = page.events.map { it.created_at }
                        ) ?: return@launch
                        until = nextUntil
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    android.util.Log.w(
                        "MetadataFetcher",
                        "NIP-99 history page failed relay=$relayUrl author=${author.take(12)}",
                        error
                    )
                } finally {
                    if (remaining.decrementAndGet() == 0) found.complete(null)
                }
            }
        }

        val match = withTimeoutOrNull(ADDRESSABLE_HISTORY_TOTAL_TIMEOUT_MS) {
            found.await()
        }
        val timedOut = match == null && !found.isCompleted
        workers.forEach { it.cancelAndJoin() }
        if (match != null) {
            eventRepo.cacheEvent(match)
        }
        AddressableFetchOutcome(
            matched = match != null,
            matchingEventCount = if (match != null) 1 else 0,
            respondingRelays = respondingRelays.size,
            targetRelayCount = targets.size,
            timedOut = timedOut,
            pagesFetched = pagesFetched.get().toInt()
        )
    }

    private suspend fun fetchAddressableSellerPage(
        relayUrl: String,
        author: String,
        until: Long?,
        kind: Int
    ): AddressableSellerPage = kotlinx.coroutines.coroutineScope {
        val page = linkedMapOf<String, NostrEvent>()
        val complete = relayPool.discovery.read(relayUrl, buildAddressableStorefrontPageFilter(author, until, kind),
            ADDRESSABLE_HISTORY_PAGE_EOSE_TIMEOUT_MS) { event ->
            if (eventRepo.isEventVisibleToUser(event)) page[event.id] = event
        }
        AddressableSellerPage(page.values.sortedByDescending { it.created_at }, complete)
    }

    fun fetchQuotedEvents(event: com.darkwisp.app.nostr.NostrEvent) {
        event.tags.filter { it.size >= 2 && it[0] == "q" }
            .forEach { tag ->
                val id = tag[1].lowercase()
                if (validHexId.matches(id)) {
                    val hints = mutableListOf<String>()
                    if (tag.size >= 3 && tag[2].startsWith("wss://")) hints.add(tag[2])
                    requestQuotedEvent(id, hints)
                }
            }
        for (match in nostrNoteUriRegex.findAll(event.content)) {
            val decoded = Nip19.decodeNostrUri(match.value)
            when (decoded) {
                is NostrUriData.NoteRef -> requestQuotedEvent(decoded.eventId, decoded.relays)
                is NostrUriData.AddressRef -> {
                    val kind = decoded.kind ?: continue
                    val author = decoded.author ?: continue
                    requestAddressableEvent(kind, author, decoded.dTag, decoded.relays)
                }
                else -> {}
            }
        }
    }

    fun sweepMissingProfiles() {
        val currentFeed = eventRepo.feed.value
        for (event in currentFeed) {
            if (eventRepo.getProfileData(event.pubkey) == null) {
                addToPendingProfiles(event.pubkey)
            }
            for (reposter in eventRepo.getReposterPubkeys(event.id).take(5)) {
                if (eventRepo.getProfileData(reposter) == null) {
                    addToPendingProfiles(reposter)
                }
            }
            if ((event.kind == 1 || event.kind == 30023) && event.id !in scannedQuoteEvents) {
                scannedQuoteEvents.add(event.id)
                fetchQuotedEvents(event)
            }
        }
        // Prevent unbounded growth
        if (scannedQuoteEvents.size > 5000) scannedQuoteEvents.clear()
    }

    /** Must be called while holding pendingProfilePubkeys lock */
    private fun flushProfileBatch() {
        if (pendingProfilePubkeys.isEmpty()) return
        val subId = "meta-batch-${metaBatchCounter++}"
        val pubkeys = pendingProfilePubkeys.toList()
        val relayHints = pendingProfileRelayHints.toMap()
        pendingProfilePubkeys.clear()
        pendingProfileRelayHints.clear()
        inFlightProfiles.addAll(pubkeys)

        pubkeys.forEach { profileAttempts[it] = (profileAttempts[it] ?: 0) + 1 }

        val maxAttempt = pubkeys.maxOf { profileAttempts[it] ?: 1 }
        if (maxAttempt <= 1) {
            outboxRouter.requestProfiles(subId, pubkeys)
        } else {
            // Retry: send to top 10 relays instead of all — most profiles are on major relays
            val filter = Filter(kinds = listOf(0, 30315), authors = pubkeys, limit = pubkeys.size * 2)
            relayPool.sendToTopRelays(ClientMessage.req(subId, filter), maxRelays = 10)
        }

        // Never send unrelated authors to a hint supplied for one profile.
        scopedHints(relayHints, true)

        scope.launch(processingContext) {
            subManager.awaitEoseWithTimeout(subId)
            subManager.closeSubscription(subId)
            synchronized(pendingProfilePubkeys) {
                inFlightProfiles.removeAll(pubkeys.toSet())
            }
        }
    }

    private fun flushReplyCountBatch() {
        if (pendingReplyCountIds.isEmpty()) return
        val subId = "reply-count-${replyCountBatchCounter++}"
        val eventIds = pendingReplyCountIds.toList()
        pendingReplyCountIds.clear()
        val filter = Filter(kinds = listOf(1, Nip22.KIND_COMMENT), eTags = eventIds)
        relayPool.sendToReadRelays(ClientMessage.req(subId, filter))
        scope.launch {
            subManager.awaitEoseWithTimeout(subId)
            subManager.closeSubscription(subId)
        }
    }

    /** Must be called while holding pendingOnDemandQuotes lock */
    private fun flushOnDemandQuoteBatch() {
        if (pendingOnDemandQuotes.isEmpty()) return
        val batch = pendingOnDemandQuotes.toList()
        val hints = pendingRelayHints.toMap()
        pendingOnDemandQuotes.clear()
        pendingRelayHints.clear()
        inFlightQuotes.addAll(batch)

        val subId = "quote-${onDemandQuoteBatchCounter++}"
        val msg = ClientMessage.req(subId, Filter(ids = batch))

        // Send to top relays by coverage (most likely to have the quoted events)
        // plus any relay hints. Falls back to sendToAll if no scored relays available.
        val topRelays = quoteRelayProvider?.invoke() ?: emptyList()
        scopedHints(hints, false)
        val targetUrls = topRelays.distinct()

        if (targetUrls.isNotEmpty()) {
            for (url in targetUrls) {
                relayPool.sendToRelayOrEphemeral(url, msg)
            }
        } else {
            relayPool.sendToTopRelays(msg, maxRelays = 10)
        }

        scope.launch {
            subManager.awaitEoseWithTimeout(subId)
            subManager.closeSubscription(subId)
            synchronized(pendingOnDemandQuotes) {
                inFlightQuotes.removeAll(batch.toSet())
            }
            // Mark unfound events as temporarily failed (will retry after QUOTE_RETRY_MS)
            val now = System.currentTimeMillis()
            for (id in batch) {
                if (eventRepo.getEvent(id) == null) {
                    failedQuoteFetches[id] = now
                }
            }
            // Prevent unbounded growth — evict oldest entries
            if (failedQuoteFetches.size > 2000) {
                val cutoff = now - QUOTE_RETRY_MS * 2
                failedQuoteFetches.entries.removeAll { it.value < cutoff }
            }
        }
    }

    private fun scopedHints(hints: Map<String, List<String>>, profiles: Boolean) {
        val public = relayPool.discovery
        val grouped = linkedMapOf<String, MutableSet<String>>()
        for ((key, urls) in hints) {
            urls.mapNotNull(DiscoveryPolicy::url).distinct().take(3).forEach { url ->
                if (url in grouped || grouped.size < 6) grouped.getOrPut(url) { linkedSetOf() }.add(key)
            }
        }
        grouped.forEach { (url, keys) ->
            scope.launch(Dispatchers.IO) {
                val filter = if (profiles) Filter(kinds = listOf(0), authors = keys.toList(), limit = keys.size)
                    else Filter(ids = keys.toList(), limit = keys.size)
                public.read(url, filter) { event ->
                    if (eventRepo.isEventVisibleToUser(event)) {
                        eventRepo.cacheEvent(event)
                        public.cache.remember(event, url)
                    }
                }
                public.cache.flush()
            }
        }
    }

    private fun flushZapCountBatch() {
        if (pendingZapCountIds.isEmpty()) return
        val subId = "zap-count-${zapCountBatchCounter++}"
        val eventIds = pendingZapCountIds.toList()
        pendingZapCountIds.clear()
        val filter = Filter(kinds = listOf(9735), eTags = eventIds)
        relayPool.sendToReadRelays(ClientMessage.req(subId, filter))
        scope.launch {
            subManager.awaitEoseWithTimeout(subId)
            subManager.closeSubscription(subId)
        }
    }
}
