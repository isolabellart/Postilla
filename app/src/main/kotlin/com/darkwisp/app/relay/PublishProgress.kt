package com.darkwisp.app.relay

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Give the indicator to the latest foreground publication only. */
internal class PublishProgress {
    private val current = MutableStateFlow<BroadcastState?>(null)
    val state: StateFlow<BroadcastState?> = current
    private var owner: Any? = null

    @Synchronized fun begin(): Any = Any().also { owner = it; current.value = null }
    @Synchronized fun update(ticket: Any, accepted: Int, sent: Int) {
        if (owner === ticket) current.value = BroadcastState(accepted.coerceAtMost(sent), sent)
    }
    @Synchronized fun finish(ticket: Any) {
        if (owner === ticket) reset()
    }
    @Synchronized fun reset() {
        owner = null
        current.value = null
    }

    suspend fun awaitConfirmation(
        results: Flow<PublishResult>,
        eventId: String,
        timeoutMs: Long,
        showProgress: Boolean,
        targets: Set<String>?,
        send: suspend () -> Int
    ): PublishOutcome {
        val ticket = if (showProgress) begin() else null
        var sent = 0
        try {
            val confirmed = withTimeoutOrNull(timeoutMs) {
                coroutineScope {
                    // Subscribe before sending, including synchronous local OKs.
                    val ack = async(start = CoroutineStart.UNDISPATCHED) {
                        results.first { it.accepted && it.eventId == eventId &&
                            (targets == null || it.relayUrl in targets) }
                    }
                    try {
                        sent = send()
                        if (sent <= 0) return@coroutineScope false
                        if (ticket != null) update(ticket, 0, sent)
                        ack.await()
                        if (ticket != null) update(ticket, 1, sent)
                        true
                    } finally {
                        ack.cancel()
                    }
                }
            } ?: false
            return PublishOutcome(sent, confirmed)
        } finally {
            if (ticket != null) finish(ticket)
        }
    }
}
