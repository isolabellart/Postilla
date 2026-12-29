package com.darkwisp.app.performance

/** Cold navigation only: no relay quorum or image decoding is required. */
internal object StartupReadiness {
    const val HEAD_SETTLE_MS = 120L
    const val HEAD_LIMIT_MS = 600L
    const val OFFLINE_EMPTY_LIMIT_MS = 1_500L
    const val ONLINE_EMPTY_LIMIT_MS = 6_000L
    const val LAYOUT_LIMIT_MS = 2_300L

    fun canRevealFeed(
        sameAccount: Boolean, switching: Boolean, hasFeed: Boolean,
        stableMs: Long, firstFeedMs: Long, elapsedMs: Long,
        initialDone: Boolean, offline: Boolean
    ): Boolean {
        if (!sameAccount || switching) return false
        if (hasFeed) return stableMs >= HEAD_SETTLE_MS || firstFeedMs >= HEAD_LIMIT_MS
        return initialDone || elapsedMs >= if (offline) OFFLINE_EMPTY_LIMIT_MS else ONLINE_EMPTY_LIMIT_MS
    }
}
