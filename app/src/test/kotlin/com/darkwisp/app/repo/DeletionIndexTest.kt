package com.darkwisp.app.repo

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class DeletionIndexTest {
    @Test fun concurrentRelaysNeverLoseCoordinates() {
        var saved = emptySet<String>()
        runBlocking {
            val index = DeletionIndex(setOf("before"), this + Dispatchers.Default) { saved = it }
            coroutineScope {
                repeat(8) { source ->
                    launch(Dispatchers.Default) {
                        repeat(1000) { i ->
                            val coord = "30402:$source:$i"
                            index.add(coord)
                            index.add(coord)
                            assertTrue(coord in index)
                        }
                    }
                }
            }
        }
        assertEquals(8001, saved.size)
        assertTrue("before" in saved)
    }

    @Test fun pendingWritesBelongToTheirOwnerAndExplicitClearIsScoped() {
        val a = mutableListOf<Set<String>>()
        val b = mutableListOf<Set<String>>()
        runBlocking {
            val first = DeletionIndex(setOf("old"), this) { a.add(it) }
            val second = DeletionIndex(emptySet(), this) { b.add(it) }
            first.add("one")
            second.add("two")
            first.add("three")
            assertFalse("two" in first)
            assertTrue("old" in first)
            second.clear()
        }
        assertEquals(listOf(setOf("old", "one", "three")), a)
        assertEquals(listOf(emptySet<String>()), b)
    }
}
