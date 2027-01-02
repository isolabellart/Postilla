package com.darkwisp.app.nostr

/** Nostr Archives scheduler accepts events 60 seconds to 90 days ahead. */
internal object SchedulerPolicy {
    fun validTime(timestamp: Long, now: Long): Boolean =
        timestamp >= now + 60L && timestamp <= now + 90L * 24L * 60L * 60L
    fun cancelled(message: String): Boolean = message == "cancelled 1 scheduled event(s)"
}
