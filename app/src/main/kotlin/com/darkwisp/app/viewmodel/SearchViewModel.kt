package com.darkwisp.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.util.Log
import com.darkwisp.app.nostr.ClientMessage
import com.darkwisp.app.nostr.Filter
import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.nostr.ProfileData
import com.darkwisp.app.nostr.SearchTarget
import com.darkwisp.app.nostr.Nip05SearchResolver
import com.darkwisp.app.nostr.Nip01EventOrder
import com.darkwisp.app.nostr.Nip23
import com.darkwisp.app.nostr.matchesSearchText
import java.net.URI
import com.darkwisp.app.relay.RelayConfig
import com.darkwisp.app.relay.RelayPool
import com.darkwisp.app.repo.EventRepository
import com.darkwisp.app.repo.KeyRepository
import com.darkwisp.app.repo.MuteRepository
import com.darkwisp.app.repo.NostrWineApiClient
import com.darkwisp.app.repo.rankProfileSearchResults
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class SearchFilter { PEOPLE, NOTES }
enum class SearchIssue { INVALID_REFERENCE, INCOMPLETE }

enum class RelayOption {
    DEFAULT,
    ALL_RELAYS,
    INDIVIDUAL
}

class SearchViewModel(app: Application) : AndroidViewModel(app) {
    private val keyRepo = KeyRepository(app)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    private val _filter = MutableStateFlow(SearchFilter.PEOPLE)
    val filter: StateFlow<SearchFilter> = _filter

    // Relay selection
    private val _selectedRelayOption = MutableStateFlow(RelayOption.DEFAULT)
    val selectedRelayOption: StateFlow<RelayOption> = _selectedRelayOption

    private val _selectedRelayUrl = MutableStateFlow<String?>(null)
    val selectedRelayUrl: StateFlow<String?> = _selectedRelayUrl

    // User's search relays
    private val _searchRelays = MutableStateFlow(keyRepo.getSearchRelays())
    val searchRelays: StateFlow<List<String>> = _searchRelays

    init {
        // Start collecting only after the backing StateFlow has been initialized.
        // This also picks up edits made by the separate RelayViewModel instance.
        viewModelScope.launch {
            keyRepo.searchRelaysFlow.collect { relays ->
                _searchRelays.value = relays
            }
        }
    }

    // Author filter (for note search)
    private val _authorFilter = MutableStateFlow<ProfileData?>(null)
    val authorFilter: StateFlow<ProfileData?> = _authorFilter

    private val _authorSearchResults = MutableStateFlow<List<ProfileData>>(emptyList())
    val authorSearchResults: StateFlow<List<ProfileData>> = _authorSearchResults

    private val _isAuthorSearching = MutableStateFlow(false)
    val isAuthorSearching: StateFlow<Boolean> = _isAuthorSearching

    // Results
    private val _users = MutableStateFlow<List<ProfileData>>(emptyList())
    val users: StateFlow<List<ProfileData>> = _users

    private val _notes = MutableStateFlow<List<NostrEvent>>(emptyList())
    val notes: StateFlow<List<NostrEvent>> = _notes

    private val _searchIssue = MutableStateFlow<SearchIssue?>(null)
    val searchIssue: StateFlow<SearchIssue?> = _searchIssue

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching

    private var searchJob: Job? = null
    private var authorSearchJob: Job? = null
    private var relayPool: RelayPool? = null
    private var eventRepoRef: EventRepository? = null
    private var muteRepoRef: MuteRepository? = null
    private var autoSearchJob: Job? = null
    private var searchCounter = 0
    private var searchGeneration = 0

    private var userSubId = "search-users-0"
    private var noteSubId = "search-notes-0"
    private var authorSubId = "search-author-0"
    private var metricsSubId = "engage-search-0"

    fun selectFilter(filter: SearchFilter) {
        if (_filter.value == filter) return
        _filter.value = filter
        val pool = relayPool ?: return
        val repo = eventRepoRef ?: return
        if (_query.value.isNotBlank()) search(_query.value, pool, repo, muteRepoRef)
    }

    fun selectDefaultRelay() {
        _selectedRelayOption.value = RelayOption.DEFAULT
        _selectedRelayUrl.value = null
    }

    fun selectAllRelays() {
        _selectedRelayOption.value = RelayOption.ALL_RELAYS
        _selectedRelayUrl.value = null
    }

    fun selectRelay(url: String) {
        _selectedRelayOption.value = RelayOption.INDIVIDUAL
        _selectedRelayUrl.value = url
    }

    fun addSearchRelay(url: String): Boolean {
        val trimmed = url.trim().trimEnd('/')
        if (!RelayConfig.isValidUrl(trimmed)) return false
        if (trimmed in _searchRelays.value) return false
        val updated = _searchRelays.value + trimmed
        keyRepo.saveSearchRelays(updated)
        _searchRelays.value = updated
        return true
    }

    fun removeSearchRelay(url: String) {
        val updated = _searchRelays.value - url
        keyRepo.saveSearchRelays(updated)
        _searchRelays.value = updated
        if (_selectedRelayOption.value == RelayOption.INDIVIDUAL && _selectedRelayUrl.value == url) {
            selectDefaultRelay()
        }
    }

    fun initSearchRefs(relayPool: RelayPool, eventRepo: EventRepository, muteRepo: MuteRepository?) {
        if (this.relayPool == null) this.relayPool = relayPool
        if (this.eventRepoRef == null) this.eventRepoRef = eventRepo
        if (this.muteRepoRef == null) this.muteRepoRef = muteRepo
    }

    fun updateQuery(newQuery: String) {
        _query.value = newQuery
        _searchIssue.value = null
        // Debounced auto-search: trigger after 500ms of no typing
        autoSearchJob?.cancel()
        searchGeneration++
        searchJob?.cancel()
        _isSearching.value = false
        _users.value = emptyList()
        _notes.value = emptyList()
        val pool = relayPool ?: return
        val repo = eventRepoRef ?: return
        val trimmed = newQuery.trim().removePrefix("nostr:")
        // Do not launch a search while the user has just entered a separator.
        // Searching on a trailing space can interrupt the IME composition and eat
        // the space before the next word is typed.
        if (newQuery.lastOrNull()?.isWhitespace() == true || trimmed.length < 2) {
            searchJob?.cancel()
            relayPool?.let { closeSubscriptions(it) }
            _users.value = emptyList()
            _notes.value = emptyList()
            _isSearching.value = false
            return
        }
        autoSearchJob = viewModelScope.launch {
            delay(500)
            search(newQuery, pool, repo, muteRepoRef)
        }
    }

    fun setAuthorFilter(profile: ProfileData) {
        _authorFilter.value = profile
        _authorSearchResults.value = emptyList()
    }

    fun clearAuthorFilter() {
        _authorFilter.value = null
    }

    fun prepareAuthorSearch(profile: ProfileData) {
        // Invalidate outstanding subscriptions and debounces before installing a new author.
        clear()
        _filter.value = SearchFilter.NOTES
        _authorFilter.value = profile
        _authorSearchResults.value = emptyList()
    }

    private fun selectedSearchRelays(): List<String> {
        val defaults = RelayConfig.DEFAULT_SEARCH_RELAYS.distinct()
        return when (_selectedRelayOption.value) {
            RelayOption.DEFAULT -> defaults
            RelayOption.ALL_RELAYS -> _searchRelays.value.ifEmpty { defaults }.distinct()
            RelayOption.INDIVIDUAL -> listOfNotNull(_selectedRelayUrl.value)
        }
    }

    fun searchAuthors(query: String, relayPool: RelayPool, eventRepo: EventRepository) {
        val trimmed = query.trim().removePrefix("nostr:")
        if (trimmed.isEmpty()) {
            authorSearchJob?.cancel()
            relayPool.closeOnAllRelays(authorSubId)
            _authorSearchResults.value = emptyList()
            _isAuthorSearching.value = false
            return
        }

        authorSearchJob?.cancel()
        relayPool.closeOnAllRelays(authorSubId)
        searchCounter++
        authorSubId = "search-author-$searchCounter"
        val activeSubId = authorSubId
        val profilesByPubkey = linkedMapOf<String, ProfileData>()
        val target = SearchTarget.parse(query, true)
        if (target !is SearchTarget.Text && target !is SearchTarget.Profile && target !is SearchTarget.Nip05) {
            _authorSearchResults.value = emptyList()
            _isAuthorSearching.value = false
            return
        }
        _isAuthorSearching.value = true
        _authorSearchResults.value = rankProfileSearchResults(profilesByPubkey.values, trimmed)

        authorSearchJob = viewModelScope.launch {
            val resolved = if (target is SearchTarget.Nip05) {
                val key = Nip05SearchResolver.resolve(target)
                if (key == null) {
                    if (authorSubId == activeSubId) _isAuthorSearching.value = false
                    return@launch
                }
                SearchTarget.Profile(key, emptyList())
            } else target
            val authorRequest = ClientMessage.req(activeSubId,
                resolved.filter() ?: Filter(kinds = listOf(0), search = trimmed, limit = 30))
            val local = withContext(Dispatchers.IO) {
                if (resolved is SearchTarget.Profile) listOfNotNull(eventRepo.getProfileData(resolved.pubkey))
                else eventRepo.searchProfiles(trimmed, limit = 30)
            }
            if (authorSubId != activeSubId) return@launch
            local.filter { muteRepoRef?.isBlocked(it.pubkey) != true }.forEach { profilesByPubkey[it.pubkey] = it }
            _authorSearchResults.value = if (resolved is SearchTarget.Profile) profilesByPubkey.values.toList() else rankProfileSearchResults(profilesByPubkey.values, trimmed)
            val eventJob = launch(start = CoroutineStart.UNDISPATCHED) {
                relayPool.relayEvents.collect { relayEvent ->
                    if (relayEvent.subscriptionId != activeSubId) return@collect
                    val event = relayEvent.event
                    if (event.kind != 0 || !resolved.matches(event) || muteRepoRef?.isBlocked(event.pubkey) == true || authorSubId != activeSubId) return@collect
                    val profile = ProfileData.fromEvent(event) ?: return@collect
                    eventRepo.cacheEvent(event)
                    val previous = profilesByPubkey[event.pubkey]
                    if (previous == null || profile.updatedAt > previous.updatedAt) {
                        profilesByPubkey[event.pubkey] = profile
                        _authorSearchResults.value = if (resolved is SearchTarget.Profile) profilesByPubkey.values.toList() else rankProfileSearchResults(profilesByPubkey.values, trimmed)
                    }
                }
            }

            try {
                val relays = if (resolved is SearchTarget.Profile) resolved.relays.mapNotNull(::safeHint).take(6) + relayPool.getReadRelayUrls().take(8) + selectedSearchRelays() else selectedSearchRelays()
                relays.distinct().forEach { url ->
                    runCatching { relayPool.sendToRelayOrEphemeral(url, authorRequest) }
                }
                delay(6000L)
            } finally {
                if (authorSubId == activeSubId) _isAuthorSearching.value = false
                relayPool.closeOnAllRelays(activeSubId)
                eventJob.cancel()
            }
        }
    }



    private fun safeHint(raw: String): String? = runCatching {
        val url = raw.trim().trimEnd('/')
        val uri = URI(url)
        val host = uri.host ?: return null
        url.takeIf { RelayConfig.isValidUrl(it) && uri.scheme == "wss" && uri.userInfo == null &&
            uri.port == -1 && uri.fragment == null && host.contains('.') &&
            !host.endsWith(".local", true) && !host.endsWith(".internal", true) }
    }.getOrNull()

    fun search(query: String, relayPool: RelayPool, eventRepo: EventRepository, muteRepo: MuteRepository? = null) {
        if (query.isBlank()) {
            clear()
            return
        }
        searchGeneration++
        val generation = searchGeneration
        searchJob?.cancel()
        autoSearchJob?.cancel()
        this.relayPool = relayPool
        this.eventRepoRef = eventRepo
        this.muteRepoRef = muteRepo
        closeSubscriptions(relayPool)
        searchCounter++
        userSubId = "search-users-$searchCounter"
        noteSubId = "search-notes-$searchCounter"
        metricsSubId = "engage-search-$searchCounter"
        val parsed = SearchTarget.parse(query, _filter.value == SearchFilter.PEOPLE)
        var target = parsed
        _searchIssue.value = null
        _users.value = emptyList()
        _notes.value = emptyList()
        if (target == SearchTarget.Invalid) {
            _searchIssue.value = SearchIssue.INVALID_REFERENCE
            _isSearching.value = false
            return
        }
        when (parsed) {
            is SearchTarget.Profile, is SearchTarget.Nip05 -> _filter.value = SearchFilter.PEOPLE
            is SearchTarget.Event -> _filter.value = SearchFilter.NOTES
            is SearchTarget.Address -> _filter.value = if (parsed.kind == 0) SearchFilter.PEOPLE else SearchFilter.NOTES
            else -> Unit
        }
        val activeFilter = _filter.value
        val activeSubId = if (activeFilter == SearchFilter.PEOPLE) userSubId else noteSubId
        val activeMetricsId = metricsSubId
        val trimmed = query.trim()
        val authorPubkey = _authorFilter.value?.pubkey
        val direct = parsed !is SearchTarget.Text
        val textFilter = if (activeFilter == SearchFilter.PEOPLE) {
            Filter(kinds = listOf(0), search = trimmed, limit = 50)
        } else {
            Filter(kinds = listOf(1, Nip23.KIND_LONG_FORM), authors = authorPubkey?.let { listOf(it) }, search = trimmed, limit = 100)
        }
        val profiles = linkedMapOf<String, ProfileData>()
        val events = linkedMapOf<String, NostrEvent>()
        val eose = mutableSetOf<String>()
        val sent = mutableSetOf<String>()
        val discoverySent = mutableSetOf<String>()
        val discoveryEose = mutableSetOf<String>()
        val discoveryId = "search-discovery-$searchCounter"
        _isSearching.value = true

        fun accept(event: NostrEvent) {
            if (generation != searchGeneration || !target.matches(event) ||
                !eventRepo.isEventVisibleToUser(event) || muteRepo?.isBlocked(event.pubkey) == true ||
                muteRepo?.isEventMuted(event) == true) return
            if (activeFilter == SearchFilter.PEOPLE) {
                if (event.kind != 0) return
                val profile = ProfileData.fromEvent(event) ?: return
                val previous = profiles[event.pubkey]
                if (previous != null && previous.updatedAt > profile.updatedAt) return
                eventRepo.cacheEvent(event)
                profiles[event.pubkey] = profile
                _users.value = if (direct) profiles.values.toList() else rankProfileSearchResults(profiles.values, trimmed)
            } else {
                if (event.kind in listOf(4, 13, 14, 1059, 1060)) return
                if (!direct && (event.kind !in listOf(1, Nip23.KIND_LONG_FORM) ||
                    (authorPubkey != null && authorPubkey != event.pubkey) || !matchesSearchText(event, trimmed))) return
                val key = if (event.kind in 30000..39999) "${event.kind}:${event.pubkey}:${Nip23.dTag(event)}"
                    else if (target is SearchTarget.Address) "${event.kind}:${event.pubkey}" else event.id
                val previous = events[key]
                if (previous != null && !Nip01EventOrder.isNewer(event, previous)) return
                if (events.size >= 200 && previous == null) return
                eventRepo.cacheEvent(event)
                events[key] = event
                _notes.value = events.values.sortedWith(compareByDescending<NostrEvent> { it.created_at }.thenBy { it.id })
            }
        }

        searchJob = viewModelScope.launch {
            if (parsed is SearchTarget.Nip05) {
                val key = Nip05SearchResolver.resolve(parsed)
                if (generation != searchGeneration) return@launch
                if (key == null) {
                    _searchIssue.value = SearchIssue.INCOMPLETE
                    _isSearching.value = false
                    return@launch
                }
                target = SearchTarget.Profile(key, emptyList())
            }
            val resolved = target
            val request = ClientMessage.req(activeSubId, resolved.filter() ?: textFilter)
            val author = when (resolved) {
                is SearchTarget.Profile -> resolved.pubkey
                is SearchTarget.Event -> resolved.author
                is SearchTarget.Address -> resolved.author
                else -> null
            }
            var discoveredRevision: NostrEvent? = null
            val eventJob = launch(start = CoroutineStart.UNDISPATCHED) {
                relayPool.relayEvents.collect { received ->
                    if (received.subscriptionId == activeSubId) accept(received.event)
                    else if (received.subscriptionId == discoveryId && generation == searchGeneration &&
                        received.event.kind == 10002 && received.event.pubkey == author) {
                        val previous = discoveredRevision
                        if (previous == null || Nip01EventOrder.isNewer(received.event, previous)) {
                            discoveredRevision = received.event
                            eventRepo.cacheEvent(received.event)
                            val newRelays = received.event.tags.filter { it.size >= 2 && it[0] == "r" && (it.size == 2 || it[2] == "write") }
                                .mapNotNull { safeHint(it[1]) }.distinct().take(6)
                            for (url in newRelays) {
                                if (sent.size >= 24) break
                                if (url !in sent && relayPool.sendToRelayOrEphemeral(url, request)) sent.add(url)
                            }
                        }
                    }
                }
            }
            val eoseJob = launch(start = CoroutineStart.UNDISPATCHED) {
                relayPool.relayEoseSignals.collect { signal ->
                    if (signal.subscriptionId == activeSubId) eose.add(signal.relayUrl.trimEnd('/'))
                    if (signal.subscriptionId == discoveryId) discoveryEose.add(signal.relayUrl.trimEnd('/'))
                }
            }
            var engagement = false
            try {
                val hints = when (resolved) {
                    is SearchTarget.Profile -> resolved.relays
                    is SearchTarget.Event -> resolved.relays
                    is SearchTarget.Address -> resolved.relays
                    else -> emptyList()
                }
                val nip65 = withContext(Dispatchers.IO) {
                    author?.let { eventRepo.getCachedEventsByAuthorAndKinds(it, setOf(10002), 1).firstOrNull() }
                        ?.tags?.filter { it.size >= 2 && it[0] == "r" && (it.size == 2 || it[2] == "write") }
                        ?.map { it[1] }.orEmpty()
                }
                val relays = if (direct) {
                    (hints + nip65).mapNotNull(::safeHint).distinct().take(6) +
                        relayPool.getReadRelayUrls().take(8) + selectedSearchRelays().take(4)
                } else selectedSearchRelays()
                relays.distinctBy { it.trimEnd('/') }.forEach { url ->
                    if (relayPool.sendToRelayOrEphemeral(url, request)) sent.add(url.trimEnd('/'))
                }

                if (direct && author != null && nip65.isEmpty()) {
                    val discovery = ClientMessage.req(discoveryId, Filter(kinds = listOf(10002), authors = listOf(author), limit = 1))
                    (RelayConfig.DEFAULT_INDEXER_RELAYS.take(3) + relayPool.getReadRelayUrls().take(3)).distinctBy { it.trimEnd('/') }.forEach { url ->
                        if (relayPool.sendToRelayOrEphemeral(url, discovery)) discoverySent.add(url.trimEnd('/'))
                    }
                }
                val localJob = launch {
                    when (resolved) {
                        is SearchTarget.Profile -> {
                            val local = withContext(Dispatchers.IO) {
                                eventRepo.getCachedEventsByAuthorAndKinds(resolved.pubkey, setOf(0), 1).firstOrNull()
                            }
                            local?.let(::accept)
                            if (generation == searchGeneration && profiles.isEmpty() && muteRepo?.isBlocked(resolved.pubkey) != true) {
                                eventRepo.getProfileData(resolved.pubkey)?.let {
                                    profiles[it.pubkey] = it
                                    _users.value = profiles.values.toList()
                                }
                            }
                        }
                        is SearchTarget.Event -> withContext(Dispatchers.IO) { eventRepo.getEvent(resolved.id) }?.let(::accept)
                        is SearchTarget.Address -> withContext(Dispatchers.IO) { eventRepo.searchAddress(resolved) }?.let(::accept)
                        is SearchTarget.Text -> if (activeFilter == SearchFilter.PEOPLE) {
                            val local = withContext(Dispatchers.IO) { eventRepo.searchProfiles(trimmed, limit = 50) }
                            if (generation == searchGeneration) {
                                local.filter { muteRepo?.isBlocked(it.pubkey) != true }.forEach { if (it.pubkey !in profiles) profiles[it.pubkey] = it }
                                _users.value = rankProfileSearchResults(profiles.values, trimmed)
                            }
                        } else {
                            withContext(Dispatchers.IO) { eventRepo.searchNotes(trimmed, 100, authorPubkey) }.forEach(::accept)
                        }
                        SearchTarget.Invalid, is SearchTarget.Nip05 -> Unit
                    }
                }
                val apiJob = if (!direct) launch {
                    val kinds = if (activeFilter == SearchFilter.PEOPLE) listOf(0) else listOf(1, Nip23.KIND_LONG_FORM)
                    kinds.forEach { kind ->
                        try {
                            val response = NostrWineApiClient.search(query = trimmed, kind = kind, pubkey = if (kind == 0) null else authorPubkey, limit = 50)
                            withContext(Dispatchers.Default) { response.filter { runCatching { it.verifySignature() }.getOrDefault(false) } }.forEach(::accept)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            Log.w("SearchVM", "REST search unavailable; retaining local and relay results")
                        }
                    }
                } else null
                val deadline = android.os.SystemClock.elapsedRealtime() + 12000L
                while (android.os.SystemClock.elapsedRealtime() < deadline &&
                    (!eose.containsAll(sent) || !discoveryEose.containsAll(discoverySent) || !localJob.isCompleted || apiJob?.isCompleted == false)) delay(150)
                if (generation == searchGeneration && (sent.isEmpty() || !eose.containsAll(sent) || !discoveryEose.containsAll(discoverySent) || apiJob?.isCompleted == false)) _searchIssue.value = SearchIssue.INCOMPLETE
                apiJob?.cancel()
                localJob.join()
                if (generation == searchGeneration && activeFilter == SearchFilter.NOTES && events.isNotEmpty()) {
                    engagement = true
                    relayPool.sendToReadRelays(ClientMessage.req(activeMetricsId, Filter(kinds = listOf(7, 6, 9735),
                        eTags = events.values.map { it.id }.take(100), limit = 500)))
                    _isSearching.value = false
                    delay(1500)
                }
            } finally {
                if (generation == searchGeneration) _isSearching.value = false
                relayPool.closeOnAllRelays(activeSubId)
                if (discoverySent.isNotEmpty()) relayPool.closeOnAllRelays(discoveryId)
                if (engagement) relayPool.closeOnAllRelays(activeMetricsId)
                eventJob.cancel()
                eoseJob.cancel()
            }
        }
    }

    fun clear() {
        searchGeneration++
        autoSearchJob?.cancel()
        autoSearchJob = null
        searchJob?.cancel()
        authorSearchJob?.cancel()
        relayPool?.let { closeSubscriptions(it) }
        _query.value = ""
        _searchIssue.value = null
        _users.value = emptyList()
        _notes.value = emptyList()
        _isSearching.value = false
        _authorFilter.value = null
        _authorSearchResults.value = emptyList()
        _isAuthorSearching.value = false
    }

    companion object {
        const val DEFAULT_SEARCH_RELAY = RelayConfig.DITTO_RELAY_URL
    }

    private fun closeSubscriptions(relayPool: RelayPool) {
        relayPool.closeOnAllRelays(userSubId)
        relayPool.closeOnAllRelays(noteSubId)
        relayPool.closeOnAllRelays(authorSubId)
        relayPool.closeOnAllRelays(metricsSubId)
    }
}
