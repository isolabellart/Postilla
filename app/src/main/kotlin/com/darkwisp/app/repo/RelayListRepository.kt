package com.darkwisp.app.repo

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.darkwisp.app.nostr.Nip51
import com.darkwisp.app.nostr.Nip65
import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.relay.RelayConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class RelayListRepository internal constructor(private val prefs: SharedPreferences) : AutoCloseable {
    constructor(context: Context) : this(context.getSharedPreferences("wisp_relay_lists", Context.MODE_PRIVATE))

    companion object {
        /** Re-fetch all relay lists from the network after this much time has passed. */
        const val FRESHNESS_MS = 6L * 60 * 60 * 1000  // 6 hours
        private const val SYNC_TIME_KEY = "sync_time"
    }

    private val json = Json { ignoreUnknownKeys = true }

    // pubkey -> parsed relay list
    private val cache = PersistedMetadataCache<List<RelayConfig>>(
        prefs, "rl_",
        encode = { relays -> json.encodeToString(relays.map { SerializableRelay(it.url, it.read, it.write) }) },
        decode = { encoded -> json.decodeFromString<List<SerializableRelay>>(encoded).map { RelayConfig(it.url, it.read, it.write) } },
        onFailure = { Log.w("RelayListRepository", "Relay metadata write failed", it) }
    )

    // Keep the winning id across restarts for equal-second replacements (NIP-01).
    // Old arrays cannot prove which tags were used. Preserve their timestamp and
    // require a new observation before using them as private delivery targets.
    @Serializable
    private data class Inbox(val eventId: String, val urls: List<String>)

    private val dmRelayCache = PersistedMetadataCache<Inbox>(
        prefs, "dm_",
        encode = { json.encodeToString(it) },
        decode = { encoded ->
            if (encoded.trimStart().startsWith("[")) Inbox("", emptyList())
            else json.decodeFromString<Inbox>(encoded)
        },
        onFailure = { Log.w("RelayListRepository", "DM relay metadata write failed") }
    )

    fun updateFromEvent(event: NostrEvent) {
        if (event.kind != 10002) return
        val relays = Nip65.parseRelayList(event)
        if (relays.isEmpty()) return

        cache.update(event.pubkey, relays, event.created_at)
    }

    fun getWriteRelays(pubkey: String): List<String>? {
        val relays = cache.get(pubkey) ?: return null
        return relays.filter { it.write }.map { it.url }.ifEmpty { null }
    }

    fun getReadRelays(pubkey: String): List<String>? {
        val relays = cache.get(pubkey) ?: return null
        return relays.filter { it.read }.map { it.url }.ifEmpty { null }
    }

    fun hasRelayList(pubkey: String): Boolean = cache.get(pubkey) != null

    fun updateDmRelaysFromEvent(event: NostrEvent) {
        if (event.kind != Nip51.KIND_DM_RELAYS) return
        val inbox = Inbox(event.id, Nip51.parseRelaySet(event).distinct())
        dmRelayCache.update(event.pubkey, inbox, event.created_at) { current, candidate ->
            current.eventId.isEmpty() || candidate.eventId < current.eventId
        }
    }

    /** null means unknown. A known empty list explicitly prevents delivery. */
    fun getDmRelays(pubkey: String): List<String>? =
        dmRelayCache.get(pubkey)?.takeIf { it.eventId.isNotEmpty() }?.urls

    fun hasDmRelays(pubkey: String): Boolean = !getDmRelays(pubkey).isNullOrEmpty()

    fun getMissingPubkeys(pubkeys: List<String>): List<String> =
        pubkeys.filter { cache.get(it) == null }

    /** True if a full relay-list sync completed within [FRESHNESS_MS]. */
    fun isSyncFresh(): Boolean {
        val last = prefs.getLong(SYNC_TIME_KEY, 0L)
        return last > 0L && System.currentTimeMillis() - last < FRESHNESS_MS
    }

    /** Record that a full relay-list network fetch just completed. */
    fun markSyncComplete() {
        prefs.edit().putLong(SYNC_TIME_KEY, System.currentTimeMillis()).apply()
    }

    /** Account switches evict decoded values, not the shared public relay directory. */
    fun clear() = clearMemory()

    fun clearMemory() {
        cache.clearMemory()
        dmRelayCache.clearMemory()
        // Sync freshness describes the previous account's follow set, unlike relay metadata.
        prefs.edit().remove(SYNC_TIME_KEY).apply()
    }

    suspend fun flush() {
        cache.flush()
        dmRelayCache.flush()
    }

    override fun close() {
        cache.close()
        dmRelayCache.close()
    }

    suspend fun shutdown() {
        close()
        try {
            cache.shutdown()
        } finally {
            dmRelayCache.shutdown()
        }
    }

    @Serializable
    private data class SerializableRelay(
        val url: String,
        val read: Boolean = true,
        val write: Boolean = true
    )
}
