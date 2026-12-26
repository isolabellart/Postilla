package com.darkwisp.app.viewmodel

import com.darkwisp.app.nostr.NostrEvent

/** Short-lived, in-memory receipts awaiting a profile. No payment or notification is inferred. */
internal class PendingZapProfiles(private val now: () -> Long = { System.nanoTime() }) {
    class Pending(
        val recipient: String, val event: NostrEvent, val relay: String, val subscription: String,
        val account: String, val generation: Long, val queued: Long
    )

    private val entries = LinkedHashMap<String, Pending>()

    @Synchronized fun clear() = entries.clear()

    @Synchronized
    fun offer(recipient: String, event: NostrEvent, relay: String, subscription: String,
              account: String, generation: Long) {
        if (event.kind != 9735 || event.id in entries || event.tags.size > 40 ||
            event.tags.any { it.size > 12 } || event.content.length > 4096 ||
            relay.length > 2048 || subscription.length > 256 ||
            event.tags.sumOf { tag -> tag.sumOf { it.length } } > 16384) return
        val time = now()
        if (entries.size >= 128) entries.remove(entries.keys.first())
        entries[event.id] = Pending(recipient, event, relay, subscription, account, generation, time)
    }

    @Synchronized
    fun take(recipient: String, account: String?, generation: Long?): List<Pending> {
        if (entries.isEmpty()) return emptyList()
        val time = now()
        val result = mutableListOf<Pending>()
        val iterator = entries.values.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (time - item.queued >= 60_000_000_000L ||
                item.account != account || item.generation != generation) {
                iterator.remove()
            } else if (item.recipient == recipient) {
                result.add(item)
                iterator.remove()
            }
        }
        return result
    }
}
