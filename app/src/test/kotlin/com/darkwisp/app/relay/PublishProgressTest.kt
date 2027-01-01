package com.darkwisp.app.relay

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.*
import org.junit.Test

class PublishProgressTest {
    private val progress = PublishProgress()
    private val results = MutableSharedFlow<PublishResult>(extraBufferCapacity = 8)
    private suspend fun publish(timeout: Long = 2000, send: suspend () -> Int) =
        progress.awaitConfirmation(results, "event", timeout, true, setOf("inbox"), send)

    @Test fun fastOkFiltersRelayIdAndRejection() = runBlocking {
        val outcome = publish {
            results.emit(PublishResult("other", "event", true, ""))
            results.emit(PublishResult("inbox", "other", true, ""))
            results.emit(PublishResult("inbox", "event", false, ""))
            results.emit(PublishResult("inbox", "event", true, ""))
            2
        }
        assertTrue(outcome.confirmed)
        assertNull(progress.state.value)
        assertEquals(0, results.subscriptionCount.value)
    }

    @Test fun noAckNoTargetFailureAndTimeoutReleaseCollector() = runBlocking {
        assertFalse(publish { 0 }.confirmed)
        assertFalse(publish(100) {
            results.emit(PublishResult("other", "event", true, ""))
            results.emit(PublishResult("inbox", "event", false, ""))
            2
        }.confirmed)
        assertTrue(runCatching { publish { error("failed") } }.isFailure)
        assertNull(progress.state.value)
        assertEquals(0, results.subscriptionCount.value)
    }

    @Test fun cancellingOldSendCannotClearNewerSend() = runBlocking {
        val first = launch(start = CoroutineStart.UNDISPATCHED) { publish { 2 } }
        val next = launch(start = CoroutineStart.UNDISPATCHED) { publish { 3 } }
        first.cancelAndJoin()
        assertEquals(BroadcastState(0, 3), progress.state.value)
        next.cancelAndJoin()
        assertNull(progress.state.value)
        assertEquals(0, results.subscriptionCount.value)
    }
    @Test fun scheduledPublicationRequiresOkFromSchedulerForExactEvent() = runBlocking {
        val target = "wss://scheduler.nostrarchives.com"
        val outcome = progress.awaitConfirmation(results, "scheduled", 100, false, setOf(target)) {
            results.emit(PublishResult("other", "scheduled", true, ""))
            results.emit(PublishResult(target, "different", true, ""))
            results.emit(PublishResult(target, "scheduled", false, "rejected"))
            1
        }
        assertFalse(outcome.confirmed)
        val accepted = progress.awaitConfirmation(results, "scheduled", 2000, false, setOf(target)) {
            results.emit(PublishResult(target, "scheduled", true, ""))
            1
        }
        assertTrue(accepted.confirmed)
        assertNull(progress.state.value)
        assertEquals(0, results.subscriptionCount.value)
    }

    @Test fun encryptedDraftRequiresWriteRelayAck() = runBlocking {
        val target = "write"
        assertFalse(progress.awaitConfirmation(results, "draft", 100, false, setOf(target)) {
            results.emit(PublishResult("read", "draft", true, ""))
            1
        }.confirmed)
        assertTrue(progress.awaitConfirmation(results, "draft", 2000, false, setOf(target)) {
            results.emit(PublishResult(target, "draft", true, ""))
            1
        }.confirmed)
    }
}
