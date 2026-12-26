package com.darkwisp.app.db

import com.darkwisp.app.nostr.NostrEvent
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PendingWrapStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private val a = "a".repeat(64)
    private val b = "b".repeat(64)
    // Synthetic codec isolates file lifetime and admission rules from Android Keystore.
    private fun store() = PendingWrapStore(
        root = { folder.root },
        seal = { it.content.reversed() },
        open = { it.content.reversed() },
        verify = { it.sig == "test" }
    )

    private fun wrap(i: Int, owner: String = a) = NostrEvent(
        i.toString(16).padStart(64, '0'), "outer", 1L, 1059,
        listOf(listOf("p", owner)), "synthetic", "test"
    )

    @Test fun restartAndAccountRoundTrip() {
        val first = store()
        assertTrue(first.enqueue(a, wrap(1)))
        assertTrue(first.enqueue(a, wrap(1)))
        assertTrue(first.enqueue(b, wrap(2, b)))
        val next = store()
        assertEquals(listOf(wrap(1)), next.restore(a, emptySet()))
        assertTrue(next.restore(a, setOf(wrap(1).id)).isEmpty())
        next.clear(b)
        assertTrue(store().restore(b, emptySet()).isEmpty())
        assertEquals(listOf(wrap(1)), store().restore(a, emptySet()))
        next.complete(a, wrap(1).id)
        assertTrue(store().restore(a, emptySet()).isEmpty())
    }

    @Test fun refusesInvalidOrUnrelatedAndSkipsCorruptRows() {
        val queue = store()
        assertFalse(queue.enqueue(a, wrap(1, b)))
        assertFalse(queue.enqueue(a, wrap(1).copy(kind = 4)))
        assertFalse(queue.enqueue(a, wrap(1).copy(sig = "bad")))
        assertFalse(queue.enqueue(a, wrap(1).copy(id = "../invalid")))
        assertTrue(queue.enqueue(a, wrap(1)))
        assertTrue(queue.enqueue(a, wrap(2)))
        folder.root.resolve("pending-wraps/$a/" + wrap(1).id).writeText("invalid")
        assertEquals(listOf(wrap(2)), store().restore(a, emptySet()))
    }

    @Test fun survivesMoreThanTheMemoryRetryLimit() {
        val queue = store()
        for (i in 0..512) assertTrue(queue.enqueue(a, wrap(i)))
        val restored = store().restore(a, emptySet())
        assertEquals(513, restored.map { it.id }.toSet().size)
        assertTrue(wrap(0) in restored)
    }
}
