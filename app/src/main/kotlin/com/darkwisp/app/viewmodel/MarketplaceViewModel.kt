package com.darkwisp.app.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.darkwisp.app.nostr.ClientMessage
import com.darkwisp.app.nostr.Filter
import com.darkwisp.app.nostr.Nip99
import com.darkwisp.app.nostr.Nip09
import com.darkwisp.app.nostr.Nip19
import com.darkwisp.app.nostr.Nip01EventOrder
import com.darkwisp.app.nostr.MarketplaceRelays
import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.relay.RelayConfig
import com.darkwisp.app.relay.DiscoveryPolicy
import kotlinx.coroutines.isActive
import com.darkwisp.app.relay.RelayPool
import com.darkwisp.app.repo.EventRepository
import com.darkwisp.app.repo.RelayListRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

enum class MarketplaceScope { ALL, FOLLOWING, MINE }

sealed class MarketplaceNaddrLookupState {
    object Idle : MarketplaceNaddrLookupState()
    object Loading : MarketplaceNaddrLookupState()
    data class Found(val event: NostrEvent) : MarketplaceNaddrLookupState()
    object Invalid : MarketplaceNaddrLookupState()
    object Unsupported : MarketplaceNaddrLookupState()
    object Incomplete : MarketplaceNaddrLookupState()
    object NotFound : MarketplaceNaddrLookupState()
}

/** Accept a bare naddr or its NIP-21 nostr: URI form from the Marketplace search field. */
internal fun normalizeMarketplaceNaddrInput(query: String): String? {
    var value = query.trim()
    if (value.startsWith("nostr:", ignoreCase = true)) {
        value = value.substringAfter(':').trim()
    }
    return value
        .takeIf { it.startsWith("naddr1", ignoreCase = true) }
        ?.lowercase()
}

class MarketplaceViewModel(app: Application) : AndroidViewModel(app) {
    private val _listings = MutableStateFlow<List<NostrEvent>>(emptyList())
    val listings: StateFlow<List<NostrEvent>> = _listings

    private val _sellerInventory = MutableStateFlow<List<NostrEvent>>(emptyList())
    val sellerInventory: StateFlow<List<NostrEvent>> = _sellerInventory
    private val _sellerInventoryLoaded = MutableStateFlow(false)
    val sellerInventoryLoaded: StateFlow<Boolean> = _sellerInventoryLoaded

    private val _scope = MutableStateFlow(MarketplaceScope.MINE)
    val scope: StateFlow<MarketplaceScope> = _scope

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery
    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory
    private val _availableCategories = MutableStateFlow<List<String>>(emptyList())
    val availableCategories: StateFlow<List<String>> = _availableCategories
    private val _selectedLocation = MutableStateFlow<String?>(null)
    val selectedLocation: StateFlow<String?> = _selectedLocation
    private val _availableLocations = MutableStateFlow<List<String>>(emptyList())
    val availableLocations: StateFlow<List<String>> = _availableLocations
    private val _hideSold = MutableStateFlow(true)
    val hideSold: StateFlow<Boolean> = _hideSold

    private val hiddenPreferences = app.getSharedPreferences("marketplace_display", android.content.Context.MODE_PRIVATE)
    private val _hideHidden = MutableStateFlow(false)
    val hideHidden: StateFlow<Boolean> = _hideHidden

    private val _naddrLookupState = MutableStateFlow<MarketplaceNaddrLookupState>(
        MarketplaceNaddrLookupState.Idle
    )
    val naddrLookupState: StateFlow<MarketplaceNaddrLookupState> = _naddrLookupState

    private val naddrLookupGeneration = AtomicLong()
    private var naddrLookupJob: Job? = null
    private val cachedByAddress = linkedMapOf<String, NostrEvent>()
    private val cacheLock = Any()
    // Signed public Marketplace address deletions, independent of the viewing account.
    private val marketplaceDeletedCoordinates = mutableMapOf<String, Long>()
    private var loadJob: Job? = null
    private var globalPool: RelayPool? = null
    private val _incomplete = MutableStateFlow(false)
    val incomplete: StateFlow<Boolean> = _incomplete
    @Volatile private var activeSubscriptionId: String? = null
    private var currentAuthors: Set<String> = emptySet()
    private var currentUserPubkey: String? = null
    private var currentSellerPubkey: String? = null
    private var currentEventRepository: EventRepository? = null

    companion object {
        private val subscriptionSequence = AtomicLong()
        private const val LOAD_TIMEOUT_MS = 12_000L
        private const val EOSE_DRAIN_GRACE_MS = 3_000L
        private const val MINIMUM_EOSE_COUNT = 6
        private const val MAX_CACHED_LISTINGS = 5000
        private const val SELLER_PAGE_SIZE = 500
        private const val SELLER_HISTORY_MAX_EXTRA_PAGES = 8
        private const val SELLER_PAGE_EOSE_TIMEOUT_MS = 5_000L
        private const val NADDR_LOOKUP_DEBOUNCE_MS = 350L
        private val HEX_PUBKEY_REGEX = Regex("^[0-9a-f]{64}$")

    }

    fun setScope(scope: MarketplaceScope) {
        _scope.value = scope
    }

    private fun matchesScope(event: NostrEvent, selectedScope: MarketplaceScope, authors: Set<String>, userPubkey: String?, sellerPubkey: String?): Boolean {
        if (sellerPubkey != null) return event.pubkey == sellerPubkey
        return when (selectedScope) {
            MarketplaceScope.ALL -> true
            MarketplaceScope.FOLLOWING -> event.pubkey in authors
            MarketplaceScope.MINE -> event.pubkey == userPubkey
        }
    }

    private fun publishVisibleCache(selectedScope: MarketplaceScope, authors: Set<String>, userPubkey: String?, sellerPubkey: String? = currentSellerPubkey) {
        if (selectedScope != _scope.value || userPubkey != currentUserPubkey || sellerPubkey != currentSellerPubkey) return
        val snapshot = synchronized(cacheLock) {
            cachedByAddress.values.filterNot { isMarketplaceRevisionDeleted(marketplaceDeletedCoordinates, it) }
        }
        // Resolve one latest revision per coordinate BEFORE applying visibility.
        // A hidden revision is still the authoritative state of that listing.
        val visible = visibleMarketplaceRevisions(
            snapshot.filter { matchesScope(it, selectedScope, authors, userPubkey, sellerPubkey) },
            userPubkey
        ) { currentEventRepository?.isEventVisibleToUser(it) != false }
        // Publish seller inventory progressively from local persistence and every relay
        // batch. The storefront header and review lookup must not wait for a global EOSE quorum.
        if (sellerPubkey != null) {
            _sellerInventory.value = visible.asSequence()
                .filter { it.pubkey == sellerPubkey && Nip99.dTag(it).isNotBlank() }
                .sortedWith(compareByDescending<NostrEvent> { it.created_at }.thenBy { it.id })
                .take(MAX_CACHED_LISTINGS)
                .toList()
        }
        val scoped = visible.filter {
            Nip99.matchesHiddenFilter(it, userPubkey, sellerPubkey, _hideHidden.value)
        }
        _availableCategories.value = scoped.asSequence()
            .flatMap { Nip99.categories(it).asSequence() }
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
            .toList()
        _availableLocations.value = scoped.asSequence()
            .map { Nip99.location(it).trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
            .toList()
        val query = _searchQuery.value.trim().lowercase()
        val category = _selectedCategory.value?.lowercase()
        val selectedLocation = _selectedLocation.value
        val hideSold = _hideSold.value
        _listings.value = scoped.asSequence()
            .filter { Nip99.matchesLocation(it, selectedLocation) }
            .filter { Nip99.matchesSoldFilter(it, hideSold) }
            .filter { event -> category == null || Nip99.categories(event).any { it.trim().equals(category, ignoreCase = true) } }
            .filter { event ->
                if (query.isBlank()) true else {
                    val maker = currentEventRepository?.getProfileData(event.pubkey)?.displayString.orEmpty()
                    listOf(Nip99.title(event), Nip99.summary(event), Nip99.description(event), Nip99.location(event),
                        event.pubkey, maker, Nip99.categories(event).joinToString(" "))
                        .any { it.contains(query, ignoreCase = true) }
                }
            }
            .sortedWith(compareByDescending<NostrEvent> { it.created_at }.thenBy { it.id }).take(MAX_CACHED_LISTINGS).toList()
    }

    fun setSearchQuery(query: String) {
        if (query == _searchQuery.value) return
        _searchQuery.value = query
        globalPool?.let { pool -> currentEventRepository?.let { startGlobal(pool, it, query) } }
        publishVisibleCache(_scope.value, currentAuthors, currentUserPubkey, currentSellerPubkey)
    }

    private fun startGlobal(pool: RelayPool, repo: EventRepository, input: String) {
        loadJob?.cancel()
        val token = "global-" + subscriptionSequence.incrementAndGet()
        activeSubscriptionId = token
        _incomplete.value = false
        _loading.value = false
        val query = DiscoveryPolicy.searchText(input)
        if (input.isNotBlank() && query == null) return
        val user = currentUserPubkey
        val discovery = pool.discovery
        _loading.value = true
        loadJob = viewModelScope.launch(Dispatchers.IO) {
            fun active() = activeSubscriptionId == token && pool.discovery === discovery && user == currentUserPubkey
            val seen = ConcurrentHashMap.newKeySet<String>()
            val cached = AtomicLong()
            var publisher: Job? = null
            try {
                if (query != null) delay(450)
                val targets = (DiscoveryPolicy.markets + discovery.cache.hints("market") +
                    pool.getReadRelayUrls() + MarketplaceRelays.READ).mapNotNull(DiscoveryPolicy::url)
                    .distinct().take(12)
                publisher = launch {
                    var revision = 0L
                    while (isActive && active()) {
                        if (cached.get() != revision) {
                            revision = cached.get()
                            publishVisibleCache(MarketplaceScope.ALL, emptySet(), user, null)
                        }
                        delay(200)
                    }
                }
                val complete = withTimeoutOrNull(15_000) {
                    targets.map { url -> async {
                        // Do not forward free text to a dynamic third-party hint.
                        val info = if (query != null && (url in DiscoveryPolicy.markets || url in pool.getReadRelayUrls()))
                            discovery.capabilities(url) else null
                        val searchable = query != null && info?.supportedNips?.contains(50) == true &&
                            !info.authRequired && !info.paymentRequired
                        // Unknown or restricted search capability: only a bounded public REQ.
                        val filter = Filter(kinds = if (url == DiscoveryPolicy.SCRUPLE) listOf(Nip99.KIND_LISTING)
                            else Nip99.MARKETPLACE_KINDS, limit = 80)
                        var matched = false
                        fun receive(event: NostrEvent) {
                            if (!active() || Nip99.dTag(event).isBlank()) return
                            if (query == null || listOf(Nip99.title(event), Nip99.summary(event),
                                Nip99.description(event)).any { it.contains(query, true) }) matched = true
                            if (!seen.add(event.id)) return
                            if (repo.isEventVisibleToUser(event)) {
                                repo.cacheEvent(event)
                                repo.addEventRelay(event.id, url)
                                discovery.cache.remember(event, url)
                            }
                            if (synchronized(cacheLock) {
                                    active() && mergeMarketplaceRevision(cachedByAddress, event, MAX_CACHED_LISTINGS)
                                }) cached.incrementAndGet()
                        }
                        if (searchable) {
                            val ok = discovery.read(url, filter.copy(search = query), 6000, ::receive)
                            if (matched) return@async ok
                        }
                        discovery.read(url, filter, 9000, ::receive)
                    } }.awaitAll().all { it }
                }
                if (active()) _incomplete.value = complete != true
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (active()) _incomplete.value = true
            } finally {
                publisher?.cancel()
                discovery.cache.flush()
                if (active()) {
                    publishVisibleCache(MarketplaceScope.ALL, emptySet(), user, null)
                    _listings.value.take(16).map { it.pubkey }.distinct().forEach { repo.requestProfileIfMissing(it) }
                    _loading.value = false
                    activeSubscriptionId = null
                }
            }
        }
    }

    fun setSelectedCategory(category: String?) {
        _selectedCategory.value = category
        publishVisibleCache(_scope.value, currentAuthors, currentUserPubkey, currentSellerPubkey)
    }

    fun setSelectedLocation(location: String?) {
        _selectedLocation.value = location?.trim()?.takeIf { it.isNotEmpty() }
        publishVisibleCache(_scope.value, currentAuthors, currentUserPubkey, currentSellerPubkey)
    }

    fun setHideSold(hide: Boolean) {
        _hideSold.value = hide
        publishVisibleCache(_scope.value, currentAuthors, currentUserPubkey, currentSellerPubkey)
    }

    fun setHideHidden(hide: Boolean) {
        val viewer = currentUserPubkey ?: return
        if (!Nip99.canFilterHidden(viewer, currentSellerPubkey)) return
        hiddenPreferences.edit().putBoolean("hide_hidden_$viewer", hide).apply()
        _hideHidden.value = hide
        publishVisibleCache(_scope.value, currentAuthors, viewer, currentSellerPubkey)
    }

    /**
     * Resolve a pasted NIP-19 address from the Marketplace search field.
     *
     * Relay routing stays in EventRepository/MetadataFetcher: naddr hints are tried
     * immediately, while the existing resolver also uses the seller's NIP-65 relays,
     * account/indexer relays and a paged exact-coordinate fallback when needed.
     */
    fun resolveMarketplaceNaddrQuery(query: String, eventRepository: EventRepository) {
        val naddr = normalizeMarketplaceNaddrInput(query)
        naddrLookupJob?.cancel()
        val generation = naddrLookupGeneration.incrementAndGet()

        if (naddr == null) {
            _naddrLookupState.value = MarketplaceNaddrLookupState.Idle
            return
        }

        _naddrLookupState.value = MarketplaceNaddrLookupState.Loading
        naddrLookupJob = viewModelScope.launch(Dispatchers.IO) {
            delay(NADDR_LOOKUP_DEBOUNCE_MS)
            if (naddrLookupGeneration.get() != generation) return@launch

            if (com.darkwisp.app.nostr.SearchTarget.parse(query.trim().replaceFirst(
                    Regex("(?i)^nostr:\\s*"), "nostr:"), false) !is com.darkwisp.app.nostr.SearchTarget.Address) {
                publishNaddrLookupState(generation, MarketplaceNaddrLookupState.Invalid)
                return@launch
            }
            val address = try {
                Nip19.naddrDecode(naddr)
            } catch (_: Exception) {
                publishNaddrLookupState(generation, MarketplaceNaddrLookupState.Invalid)
                return@launch
            }

            val author = address.author
            val kind = address.kind
            if (
                author == null ||
                !HEX_PUBKEY_REGEX.matches(author) ||
                kind == null
            ) {
                publishNaddrLookupState(generation, MarketplaceNaddrLookupState.Invalid)
                return@launch
            }

            if (!Nip99.isMarketplaceKind(kind)) {
                publishNaddrLookupState(generation, MarketplaceNaddrLookupState.Unsupported)
                return@launch
            }

            try {
                fun newest() = Nip01EventOrder.newest(listOfNotNull(
                    eventRepository.findAddressableEvent(kind, author, address.dTag),
                    eventRepository.findPersistedMarketplaceListing(kind, author, address.dTag)
                ).filter { isUsableMarketplaceAddressEvent(it, kind, author, address.dTag, eventRepository) })
                newest()?.let {
                    eventRepository.cacheEvent(it)
                    publishMarketplaceAddressRevision(generation, it)
                }
                val observer = launch(start = CoroutineStart.UNDISPATCHED) {
                    eventRepository.observeAddressableEvent(kind, author, address.dTag).collect { event ->
                        if (event != null && isUsableMarketplaceAddressEvent(event, kind, author, address.dTag, eventRepository))
                            publishMarketplaceAddressRevision(generation, event)
                    }
                }
                val complete = try {
                    eventRepository.metadataFetcher?.resolveAddress(kind, author, address.dTag, address.relays) == true
                } finally {
                    observer.cancelAndJoin()
                }
                val best = newest()
                if (best != null) {
                    eventRepository.requestProfileIfMissing(author)
                    publishMarketplaceAddressRevision(generation, best)
                } else publishNaddrLookupState(generation, if (complete) MarketplaceNaddrLookupState.NotFound
                    else MarketplaceNaddrLookupState.Incomplete)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("MarketplaceVM", "Could not resolve Marketplace naddr", error)
                publishNaddrLookupState(generation, MarketplaceNaddrLookupState.Incomplete)
            }
        }
    }

    private fun isUsableMarketplaceAddressEvent(
        event: NostrEvent,
        kind: Int,
        author: String,
        dTag: String,
        eventRepository: EventRepository
    ): Boolean =
        event.kind == kind &&
            event.pubkey == author &&
            Nip99.dTag(event) == dTag &&
            eventRepository.isEventVisibleToUser(event)

    private fun publishMarketplaceAddressRevision(generation: Long, event: NostrEvent) {
        val state = if (Nip99.isVisibleToViewer(event, currentUserPubkey) &&
            synchronized(cacheLock) { !isMarketplaceRevisionDeleted(marketplaceDeletedCoordinates, event) })
            MarketplaceNaddrLookupState.Found(event)
        else MarketplaceNaddrLookupState.NotFound
        publishNaddrLookupState(generation, state)
    }

    private fun publishNaddrLookupState(
        generation: Long,
        state: MarketplaceNaddrLookupState
    ) {
        if (naddrLookupGeneration.get() == generation) {
            _naddrLookupState.value = state
        }
    }

    fun load(
        selectedScope: MarketplaceScope,
        relayPool: RelayPool,
        eventRepository: EventRepository,
        followedPubkeys: List<String>,
        userPubkey: String?,
        relayListRepository: RelayListRepository,
        sellerPubkey: String? = null
    ) {
        _scope.value = selectedScope
        globalPool = null
        _incomplete.value = false
        val previousUserPubkey = currentUserPubkey
        currentUserPubkey = userPubkey
        _hideHidden.value = userPubkey?.let { hiddenPreferences.getBoolean("hide_hidden_$it", false) } ?: false
        if (userPubkey != previousUserPubkey) {
            if (previousUserPubkey != null) _searchQuery.value = ""
            synchronized(cacheLock) {
                cachedByAddress.clear()
                marketplaceDeletedCoordinates.clear()
            }
            naddrLookupGeneration.incrementAndGet()
            naddrLookupJob?.cancel()
            _naddrLookupState.value = MarketplaceNaddrLookupState.Idle
            _listings.value = emptyList()
        }
        val previousSellerPubkey = currentSellerPubkey
        currentSellerPubkey = sellerPubkey
        currentEventRepository = eventRepository
        if (sellerPubkey == null) {
            _sellerInventory.value = emptyList()
            _sellerInventoryLoaded.value = true
        } else if (sellerPubkey != previousSellerPubkey || userPubkey != previousUserPubkey) {
            _listings.value = emptyList()
            _sellerInventory.value = emptyList()
            _sellerInventoryLoaded.value = false
        }
        val authors = when {
            sellerPubkey != null -> setOf(sellerPubkey)
            selectedScope == MarketplaceScope.ALL -> emptySet()
            selectedScope == MarketplaceScope.FOLLOWING -> followedPubkeys.toSet()
            else -> setOfNotNull(userPubkey)
        }
        currentAuthors = authors

        // Detach the previous request before cancelling it. Its finally block
        // must not reset the next request's loading indicator or error state.
        val oldSubId = activeSubscriptionId
        activeSubscriptionId = null
        loadJob?.cancel()
        oldSubId?.takeUnless { it.startsWith("global-") }?.let { relayPool.closeOnAllRelays(it) }

        if (selectedScope != MarketplaceScope.ALL && authors.isEmpty()) {
            _listings.value = emptyList()
            _sellerInventory.value = emptyList()
            _sellerInventoryLoaded.value = true
            _loading.value = false
            _error.value = null
            return
        }

        // A seller's persistent revisions are reconciled before displaying cached cards.
        // This avoids reviving an older public card when its Hidden revision is on disk.
        if (sellerPubkey == null) publishVisibleCache(selectedScope, authors, userPubkey, sellerPubkey)
        _loading.value = true
        _error.value = null

        if (sellerPubkey == null && selectedScope == MarketplaceScope.ALL) {
            globalPool = relayPool
            startGlobal(relayPool, eventRepository, _searchQuery.value)
            return
        }
        val subId = "marketplace-${subscriptionSequence.incrementAndGet()}"
        activeSubscriptionId = subId

        loadJob = viewModelScope.launch(Dispatchers.IO) {
            var sellerRelayTargets = emptyList<String>()
            var cachePublisher: Job? = null
            try {
                if (sellerPubkey != null) {
                    // Paint the seller storefront from ObjectBox before network discovery;
                    // a previously seen catalogue must not appear empty while relays connect.
                    val storedListings = eventRepository.getCachedEventsByAuthorAndKinds(
                        sellerPubkey,
                        Nip99.MARKETPLACE_KINDS.toSet(),
                        limit = 5_000
                    )
                    val storedDeletions = eventRepository.getCachedEventsByAuthorAndKinds(
                        sellerPubkey, setOf(Nip09.KIND_DELETION), limit = 5_000
                    )
                    synchronized(cacheLock) {
                        storedDeletions.forEach { mergeMarketplaceDeletion(marketplaceDeletedCoordinates, it) }
                        storedListings.forEach { event ->
                            mergeMarketplaceRevision(cachedByAddress, event, MAX_CACHED_LISTINGS)
                        }
                    }
                    if (activeSubscriptionId == subId) {
                        publishVisibleCache(selectedScope, authors, userPubkey, sellerPubkey)
                    }

                    // Refresh seller NIP-65 on every catalogue load. A stale non-empty
                    // outbox cache must not prevent discovery of newly added write relays.
                    val public = relayPool.discovery
                    val signedLists = java.util.concurrent.ConcurrentLinkedQueue<NostrEvent>()
                    public.resolve(com.darkwisp.app.nostr.SearchTarget.Address(10002, sellerPubkey, "",
                        public.cache.hints("a$sellerPubkey")), RelayConfig.DEFAULT_INDEXER_RELAYS) { event, _ ->
                        signedLists.add(event)
                    }
                    if (activeSubscriptionId != subId || public !== relayPool.discovery) return@launch
                    Nip01EventOrder.newest(signedLists)?.let(relayListRepository::updateFromEvent)
                    val sources = (public.cache.hints("a$sellerPubkey") + DiscoveryPolicy.SCRUPLE +
                        relayListRepository.getWriteRelays(sellerPubkey).orEmpty() +
                        eventRepository.relayHintStore?.getHints(sellerPubkey).orEmpty())
                        .mapNotNull(DiscoveryPolicy::url).distinct()
                    val shared = MarketplaceRelays.READ + MarketplaceRelays.WRITE + relayPool.getReadRelayUrls()
                    sellerRelayTargets = sources.filter { it in shared }
                    // Private hints never go through the publishing/auto-reconnect path.
                    sources.filterNot { it in shared }.take(4).forEach { url ->
                        launch {
                            val page = Filter(kinds = Nip99.MARKETPLACE_KINDS, authors = listOf(sellerPubkey), limit = 80)
                            public.read(url, page) { event ->
                                if (activeSubscriptionId == subId && eventRepository.isEventVisibleToUser(event)) {
                                    eventRepository.cacheEvent(event)
                                    public.cache.remember(event, url)
                                    synchronized(cacheLock) { mergeMarketplaceRevision(cachedByAddress, event, MAX_CACHED_LISTINGS) }
                                }
                            }
                            public.cache.flush()
                            if (activeSubscriptionId == subId) publishVisibleCache(selectedScope, authors, userPubkey, sellerPubkey)
                        }
                    }
                }

                val filter = Filter(
                    kinds = Nip99.MARKETPLACE_KINDS,
                    authors = authors.takeIf { it.isNotEmpty() }?.toList(),
                    // Seller catalogues use bounded first pages and then paginate each
                    // saturated relay independently. Global discovery keeps its larger cap.
                    limit = if (sellerPubkey != null) SELLER_PAGE_SIZE else 5000
                )
                // Legacy product migration publishes a separate signed NIP-09
                // address deletion. Without retrieving it, a visitor can see the
                // old legacy product next to (or instead of) the hidden NIP-99 revision.
                val request = if (sellerPubkey != null) ClientMessage.req(subId, listOf(
                    filter,
                    Filter(kinds = listOf(Nip09.KIND_DELETION), authors = listOf(sellerPubkey),
                        kTags = Nip99.MARKETPLACE_KINDS.map { it.toString() }, limit = SELLER_PAGE_SIZE)
                )) else ClientMessage.req(subId, filter)

                // Search the account's configured relays, public indexers, and
                // the public relay sets used by NIP-99 marketplaces. This avoids
                // relying on a single indexer that may not carry external listings.
                // Subscribe to the result stream before sending REQ. Some relays reply
                // immediately; collecting afterwards loses their EVENT/EOSE frames.
                val remoteListingCount = AtomicLong(0L)
                val publishedListingCount = AtomicLong(-1L)
                // Sort/filter only at a bounded cadence, not once for each relay event.
                cachePublisher = launch {
                    while (true) {
                        val revision = remoteListingCount.get()
                        if (activeSubscriptionId == subId && revision != publishedListingCount.get()) {
                            publishVisibleCache(selectedScope, authors, userPubkey, sellerPubkey)
                            publishedListingCount.set(revision)
                        }
                        delay(200)
                    }
                }
                val sellerInitialEventsByRelay = ConcurrentHashMap<String, ConcurrentHashMap<String, NostrEvent>>()
                val eventCollector = launch(start = CoroutineStart.UNDISPATCHED) {
                    relayPool.relayEvents
                        .filter { it.subscriptionId == subId }
                        .collect { relayEvent ->
                            if (activeSubscriptionId != subId) return@collect
                            val event = relayEvent.event
                            if (sellerPubkey != null && event.kind == Nip09.KIND_DELETION) {
                                if (event.pubkey != sellerPubkey || event.created_at > System.currentTimeMillis() / 1000 + 30) return@collect
                                val deleted = Nip99.marketplaceDeletedAddresses(event)
                                if (deleted.isNotEmpty()) {
                                    eventRepository.eventPersistence?.persistEvent(event)
                                    if (synchronized(cacheLock) { mergeMarketplaceDeletion(marketplaceDeletedCoordinates, event) }) {
                                        remoteListingCount.incrementAndGet()
                                    }
                                }
                                return@collect
                            }
                            if (!Nip99.isMarketplaceKind(event.kind)) return@collect
                            if (sellerPubkey != null && event.pubkey != sellerPubkey) return@collect
                            if (sellerPubkey == null && selectedScope == MarketplaceScope.FOLLOWING && event.pubkey !in authors) return@collect
                            if (sellerPubkey == null && selectedScope == MarketplaceScope.MINE && event.pubkey != userPubkey) return@collect
                            val dTag = Nip99.dTag(event)
                            if (dTag.isBlank() || event.created_at > System.currentTimeMillis() / 1000 + 30) return@collect
                            // Track every matching revision, including Hidden, before display filters.
                            // Otherwise a stale public revision can win on a visitor's device.
                            if (sellerPubkey != null) {
                                sellerInitialEventsByRelay
                                    .computeIfAbsent(relayEvent.relayUrl) { ConcurrentHashMap() }[event.id] = event
                            }
                            // Repository moderation/deletion checks still apply. Hidden is
                            // a public signed revision, not a reason to discard it from cache.
                            if (eventRepository.isEventVisibleToUser(event)) {
                                eventRepository.addEvent(event)
                                eventRepository.requestProfileIfMissing(event.pubkey)
                            }

                            val updated = synchronized(cacheLock) {
                                mergeMarketplaceRevision(cachedByAddress, event, MAX_CACHED_LISTINGS)
                            }
                            if (updated) {
                                remoteListingCount.incrementAndGet()
                            }
                        }
                }

                // Use the same seller/public discovery sources for either account.
                // Account-specific relays remain a supplemental source.
                val sharedTargets = (sellerRelayTargets +
                    (if (sellerPubkey != null) MarketplaceRelays.WRITE else emptyList()) +
                    MarketplaceRelays.READ + RelayConfig.DEFAULT_INDEXER_RELAYS).distinct()
                val targets = if (sellerPubkey != null) {
                    marketplaceStorefrontRelayTargets(sharedTargets, relayPool.getRelayUrls(), RelayPool.MAX_EPHEMERAL)
                } else (sharedTargets + relayPool.getRelayUrls()).distinct()
                val eoseTracker = MarketplaceRelayEoseTracker(targets)
                val eoseCollector = launch(start = CoroutineStart.UNDISPATCHED) {
                    relayPool.relayEoseSignals
                        .filter { it.subscriptionId == subId }
                        .collect { signal -> eoseTracker.markCompleted(signal.relayUrl) }
                }

                // Keep collecting after the first six distinct relays finish. A slower
                // indexer can hold listings that are absent from the faster relays.
                val reconnectableTargets = sharedTargets.toSet()
                targets.forEach { relay ->
                    eoseTracker.markSent(relay)
                    val sent = relayPool.sendToRelayOrEphemeral(
                        relay,
                        request,
                        skipBadCheck = true,
                        autoReconnect = relay in reconnectableTargets
                    )
                    if (!sent) eoseTracker.markNotSent(relay)
                }

                var drainStartedAt = 0L
                val completedWithinWindow = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                    while (true) {
                        val completedCount = eoseTracker.completedCount()
                        val sentSellerRelayTargets = sellerRelayTargets.filter(eoseTracker::wasSent)
                        // One or two seller outbox relays are enough to establish a useful
                        // response quorum; requiring every advertised relay made one dead
                        // endpoint hold the entire storefront open until timeout.
                        val requiredSellerResponses = minOf(2, sentSellerRelayTargets.size)
                        val sellerRelaysCompleted =
                            sentSellerRelayTargets.count(eoseTracker::hasCompleted) >= requiredSellerResponses
                        if (eoseTracker.targetCount() == 0) break
                        // For a storefront, don't stop after an account-dependent
                        // quorum while a common discovery relay is still responding.
                        val sharedRelaysCompleted = sharedTargets.filter(eoseTracker::wasSent)
                            .all(eoseTracker::hasCompleted)
                        if (completedCount >= eoseTracker.minimumResponseCount() &&
                            sellerRelaysCompleted && (sellerPubkey == null || sharedRelaysCompleted)
                        ) {
                            if (drainStartedAt == 0L) {
                                drainStartedAt = System.currentTimeMillis()
                            }
                            val graceElapsed =
                                System.currentTimeMillis() - drainStartedAt >= EOSE_DRAIN_GRACE_MS
                            if (eoseTracker.allTargetsCompleted() || graceElapsed) break
                        }
                        delay(100)
                    }
                    true
                } == true

                var sellerHistoryComplete = true
                if (sellerPubkey != null) {
                    val saturatedRelayPages = sellerInitialEventsByRelay.entries
                        .filter { (relayUrl, events) ->
                            eoseTracker.hasCompleted(relayUrl) && events.size >= SELLER_PAGE_SIZE
                        }
                        .associate { it.key to it.value.values.toList() }
                    if (saturatedRelayPages.isNotEmpty()) {
                        sellerHistoryComplete = fetchSellerHistoryPages(
                            sellerPubkey,
                            saturatedRelayPages,
                            relayPool,
                            eventRepository
                        )
                    }
                }
                val sellerInventoryComplete =
                    completedWithinWindow && eoseTracker.completedCount() > 0 && sellerHistoryComplete
                if (sellerPubkey != null && sellerInventoryComplete && activeSubscriptionId == subId) {
                    publishCompleteSellerInventory(sellerPubkey, eventRepository)
                    _sellerInventoryLoaded.value = true
                }

                Log.i(
                    "MarketplaceVM",
                    "Listing fetch finished sub=$subId seller=${sellerPubkey?.take(12) ?: "all"} " +
                        "relays=${eoseTracker.completedCount()}/${eoseTracker.targetCount()} " +
                        "sellerRelays=${sellerRelayTargets.size} sentRelays=${eoseTracker.targetCount()} " +
                        "remoteUpdates=${remoteListingCount.get()} timeout=${!completedWithinWindow}"
                )
                eoseCollector.cancel()
                eventCollector.cancel()
                eventCollector.join()
                cachePublisher?.cancel()
                cachePublisher?.join()
                if (activeSubscriptionId == subId) publishVisibleCache(selectedScope, authors, userPubkey, sellerPubkey)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (activeSubscriptionId == subId) {
                    _error.value = error.localizedMessage ?: error.message
                }
            } finally {
                cachePublisher?.cancel()
                relayPool.closeOnAllRelays(subId)
                if (activeSubscriptionId == subId) {
                    activeSubscriptionId = null
                    // A timeout must not turn a partial relay response into a complete
                    // seller inventory. Keep the last complete snapshot, if any.
                    _loading.value = false
                }
            }
        }
    }

    private data class SellerHistoryPage(
        val rawEvents: List<NostrEvent>,
        val completed: Boolean
    )

    /**
     * Continue only relays whose first seller page was saturated. Each relay gets
     * its own timestamp cursor so one busy relay cannot skip another relay's history.
     * A repeated full page or an EOSE timeout is reported as incomplete, never as success.
     */
    private suspend fun fetchSellerHistoryPages(
        sellerPubkey: String,
        saturatedPages: Map<String, List<NostrEvent>>,
        relayPool: RelayPool,
        eventRepository: EventRepository
    ): Boolean = coroutineScope {
        saturatedPages.entries.map { (relayUrl, firstPage) ->
            async {
                var until = firstPage.minOfOrNull { it.created_at } ?: return@async true
                val seenIds = firstPage.mapTo(mutableSetOf()) { it.id }
                repeat(SELLER_HISTORY_MAX_EXTRA_PAGES) {
                    val page = fetchSellerHistoryPage(
                        relayUrl, sellerPubkey, until, relayPool, eventRepository
                    )
                    if (!page.completed) return@async false

                    val added = page.rawEvents.count { seenIds.add(it.id) }
                    // fetchSellerHistoryPage merges all valid revisions before returning.
                    if (page.rawEvents.size < SELLER_PAGE_SIZE) {
                        publishVisibleCache(_scope.value, currentAuthors, currentUserPubkey, sellerPubkey)
                        return@async true
                    }
                    if (added == 0) return@async false

                    val nextUntil = page.rawEvents.minOfOrNull { it.created_at } ?: return@async true
                    if (nextUntil >= until) return@async false
                    until = nextUntil
                    publishVisibleCache(_scope.value, currentAuthors, currentUserPubkey, sellerPubkey)
                }
                // Reaching the safety page cap is not proof of a complete inventory.
                false
            }
        }.awaitAll().all { it }
    }

    private suspend fun fetchSellerHistoryPage(
        relayUrl: String,
        sellerPubkey: String,
        until: Long,
        relayPool: RelayPool,
        eventRepository: EventRepository
    ): SellerHistoryPage = coroutineScope {
        val subId = "marketplace-history-${subscriptionSequence.incrementAndGet()}"
        val request = ClientMessage.req(
            subId,
            Filter(
                kinds = Nip99.MARKETPLACE_KINDS,
                authors = listOf(sellerPubkey),
                until = until,
                limit = SELLER_PAGE_SIZE
            )
        )
        val rawPageEvents = ConcurrentHashMap<String, NostrEvent>()
        val eventCollector = launch(start = CoroutineStart.UNDISPATCHED) {
            relayPool.relayEvents
                .filter { it.subscriptionId == subId && it.relayUrl == relayUrl }
                .collect { frame ->
                    val event = frame.event
                    if (
                        event.pubkey == sellerPubkey &&
                        Nip99.isMarketplaceKind(event.kind) &&
                        Nip99.dTag(event).isNotBlank() &&
                        event.created_at <= System.currentTimeMillis() / 1000 + 30
                    ) {
                        rawPageEvents.putIfAbsent(event.id, event)
                    }
                }
        }
        val eoseWaiter = async(start = CoroutineStart.UNDISPATCHED) {
            relayPool.relayEoseSignals.first {
                it.subscriptionId == subId && it.relayUrl == relayUrl
            }
        }
        try {
            val sent = relayPool.sendToRelayOrEphemeral(
                relayUrl, request, skipBadCheck = true, autoReconnect = true
            )
            if (!sent) return@coroutineScope SellerHistoryPage(emptyList(), false)
            val completed = withTimeoutOrNull(SELLER_PAGE_EOSE_TIMEOUT_MS) {
                eoseWaiter.await()
                true
            } == true
            val rawEvents = rawPageEvents.values.sortedByDescending { it.created_at }
            // Even a partially received page can contain a newer Hidden revision.
            // Keep its valid events but never mark an incomplete page complete.
            rawEvents.forEach { event ->
                if (eventRepository.isEventVisibleToUser(event)) eventRepository.addEvent(event)
                synchronized(cacheLock) {
                    mergeMarketplaceRevision(cachedByAddress, event, MAX_CACHED_LISTINGS)
                }
            }
            publishVisibleCache(_scope.value, currentAuthors, currentUserPubkey, sellerPubkey)
            SellerHistoryPage(rawEvents, completed)
        } finally {
            eoseWaiter.cancelAndJoin()
            eventCollector.cancelAndJoin()
            relayPool.closeOnAllRelays(subId)
        }
    }

    private fun publishCompleteSellerInventory(
        sellerPubkey: String,
        eventRepository: EventRepository
    ) {
        val snapshot = synchronized(cacheLock) {
            visibleMarketplaceRevisions(
                cachedByAddress.values.filter { it.pubkey == sellerPubkey && !isMarketplaceRevisionDeleted(marketplaceDeletedCoordinates, it) },
                currentUserPubkey,
                eventRepository::isEventVisibleToUser
            ).asSequence().sortedWith(compareByDescending<NostrEvent> { it.created_at }.thenBy { it.id })
                .take(MAX_CACHED_LISTINGS)
                .toList()
        }
        _sellerInventory.value = snapshot
    }

    fun addOrUpdate(event: NostrEvent) {
        if (!Nip99.isMarketplaceKind(event.kind) || Nip99.dTag(event).isBlank()) return
        synchronized(cacheLock) {
            mergeMarketplaceRevision(cachedByAddress, event, MAX_CACHED_LISTINGS)
        }
        publishVisibleCache(_scope.value, currentAuthors, currentUserPubkey, currentSellerPubkey)
    }

    fun removeByExactAddress(kind: Int, pubkey: String, dTag: String) {
        if (dTag.isBlank()) return
        synchronized(cacheLock) {
            cachedByAddress.entries.removeAll { (_, event) ->
                event.kind == kind && event.pubkey == pubkey && Nip99.dTag(event) == dTag
            }
        }
        publishVisibleCache(_scope.value, currentAuthors, currentUserPubkey, currentSellerPubkey)
    }

    fun removeByAddress(pubkey: String, dTag: String) {
        if (dTag.isBlank()) return
        synchronized(cacheLock) {
            cachedByAddress.entries.removeAll { (_, event) -> event.pubkey == pubkey && Nip99.dTag(event) == dTag }
        }
        publishVisibleCache(_scope.value, currentAuthors, currentUserPubkey)
    }

    /** The navigation graph owns this VM, so leaving Marketplace must stop its queries. */
    fun stopLoading() {
        globalPool = null
        activeSubscriptionId = null
        loadJob?.cancel()
        loadJob = null
        naddrLookupGeneration.incrementAndGet()
        naddrLookupJob?.cancel()
        naddrLookupJob = null
        _loading.value = false
    }

    override fun onCleared() {
        stopLoading()
        super.onCleared()
    }
}
