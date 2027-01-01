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

    private val _drafts = MutableStateFlow<List<Nip37.Draft>>(emptyList())
    val drafts: StateFlow<List<Nip37.Draft>> = _drafts

    private val _scheduledPosts = MutableStateFlow<List<NostrEvent>>(emptyList())
    val scheduledPosts: StateFlow<List<NostrEvent>> = _scheduledPosts

    private val _scheduledLoading = MutableStateFlow(false)
    val scheduledLoading: StateFlow<Boolean> = _scheduledLoading

    private var owner: String? = null
    private var pool: RelayPool? = null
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
                        draftRevisions[dTag] = event
                        removeDraftLocally(dTag)
                    } else {
                        val draft = Nip37.parseDraft(event, decrypted) ?: return@collect
                        draftRevisions[dTag] = event
                        addDraftLocally(draft)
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
        scheduledJob = viewModelScope.launch {
            kotlinx.coroutines.coroutineScope {
                // Both collectors must be installed before issuing the query (including an empty EOSE).
                launch(start = CoroutineStart.UNDISPATCHED) {
                    relayPool.relayEvents.collect { delivery ->
                        if (delivery.relayUrl != SCHEDULER_RELAY || delivery.subscriptionId != subId ||
                            owner != signer.pubkeyHex || scheduledSubId != subId) return@collect
                        val event = delivery.event
                        if (event.kind != 1 || event.pubkey != signer.pubkeyHex) return@collect
                        val current = _scheduledPosts.value
                        if (current.none { it.id == event.id }) {
                            _scheduledPosts.value = (current + event).sortedByDescending { it.created_at }
                        }
                    }
                }
                launch(start = CoroutineStart.UNDISPATCHED) {
                    withTimeoutOrNull(15_000L) {
                        relayPool.relayEoseSignals.first {
                            it.relayUrl == SCHEDULER_RELAY && it.subscriptionId == subId
                        }
                    }
                    if (scheduledSubId == subId) _scheduledLoading.value = false
                }
                relayPool.prepareSchedulerRelay(SCHEDULER_RELAY)
                val filter = Filter(kinds = listOf(1), authors = listOf(signer.pubkeyHex), limit = 100)
                if (!relayPool.sendToRelayOrEphemeral(SCHEDULER_RELAY, ClientMessage.req(subId, filter),
                        skipBadCheck = true)) _scheduledLoading.value = false
            }
        }
    }

    fun deleteScheduledPost(eventId: String, relayPool: RelayPool, signer: NostrSigner?) {
        if (signer == null || owner != signer.pubkeyHex) return
        viewModelScope.launch {
            try {
                val event = signer.signEvent(kind = 5, content = "", tags = Nip09.buildDeletionTags(eventId, 1))
                if (owner != signer.pubkeyHex) return@launch
                relayPool.prepareSchedulerRelay(SCHEDULER_RELAY)
                val result = relayPool.publishWithConfirmation(event.id, showProgress = false,
                    targets = setOf(SCHEDULER_RELAY)) {
                    if (owner == signer.pubkeyHex &&
                        relayPool.sendSchedulerEvent(SCHEDULER_RELAY, ClientMessage.event(event))) 1 else 0
                }
                if (result.confirmed && owner == signer.pubkeyHex) {
                    _scheduledPosts.value = _scheduledPosts.value.filter { it.id != eventId }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the post visible until the scheduler confirms removal.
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
        removeDraftLocally(dTag)
        // Persist locally first so any future relay response for this coord is silently dropped,
        // even before the kind 5 deletion propagates.
        deletedEventsRepo?.markDeletedAddress(Nip37.KIND_DRAFT, signer.pubkeyHex, dTag)

        viewModelScope.launch(Dispatchers.Default) {
            try {
                // NIP-09: publish an addressable-delete (kind 5 with "a" tag) so relays drop the draft.
                val deletionTags = Nip09.buildAddressableDeletionTags(Nip37.KIND_DRAFT, signer.pubkeyHex, dTag)
                val deleteEvent = signer.signEvent(kind = 5, content = "", tags = deletionTags)
                relayPool.sendToWriteRelays(ClientMessage.event(deleteEvent))

                // Also publish an empty-content replacement so clients that don't honor NIP-09
                // (or that use the replace-by-address semantics of NIP-37) still observe deletion.
                val replacementTags = Nip37.buildDraftTags(dTag, innerKind)
                val encrypted = signer.nip44Encrypt("", signer.pubkeyHex)
                val replacement = signer.signEvent(
                    kind = Nip37.KIND_DRAFT,
                    content = encrypted,
                    tags = replacementTags
                )
                relayPool.sendToWriteRelays(ClientMessage.event(replacement))
            } catch (_: Exception) {
                // Best effort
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
    }

    override fun onCleared() {
        stopLoading()
        super.onCleared()
    }
}
