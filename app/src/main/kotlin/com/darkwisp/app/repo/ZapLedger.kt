package com.darkwisp.app.repo

/** A target's payment identities, amounts and details expire as a single unit. */
internal class ZapLedger(private val capacity: Int) {
    init { require(capacity > 0) }

    private class Payment(val msats: Long, val detail: ZapDetail?, val own: Boolean)
    private class Entry {
        val payments = linkedMapOf<String, Payment>()
        var msats = 0L
        var own = false
    }

    private val targets = LinkedHashMap<String, Entry>(16, 0.75f, true)

    @Synchronized
    fun record(target: String, hash: String, msats: Long, detail: ZapDetail?, own: Boolean): Boolean {
        if (target.isBlank() || hash.isBlank() || msats <= 0) return false
        val entry = targets.getOrPut(target) { Entry() }
        if (msats > Long.MAX_VALUE - entry.msats || hash in entry.payments) return false
        entry.msats += msats
        entry.payments[hash] = Payment(msats, detail, own)
        if (own) entry.own = true
        if (targets.size > capacity) targets.remove(targets.keys.first())
        return true
    }

    // A receipt can be verified before its e-tag is known to identify an article.
    @Synchronized fun bind(id: String, coordinate: String): Boolean {
        if (id == coordinate) return false
        val initial = targets.remove(id) ?: return false
        initial.payments.forEach { (hash, p) -> record(coordinate, hash, p.msats, p.detail, p.own) }
        return true
    }

    @Synchronized fun sats(target: String): Long = (targets[target]?.msats ?: 0L) / 1000L
    @Synchronized fun details(target: String): List<ZapDetail> = targets[target]?.payments?.values?.mapNotNull { it.detail }.orEmpty()
    @Synchronized fun hasOwn(target: String): Boolean = targets[target]?.own == true
    @Synchronized fun clear() = targets.clear()
}
