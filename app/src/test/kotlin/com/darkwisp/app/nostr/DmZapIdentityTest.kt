package com.darkwisp.app.nostr

import org.junit.Assert.*
import org.junit.Test

class DmZapIdentityTest {
    private val first = DmZap("sender", 5, 42, "one")
    private val second = first.copy(receiptKey = "two")

    @Test fun twoPaymentsInSameSecondAndDuplicateDelivery() {
        val both = second.mergeInto(first.mergeInto(emptyList()))
        assertEquals(listOf(first, second), both)
        assertSame(both, first.copy(timestamp = 43).mergeInto(both))
        assertNotEquals(first.notificationKey("message"), second.notificationKey("message"))
    }

    @Test fun oneMatchingLegacyRowIsUpgradedWithoutAnExtraPayment() {
        val previous = listOf(first.copy(receiptKey = null))
        val upgraded = first.mergeInto(previous)
        assertEquals(listOf(first), upgraded)
        assertEquals(2, second.mergeInto(upgraded).size)
        assertEquals(2, second.copy(sats = 6).mergeInto(previous).size)
        assertSame(previous, first.copy(receiptKey = null).mergeInto(previous))
    }
}
