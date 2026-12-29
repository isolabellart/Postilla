package com.darkwisp.app.repo

import org.junit.Assert.*
import org.junit.Test

class StoryPaymentTest {
    @Test fun onlyOneExactOutgoingMatchCanResolveAnUncertainPayment() {
        val tx = WalletTransaction("outgoing", null, "ab", 1000, createdAt = 10, settledAt = 11)
        assertNull(matchingOutgoingStatus("ab", emptyList()))
        assertNull(matchingOutgoingStatus("ab", listOf(tx.copy(type = "incoming"))))
        assertNull(matchingOutgoingStatus("ca", listOf(tx)))
        assertNull(matchingOutgoingStatus("ab", listOf(tx, tx)))
        for (status in TransactionStatus.values()) {
            assertEquals(status, matchingOutgoingStatus("AB", listOf(tx.copy(status = status))))
        }
    }
}
