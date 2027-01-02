package com.darkwisp.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.darkwisp.app.nostr.ClientMessage
import com.darkwisp.app.nostr.Filter
import com.darkwisp.app.nostr.Nip09
import com.darkwisp.app.nostr.Nip37
import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.nostr.NostrSigner
import com.darkwisp.app.relay.RelayPool
import com.darkwisp.app.repo.DeletedEventsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import com.darkwisp.app.nostr.Nip01EventOrder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class DraftsViewModel(app: Application) : AndroidViewModel(app) {

    private val localDrafts = com.darkwisp.app.repo.LocalDraftRepository(app)
    private var syncJob: Job? = null
    private val _drafts = MutableStateFlow<List<Nip37.Draft>>(emptyList())
    val drafts: StateFlow<List<Nip37.Draft>> = _drafts

    private val _scheduledPosts = MutableStateFlow<List<NostrEvent>>(emptyList())
    val scheduledPosts: StateFlow<List<NostrEvent>> = _scheduledPosts

    private val _scheduledLoading = MutableStateFlow(false)
    val scheduledLoading: StateFlow<Boolean> = _scheduledLoading
    private val _scheduledError = MutableStateFlow<Int?>(null)
    val scheduledError: StateFlow<Int?> = _scheduledError

    @Volatile private var owner: String? = null
    @Volatile private var pool: RelayPool? = null
    private var draftsSubId: String? = null
    private var scheduledSubId: String? = null
    private var draftsJob: Job? = null
    private var scheduledJob: Job? = null
    private val draftRevisions = mutableMapOf<String, NostrEvent>()

    companion object {
        val SCHEDULER_RELAY = "wss://scheduler.nostrarchives.com"
    }

    fun loadDrafts(relayPool: RelayPool, signer: NostrSigner?, deletedEventsRepo: DeletedEventsRepository? = null) {
        if (signer == null) { resetLoadState(); return }
        if (owner != signer.pubkeyHex || pool !== relayPool) {
            resetLoadState()
            owner = signer.pubkeyHex
            pool = relayPool
        }
        draftsJob?.cancel()
        draftsSubId?.let(relayPool::closeOnAllRelays)
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            try {
                val records = localDrafts.entries(signer.pubkeyHex)
                if (owner == signer.pubkeyHex && pool === relayPool) {
                    val cached = records.filterNot { it.deleted || deletedEventsRepo?.isAddressDeleted(
                        Nip37.KIND_DRAFT, signer.pubkeyHex, it.draft.dTag) == true }.map { it.draft }
                    _drafts.value = (cached + _drafts.value).associateBy { it.dTag }.values.sortedByDescending { it.createdAt }
                }
                com.darkwisp.app.relay.ConnectivityFlow.observe(getApplication<Application>()).collect { status ->
                    if (status is com.darkwisp.app.relay.ConnectivityStatus.Active && owner == signer.pubkeyHex &&
                        pool === relayPool) {
                        localDrafts.sync(signer.pubkeyHex, signer, relayPool) {
                            owner == signer.pubkeyHex && pool === relayPool
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Storage or connectivity failure must not discard an existing draft.
            }
        }
        val subId = "drafts_${java.util.UUID.randomUUID()}"
        draftsSubId = subId
        val filter = Filter(kinds = listOf(Nip37.KIND_DRAFT), authors = listOf(signer.pubkeyHex), limit = 50)
        // Register before REQ: a fast relay can return a cached event immediately.
        draftsJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            relayPool.relayEvents.collect { delivery ->
                if (delivery.subscriptionId != subId || owner != signer.pubkeyHex) return@collect
                val event = delivery.event
                if (event.kind != Nip37.KIND_DRAFT || event.pubkey != signer.pubkeyHex) return@collect
                val dTag = event.tags.firstOrNull { it.size >= 2 && it[0] == "d" }?.get(1) ?: return@collect
                if (deletedEventsRepo?.isAddressDeleted(Nip37.KIND_DRAFT, signer.pubkeyHex, dTag) == true) {
                    removeDraftLocally(dTag)
                    return@collect
                }
                val previous = draftRevisions[dTag]
                if (previous != null && !Nip01EventOrder.isNewer(event, previous)) return@collect
                try {
                    val decrypted = withContext(Dispatchers.IO) {
                        signer.nip44Decrypt(event.content, signer.pubkeyHex)
                    }
                    if (owner != signer.pubkeyHex || draftsSubId != subId) return@collect
                    if (deletedEventsRepo?.isAddressDeleted(Nip37.KIND_DRAFT, signer.pubkeyHex, dTag) == true) {
                        removeDraftLocally(dTag)
                        return@collect
                    }
                    if (decrypted.isBlank()) {
                        val tombstone = Nip37.Draft(dTag, 1, "", emptyList(), event.created_at, event.id)
                        if (localDrafts.acceptRemote(signer.pubkeyHex, tombstone, event.created_at, true) &&
                            owner == signer.pubkeyHex && draftsSubId == subId) {
                            draftRevisions[dTag] = event
                            removeDraftLocally(dTag)
                        }
                    } else {
                        val draft = Nip37.parseDraft(event, decrypted) ?: return@collect
                        if (localDrafts.acceptRemote(signer.pubkeyHex, draft, event.created_at, false) &&
                            owner == signer.pubkeyHex && draftsSubId == subId) {
                            draftRevisions[dTag] = event
                            addDraftLocally(draft)
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // A failed decryption is not a newer readable revision.
                }
            }
        }
        for (url in relayPool.getWriteRelayUrls()) {
            relayPool.sendToRelayOrEphemeral(url, ClientMessage.req(subId, filter), skipBadCheck = true)
        }
    }

    fun loadScheduledPosts(relayPool: RelayPool, signer: NostrSigner?) {
        if (signer == null || owner != signer.pubkeyHex || pool !== relayPool) return
        scheduledJob?.cancel()
        scheduledSubId?.let(relayPool::closeOnAllRelays)
        val subId = "scheduled_${java.util.UUID.randomUUID()}"
        scheduledSubId = subId
        _scheduledPosts.value = emptyList()
        _scheduledLoading.value = true
        _scheduledError.value = null
        scheduledJob = viewModelScope.launch {
            if (com.darkwisp.app.relay.ConnectivityFlow.isOffline(getApplication<Application>())) {
                _scheduledLoading.value = false
                _scheduledError.value = com.darkwisp.app.R.string.error_scheduler_relay
                return@launch
            }
            kotlinx.coroutines.coroutineScope {
                // Both collectors must be installed before issuing the query (including an empty EOSE).
                launch(start = CoroutineStart.UNDISPATCHED) {
                    relayPool.relayEvents.collect { delivery ->
                        if (delivery.relayUrl != SCHEDULER_RELAY || delivery.subscriptionId != subId ||
                            owner != signer.pubkeyHex || scheduledSubId != subId) return@collect
                        val event = delivery.event
                        if (event.pubkey != signer.pubkeyHex || event.created_at <= System.currentTimeMillis() / 1000) return@collect
                        val current = _scheduledPosts.value
                        if (current.none { it.id == event.id }) {
                            _scheduledPosts.value = (current + event).sortedByDescending { it.created_at }
                        }
                    }
                }
                launch(start = CoroutineStart.UNDISPATCHED) {
                    val eose = withTimeoutOrNull(45_000L) {
                        relayPool.relayEoseSignals.first {
                            it.relayUrl == SCHEDULER_RELAY && it.subscriptionId == subId
                        }
                    }
                    if (scheduledSubId == subId) {
                        _scheduledLoading.value = false
                        if (eose == null) _scheduledError.value = com.darkwisp.app.R.string.error_scheduler_unconfirmed
                    }
                }
                if (!relayPool.prepareSchedulerRelay(SCHEDULER_RELAY)) {
                    if (scheduledSubId == subId) {
                        _scheduledLoading.value = false
                        _scheduledError.value = com.darkwisp.app.R.string.error_scheduler_relay
                    }
                    return@coroutineScope
                }
                val filter = Filter(authors = listOf(signer.pubkeyHex), limit = 200)
                if (!relayPool.sendSchedulerEvent(SCHEDULER_RELAY, ClientMessage.req(subId, filter))) {
                    _scheduledLoading.value = false
                    _scheduledError.value = com.darkwisp.app.R.string.error_scheduler_relay
                }
            }
        }
    }

    fun deleteScheduledPost(eventId: String, relayPool: RelayPool, signer: NostrSigner?) {
        if (signer == null || owner != signer.pubkeyHex) return
        viewModelScope.launch {
            try {
                val post = _scheduledPosts.value.firstOrNull { it.id == eventId } ?: return@launch
                val event = signer.signEvent(kind = 5, content = "", tags = Nip09.buildDeletionTags(eventId, post.kind))
                if (owner != signer.pubkeyHex) return@launch
                if (!relayPool.prepareSchedulerRelay(SCHEDULER_RELAY)) {
                    _scheduledError.value = com.darkwisp.app.R.string.error_scheduler_relay
                    return@launch
                }
                val confirmed = relayPool.confirmSchedulerCancellation(SCHEDULER_RELAY, event) {
                    owner == signer.pubkeyHex && pool === relayPool
                }
                if (confirmed && owner == signer.pubkeyHex) {
                    _scheduledPosts.value = _scheduledPosts.value.filter { it.id != eventId }
                    _scheduledError.value = null
                } else if (owner == signer.pubkeyHex) _scheduledError.value = com.darkwisp.app.R.string.error_scheduler_unconfirmed
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (owner == signer.pubkeyHex) _scheduledError.value = com.darkwisp.app.R.string.error_scheduler_unconfirmed
            }
        }
    }

    fun deleteDraft(
        dTag: String,
        relayPool: RelayPool,
        signer: NostrSigner?,
        deletedEventsRepo: DeletedEventsRepository? = null
    ) {
        if (signer == null) return
        val innerKind = _drafts.value.firstOrNull { it.dTag == dTag }?.kind ?: 1
        viewModelScope.launch {
            try {
                localDrafts.delete(signer.pubkeyHex, dTag, innerKind)
                if (owner != signer.pubkeyHex || pool !== relayPool) return@launch
                removeDraftLocally(dTag)
                withContext(Dispatchers.IO) {
                    deletedEventsRepo?.markDeletedAddress(Nip37.KIND_DRAFT, signer.pubkeyHex, dTag)
                }
                localDrafts.sync(signer.pubkeyHex, signer, relayPool) {
                    owner == signer.pubkeyHex && pool === relayPool
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the draft visible if the local deletion could not be committed.
            }
        }
    }

    fun addDraftLocally(draft: Nip37.Draft) {
        val current = _drafts.value.toMutableList()
        val idx = current.indexOfFirst { it.dTag == draft.dTag }
        if (idx >= 0) {
            current[idx] = draft
        } else {
            current.add(draft)
        }
        _drafts.value = current.sortedByDescending { it.createdAt }
    }

    fun removeDraftLocally(dTag: String) {
        _drafts.value = _drafts.value.filter { it.dTag != dTag }
    }

    fun stopLoading() {
        syncJob?.cancel()
        syncJob = null
        draftsJob?.cancel()
        scheduledJob?.cancel()
        draftsJob = null
        scheduledJob = null
        draftsSubId?.let { pool?.closeOnAllRelays(it) }
        scheduledSubId?.let { pool?.closeOnAllRelays(it) }
        draftsSubId = null
        scheduledSubId = null
        _scheduledLoading.value = false
    }

    fun resetLoadState() {
        stopLoading()
        owner = null
        pool = null
        draftRevisions.clear()
        _drafts.value = emptyList()
        _scheduledPosts.value = emptyList()
        _scheduledError.value = null
    }

    override fun onCleared() {
        stopLoading()
        super.onCleared()
    }
}
