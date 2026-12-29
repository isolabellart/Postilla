package com.darkwisp.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.darkwisp.app.nostr.ClientMessage
import com.darkwisp.app.nostr.Filter
import com.darkwisp.app.nostr.Nip10
import com.darkwisp.app.nostr.Nip22
import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.repo.ZapTarget
import com.darkwisp.app.relay.OutboxRouter
import com.darkwisp.app.relay.RelayPool
import com.darkwisp.app.relay.RelayScoreBoard
import com.darkwisp.app.repo.EventRepository
import com.darkwisp.app.repo.ExtendedNetworkCache
import com.darkwisp.app.repo.MuteRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CompletableDeferred
import com.darkwisp.app.nostr.Nip23
import com.darkwisp.app.nostr.Stories
import com.darkwisp.app.normalizeHashtag
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal val hashtagKinds = listOf(1, 20, 21, 22, Nip23.KIND_LONG_FORM)

internal fun hashtagVariants(tags: List<String>): List<String> =
    tags.mapNotNull(::normalizeHashtag).flatMap { tag ->
        listOf(tag, tag.lowercase(), tag.uppercase(), tag.lowercase().replaceFirstChar { it.titlecase() })
    }.distinct()

internal fun filterVisibleHashtagEvents(
    events: Iterable<NostrEvent>,
    isVisibleToUser: (NostrEvent) -> Boolean
): List<NostrEvent> =
    events.asSequence()
        .filter { it.kind in hashtagKinds && !Stories.isStoryEvent(it) && isVisibleToUser(it) }
        .sortedWith(compareByDescending<NostrEvent> { it.created_at }.thenBy { it.id })
        .distinctBy { if (it.kind == Nip23.KIND_LONG_FORM) Nip22.addressableRootTag(it) else it.id }
        .toList()

class HashtagFeedViewModel(app: Application) : AndroidViewModel(app) {
    private val _notes = MutableStateFlow<List<NostrEvent>>(emptyList())
    val notes: StateFlow<List<NostrEvent>> = _notes

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _hashtag = MutableStateFlow("")
    val hashtag: StateFlow<String> = _hashtag

    private val _setName = MutableStateFlow<String?>(null)
    val setName: StateFlow<String?> = _setName

    private var relayPoolRef: RelayPool? = null
    private var eventRepoRef: EventRepository? = null
    private var outboxRouterRef: OutboxRouter? = null
    private var relayScoreBoardRef: RelayScoreBoard? = null
    private var loadJob: Job? = null
    private var visibilityObserverJob: Job? = null
    private val activeSubIds = mutableListOf<String>()
    private val allNotes = mutableListOf<NostrEvent>()
    private var loadCounter = 0
    private var query = emptyList<String>()
    private val seenIds = mutableSetOf<String>()
    private val cursors = linkedMapOf<String, Long?>()
    private var page = 0
    // A previous hashtag destination can remain on the navigation back stack.
    // Its subscriptions must never collide with those of the new destination.
    private val subscriptionScope = java.util.UUID.randomUUID().toString().take(16)
    private var noteSub = "hashtag-notes-$subscriptionScope-0"
    private var engagePrefix = "hashtag-engage-$subscriptionScope-0"

    fun loadHashtag(
        tag: String,
        relayPool: RelayPool,
        eventRepo: EventRepository,
        muteRepo: MuteRepository? = null,
        outboxRouter: OutboxRouter? = null,
        relayScoreBoard: RelayScoreBoard? = null
    ) {
        _setName.value = null
        loadTags(listOf(tag), tag, relayPool, eventRepo, muteRepo, outboxRouter, relayScoreBoard)
    }

    fun loadHashtags(
        tags: List<String>,
        name: String,
        relayPool: RelayPool,
        eventRepo: EventRepository,
        muteRepo: MuteRepository? = null,
        outboxRouter: OutboxRouter? = null,
        relayScoreBoard: RelayScoreBoard? = null
    ) {
        _setName.value = name
        loadTags(tags, tags.firstOrNull() ?: "", relayPool, eventRepo, muteRepo, outboxRouter, relayScoreBoard)
    }

    private fun loadTags(
        tags: List<String>,
        displayTag: String,
        relayPool: RelayPool,
        eventRepo: EventRepository,
        muteRepo: MuteRepository? = null,
        outboxRouter: OutboxRouter? = null,
        relayScoreBoard: RelayScoreBoard? = null
    ) {
        if (tags.isEmpty()) return

        loadJob?.cancel()
        relayPoolRef?.let { closeAllSubs(it) }

        _hashtag.value = displayTag
        _notes.value = emptyList()
        allNotes.clear()
        _isLoading.value = true
        relayPoolRef = relayPool
        eventRepoRef = eventRepo
        outboxRouterRef = outboxRouter
        relayScoreBoardRef = relayScoreBoard

        visibilityObserverJob?.cancel()
        val effectiveMuteRepo = muteRepo ?: eventRepo.muteRepo
        val blockedPubkeys = effectiveMuteRepo?.blockedPubkeys ?: flowOf<Set<String>>(emptySet())
        val mutedWords = effectiveMuteRepo?.mutedWords ?: flowOf<Set<String>>(emptySet())
        val mutedThreads = effectiveMuteRepo?.mutedThreads ?: flowOf<Set<String>>(emptySet())
        val wotEnabled = eventRepo.safetyPrefs?.wotFilterEnabled ?: flowOf(false)
        val networkSnapshot = eventRepo.extendedNetworkRepo?.cachedNetwork
            ?: flowOf<ExtendedNetworkCache?>(null)
        visibilityObserverJob = combine(
            blockedPubkeys,
            mutedWords,
            mutedThreads,
            wotEnabled,
            networkSnapshot
        ) { _, _, _, _, _ ->
            publishVisibleNotes(eventRepo)
        }.launchIn(viewModelScope)

        loadCounter++
        noteSub = "hashtag-notes-$subscriptionScope-$loadCounter"
        engagePrefix = "hashtag-engage-$subscriptionScope-$loadCounter"

        query = hashtagVariants(tags)
        cursors.clear()
        seenIds.clear()
        page = 0
        (listOf(SearchViewModel.DEFAULT_SEARCH_RELAY) + relayPool.getReadRelayUrls())
            .distinct().forEach { cursors[it] = null }
        fetchPage(relayPool, eventRepo)
    }

    fun loadMore() {
        if (_isLoading.value || cursors.isEmpty()) return
        fetchPage(relayPoolRef ?: return, eventRepoRef ?: return)
    }

    private fun fetchPage(pool: RelayPool, repo: EventRepository) {
        loadJob?.cancel()
        closeAllSubs(pool)
        if (query.isEmpty()) {
            _isLoading.value = false
            return
        }
        _isLoading.value = true
        page++
        val pageId = "$noteSub-$page"
        val targets = cursors.keys.mapIndexed { i, url -> "$pageId-$i" to url }.toMap()
        val filters = query.map { it.lowercase() }.toSet()
        val prefix = "$engagePrefix-$page-"
        loadJob = viewModelScope.launch {
            val remaining = targets.keys.toMutableSet()
            val done = CompletableDeferred<Unit>()
            val oldest = mutableMapOf<String, Long>()
            val completed = mutableSetOf<String>()
            val eose = launch(start = CoroutineStart.UNDISPATCHED) {
                pool.relayEoseSignals.collect { signal ->
                    if (targets[signal.subscriptionId] == signal.relayUrl) {
                        completed.add(signal.relayUrl)
                        remaining.remove(signal.subscriptionId)
                        if (remaining.isEmpty()) done.complete(Unit)
                    }
                }
            }
            var dirty = false
            val events = launch(start = CoroutineStart.UNDISPATCHED) {
                pool.relayEvents.collect { (event, url, sub) ->
                    if (targets[sub] == url) {
                        if (event.kind !in hashtagKinds || event.created_at <= 0 ||
                            event.created_at > (cursors[url] ?: Long.MAX_VALUE) ||
                            event.tags.none { it.size > 1 && it[0] == "t" && it[1].lowercase() in filters }
                        ) return@collect
                        oldest[url] = minOf(oldest[url] ?: Long.MAX_VALUE, event.created_at)
                        if (seenIds.add(event.id) && !Stories.isStoryEvent(event)) {
                            allNotes.add(event)
                            dirty = true
                        }
                    } else if (sub.startsWith(prefix)) {
                        when (event.kind) {
                            5, 6, 7, 1018 -> repo.addEvent(event)
                            1, Nip22.KIND_COMMENT -> Nip10.getReplyTarget(event)?.let { repo.addReplyCount(it, event.id) }
                        }
                    }
                }
            }
            val refresh = launch {
                while (true) {
                    delay(150)
                    if (dirty) {
                        dirty = false
                        publishVisibleNotes(repo)
                    }
                }
            }
            targets.forEach { (id, url) ->
                activeSubIds.add(id)
                val filter = Filter(kinds = hashtagKinds, tTags = query, until = cursors[url], limit = 100)
                if (!pool.sendToRelayOrEphemeral(url, ClientMessage.req(id, filter))) remaining.remove(id)
            }
            if (remaining.isNotEmpty()) withTimeoutOrNull(6_000L) { done.await() }
            delay(200)
            eose.cancel()
            refresh.cancel()
            targets.forEach { (id, url) ->
                pool.closeOnAllRelays(id)
                activeSubIds.remove(id)
                val boundary = oldest[url]
                if (boundary != null) cursors[url] = boundary - 1
                else if (url in completed) cursors.remove(url)
            }
            publishVisibleNotes(repo)
            _isLoading.value = false
            subscribeEngagement(pool, repo, prefix)
            delay(10_000L)
            closeAllSubs(pool)
            events.cancel()
        }
    }

    private fun publishVisibleNotes(eventRepo: EventRepository) {
        val visible = filterVisibleHashtagEvents(allNotes, eventRepo::isEventVisibleToUser)
        val previousIds = _notes.value.mapTo(HashSet()) { it.id }
        visible.filter { it.id !in previousIds }.forEach { event ->
            eventRepo.cacheEvent(event)
            eventRepo.requestProfileIfMissing(event.pubkey)
        }
        _notes.value = visible
    }

    private fun subscribeEngagement(relayPool: RelayPool, eventRepo: EventRepository, engagePrefix: String) {
        val notes = _notes.value
        if (notes.isEmpty()) return

        val router = outboxRouterRef
        if (router != null) {
            val eventsByAuthor = mutableMapOf<String, MutableList<String>>()
            for (note in notes) {
                eventsByAuthor.getOrPut(note.pubkey) { mutableListOf() }.add(note.id)
            }
            val safetyNet = relayScoreBoardRef?.getScoredRelays()?.take(5)?.map { it.url } ?: emptyList()
            router.subscribeEngagementByAuthors(engagePrefix, eventsByAuthor, activeSubIds, safetyNet, articles = ZapTarget.articles(notes))
        } else {
            // Fallback: query search relay directly
            val eventIds = notes.map { it.id }.distinct()
            eventIds.chunked(50).forEachIndexed { index, batch ->
                val subId = if (index == 0) engagePrefix else "$engagePrefix-$index"
                activeSubIds.add(subId)
                val filter = com.darkwisp.app.relay.OutboxRouter.engagementFilters(batch, null, ZapTarget.articles(notes))
                relayPool.sendToRelayOrEphemeral(SearchViewModel.DEFAULT_SEARCH_RELAY, ClientMessage.req(subId, filter))
            }
        }
    }

    private fun closeAllSubs(relayPool: RelayPool) {
        for (subId in activeSubIds) {
            relayPool.closeOnAllRelays(subId)
        }
        activeSubIds.clear()
    }

    override fun onCleared() {
        super.onCleared()
        loadJob?.cancel()
        visibilityObserverJob?.cancel()
        relayPoolRef?.let { closeAllSubs(it) }
    }
}
