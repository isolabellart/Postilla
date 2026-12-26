package com.darkwisp.app.repo

/** A target's payment identities, amounts and details expire as a single unit. */
internal class ZapLedger(private val capacity: Int) {
    init { require(capacity > 0) }

    private class Entry {
        val hashes = mutableSetOf<String>()
        val details = mutableListOf<ZapDetail>()
        var msats = 0L
        var own = false
    }

    private val targets = LinkedHashMap<String, Entry>(16, 0.75f, true)

    @Synchronized
    fun record(target: String, hash: String, msats: Long, detail: ZapDetail?, own: Boolean): Boolean {
        if (target.isBlank() || hash.isBlank() || msats <= 0) return false
        val entry = targets.getOrPut(target) { Entry() }
        if (msats > Long.MAX_VALUE - entry.msats || !entry.hashes.add(hash)) return false
        entry.msats += msats
        if (detail != null) entry.details.add(detail)
        if (own) entry.own = true
        if (targets.size > capacity) targets.remove(targets.keys.first())
        return true
    }

    @Synchronized fun sats(target: String): Long = (targets[target]?.msats ?: 0L) / 1000L
    @Synchronized fun details(target: String): List<ZapDetail> = targets[target]?.details?.toList().orEmpty()
    @Synchronized fun hasOwn(target: String): Boolean = targets[target]?.own == true
    @Synchronized fun clear() = targets.clear()
}
