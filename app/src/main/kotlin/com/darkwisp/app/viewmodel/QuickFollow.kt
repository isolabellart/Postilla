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
        val complete = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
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
            events.join()
        }
        complete
    }

    // Fixed identities. Display names are only placeholders until signed kind 0 arrives.
    fun roster(owner: String?): List<QuickProfile> {
        val creators = OnboardingViewModel.CREATOR_PUBKEYS
        return listOf(
            creators[1] to "utxo the webmaster",
            creators[0] to "fiatjaf",
            "f4db5270bd991b17bea1e6d035f45dee392919c29474bbac10342d223c74e0d0" to "isolabellart",
            "8af9683c5868749cc3a261a0e006f3f53e4bea0aa81f31f0f027d684e7f0c0c8" to "Postilla",
            "a1d770d6329338156befb90158277ce9683c66cb2901e860844e330f70a92efc" to "s̅h̅i̅v̅a̅",
            "6e479b7a5671f58a7a5d04ecedb00c1345b8918a8f8e270dc807ddb2818dba28" to "Derek Ross",
            "ee6ea13ab9fe5c4a68eaf9b1a34fe014a66b40117c50ee2a614f4cda959b6e74" to "Dr. The Daniel 🖖",
            "590e15b38be0560309d02cf9dd203cb2d61d87272dd708af3d5a10526f29feb9" to "🟡 Beina",
        ).filter { it.first != owner }.map { QuickProfile(it.first, it.second, "") }
    }

    suspend fun suggestions(vm: FeedViewModel, owner: String): List<QuickProfile> = withContext(Dispatchers.Default) {
        val pool = vm.relayPool
        val initial = roster(owner).filterNot { it.pubkey in vm.muteRepo.blockedPubkeys.value }
        val keys = initial.map { it.pubkey }
        if (keys.isEmpty()) return@withContext initial
        pool.awaitAnyConnected(timeoutMs = 3500)
        val reads = pool.getReadRelayUrls().filter(pool::isRelayConnected).take(5).toSet()
        val latest = mutableMapOf<String, NostrEvent>()
        query(pool, reads, Filter(kinds = listOf(0), authors = keys, limit = keys.size), 2600) {
            if (it.kind == 0 && it.pubkey in keys && it.created_at <= System.currentTimeMillis()/1000 + 30) {
                val previous = latest[it.pubkey]
                if (previous == null || com.darkwisp.app.nostr.Nip01EventOrder.isNewer(it, previous)) {
                    latest[it.pubkey] = it
                }
            }
        }
        initial.map { item ->
            val profile = latest[item.pubkey]?.let { ProfileData.fromEvent(it) } ?: return@map item
            val name = NoticeIdentity.name(profile.displayName, profile.name) ?: item.name
            val avatar = profile.picture?.trim()?.takeIf { it.length in 9..2048 && it.startsWith("https://") }
            item.copy(name = name, picture = avatar.orEmpty())
        }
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
