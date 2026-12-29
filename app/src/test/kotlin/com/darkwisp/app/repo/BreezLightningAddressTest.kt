package com.darkwisp.app.repo

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

/** Based on Marc26z's PR #66; no network, signer, or payments. */
class BreezLightningAddressTest {
    @Test fun currentDomain() {
        assertEquals("@breez.cash", BreezLightningAddress.SUFFIX)
        assertTrue(BreezLightningAddress.isCurrent("alice@breez.cash"))
        assertTrue(BreezLightningAddress.isCurrent("alice@BREEZ.CASH"))
        assertTrue(BreezLightningAddress.isCurrent("a.b@breez.cash"))
        assertFalse(BreezLightningAddress.isCurrent("alice@breez.tips"))
    }
    @Test fun neverGuessAddressFromLegacy() {
        assertTrue(BreezLightningAddress.isLegacy("alice@breez.tips"))
        assertNull(BreezLightningAddress.profileMigration("alice@breez.tips", "alice@breez.tips"))
    }
    @Test fun onlySameUserAndExactDomain() {
        assertEquals("alice@breez.cash", BreezLightningAddress.profileMigration("alice@breez.cash", "alice@BREEZ.TIPS"))
        for (old in listOf(null, "ALICE@breez.tips", "other@breez.tips", "alice@breez.cash", "alice@other.example", "alice@breez.tips.evil", "alice@sub.breez.tips")) {
            assertNull(BreezLightningAddress.profileMigration("alice@breez.cash", old))
        }
    }
    @Test fun malformedAddressesRejected() {
        for (address in listOf("", "breez.cash", "@breez.cash", "a@b@breez.cash", ".a@breez.cash", "a..b@breez.cash", " a@breez.cash", "a@breez.cash/")) {
            assertFalse(BreezLightningAddress.isCurrent(address))
            assertNull(BreezLightningAddress.profileMigration(address, "a@breez.tips"))
        }
    }
    @Test fun preserveAllMetadata() {
        val raw = """{"name":"alice","lud16":"alice@breez.tips","website":"https://example.com","lud06":"old","extra":{"values":[1,2,null]}}"""
        val before = Json.parseToJsonElement(raw).jsonObject
        val updated = BreezLightningAddress.profileContentWithAddress(raw, "alice@breez.cash")!!
        val after = Json.parseToJsonElement(updated).jsonObject
        assertEquals(before - "lud16", after - "lud16")
        assertEquals("alice@breez.cash", after["lud16"]!!.jsonPrimitive.content)
    }
    @Test fun doNotReplaceMalformedProfileOrPublishLegacy() {
        for (raw in listOf("", "invalid json", "[]", "null", "42")) {
            assertNull(BreezLightningAddress.profileContentWithAddress(raw, "alice@breez.cash"))
        }
        assertNull(BreezLightningAddress.profileContentWithAddress("{}", "alice@breez.tips"))
        assertNull(BreezLightningAddress.profileAddress("""{"lud16":123}"""))
    }
    @Test fun newAddressCanBeAddedToValidProfile() {
        assertEquals("alice@breez.cash", BreezLightningAddress.profileAddress(
            BreezLightningAddress.profileContentWithAddress("""{"name":"alice"}""", "alice@breez.cash")!!))
    }
}
