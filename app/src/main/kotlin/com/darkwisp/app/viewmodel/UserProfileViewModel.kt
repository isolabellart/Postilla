package com.darkwisp.app.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.darkwisp.app.nostr.ClientMessage
import com.darkwisp.app.nostr.Filter
import com.darkwisp.app.nostr.Nip02
import com.darkwisp.app.nostr.Nip09
import com.darkwisp.app.nostr.Nip10
import com.darkwisp.app.nostr.Nip22
import com.darkwisp.app.nostr.Nip71
import com.darkwisp.app.nostr.Nip23
import com.darkwisp.app.nostr.Nip51
import com.darkwisp.app.nostr.Nip65
import com.darkwisp.app.nostr.NipA3
import com.darkwisp.app.nostr.LocalSigner
import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.repo.ZapTarget
import com.darkwisp.app.nostr.NostrSigner
import com.darkwisp.app.nostr.ProfileData
import com.darkwisp.app.relay.OutboxRouter
import com.darkwisp.app.relay.RelayConfig
import com.darkwisp.app.relay.RelayPool
import com.darkwisp.app.repo.ContactRepository
import com.darkwisp.app.repo.EventRepository
import com.darkwisp.app.repo.DiscoveryState
import com.darkwisp.app.repo.ExtendedNetworkRepository
import com.darkwisp.app.repo.KeyRepository
import com.darkwisp.app.repo.PaymentTargetRepository
import com.darkwisp.app.repo.RelayHintStore
import com.darkwisp.app.repo.RelayListRepository
import com.darkwisp.app.relay.SubscriptionManager
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class UserProfileViewModel(app: Application) : AndroidViewModel(app) {
    private val keyRepo = KeyRepository(app)

    private val _profile = MutableStateFlow<ProfileData?>(null)
    val profile: StateFlow<ProfileData?> = _profile

    private val _isFollowing = MutableStateFlow(false)
    val isFollowing: StateFlow<Boolean> = _isFollowing

    private val _rootNotes = MutableStateFlow<List<NostrEvent>>(emptyList())
    val rootNotes: StateFlow<List<NostrEvent>> = _rootNotes

    private val _replies = MutableStateFlow<List<NostrEvent>>(emptyList())
    val replies: StateFlow<List<NostrEvent>> = _replies

    // Track which root notes are reposts: inner event id -> reposter pubkey
    private val _repostAuthors = mutableMapOf<String, String>()
    val repostAuthors: Map<String, String> get() = _repostAuthors

    // Track each profile repost event so NIP-09 can remove the correct embedded note.
    private val _repostSortTime = mutableMapOf<String, Long>()
    private val _repostEventIdsByTarget = mutableMapOf<String, MutableSet<String>>()
    private val _repostEventTargets = mutableMapOf<String, String>()
    private val _repostEventTimes = mutableMapOf<String, MutableMap<String, Long>>()
    private val _deletedRepostEventIds = mutableSetOf<String>()

    private val _followList = MutableStateFlow<List<Nip02.FollowEntry>>(emptyList())
    val followList: StateFlow<List<Nip02.FollowEntry>> = _followList

    private val _relayList = MutableStateFlow<List<RelayConfig>>(emptyList())
    val relayList: StateFlow<List<RelayConfig>> = _relayList

    private val _paymentTargets = MutableStateFlow<List<NipA3.PaymentTarget>>(emptyList())
    val paymentTargets: StateFlow<List<NipA3.PaymentTarget>> = _paymentTargets

    private val _pinnedNoteIds = MutableStateFlow<Set<String>>(emptySet())
    val pinnedNoteIds: StateFlow<Set<String>> = _pinnedNoteIds

    private val _relayHints = MutableStateFlow<Set<String>>(emptySet())
    val relayHints: StateFlow<Set<String>> = _relayHints

    private val _followedBy = MutableStateFlow<List<String>>(emptyList())
    val followedBy: StateFlow<List<String>> = _followedBy

    private val _followProfileVersion = MutableStateFlow(0)
    val followProfileVersion: StateFlow<Int> = _followProfileVersion

    private val _followers = MutableStateFlow<List<ProfileData>>(emptyList())
    val followers: StateFlow<List<ProfileData>> = _followers

    private val _followersLoading = MutableStateFlow(false)
    val followersLoading: StateFlow<Boolean> = _followersLoading

    private val _galleryPosts = MutableStateFlow<List<NostrEvent>>(emptyList())
    val galleryPosts: StateFlow<List<NostrEvent>> = _galleryPosts



    private var targetPubkey: String = ""
    private var eventRepoRef: EventRepository? = null
    private var relayPoolRef: RelayPool? = null
    private var outboxRouterRef: OutboxRouter? = null
    private var subManagerRef: SubscriptionManager? = null
    private var relayHintStoreRef: RelayHintStore? = null
    private var paymentTargetRepoRef: PaymentTargetRepository? = null
    private val activeEngagementSubIds = mutableListOf<String>()
    private val activeFollowProfileSubIds = mutableListOf<String>()
    private var topRelayUrls: List<String> = emptyList()

    private var extendedNetworkRepoRef: ExtendedNetworkRepository? = null
    private val _articlesLoading = MutableStateFlow(false)
    val articlesLoading: StateFlow<Boolean> = _articlesLoading
    private var isLoadingMoreNotes = false
    private var profileEventsJob: Job? = null
    private var initialHistoryJob: Job? = null
    private var historyJob: Job? = null
    private var historyGeneration = 0
    private var historySequence = 0
    private var relayListRepoRef: RelayListRepository? = null
    private val noteHistory = mutableMapOf<String, ProfileHistoryCursor>()
    private val articleHistory = mutableMapOf<String, ProfileHistoryCursor>()
    private var isLoadingMoreReplies = false
    private var profileFollowersGen = 0
    private var profileFollowersJob: Job? = null
    // Track oldest event timestamps from the target user (kind 1/6) for pagination.
    // rootNotes contains repost inner events with different authors/timestamps,
    // so we track the user's own event timestamps separately.
    private var oldestReplyTimestamp: Long = Long.MAX_VALUE
    private var latestProfileTimestamp: Long = 0
    private var latestFollowListTimestamp: Long = 0
    private var latestRelayListTimestamp: Long = 0
    private val pinListRevisionTracker = PinListRevisionTracker()

    companion object {
        private val SUB_IDS = setOf("userprofile", "userposts", "userarticles", "usergallery", "userfollows", "userrelays", "userpins", "userpaytargets", "followprofiles")
        private val PROFILE_CACHE_KINDS = setOf(
            1, 6, 20, 21, 22, Nip71.KIND_VIDEO_ADDRESSABLE_HORIZONTAL,
            Nip71.KIND_VIDEO_ADDRESSABLE_VERTICAL, 1068, 6969, Nip22.KIND_COMMENT, 30023
        )
    }

    /** Replace a revised NIP-71 addressable video in the live profile collections. */
    fun updateAddressableVideo(event: NostrEvent) {
        if (!Nip71.isAddressableVideo(event)) return
        val dTag = Nip71.getDTag(event)?.takeIf { it.isNotBlank() } ?: return

        val updatedRoots = Nip71.onlyLatestAddressableVideoRevisions(_rootNotes.value + event)
        _rootNotes.value = updatedRoots.sortedByDescending { it.created_at }

        val updatedGallery = Nip71.onlyLatestAddressableVideoRevisions(_galleryPosts.value + event)
        _galleryPosts.value = updatedGallery.sortedByDescending { it.created_at }
    }

    fun loadProfile(
        pubkey: String,
        eventRepo: EventRepository,
        contactRepo: ContactRepository,
        relayPool: RelayPool,
        outboxRouter: OutboxRouter? = null,
        relayListRepo: RelayListRepository? = null,
        subManager: SubscriptionManager? = null,
        topRelayUrls: List<String> = emptyList(),
        relayHintStore: RelayHintStore? = null,
        extendedNetworkRepo: ExtendedNetworkRepository? = null,
        paymentTargetRepo: PaymentTargetRepository? = null
    ) {
        profileEventsJob?.cancel()
        initialHistoryJob?.cancel()
        historyJob?.cancel()
        historyGeneration++
        _articlesLoading.value = true
        noteHistory.clear()
        articleHistory.clear()
        isLoadingMoreNotes = false
        isLoadingMoreReplies = false
        relayListRepoRef = relayListRepo
        targetPubkey = pubkey
        _repostAuthors.clear()
        _repostSortTime.clear()
        _repostEventIdsByTarget.clear()
        _repostEventTargets.clear()
        _repostEventTimes.clear()
        _deletedRepostEventIds.clear()
        eventRepoRef = eventRepo
        relayPoolRef = relayPool
        outboxRouterRef = outboxRouter
        subManagerRef = subManager
        relayHintStoreRef = relayHintStore
        this.topRelayUrls = topRelayUrls
        oldestReplyTimestamp = Long.MAX_VALUE
        latestProfileTimestamp = 0
        latestFollowListTimestamp = 0
        latestRelayListTimestamp = 0
        pinListRevisionTracker.reset()
        _rootNotes.value = emptyList()
        _replies.value = emptyList()
        _followers.value = emptyList()
        _followersLoading.value = false
        _galleryPosts.value = emptyList()
        _profile.value = eventRepo.getProfileData(pubkey)
        paymentTargetRepoRef = paymentTargetRepo
        _paymentTargets.value = paymentTargetRepo?.getTargets(pubkey) ?: emptyList()
        _relayHints.value = relayHintStore?.getHints(pubkey) ?: emptySet()
        _isFollowing.value = contactRepo.isFollowing(pubkey)
        // Paint the profile from local history immediately; relay responses will merge into it.
        viewModelScope.launch(Dispatchers.IO) {
            val cachedEvents = eventRepo.getCachedEventsByAuthorAndKinds(
                pubkey = pubkey,
                kinds = PROFILE_CACHE_KINDS - 30023,
                limit = 200
            ) + eventRepo.getCachedEventsByAuthorAndKinds(pubkey, setOf(30023), 100)
            withContext(Dispatchers.Main.immediate) {
                if (targetPubkey == pubkey && cachedEvents.isNotEmpty()) {
                    seedProfileFromCache(cachedEvents, eventRepo)
                }
            }
        }
        extendedNetworkRepoRef = extendedNetworkRepo
        _followedBy.value = extendedNetworkRepo?.getFollowedBy(pubkey)?.toList() ?: emptyList()
        Log.d("UserProfileVM", "loadProfile: followedBy=${_followedBy.value.size} for $pubkey, discoveryState=${extendedNetworkRepo?.discoveryState?.value}")

        // If social graph is still being computed, re-query when discovery completes
        if (_followedBy.value.isEmpty() && extendedNetworkRepo != null) {
            viewModelScope.launch {
                extendedNetworkRepo.discoveryState.first { it is DiscoveryState.Complete || it is DiscoveryState.Failed }
                val result = extendedNetworkRepo.getFollowedBy(pubkey).toList()
                Log.d("UserProfileVM", "Discovery finished, followedBy=${result.size} for $pubkey")
                _followedBy.value = result
            }
        }

        // Close any prior subs (e.g. re-subscribe after relay list discovery)
        closeAllSubs(relayPool)

        // Request relay list for this user
        outboxRouter?.requestMissingRelayLists(listOf(pubkey))

        // Request fresh profile, posts, follow list, and relay list
        val profileFilter = Filter(kinds = listOf(0), authors = listOf(pubkey), limit = 1)
        val postsFilter = Filter(
            kinds = listOf(
                1, Nip22.KIND_COMMENT, 5, 6, 1068, 6969, 20, 21, 22,
                Nip71.KIND_VIDEO_ADDRESSABLE_HORIZONTAL, Nip71.KIND_VIDEO_ADDRESSABLE_VERTICAL
            ),
            authors = listOf(pubkey),
            limit = 50
        )
        val articlesFilter = Filter(kinds = listOf(30023), authors = listOf(pubkey), limit = 50)
        // Gallery posts can be old and curated — fetch separately with no since filter, higher limit
        val galleryFilter = Filter(
            kinds = listOf(
                20, 21, 22, Nip71.KIND_VIDEO_ADDRESSABLE_HORIZONTAL, Nip71.KIND_VIDEO_ADDRESSABLE_VERTICAL
            ),
            authors = listOf(pubkey),
            limit = 100
        )
        val followFilter = Filter(kinds = listOf(3), authors = listOf(pubkey), limit = 1)
        val relayFilter = Filter(kinds = listOf(10002), authors = listOf(pubkey), limit = 1)
        val pinFilter = Filter(kinds = listOf(10001), authors = listOf(pubkey), limit = 1)
        val payTargetsFilter = Filter(kinds = listOf(NipA3.KIND), authors = listOf(pubkey), limit = 1)

        // After posts EOSE, subscribe for engagement data
        if (subManager != null) {
            viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
                withTimeoutOrNull(15_000) {
                    relayPool.eoseSignals.first { it == "userposts" }
                }
                subscribeEngagementForProfile(relayPool)
            }
        }

        val initialPages = mutableMapOf<Pair<String, String>, MutableMap<String, Long>>()
        initialHistoryJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            launch(start = CoroutineStart.UNDISPATCHED) {
                withTimeoutOrNull(12_000) { relayPool.eoseSignals.first { it == "userarticles" } }
                if (!isLoadingMoreNotes) _articlesLoading.value = false
            }
            relayPool.relayEoseSignals.collect { signal ->
                val cursors = when (signal.subscriptionId) {
                    "userposts" -> noteHistory
                    "userarticles" -> articleHistory
                    else -> return@collect
                }
                val url = signal.relayUrl.trimEnd('/')
                val page = initialPages.remove(signal.subscriptionId to url).orEmpty()
                if (url !in cursors && page.isNotEmpty()) cursors[url] = ProfileHistoryCursor().advance(page.values)
            }
        }
        profileEventsJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            relayPool.relayEvents.collect { (event, relayUrl, subscriptionId) ->
                if (event.pubkey == pubkey && subscriptionId in setOf("userposts", "userarticles")) {
                    val key = subscriptionId to relayUrl.trimEnd('/')
                    val page = initialPages.getOrPut(key) { linkedMapOf() }
                    if (page.size < 100) page[event.id] = event.created_at
                }
                // Track relay hints for all events we see
                relayHintStore?.addAuthorRelay(event.pubkey, relayUrl)
                relayHintStore?.extractHintsFromTags(event)
                // Refresh hints for the profile being viewed
                if (event.pubkey == pubkey) {
                    _relayHints.value = relayHintStore?.getHints(pubkey) ?: emptySet()
                }
                // Only process events from our own subscriptions
                if (subscriptionId !in SUB_IDS && !subscriptionId.startsWith("followprofiles") && !subscriptionId.startsWith("user-engage") && !subscriptionId.startsWith("userposts-more-") && !subscriptionId.startsWith("userarticles-more-") && subscriptionId != "userreplies-more") return@collect
                if (event.id in _deletedRepostEventIds) return@collect

                // Route engagement events — reactions, zaps, reply counts
                if (subscriptionId.startsWith("user-engage")) {
                    when (event.kind) {
                        7 -> eventRepo.addEvent(event)
                        1, Nip22.KIND_COMMENT -> {
                            val coordinate = Nip22.longFormRootCoordinate(event)
                            if (coordinate != null) {
                                _rootNotes.value.firstOrNull { it.kind == 30023 &&
                                    Nip22.addressableRootTag(it) == coordinate }?.let { root ->
                                    eventRepo.cacheEvent(event)
                                    eventRepo.addReplyCount(root.id, event.id)
                                }
                            }
                            val parentId = Nip10.getReplyTarget(event)
                            if (parentId != null) eventRepo.addReplyCount(parentId, event.id)
                        }
                    }
                    return@collect
                }

                // MiaLuna stories (kind 1418, or labeled 20/22 from MiaLuna <= 0.25) are
                // only shown as stories: the profile shows a ring, never a grid tile.
                if (com.darkwisp.app.nostr.Stories.isStoryEvent(event)) {
                    eventRepo.addEvent(event)
                    return@collect
                }

                if (event.kind == 10002 && event.pubkey == pubkey) {
                    relayListRepo?.updateFromEvent(event)
                }
                if (event.kind == NipA3.KIND && event.pubkey == pubkey) {
                    paymentTargetRepoRef?.updateFromEvent(event)
                    _paymentTargets.value =
                        paymentTargetRepoRef?.getTargets(pubkey) ?: NipA3.parse(event)
                }
                if (event.pubkey == pubkey) {
                    if (!eventRepo.isEventVisibleToUser(event) && event.kind != 5) return@collect
                    when (event.kind) {
                        0 -> {
                            if (event.created_at > latestProfileTimestamp) {
                                latestProfileTimestamp = event.created_at
                                eventRepo.cacheEvent(event)
                                _profile.value = eventRepo.getProfileData(pubkey)
                            }
                        }
                        1, Nip22.KIND_COMMENT -> {
                            eventRepo.cacheEvent(event)
                            if (event.kind == Nip22.KIND_COMMENT || Nip10.getReplyTarget(event) != null) {
                                if (event.created_at < oldestReplyTimestamp) oldestReplyTimestamp = event.created_at
                                val current = _replies.value.toMutableList()
                                if (current.none { it.id == event.id }) {
                                    current.add(event)
                                    current.sortByDescending { it.created_at }
                                    _replies.value = current
                                }
                            } else {
                                val current = _rootNotes.value.toMutableList()
                                if (current.none { it.id == event.id }) {
                                    current.add(event)
                                    current.sortByDescending { _repostSortTime[it.id] ?: it.created_at }
                                    _rootNotes.value = current
                                }
                            }
                        }
                        30023, 1068, 6969 -> {
                            eventRepo.cacheEvent(event)
                            val current = _rootNotes.value.toMutableList()
                            addRootNoteToList(current, event)
                            _rootNotes.value = current
                        }
                        20, 21, 22, Nip71.KIND_VIDEO_ADDRESSABLE_HORIZONTAL, Nip71.KIND_VIDEO_ADDRESSABLE_VERTICAL -> {
                            eventRepo.cacheEvent(event)
                            // Add to gallery posts
                            val gallery = Nip71.onlyLatestAddressableVideoRevisions(_galleryPosts.value + event)
                            _galleryPosts.value = gallery.sortedByDescending { it.created_at }
                            // Also show in root notes feed; late older revisions are ignored.
                            val current = Nip71.onlyLatestAddressableVideoRevisions(_rootNotes.value + event)
                            _rootNotes.value = current.sortedByDescending { _repostSortTime[it.id] ?: it.created_at }
                        }
                        5 -> {
                            // Feed the deletion through the shared repository as well, so
                            // the timeline and repost counters reconcile with this profile.
                            eventRepo.addEvent(event)
                            val currentRoots = _rootNotes.value.toMutableList()
                            val currentReplies = _replies.value.toMutableList()
                            var rootsChanged = false
                            var repliesChanged = false

                            for (deletedId in Nip09.getDeletedEventIds(event)) {
                                _deletedRepostEventIds.add(deletedId)
                                val targetId = _repostEventTargets.remove(deletedId)
                                if (targetId != null) {
                                    val repostIds = _repostEventIdsByTarget[targetId]
                                    repostIds?.remove(deletedId)
                                    _repostEventTimes[targetId]?.remove(deletedId)
                                    if (repostIds.isNullOrEmpty()) {
                                        _repostEventIdsByTarget.remove(targetId)
                                        _repostEventTimes.remove(targetId)
                                        _repostAuthors.remove(targetId)
                                        _repostSortTime.remove(targetId)
                                        val original = currentRoots.firstOrNull { it.id == targetId }
                                            ?: eventRepo.getEvent(targetId)
                                        // If the embedded note was authored by this profile,
                                        // it remains a normal note after its repost is undone.
                                        if (original?.pubkey != pubkey) {
                                            if (currentRoots.removeAll { it.id == targetId }) rootsChanged = true
                                        }
                                    } else {
                                        _repostSortTime[targetId] =
                                            _repostEventTimes[targetId]?.values?.maxOrNull() ?: 0L
                                    }
                                    rootsChanged = true
                                } else {
                                    if (currentRoots.removeAll { it.id == deletedId }) rootsChanged = true
                                    if (currentReplies.removeAll { it.id == deletedId }) repliesChanged = true
                                }
                            }

                            if (rootsChanged) {
                                currentRoots.sortByDescending { _repostSortTime[it.id] ?: it.created_at }
                                _rootNotes.value = currentRoots
                            }
                            if (repliesChanged) _replies.value = currentReplies
                        }
                        6 -> {
                            if (event.id in _deletedRepostEventIds) return@collect
                            eventRepo.addEvent(event)
                            // Show the reposted event in profile's root notes and retain the
                            // wrapper IDs/timestamps so a later kind-5 deletion can undo it.
                            if (event.content.isNotBlank()) {
                                val inner = NostrEvent.parseVerifiedOrNull(event.content)
                                if (inner != null) {
                                    eventRepo.cacheEvent(inner)
                                    _repostEventTargets[event.id] = inner.id
                                    _repostEventIdsByTarget.getOrPut(inner.id) { mutableSetOf() }.add(event.id)
                                    val times = _repostEventTimes.getOrPut(inner.id) { mutableMapOf() }
                                    times[event.id] = event.created_at
                                    _repostAuthors[inner.id] = event.pubkey
                                    _repostSortTime[inner.id] = times.values.maxOrNull() ?: event.created_at
                                    val current = _rootNotes.value.toMutableList()
                                    current.removeAll { it.id == inner.id }
                                    current.add(inner)
                                    current.sortByDescending { _repostSortTime[it.id] ?: it.created_at }
                                    _rootNotes.value = current
                                }
                            }
                        }
                        3 -> {
                            if (event.created_at <= latestFollowListTimestamp) return@collect
                            latestFollowListTimestamp = event.created_at
                            val follows = Nip02.parseFollowList(event)
                            _followList.value = follows
                            // Request profiles for followed users we haven't cached
                            val uncached = follows
                                .map { it.pubkey }
                                .filter { eventRepo.getProfileData(it) == null }
                            if (uncached.isNotEmpty()) {
                                // Close any prior follow profile subs
                                for (subId in activeFollowProfileSubIds) relayPool.closeOnAllRelays(subId)
                                activeFollowProfileSubIds.clear()
                                // Chunk into batches to stay within relay filter limits
                                val batches = uncached.chunked(50)
                                batches.forEachIndexed { index, batch ->
                                    val subId = if (index == 0) "followprofiles" else "followprofiles-$index"
                                    activeFollowProfileSubIds.add(subId)
                                    val profileReq = Filter(
                                        kinds = listOf(0),
                                        authors = batch,
                                        limit = batch.size
                                    )
                                    relayPool.sendToAll(
                                        ClientMessage.req(subId, profileReq)
                                    )
                                }
                                // Close all followprofiles subs after EOSE or timeout
                                viewModelScope.launch {
                                    withTimeoutOrNull(15_000) {
                                        relayPool.eoseSignals.first { it == "followprofiles" }
                                    }
                                    for (subId in activeFollowProfileSubIds) {
                                        relayPool.closeOnAllRelays(subId)
                                    }
                                    activeFollowProfileSubIds.clear()
                                }
                            }
                        }
                        10001 -> {
                            if (pinListRevisionTracker.shouldAccept(event.created_at)) {
                                _pinnedNoteIds.value = Nip51.parsePinList(event)
                            }
                        }
                        10002 -> {
                            if (event.created_at <= latestRelayListTimestamp) return@collect
                            latestRelayListTimestamp = event.created_at
                            _relayList.value = Nip65.parseRelayList(event)
                            // Re-subscribe now that we know the user's write relays
                            outboxRouterRef?.let { router ->
                                // Close old subs before re-subscribing
                                relayPool.closeOnAllRelays("userposts")
                                relayPool.closeOnAllRelays("userarticles")
                                relayPool.closeOnAllRelays("userprofile")
                                relayPool.closeOnAllRelays("userfollows")
                                router.subscribeToUserWriteRelays("userposts", pubkey, postsFilter)
                                router.subscribeToUserWriteRelays("userarticles", pubkey, articlesFilter)
                                for (url in topRelayUrls) {
                                    relayPool.sendToRelayOrEphemeral(url, ClientMessage.req("userposts", postsFilter))
                                    relayPool.sendToRelayOrEphemeral(url, ClientMessage.req("userarticles", articlesFilter))
                                }
                                router.subscribeToUserWriteRelays("userprofile", pubkey, profileFilter)
                                router.subscribeToUserWriteRelays("userfollows", pubkey, followFilter)
                            }
                        }
                    }
                } else if (event.kind == 0) {
                    // Profile for a followed user
                    eventRepo.cacheEvent(event)
                    _followProfileVersion.value++
                }
            }
        }
        if (outboxRouter != null) {
            outboxRouter.subscribeToUserWriteRelays("userprofile", pubkey, profileFilter)
            outboxRouter.subscribeToUserWriteRelays("userposts", pubkey, postsFilter)
            outboxRouter.subscribeToUserWriteRelays("userarticles", pubkey, articlesFilter)
            outboxRouter.subscribeToUserWriteRelays("usergallery", pubkey, galleryFilter)
            outboxRouter.subscribeToUserWriteRelays("userfollows", pubkey, followFilter)
            outboxRouter.subscribeToUserWriteRelays("userrelays", pubkey, relayFilter)
            outboxRouter.subscribeToUserWriteRelays("userpins", pubkey, pinFilter)
            outboxRouter.subscribeToUserWriteRelays("userpaytargets", pubkey, payTargetsFilter)
        } else {
            relayPool.sendToAll(ClientMessage.req("userprofile", profileFilter))
            relayPool.sendToAll(ClientMessage.req("userposts", postsFilter))
            relayPool.sendToAll(ClientMessage.req("userarticles", articlesFilter))
            relayPool.sendToAll(ClientMessage.req("usergallery", galleryFilter))
            relayPool.sendToAll(ClientMessage.req("userfollows", followFilter))
            relayPool.sendToAll(ClientMessage.req("userrelays", relayFilter))
            relayPool.sendToAll(ClientMessage.req("userpins", pinFilter))
            relayPool.sendToAll(ClientMessage.req("userpaytargets", payTargetsFilter))
        }
        // Also query top scored relays as safety net
        for (url in topRelayUrls) {
            relayPool.sendToRelayOrEphemeral(url, ClientMessage.req("userposts", postsFilter))
            relayPool.sendToRelayOrEphemeral(url, ClientMessage.req("userarticles", articlesFilter))
            relayPool.sendToRelayOrEphemeral(url, ClientMessage.req("usergallery", galleryFilter))
            relayPool.sendToRelayOrEphemeral(url, ClientMessage.req("userprofile", profileFilter))
            relayPool.sendToRelayOrEphemeral(url, ClientMessage.req("userfollows", followFilter))
        }
    }

    private fun subscribeEngagementForProfile(relayPool: RelayPool) {
        for (subId in activeEngagementSubIds) relayPool.closeOnAllRelays(subId)
        activeEngagementSubIds.clear()

        val eventIds = (_rootNotes.value.map { it.id } +
            _replies.value.map { it.id }).distinct()
        if (eventIds.isEmpty()) return

        // Query address references separately. Combining #e and #a would require both.
        _rootNotes.value.filter { it.kind == 30023 }.map { Nip22.addressableRootTag(it) }
            .distinct().chunked(40).forEachIndexed { index, addresses ->
                val subId = "user-engage-articles-$index-${targetPubkey.take(12)}"
                activeEngagementSubIds.add(subId)
                val msg = ClientMessage.req(subId, listOf(
                    Filter(kinds = listOf(1, Nip22.KIND_COMMENT, 6, 7, 9735), aTags = addresses),
                    Filter(kinds = listOf(Nip22.KIND_COMMENT), bigATags = addresses)
                ))
                (relayPool.getReadRelayUrls() + topRelayUrls).distinct().forEach { url ->
                    relayPool.sendToRelayOrEphemeral(url, msg)
                }
            }

        // All events belong to targetPubkey — route to their inbox relays
        val router = outboxRouterRef
        if (router != null) {
            val eventsByAuthor = mapOf(targetPubkey to eventIds)
            router.subscribeEngagementByAuthors("user-engage", eventsByAuthor, activeEngagementSubIds, articles = ZapTarget.articles(_rootNotes.value))
        } else {
            // Fallback: no router available, use read relays
            eventIds.chunked(50).forEachIndexed { index, batch ->
                val subId = if (index == 0) "user-engage" else "user-engage-$index"
                activeEngagementSubIds.add(subId)
                val filters = listOf(
                    Filter(kinds = listOf(7), eTags = batch),
                    Filter(kinds = listOf(6), eTags = batch),
                    Filter(kinds = listOf(9735), eTags = batch),
                    Filter(kinds = listOf(1, Nip22.KIND_COMMENT), eTags = batch)
                )
                relayPool.sendToReadRelays(ClientMessage.req(subId, filters))
            }
        }
        // Also query top scored relays for engagement
        eventIds.chunked(50).forEachIndexed { index, batch ->
            val subId = "user-engage-top-$index"
            activeEngagementSubIds.add(subId)
            val filters = listOf(
                Filter(kinds = listOf(7), eTags = batch),
                Filter(kinds = listOf(6), eTags = batch),
                Filter(kinds = listOf(9735), eTags = batch),
                Filter(kinds = listOf(1, Nip22.KIND_COMMENT), eTags = batch)
            )
            for (url in topRelayUrls) {
                relayPool.sendToRelayOrEphemeral(url, ClientMessage.req(subId, filters))
            }
        }
    }

    private fun closeAllSubs(relayPool: RelayPool) {
        for (subId in SUB_IDS) {
            relayPool.closeOnAllRelays(subId)
        }
        relayPool.closeOnAllRelays("userreplies-more")
        for (subId in activeFollowProfileSubIds) {
            relayPool.closeOnAllRelays(subId)
        }
        activeFollowProfileSubIds.clear()
        for (subId in activeEngagementSubIds) {
            relayPool.closeOnAllRelays(subId)
        }
        activeEngagementSubIds.clear()
        profileFollowersJob?.cancel()
        profileFollowersJob = null
    }

    override fun onCleared() {
        profileEventsJob?.cancel()
        initialHistoryJob?.cancel()
        historyJob?.cancel()
        super.onCleared()
        relayPoolRef?.let { closeAllSubs(it) }
    }

    /**
     * Merge locally persisted profile events into the visible timeline before the relay fetch completes.
     * EventRepository applies the same mute/deletion/trust visibility rules used by other auxiliary views.
     */
    private fun seedProfileFromCache(events: List<NostrEvent>, eventRepo: EventRepository) {
        val roots = _rootNotes.value.toMutableList()
        val replies = _replies.value.toMutableList()
        val gallery = _galleryPosts.value.toMutableList()

        for (event in events.sortedBy { it.created_at }) {
            if (event.pubkey != targetPubkey || !eventRepo.isEventVisibleToUser(event)) continue
            if (com.darkwisp.app.nostr.Stories.isStoryEvent(event)) continue
            eventRepo.cacheEvent(event)
            when (event.kind) {
                1, Nip22.KIND_COMMENT -> {
                    if (event.kind == Nip22.KIND_COMMENT || Nip10.getReplyTarget(event) != null) {
                        if (event.created_at < oldestReplyTimestamp) oldestReplyTimestamp = event.created_at
                        if (replies.none { it.id == event.id }) replies.add(event)
                    } else {
                        if (roots.none { it.id == event.id }) roots.add(event)
                    }
                }
                30023, 1068, 6969 -> {
                    addRootNoteToList(roots, event)
                }
                20, 21, 22, Nip71.KIND_VIDEO_ADDRESSABLE_HORIZONTAL, Nip71.KIND_VIDEO_ADDRESSABLE_VERTICAL -> {
                    if (gallery.none { it.id == event.id }) gallery.add(event)
                    if (roots.none { it.id == event.id }) roots.add(event)
                }
                6 -> {
                    if (event.id in _deletedRepostEventIds || event.content.isBlank()) continue
                    try {
                        val inner = NostrEvent.parseVerifiedOrNull(event.content) ?: continue
                        if (!eventRepo.isEventVisibleToUser(inner)) continue
                        eventRepo.cacheEvent(inner)
                        _repostEventTargets[event.id] = inner.id
                        _repostEventIdsByTarget.getOrPut(inner.id) { mutableSetOf() }.add(event.id)
                        val times = _repostEventTimes.getOrPut(inner.id) { mutableMapOf() }
                        times[event.id] = event.created_at
                        _repostAuthors[inner.id] = event.pubkey
                        _repostSortTime[inner.id] = times.values.maxOrNull() ?: event.created_at
                        roots.removeAll { it.id == inner.id }
                        roots.add(inner)
                    } catch (_: Exception) {
                        // Ignore malformed cached repost wrappers; the relay fetch can still supply valid content.
                    }
                }
            }
        }

        _rootNotes.value = Nip71.onlyLatestAddressableVideoRevisions(roots.distinctBy { it.id })
            .sortedByDescending { _repostSortTime[it.id] ?: it.created_at }
        _replies.value = replies.distinctBy { it.id }.sortedByDescending { it.created_at }
        _galleryPosts.value = Nip71.onlyLatestAddressableVideoRevisions(gallery.distinctBy { it.id })
            .sortedByDescending { it.created_at }
    }

    /**
     * Insert a root profile post while keeping only the current revision of each
     * NIP-23 author + d-tag coordinate. Prior versions remain in EventRepository's
     * cache/history, but are not rendered as separate profile timeline cards.
     */
    private fun addRootNoteToList(roots: MutableList<NostrEvent>, event: NostrEvent) {
        if (event.kind == Nip23.KIND_LONG_FORM) {
            val dTag = Nip23.dTag(event)
            if (dTag.isNotBlank()) {
                val latest = Nip23.latestRevision(
                    roots.filter { it.kind == Nip23.KIND_LONG_FORM } + event,
                    event.pubkey,
                    dTag
                ) ?: event
                roots.removeAll {
                    it.kind == Nip23.KIND_LONG_FORM &&
                        it.pubkey == event.pubkey &&
                        Nip23.dTag(it) == dTag
                }
                roots.add(latest)
            } else if (roots.none { it.id == event.id }) {
                roots.add(event)
            }
        } else if (roots.none { it.id == event.id }) {
            roots.add(event)
        }
        roots.sortByDescending { _repostSortTime[it.id] ?: it.created_at }
    }

    /**
     * Start the EOSE collector before sending a pagination REQ, so a fast relay cannot
     * finish before the waiter is listening. Wait for a useful quorum, not the first relay.
     */
    private fun startProfileEoseWait(pool: RelayPool, subId: String) = viewModelScope.async(start = CoroutineStart.UNDISPATCHED) {
        val connected = pool.connectedCount.value
        val expected = if (connected <= 1) 1 else
            maxOf(2, (connected * 0.25).toInt()).coerceAtMost(6).coerceAtMost(connected)
        val timeoutMs = 12_000L
        val manager = subManagerRef
        if (manager != null) {
            manager.awaitEoseCount(subId, expected, timeoutMs = timeoutMs)
        } else {
            var received = 0
            withTimeoutOrNull(timeoutMs) {
                pool.eoseSignals.filter { it == subId }.take(expected).collect { received++ }
            }
            received
        }
    }

    /** Send one pagination query to the author write relays plus distinct scored fallback relays. */
    private fun sendProfilePaginationQuery(pool: RelayPool, subId: String, filter: Filter) {
        val message = ClientMessage.req(subId, filter)
        val targeted = linkedSetOf<String>()
        val router = outboxRouterRef
        if (router != null) {
            targeted.addAll(router.subscribeToUserWriteRelays(subId, targetPubkey, filter))
        } else {
            pool.sendToAll(message)
            targeted.addAll(pool.getRelayUrls())
        }
        for (url in topRelayUrls.distinct()) {
            if (url !in targeted && pool.sendToRelayOrEphemeral(url, message)) targeted.add(url)
        }
    }
    /** Page each actual relay independently; cache/gallery entries never move the network cursor. */
    private suspend fun pageHistory(pool: RelayPool, prefix: String, kinds: List<Int>,
                                    cursors: MutableMap<String, ProfileHistoryCursor>) = kotlinx.coroutines.coroutineScope {
        val author = targetPubkey
        val id = "$prefix-${++historySequence}"
        val writeRelays = relayListRepoRef?.getWriteRelays(author).orEmpty()
        val local = if (author == pool.localRelayUserPubkey) listOfNotNull(pool.getLocalRelayUrl()) else emptyList()
        val urls = (writeRelays.ifEmpty { pool.getReadRelayUrls().ifEmpty { pool.getRelayUrls() } } +
            topRelayUrls + local).distinctBy { it.trimEnd('/') }
        val pages = mutableMapOf<String, MutableMap<String, Long>>()
        val completed = mutableSetOf<String>()
        val sent = mutableSetOf<String>()
        val events = launch(start = CoroutineStart.UNDISPATCHED) {
            pool.relayEvents.collect { received ->
                if (received.subscriptionId != id || received.event.pubkey != author || received.event.kind !in kinds) return@collect
                val page = pages.getOrPut(received.relayUrl.trimEnd('/')) { linkedMapOf() }
                if (page.size < 500) page[received.event.id] = received.event.created_at
            }
        }
        val eose = launch(start = CoroutineStart.UNDISPATCHED) {
            pool.relayEoseSignals.collect { signal ->
                if (signal.subscriptionId == id) completed.add(signal.relayUrl.trimEnd('/'))
            }
        }
        try {
            for (url in urls) {
                val key = url.trimEnd('/')
                val cursor = cursors[key] ?: ProfileHistoryCursor()
                if (cursor.exhausted) continue
                val filter = Filter(kinds = kinds, authors = listOf(author), until = cursor.until, limit = cursor.limit)
                if (pool.sendToRelayOrEphemeral(url, ClientMessage.req(id, filter))) sent.add(key)
            }
            withTimeoutOrNull(12_000) {
                while (!completed.containsAll(sent)) delay(100)
            }
            // Only confirmed pages advance. Timed-out relays are retried at the same boundary.
            for (key in sent.intersect(completed)) {
                cursors[key] = (cursors[key] ?: ProfileHistoryCursor()).advance(pages[key]?.values.orEmpty())
            }
        } finally {
            pool.closeOnAllRelays(id)
            events.cancel()
            eose.cancel()
        }
    }

    fun loadMoreNotes(articlesOnly: Boolean = false) {
        if (isLoadingMoreNotes) return
        val pool = relayPoolRef ?: return
        isLoadingMoreNotes = true
        _articlesLoading.value = true
        val generation = historyGeneration
        historyJob = viewModelScope.launch {
            try {
                kotlinx.coroutines.coroutineScope {
                    if (!articlesOnly) launch { pageHistory(pool, "userposts-more", listOf(1, Nip22.KIND_COMMENT, 5, 6, 1068, 6969, 20, 21, 22,
                        Nip71.KIND_VIDEO_ADDRESSABLE_HORIZONTAL, Nip71.KIND_VIDEO_ADDRESSABLE_VERTICAL), noteHistory) }
                    launch { pageHistory(pool, "userarticles-more", listOf(30023), articleHistory) }
                }
            } finally {
                if (generation == historyGeneration) {
                    isLoadingMoreNotes = false
                    _articlesLoading.value = false
                }
            }
        }
    }

    fun loadMoreReplies() {
        if (isLoadingMoreReplies) return
        isLoadingMoreReplies = true
        if (oldestReplyTimestamp == Long.MAX_VALUE) { isLoadingMoreReplies = false; return }

        val pool = relayPoolRef ?: run { isLoadingMoreReplies = false; return }
        val filter = Filter(kinds = listOf(1, Nip22.KIND_COMMENT), authors = listOf(targetPubkey), until = oldestReplyTimestamp - 1, limit = 50)
        val eoseWaiter = startProfileEoseWait(pool, "userreplies-more")
        sendProfilePaginationQuery(pool, "userreplies-more", filter)

        viewModelScope.launch {
            val receivedEose = eoseWaiter.await()
            Log.d("UserProfileVM", "loadMoreReplies: received $receivedEose EOSE signals")
            pool.closeOnAllRelays("userreplies-more")
            isLoadingMoreReplies = false
        }
    }

    fun loadFollowers() {
        val pool = relayPoolRef ?: return
        if (_followersLoading.value && _followers.value.isNotEmpty()) return
        profileFollowersJob?.cancel()
        _followers.value = emptyList()
        _followersLoading.value = true
        val pubkey = targetPubkey
        profileFollowersGen++
        val generation = profileFollowersGen
        val sources = (pool.getReadRelayUrls() + RelayConfig.DEFAULT_INDEXER_RELAYS).distinct().take(12)
        profileFollowersJob = viewModelScope.launch {
            val followerPubkeys = linkedSetOf<String>()
            try {
                val subId = "profile-followers-lists-$generation"
                val collector = launch(start = CoroutineStart.UNDISPATCHED) {
                    pool.relayEvents.collect { re ->
                        if (re.subscriptionId != subId || profileFollowersGen != generation) return@collect
                        val event = re.event
                        if (event.kind == 3 && event.pubkey != pubkey &&
                            event.tags.any { it.size >= 2 && it[0] == "p" && it[1] == pubkey }
                        ) {
                            followerPubkeys.add(event.pubkey)
                            eventRepoRef?.cacheEvent(event)
                        }
                    }
                }
                try {
                    val filter = Filter(kinds = listOf(3), pTags = listOf(pubkey), limit = 500)
                    val request = ClientMessage.req(subId, filter)
                    sources.forEach { url -> runCatching { pool.sendToRelayOrEphemeral(url, request, skipBadCheck = true) } }
                    val sm = subManagerRef
                    if (sm != null) sm.awaitEoseWithTimeout(subId, timeoutMs = 12_000)
                    else withTimeoutOrNull(12_000) { pool.eoseSignals.first { it == subId } }
                } finally {
                    collector.cancel()
                    pool.closeOnAllRelays(subId)
                }
                if (profileFollowersGen != generation) return@launch
                val authors = followerPubkeys.take(200)
                val missing = authors.filter { eventRepoRef?.getProfileData(it) == null }
                if (missing.isNotEmpty()) {
                    val metadataSubId = "profile-followers-metadata-$generation"
                    val metadataCollector = launch(start = CoroutineStart.UNDISPATCHED) {
                        pool.relayEvents.collect { re ->
                            if (re.subscriptionId == metadataSubId && profileFollowersGen == generation &&
                                re.event.kind == 0 && re.event.pubkey in missing
                            ) eventRepoRef?.cacheEvent(re.event)
                        }
                    }
                    try {
                        val filter = Filter(kinds = listOf(0), authors = missing, limit = missing.size)
                        val request = ClientMessage.req(metadataSubId, filter)
                        sources.forEach { url -> runCatching { pool.sendToRelayOrEphemeral(url, request, skipBadCheck = true) } }
                        val sm = subManagerRef
                        if (sm != null) sm.awaitEoseWithTimeout(metadataSubId, timeoutMs = 12_000)
                        else withTimeoutOrNull(12_000) { pool.eoseSignals.first { it == metadataSubId } }
                    } finally {
                        metadataCollector.cancel()
                        pool.closeOnAllRelays(metadataSubId)
                    }
                }
                if (profileFollowersGen == generation) _followers.value = authors.mapNotNull { eventRepoRef?.getProfileData(it) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("UserProfileVM", "NIP-02 reverse follower lookup failed", error)
            } finally {
                if (profileFollowersGen == generation) _followersLoading.value = false
            }
        }
    }

    fun toggleFollow(
        contactRepo: ContactRepository,
        relayPool: RelayPool,
        signer: NostrSigner? = null
    ) {
        val s = signer ?: keyRepo.getKeypair()?.let { LocalSigner(it.privkey, it.pubkey) } ?: return
        val currentList = contactRepo.getFollowList()
        val newList = if (contactRepo.isFollowing(targetPubkey)) {
            Nip02.removeFollow(currentList, targetPubkey)
        } else {
            Nip02.addFollow(currentList, targetPubkey)
        }

        val tags = Nip02.buildFollowTags(newList)
        viewModelScope.launch {
            val event = s.signEvent(kind = 3, content = "", tags = tags)
            relayPool.sendToWriteRelays(ClientMessage.event(event))
            contactRepo.updateFromEvent(event)
            _isFollowing.value = contactRepo.isFollowing(targetPubkey)
        }
    }
}
