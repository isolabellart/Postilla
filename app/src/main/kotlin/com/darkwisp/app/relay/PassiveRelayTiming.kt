package com.darkwisp.app.relay

/** Bounded, passive REQ enqueue → EOSE measurement. Not network RTT.
 * One in-flight public feed sample per socket; no timers, probes, payloads or persisted IDs.
 */
internal class PassiveRelayTiming {
    private var pendingId: String? = null
    private var startedAt = 0L
    private var lastAt = Long.MIN_VALUE
    @Volatile var millis: Long? = null
        private set

    @Synchronized fun begin(id: String, now: Long) {
        if (!id.startsWith("feed")) return
        if (lastAt != Long.MIN_VALUE && now - lastAt < 30_000L) return
        if (pendingId != null && now - startedAt < 30_000L) return
        pendingId = id
        startedAt = now
    }

    @Synchronized fun failed(id: String) {
        if (pendingId == id) pendingId = null
    }

    @Synchronized fun completed(id: String, now: Long): Boolean {
        if (pendingId != id) return false
        pendingId = null
        val elapsed = now - startedAt
        if (elapsed !in 0L..30_000L) return false
        millis = elapsed
        lastAt = now
        return true
    }

    @Synchronized fun reset() {
        pendingId = null
        lastAt = Long.MIN_VALUE
        millis = null
    }
}
