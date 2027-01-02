package com.darkwisp.app.repo

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.darkwisp.app.nostr.ClientMessage
import com.darkwisp.app.nostr.Nip37
import com.darkwisp.app.nostr.NostrSigner
import com.darkwisp.app.relay.ConnectivityFlow
import com.darkwisp.app.relay.RelayPool
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.util.UUID

/** Encrypted local-first NIP-37 outbox. Callers must never put draft contents in logs. */
class LocalDraftRepository(context: Context) {
    private val app = context.applicationContext
    private val prefs by lazy {
        EncryptedSharedPreferences.create(
            app, "postilla_private_drafts",
            MasterKey.Builder(app).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    @Serializable
    data class Entry(
        val draft: Nip37.Draft,
        val pending: Boolean,
        val deleted: Boolean = false,
        val revision: String = UUID.randomUUID().toString(),
        val wrapperTime: Long = 0L
    )

    private fun prefix(owner: String): String {
        require(owner.matches(Regex("[0-9a-f]{64}")))
        return "$owner:"
    }
    private fun key(owner: String, id: String) = prefix(owner) + id
    private fun read(owner: String, id: String): Entry? =
        prefs.getString(key(owner, id), null)?.let { Json.decodeFromString<Entry>(it) }
    private fun write(owner: String, entry: Entry) {
        check(prefs.edit().putString(key(owner, entry.draft.dTag), Json.encodeToString(entry)).commit())
    }

    suspend fun entries(owner: String): List<Entry> = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val prefix = prefix(owner)
            prefs.all.filterKeys { it.startsWith(prefix) }.values.mapNotNull {
                (it as? String)?.let { value -> Json.decodeFromString<Entry>(value) }
            }
        }
    }

    suspend fun save(owner: String, draft: Nip37.Draft) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val old = read(owner, draft.dTag)
            write(owner, Entry(draft, pending = true, wrapperTime = old?.wrapperTime ?: 0L))
        }
    }

    suspend fun delete(owner: String, id: String, kind: Int) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val previous = read(owner, id)
            write(owner, Entry(Nip37.Draft(id, kind, "", emptyList(), System.currentTimeMillis() / 1000),
                pending = true, deleted = true, wrapperTime = previous?.wrapperTime ?: 0L))
        }
    }

    /** Unconfirmed local edits and tombstones cannot be overwritten by a relay echo. */
    suspend fun acceptRemote(owner: String, draft: Nip37.Draft, wrapperTime: Long, deleted: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val previous = read(owner, draft.dTag)
                val incoming = Entry(draft, pending = false, deleted = deleted, wrapperTime = wrapperTime)
                if (!accepts(previous, incoming)) false else {
                    write(owner, incoming)
                    true
                }
            }
        }

    suspend fun sync(owner: String, signer: NostrSigner, pool: RelayPool, permitted: () -> Boolean) {
        try {
        if (signer.pubkeyHex != owner || !permitted() || ConnectivityFlow.isOffline(app)) return
        syncLock.withLock {
            withContext(Dispatchers.IO) {
                for (entry in entries(owner).filter { it.pending }) {
                    if (!permitted() || ConnectivityFlow.isOffline(app)) break
                    try {
                        val draft = entry.draft
                        val inner = if (entry.deleted) "" else Nip37.serializeDraftContent(
                            owner, draft.kind, draft.content, draft.tags)
                        val encrypted = signer.nip44Encrypt(inner, owner)
                        if (!permitted()) break
                        val event = signer.signEvent(kind = Nip37.KIND_DRAFT, content = encrypted,
                            tags = Nip37.buildDraftTags(draft.dTag, draft.kind),
                            createdAt = maxOf(System.currentTimeMillis() / 1000, entry.wrapperTime + 1))
                        if (event.pubkey != owner || !permitted()) break
                        val targets = pool.getWriteRelayUrls().toSet()
                        if (targets.isEmpty()) break
                        pool.ensureWriteRelaysConnected()
                        val result = pool.publishWithConfirmation(event.id, showProgress = false, targets = targets) {
                            if (!permitted() || synchronized(lock) { read(owner, draft.dTag)?.revision != entry.revision }) 0
                            else pool.sendToWriteRelays(ClientMessage.event(event))
                        }
                        if (result.confirmed) synchronized(lock) {
                            if (read(owner, draft.dTag)?.revision == entry.revision) {
                                write(owner, entry.copy(pending = false, wrapperTime = event.created_at,
                                    draft = draft.copy(wrapperEventId = event.id)))
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Keep the encrypted revision pending for a later foreground attempt.
                    }
                }
            }
        }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Access failure: preserve encrypted state and retry on next foreground load.
        }
    }

    companion object {
        private val lock = Any()
        private val syncLock = Mutex()
        internal fun accepts(previous: Entry?, incoming: Entry): Boolean {
            if (previous == null) return true
            if (previous.pending || previous.deleted) return false
            return incoming.wrapperTime > previous.wrapperTime ||
                (incoming.wrapperTime == previous.wrapperTime &&
                    incoming.draft.wrapperEventId < previous.draft.wrapperEventId)
        }
    }
}
