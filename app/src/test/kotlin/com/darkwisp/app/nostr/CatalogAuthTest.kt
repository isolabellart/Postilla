package com.darkwisp.app.nostr

import org.junit.Assert.*
import org.junit.Test

class CatalogAuthTest {
    private val origin = "https://shop.example"
    private val challenge = "ab".repeat(32)

    @Test fun exactOriginOnly() {
        assertEquals(origin, catalogOrigin("https://SHOP.example:443/gallery#/a"))
        assertNotEquals(origin, catalogOrigin("https://shop.example.other.org"))
        for (invalid in listOf("https://shop.example@evil.org", "https://shop.example:444",
            "http://shop.example", "file:///gallery", "https://127.0.0.1", "https://shop.example\\@evil.org")) {
            assertNull(catalogOrigin(invalid))
        }
    }

    @Test fun scriptsRequireConsentOrAnExistingSessionGrant() {
        assertFalse(catalogScriptAllowed(origin, origin, false, false))
        assertTrue(catalogScriptAllowed(origin, "https://SHOP.example:443/store", true, false))
        assertTrue(catalogScriptAllowed(origin, origin, false, true))
        assertFalse(CatalogConsent(false).consume())
    }

    @Test fun consentCannotAuthorizeAnotherOriginOrLocalContent() {
        for (target in listOf("https://shop.example.other.org", "https://shop.example@other.org",
            "https://shop.example:8443", "http://shop.example", "file:///shop",
            "content://shop.example/item", "data:text/html,hello", "about:blank")) {
            assertFalse(catalogScriptAllowed(origin, target, true, false))
            assertFalse(catalogScriptAllowed(origin, target, false, true))
        }
    }

    @Test fun fixedLoginTarget() {
        assertEquals(listOf(listOf("u", "$origin/api/nostr/login/verify"), listOf("method", "POST"),
            listOf("domain", "shop.example"), listOf("challenge", challenge)), catalogTags(origin, challenge))
    }

    @Test fun rejectUntrustedSigningInput() {
        for (invalid in listOf("", challenge.drop(1), challenge + "a", "z".repeat(64), """{"kind":1}"""))
            assertNull(catalogTags(origin, invalid))
        assertNull(catalogTags("$origin/path", challenge))
        assertNull(catalogTags("http://shop.example", challenge))
    }

    @Test fun previousSessionDoesNotAuthorizeSigning() {
        assertFalse(CatalogConsent(false).consume())
        val grant = CatalogConsent(true)
        assertTrue(grant.consume())
        assertFalse(grant.consume())
    }
}
