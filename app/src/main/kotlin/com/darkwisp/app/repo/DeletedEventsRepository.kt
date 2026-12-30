package com.darkwisp.app.repo

import android.content.Context
import com.darkwisp.app.nostr.NostrEvent
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** One writer per key. Never iterate a mutable HashSet on a relay or UI callback. */
internal class DeletionIndex(
    initial: Set<String>,
    private val scope: CoroutineScope,
    private val persist: (Set<String>) -> Unit
) {
    private val entries = ConcurrentHashMap.newKeySet<String>().apply { addAll(initial) }
    private val dirty = AtomicBoolean()
    private val writing = AtomicBoolean()

    operator fun contains(value: String) = entries.contains(value)
    fun add(value: String) {
        if (entries.add(value)) changed()
    }

    fun clear() {
        entries.clear()
        changed()
    }

    private fun changed() {
        dirty.set(true)
        if (!writing.compareAndSet(false, true)) return
        scope.launch {
            try {
                // A concurrent addition schedules another pass, including during apply().
                while (dirty.getAndSet(false)) persist(HashSet(entries))
            } finally {
                writing.set(false)
                if (dirty.get()) changed()
            }
        }
    }
}

class DeletedEventsRepository(private val context: Context, pubkeyHex: String? = null) {
    private class Account(val ids: DeletionIndex, val addresses: DeletionIndex)

    // A queued write holds its own index alive. A quick A -> B -> A switch must
    // reuse it even before SharedPreferences has received the pending values.
    private val pending = ConcurrentHashMap<String, WeakReference<DeletionIndex>>()
    private val writer = CoroutineScope(Dispatchers.IO)

    private fun account(pubkey: String?): Account {
        val name = prefsName(pubkey)
        val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        pending.forEach { (key, ref) -> if (ref.get() == null) pending.remove(key, ref) }
        fun index(key: String): DeletionIndex {
            val id = "$name/$key"
            var fresh: DeletionIndex? = null
            while (true) {
                val previous = pending[id]
                previous?.get()?.let { return it }
                val next = fresh ?: DeletionIndex(prefs.getStringSet(key, null).orEmpty(), writer) { snapshot ->
                    prefs.edit().putStringSet(key, snapshot).apply()
                }.also { fresh = it }
                val ref = WeakReference(next)
                if (previous == null && pending.putIfAbsent(id, ref) == null) return next
                if (previous != null && pending.replace(id, previous, ref)) return next
            }
        }
        return Account(index("deleted_event_ids"), index("deleted_event_addresses"))
    }

    @Volatile private var current = account(pubkeyHex)

    fun markDeleted(eventId: String) = current.ids.add(eventId)
    fun isDeleted(eventId: String): Boolean = eventId in current.ids
    fun markDeletedAddress(coord: String) = current.addresses.add(coord)
    fun markDeletedAddress(kind: Int, pubkey: String, dTag: String) =
        markDeletedAddress(addressCoord(kind, pubkey, dTag))
    fun isAddressDeleted(coord: String): Boolean = coord in current.addresses
    fun isAddressDeleted(kind: Int, pubkey: String, dTag: String): Boolean =
        isAddressDeleted(addressCoord(kind, pubkey, dTag))

    fun isEventDeleted(event: NostrEvent): Boolean {
        val owner = current
        if (event.id in owner.ids) return true
        if (event.kind !in 30000..39999) return false
        val dTag = event.tags.firstOrNull { it.size >= 2 && it[0] == "d" }?.get(1) ?: ""
        return addressCoord(event.kind, event.pubkey, dTag) in owner.addresses
    }

    fun clear() {
        val owner = current
        owner.ids.clear()
        owner.addresses.clear()
    }

    fun reload(pubkeyHex: String?) {
        current = account(pubkeyHex)
    }

    companion object {
        fun addressCoord(kind: Int, pubkey: String, dTag: String): String = "$kind:$pubkey:$dTag"

        private fun prefsName(pubkeyHex: String?): String =
            if (pubkeyHex != null) "wisp_deleted_events_$pubkeyHex" else "wisp_deleted_events"
    }
}
