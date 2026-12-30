package com.darkwisp.app.nostr

import org.junit.Assert.*
import org.junit.Test

class CatalogDocumentTest {
    private val origin = "https://shop.example"

    @Test fun onlyOneLocalMainFrameCanStartAuthentication() {
        val doc = CatalogDocument(origin)
        assertEquals(origin, catalogOrigin(doc.url))
        assertFalse(doc.url.contains(doc.capability))
        assertNull(doc.message(doc.url, "${doc.capability}:ready"))
        assertFalse(doc.serve(doc.url, "POST", true))
        assertFalse(doc.serve(doc.url, "GET", false))
        for (other in listOf("data:text/html;charset=utf-8;base64,", "about:blank",
            "$origin/gallery", doc.url + "?next=1", doc.url.replace("shop.", "other."))) {
            assertFalse(doc.serve(other, "GET", true))
        }
        assertTrue(doc.serve(doc.url, "GET", true))
        assertFalse(doc.serve(doc.url, "GET", true))
    }

    @Test fun oldWindowsStorePagesAndUnboundMessagesCannotSign() {
        val doc = CatalogDocument(origin)
        val other = CatalogDocument(origin)
        assertTrue(doc.serve(doc.url, "GET", true))
        val challenge = "ab".repeat(32)
        assertNull(doc.message(doc.url, challenge))
        assertNull(doc.message(doc.url, "${other.capability}:$challenge"))
        assertNull(doc.message("$origin/gallery", "${doc.capability}:ready"))
        assertNull(doc.message(other.url, "${doc.capability}:ready"))
        assertEquals(challenge, doc.message(doc.url, "${doc.capability}:$challenge"))
    }
}
