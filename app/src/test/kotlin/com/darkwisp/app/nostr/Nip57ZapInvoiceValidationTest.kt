package com.darkwisp.app.nostr

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class Nip57ZapInvoiceValidationTest {
    private data class Fixture(
        val request: NostrEvent,
        val recipient: String,
        val lud16: String,
        val decoded: Bolt11.DecodedInvoice
    )

    private fun fixture(extra: List<List<String>> = emptyList()): Fixture {
        val sender = Keys.generate()
        val recipient = "ab".repeat(32)
        val lud16 = "artist@example.com"
        val amountMsats = 125_000L
        val request = NostrEvent.create(
            privkey = sender.privkey,
            pubkey = sender.pubkey,
            kind = 9734,
            content = "test zap",
            tags = listOf(
                listOf("p", recipient),
                listOf("amount", amountMsats.toString()),
                listOf("lnurl", lud16)
            ) + extra
        )
        val descriptionHash = MessageDigest.getInstance("SHA-256")
            .digest(request.toJson().toByteArray(Charsets.UTF_8)).toHex()
        return Fixture(
            request = request,
            recipient = recipient,
            lud16 = lud16,
            decoded = Bolt11.DecodedInvoice(
                amountSats = 125,
                paymentHash = "cd".repeat(32),
                description = null,
                expiry = 3600,
                timestamp = 1_000,
                amountMsats = amountMsats,
                descriptionHash = descriptionHash
            )
        )
    }

    @Test
    fun acceptsInvoiceBoundToExactZapRequestAndRecipient() {
        val f = fixture()
        assertTrue(
            Nip57.validateZapInvoice(
                f.decoded, 125_000L, f.request, f.recipient, f.lud16, "ef".repeat(32),
                nowSeconds = 2_000
            )
        )
    }

    @Test
    fun rejectsWrongAmountAndMalformedOrMissingLnurlServiceIdentity() {
        val f = fixture()
        assertFalse(Nip57.validateZapInvoice(f.decoded, 126_000L, f.request, f.recipient, f.lud16, "ef".repeat(32), 2_000))
        assertFalse(Nip57.validateZapInvoice(f.decoded, 125_000L, f.request, f.recipient, f.lud16, "not-a-pubkey", 2_000))
        assertFalse(Nip57.validateZapInvoice(f.decoded, 125_000L, f.request, f.recipient, f.lud16, null, 2_000))
    }

    @Test
    fun rejectsMismatchedDescriptionHashExpiredInvoiceAndTamperedRequest() {
        val f = fixture()
        assertFalse(
            Nip57.validateZapInvoice(
                f.decoded.copy(descriptionHash = "ef".repeat(32)),
                125_000L, f.request, f.recipient, f.lud16, "ef".repeat(32), 2_000
            )
        )
        assertFalse(
            Nip57.validateZapInvoice(
                f.decoded.copy(timestamp = 0, expiry = 1),
                125_000L, f.request, f.recipient, f.lud16, "ef".repeat(32), 2_000
            )
        )
        assertFalse(
            Nip57.validateZapInvoice(
                f.decoded, 125_000L, f.request.copy(content = "tampered"),
                f.recipient, f.lud16, "ef".repeat(32), 2_000
            )
        )
    }

    @Test
    fun callbackMustUseHttpsWithoutEmbeddedCredentials() {
        assertTrue(Nip57.isSecureCallbackUrl("https://wallet.example/lnurl/callback"))
        assertFalse(Nip57.isSecureCallbackUrl("http://wallet.example/callback"))
        assertFalse(Nip57.isSecureCallbackUrl("https://user:pass@wallet.example/callback"))
        assertFalse(Nip57.isSecureCallbackUrl("https://wallet.example/callback#fragment"))
    }

    @Test fun duplicateDestinationFieldsAreRejectedEvenWhenSigned() {
        for (tag in listOf("p", "amount", "lnurl")) {
            val f = fixture(listOf(listOf(tag, "other")))
            assertFalse(Nip57.validateZapInvoice(f.decoded, 125_000L, f.request, f.recipient, f.lud16, "ef".repeat(32), 2_000))
        }
    }

    @Test fun discoveryAndCallbacksKeepAmountAndIdentityUnambiguous() {
        assertTrue(Nip57.lightningEndpoint("studio+tip@example.com") == "https://example.com/.well-known/lnurlp/studio+tip")
        for (s in listOf("..@example.com", "a@b@example.com", "a@example.com/x", "a@example.com?y", "a@127.0.0.1")) {
            assertTrue(Nip57.lightningEndpoint(s) == null)
        }
        assertTrue(Nip57.isSecureCallbackUrl("https://example.com/ln?session=test"))
        assertFalse(Nip57.isSecureCallbackUrl("https://example.com/ln?%61mount=1"))
        assertFalse(Nip57.isSecureCallbackUrl("https://example.com/ln?nostr=x"))
    }

    @Test fun onlySignedOfferResponsesForThisRequestAndPayerMatch() {
        val service = Keys.generate()
        val payer = "ab".repeat(32)
        val id = "cd".repeat(32)
        val tags = listOf(listOf("p", payer), listOf("e", id), listOf("clink_version", "1"))
        fun event(fields: List<List<String>>) = NostrEvent.create(privkey = service.privkey,
            pubkey = service.pubkey, kind = 21001, content = "synthetic", tags = fields)
        val valid = event(tags)
        fun matches(response: NostrEvent) = com.darkwisp.app.repo.NofferClient.matchesResponse(response, service.pubkey.toHex(), payer, id)
        assertTrue(matches(valid))
        assertFalse(matches(valid.copy(content = "changed")))
        assertFalse(matches(event(tags + listOf(listOf("e", id)))))
        assertFalse(matches(event(tags.filter { it.first() != "p" })))
        assertFalse(matches(event(tags.map { if (it.first() == "e") listOf("e", payer) else it })))
    }
}
