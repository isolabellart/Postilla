package com.darkwisp.app.repo

import org.junit.Assert.*
import org.junit.Test
import kotlin.concurrent.thread

class ZapLedgerTest {
    private val ledger = ZapLedger(2)
    private val first = ZapDetail("author", 1, "one", receiptEventId = "r1")

    @Test fun repeatedAuthorDistinctPaymentsAndReplay() {
        assertTrue(ledger.record("a", "p", 1500, first, true))
        assertFalse(ledger.record("a", "p", 1500, first.copy(receiptEventId = "alias"), true))
        val next = first.copy(message = "two", receiptEventId = "r2")
        assertTrue(ledger.record("a", "q", 1500, next, true))
        assertEquals(3L, ledger.sats("a"))
        assertEquals(listOf(first, next), ledger.details("a"))
        assertTrue(ledger.hasOwn("a"))
    }

    @Test fun concurrentRelayDeliveriesOnlyCountOnce() {
        val workers = List(8) {
            thread { repeat(200) { ledger.record("a", "p$it", 1000, first, false) } }
        }
        workers.forEach { it.join() }
        assertEquals(200L, ledger.sats("a"))
        assertEquals(200, ledger.details("a").size)
        assertFalse(ledger.hasOwn("a"))
    }

    @Test fun invalidAmountsEvictionAndSessionReset() {
        assertFalse(ledger.record("a", "p", 0, first, true))
        assertTrue(ledger.record("a", "p", 1000, first, true))
        assertFalse(ledger.record("a", "q", Long.MAX_VALUE, null, false))
        assertTrue(ledger.record("a", "q", 1000, null, false))
        ledger.record("b", "r", 1000, null, false)
        ledger.record("c", "s", 1000, null, false)
        assertFalse(ledger.hasOwn("a"))
        assertTrue(ledger.details("a").isEmpty())
        assertEquals(0L, ledger.sats("a"))
        assertTrue(ledger.record("a", "p", 1000, first, true))
        ledger.clear()
        assertEquals(0L, ledger.sats("a"))
        assertTrue(ledger.details("a").isEmpty())
        assertFalse(ledger.hasOwn("a"))
    }
}
