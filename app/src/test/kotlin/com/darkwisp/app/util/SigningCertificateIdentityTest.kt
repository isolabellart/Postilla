package com.darkwisp.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SigningCertificateIdentityTest {
    @Test
    fun digestUsesLowercaseHexAndAll64Characters() {
        val digest = SigningCertificateIdentity.sha256("abc".toByteArray())
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", digest)
        assertTrue(digest.matches(Regex("[0-9a-f]{64}")))
    }

    @Test
    fun includesAllDistinctCurrentSignersInStableOrder() {
        val first = "a".toByteArray()
        val second = "b".toByteArray()
        val expected = listOf(SigningCertificateIdentity.sha256(first),
            SigningCertificateIdentity.sha256(second)).sorted()
        assertEquals(expected, SigningCertificateIdentity.fingerprints(listOf(second, first, first)))
    }

    @Test
    fun unavailableOrMalformedSignersNeverReturnAnExpectedFingerprint() {
        assertTrue(SigningCertificateIdentity.fingerprints(emptyList()).isEmpty())
        assertTrue(SigningCertificateIdentity.fingerprints(listOf(byteArrayOf())).isEmpty())
        assertTrue(SigningCertificateIdentity.fingerprints(listOf("a".toByteArray(), byteArrayOf())).isEmpty())
    }
}
