package com.darkwisp.app.viewmodel

import com.darkwisp.app.NoticeIdentity
import com.darkwisp.app.nostr.ClientMessage
import com.darkwisp.app.nostr.Filter
import com.darkwisp.app.nostr.Nip02
import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.nostr.ProfileData
import com.darkwisp.app.relay.RelayPool
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

internal data class QuickProfile(val pubkey: String, val name: String, val picture: String)

internal object QuickFollow {
    private val key = Regex("[0-9a-f]{64}")

    fun candidates(profiles: List<ProfileData>, owner: String, excluded: Set<String>): List<QuickProfile> =
        profiles.sortedByDescending { it.updatedAt }.distinctBy { it.pubkey }.mapNotNull {
            if (!key.matches(it.pubkey) || it.pubkey == owner || it.pubkey in excluded) return@mapNotNull null
            val name = NoticeIdentity.name(it.displayName, it.name) ?: return@mapNotNull null
            val url = it.picture?.trim()?.takeIf { url ->
                url.length <= 2048 && url.startsWith("https://") && url.length > 8
            } ?: return@mapNotNull null
            QuickProfile(it.pubkey, name, url)
        }

    // Never reconstruct kind 3 from parsed p tags. Other tags and content belong to the user.
    fun append(base: NostrEvent, owner: String, target: String, now: Long): List<List<String>>? {
        if (base.kind != 3 || base.pubkey != owner || base.created_at >= now ||
            !key.matches(target) || target == owner ||
            base.tags.any { it.firstOrNull() == "p" && it.getOrNull(1).equals(target, true) }) return null
        return base.tags + listOf(listOf("p", target))
    }

    // The pool verifies signatures before emitting. Install both collectors before REQ.
    // One owner coroutine consumes the bounded snapshot only after both collectors stop.
    private suspend fun query(
        pool: RelayPool, urls: Set<String>, filter: Filter, timeout: Long,
        receive: (NostrEvent) -> Unit
    ): Set<String> = coroutineScope {
        if (urls.isEmpty()) return@coroutineScope emptySet()
        val prefix = "onb-quick-"
        pool.registerDedupBypass(prefix)
        val id = prefix + UUID.randomUUID()
        val complete = mutableSetOf<String>()
        val events = launch(start = CoroutineStart.UNDISPATCHED) {
            pool.relayEvents.collect {
                if (it.subscriptionId == id && it.relayUrl in urls) receive(it.event)
            }
        }
        try {
            withTimeoutOrNull(timeout) {
                val ends = launch(start = CoroutineStart.UNDISPATCHED) {
                    pool.relayEoseSignals.first {
                        if (it.subscriptionId == id && it.relayUrl in urls) complete.add(it.relayUrl)
                        complete.size == urls.size
                    }
                }
                val message = ClientMessage.req(id, filter)
                urls.forEach { pool.sendToRelay(it, message) }
                ends.join()
                // EVENT and EOSE have independent delivery queues.
                kotlinx.coroutines.yield()
            }
        } finally {
            events.cancel()
            pool.closeOnAllRelays(id)
        }
        complete
    }

    // Same creators and active-author discovery as OnboardingViewModel, scoped to
    // the existing account's read relays. No shared selections or signup publication.
    suspend fun suggestions(vm: FeedViewModel, owner: String): List<QuickProfile> = withContext(Dispatchers.Default) {
        val pool = vm.relayPool
        pool.awaitAnyConnected(timeoutMs = 3500)
        val reads = pool.getReadRelayUrls().filter(pool::isRelayConnected).take(5).toSet()
        val authors = OnboardingViewModel.CREATOR_PUBKEYS.toMutableSet()
        val since = System.currentTimeMillis() / 1000 - 1200
        query(pool, reads, Filter(kinds = listOf(1), since = since, limit = 36), 1800) {
            if (it.kind == 1 && it.created_at >= since && authors.size < 72) authors.add(it.pubkey)
        }
        val excluded = vm.contactRepo.followList.value.map { it.pubkey }.toSet() + vm.muteRepo.blockedPubkeys.value + owner
        val keys = (authors - excluded).take(32)
        if (keys.isEmpty()) return@withContext emptyList()
        val profiles = keys.mapNotNull { vm.profileRepo.get(it) }.toMutableList()
        query(pool, reads, Filter(kinds = listOf(0), authors = keys, limit = keys.size), 2600) {
            if (it.kind == 0 && it.pubkey in keys && profiles.size < 200) {
                ProfileData.fromEvent(it)?.let(profiles::add)
            }
        }
        candidates(profiles, owner, excluded)
    }

    // Only the explicit confirmation after a long press may call this method.
    suspend fun confirm(vm: FeedViewModel, owner: String, target: String): Boolean {
        val signer = vm.signer ?: return false
        val generation = vm.accountGeneration.value
        val contacts = vm.contactRepo
        val pool = vm.relayPool
        val writes = pool.getWriteRelayUrls().toSet()
        fun active() = !vm.accountSwitching.value && generation == vm.accountGeneration.value &&
            vm.getUserPubkey() == owner &&
            !vm.keyRepo.isReadOnly() && vm.signer === signer && signer.pubkeyHex == owner &&
            target !in vm.muteRepo.blockedPubkeys.value && writes == pool.getWriteRelayUrls().toSet()
        if (!active() || writes.none(pool::isRelayConnected)) return false
        val base = withContext(Dispatchers.Default) {
            val sources = (writes + pool.getReadRelayUrls()).filter(pool::isRelayConnected).toSet()
            var latest: NostrEvent? = null
            val answered = query(pool, sources, Filter(kinds = listOf(3), authors = listOf(owner), limit = 1), 3500) {
                if (it.kind == 3 && it.pubkey == owner && it.created_at > (latest?.created_at ?: 0)) latest = it
            }
            latest?.takeIf { answered.any(writes::contains) }
        } ?: return false
        val stamp = System.currentTimeMillis() / 1000
        val tags = append(base, owner, target, stamp) ?: return false
        val entries = withContext(Dispatchers.Default) { Nip02.parseFollowList(base) }
        fun unchanged() = active() && contacts.matchesRevision(base.created_at, entries)
        if (!unchanged()) return false
        val signed = withContext(Dispatchers.IO) {
            signer.signEvent(3, base.content, tags, stamp)
        }
        if (signed.kind != 3 || signed.pubkey != owner || signed.tags != tags ||
            signed.content != base.content || signed.created_at != stamp ||
            !withContext(Dispatchers.Default) { signed.verifySignature() }) return false
        val message = withContext(Dispatchers.Default) { ClientMessage.event(signed) }
        val result = pool.publishWithConfirmation(signed.id, showProgress = false, targets = writes) {
            currentCoroutineContext().ensureActive()
            if (unchanged()) pool.sendToWriteRelays(message) else 0
        }
        if (!result.confirmed || !active()) return false
        withContext(Dispatchers.IO) {
            if (unchanged()) contacts.updateFromEvent(signed)
        }
        return contacts.followList.value.any { it.pubkey == target }
    }
}
