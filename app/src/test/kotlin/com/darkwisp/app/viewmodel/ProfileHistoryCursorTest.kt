package com.darkwisp.app.viewmodel

import org.junit.Assert.*
import org.junit.Test

class ProfileHistoryCursorTest {
    @Test fun overlapsTimestampRatherThanSkippingIt() {
        val cursor = ProfileHistoryCursor().advance(listOf(120L, 110L, 100L))
        assertEquals(100L, cursor.until)
        val saturated = cursor.advance(List(50) { 100L })
        assertEquals(100L, saturated.until)
        assertEquals(100, saturated.limit)
        assertEquals(99L, saturated.advance(listOf(100L)).until)
    }

    @Test fun emptyPageFinishesOnlyThatRelayAndStream() {
        val notes = ProfileHistoryCursor().advance(listOf(20L, 10L))
        val articles = ProfileHistoryCursor().advance(listOf(1000L))
        assertTrue(notes.advance(emptyList()).exhausted)
        assertFalse(articles.exhausted)
        assertEquals(1000L, articles.until)
    }
}
