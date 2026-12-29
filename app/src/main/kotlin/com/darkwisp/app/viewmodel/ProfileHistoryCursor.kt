package com.darkwisp.app.viewmodel

/** Inclusive relay-local pagination; do not jump over a timestamp shared by many events. */
internal data class ProfileHistoryCursor(val until: Long? = null, val limit: Int = 50, val exhausted: Boolean = false) {
    fun advance(timestamps: Collection<Long>): ProfileHistoryCursor {
        if (timestamps.isEmpty()) return copy(exhausted = true)
        val oldest = timestamps.minOrNull() ?: return this
        if (until == null || oldest < until) return ProfileHistoryCursor(until = oldest)
        if (timestamps.size >= limit) return copy(limit = (limit * 2).coerceAtMost(400))
        return if (until <= 0) copy(exhausted = true) else ProfileHistoryCursor(until = until - 1)
    }
}
