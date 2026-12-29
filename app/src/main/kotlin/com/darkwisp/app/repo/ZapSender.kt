package com.darkwisp.app.repo

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.darkwisp.app.nostr.Bolt11
import com.darkwisp.app.nostr.Keys
import com.darkwisp.app.nostr.Nip57
import com.darkwisp.app.nostr.NostrSigner
import com.darkwisp.app.nostr.NostrClientTag
import com.darkwisp.app.nostr.hexToByteArray
import java.security.MessageDigest
import com.darkwisp.app.relay.RelayPool
import okhttp3.OkHttpClient



internal class UnconfirmedZap : Exception()

internal fun matchingOutgoingStatus(hash: String, rows: List<WalletTransaction>): TransactionStatus? =
    rows.singleOrNull { it.type == "outgoing" && it.paymentHash.equals(hash, ignoreCase = true) }?.status

class ZapSender(
    private val keyRepo: KeyRepository,
    private val getWalletProvider: () -> WalletProvider,
    private val relayPool: RelayPool,
    private val relayListRepo: RelayListRepository,
    /** Provider, not a captured client: ZapSender outlives Tor toggles and must
     *  resolve the current client per LNURL request. */
    private val httpClient: () -> OkHttpClient,
    private val interfacePrefs: InterfacePreferences,
    private val generation: () -> Long = { 0L }
) {
    var signer: NostrSigner? = null

    companion object {
        private const val PREFS_NAME = "wisp_zap_recipients"
        private const val MAX_ENTRIES = 500

        /** In-memory map of payment hash → recipient pubkey for outgoing zaps. */
        private val _zapRecipients = LinkedHashMap<String, String>()
        private var prefs: SharedPreferences? = null
        private var pendingStories: SharedPreferences? = null
        private lateinit var resourcesContext: Context
        fun uncertainMessage(): String = resourcesContext.getString(com.darkwisp.app.R.string.zap_check_before_retry)
        fun storyActionError(): String = resourcesContext.getString(com.darkwisp.app.R.string.story_reaction_unconfirmed)

        /** Call once from Application.onCreate to enable persistence. */
        fun init(context: Context) {
            resourcesContext = context.applicationContext
            pendingStories = context.getSharedPreferences("postilla_pending_story_payments", Context.MODE_PRIVATE)
            prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            // Load persisted entries into memory
            synchronized(_zapRecipients) {
                prefs?.all?.forEach { (hash, pubkey) ->
                    if (pubkey is String) _zapRecipients[hash] = pubkey
                }
                if (_zapRecipients.isNotEmpty()) {
                    Log.d("ZapSender", "Loaded ${_zapRecipients.size} persisted zap recipients")
                }
            }
        }

        fun getZapRecipient(paymentHash: String): String? = synchronized(_zapRecipients) {
            _zapRecipients[paymentHash]
        }

        /**
         * Persist a payment hash → recipient pubkey mapping.
         * Called both at zap-send time and when resolving historical zap receipts.
         */
        fun persistRecipient(paymentHash: String, recipientPubkey: String) {
            synchronized(_zapRecipients) {
                if (_zapRecipients[paymentHash] == recipientPubkey) return
                _zapRecipients[paymentHash] = recipientPubkey
                while (_zapRecipients.size > MAX_ENTRIES) {
                    val first = _zapRecipients.keys.first()
                    _zapRecipients.remove(first)
                    prefs?.edit()?.remove(first)?.apply()
                }
            }
            prefs?.edit()?.putString(paymentHash, recipientPubkey)?.apply()
        }

        private fun recordZap(bolt11: String, recipientPubkey: String) {
            val decoded = Bolt11.decode(bolt11)
            val hash = decoded?.paymentHash ?: return
            persistRecipient(hash, recipientPubkey)
        }
    }

    suspend fun sendZap(
        recipientLud16: String,
        recipientPubkey: String,
        eventId: String?,
        amountMsats: Long,
        message: String = "",
        isAnonymous: Boolean = false,
        isPrivate: Boolean = false,
        extraTags: List<List<String>> = emptyList(),
        extraRelayHints: List<String> = emptyList(),
        eventCreatedAt: Long? = null,
        story: Boolean = false
    ): Result<Unit> {
        val owner = keyRepo.getPubkeyHex() ?: return Result.failure(Exception("No signer or keypair available"))
        val epoch = generation()
        val wallet = getWalletProvider()
        val originalSigner = signer
        fun current() = generation() == epoch && keyRepo.getPubkeyHex() == owner &&
            getWalletProvider() === wallet && originalSigner === signer
        fun invalid() = Result.failure<Unit>(SecurityException("Lightning invoice does not match the Zap request"))
        if (amountMsats <= 0L) return invalid()
        // Persist only the payment hash, never the invoice, preimage or keys.
        // Missing history (e.g. no list_transactions permission) is inconclusive.
        val pendingKey = if (story && eventId != null) "$owner/$eventId" else null
        val storage = pendingStories
        if (pendingKey != null) {
            if (storage == null) return invalid()
            val previous = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                storage.getString(pendingKey, null)
            }
            if (previous != null) {
                val status = kotlinx.coroutines.withTimeoutOrNull(15_000L) {
                    matchingOutgoingStatus(previous, wallet.listTransactions(limit = 100).getOrNull().orEmpty())
                }
                if (!current() || status == null || status == TransactionStatus.PENDING)
                    return Result.failure(UnconfirmedZap())
                val cleared = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    storage.edit().remove(pendingKey).commit()
                }
                if (!cleared) return Result.failure(UnconfirmedZap())
                // A tap reconciling a settled transfer must never start another payment.
                if (status == TransactionStatus.COMPLETED) return Result.success(Unit)
            }
        }
        // 1. LNURL discovery
        val payInfo = Nip57.resolveLud16(recipientLud16, httpClient())
            ?: return Result.failure(Exception("Could not resolve lightning address"))

        if (!current() || payInfo.nostrPubkey?.matches(Regex("(?i)^[0-9a-f]{64}$")) != true) return invalid()
        if (!payInfo.allowsNostr) {
            return Result.failure(Exception("Recipient does not support Nostr zaps"))
        }

        if (amountMsats < payInfo.minSendable || amountMsats > payInfo.maxSendable) {
            return Result.failure(Exception("Amount out of range (${payInfo.minSendable / 1000}-${payInfo.maxSendable / 1000} sats)"))
        }

        // 2. Build zap request (kind 9734). For DIP-03 private zaps we route
        // the receipt only to both parties' NIP-51 DM relays — assumed to be
        // AUTH-gated for reads — so the LNURL-published kind 9735 (which
        // carries the recipient pubkey, amount, and target note id) never lands
        // on a publicly readable relay. The anon-tag envelope hides the sender
        // identity as a second layer in case the LNURL ignores `relays` or one
        // of the DM relays turns out to serve reads unauthed.
        fun privateRelays(): List<String> {
            val theirs = relayListRepo.getDmRelays(recipientPubkey).orEmpty()
            val ours = relayPool.getDmRelayUrls()
            if (theirs.isEmpty() || ours.isEmpty()) return emptyList()
            return (listOf(theirs.first(), ours.first()) + theirs + ours).distinct().take(5)
        }
        val relayUrls = if (isPrivate) {
            privateRelays().ifEmpty {
                return Result.failure(Exception("Private zaps require DM relays on both sides"))
            }
        } else {
            val recipientRelays = relayListRepo.getReadRelays(recipientPubkey) ?: emptyList()
            val ourRelays = relayPool.getReadRelayUrls()
            (extraRelayHints + recipientRelays + ourRelays).distinct().take(5)
                .ifEmpty { relayPool.getRelayUrls().take(3) }
        }

        val allExtraTags = NostrClientTag.apply(
            extraTags,
            interfacePrefs.isClientTagEnabled()
        )

        val zapRequest = when {
            isAnonymous -> {
                val throwaway = Keys.generate()
                Nip57.buildZapRequest(
                    senderPrivkey = throwaway.privkey,
                    senderPubkey = throwaway.pubkey,
                    recipientPubkey = recipientPubkey,
                    eventId = eventId,
                    amountMsats = amountMsats,
                    relayUrls = relayUrls,
                    lnurl = recipientLud16,
                    message = message,
                    extraTags = allExtraTags
                )
            }
            isPrivate -> {
                // DIP-03 requires a concrete note target (id + created_at) to
                // derive the deterministic ephemeral key. Profile / addressable
                // zaps fall back to non-private at the UI gate; this is a
                // defensive guard.
                if (eventId == null || eventCreatedAt == null) {
                    return Result.failure(Exception("Private zaps require a note target"))
                }
                val keypair = keyRepo.getKeypair()
                    ?: return Result.failure(Exception("Private zaps require a local private key"))
                Nip57.buildPrivateZapRequest(
                    senderPrivkey = keypair.privkey,
                    senderPubkey = keypair.pubkey,
                    recipientPubkey = recipientPubkey,
                    eventId = eventId,
                    eventCreatedAt = eventCreatedAt,
                    amountMsats = amountMsats,
                    relayUrls = relayUrls,
                    lnurl = recipientLud16,
                    message = message,
                    extraTags = allExtraTags
                )
            }
            else -> {
                val s = signer
                val keypair = keyRepo.getKeypair()
                when {
                    s != null -> Nip57.buildZapRequestWithSigner(
                        signer = s,
                        recipientPubkey = recipientPubkey,
                        eventId = eventId,
                        amountMsats = amountMsats,
                        relayUrls = relayUrls,
                        lnurl = recipientLud16,
                        message = message,
                        extraTags = allExtraTags
                    )
                    keypair != null -> Nip57.buildZapRequest(
                        senderPrivkey = keypair.privkey,
                        senderPubkey = keypair.pubkey,
                        recipientPubkey = recipientPubkey,
                        eventId = eventId,
                        amountMsats = amountMsats,
                        relayUrls = relayUrls,
                        lnurl = recipientLud16,
                        message = message,
                        extraTags = allExtraTags
                    )
                    else -> return Result.failure(Exception("No signer or keypair available"))
                }
            }
        }

        if (!current() || (!isPrivate && !isAnonymous && zapRequest.pubkey != owner) ||
            (isPrivate && relayUrls != privateRelays())) return invalid()
        // 3. Fetch invoice from LNURL callback
        val bolt11 = Nip57.fetchInvoice(payInfo.callback, amountMsats, zapRequest, httpClient())
            ?: return Result.failure(Exception("Could not get invoice from lightning provider"))

        // 4. Fail closed unless the invoice is cryptographically bound to this
        // exact signed Zap request, amount and recipient identity.
        if (!Nip57.validateZapInvoice(
                invoice = bolt11,
                amountMsats = amountMsats,
                zapRequest = zapRequest,
                recipientPubkey = recipientPubkey,
                recipientLud16 = recipientLud16,
                lnurlPubkey = payInfo.nostrPubkey
            )
        ) {
            return Result.failure(SecurityException("Lightning invoice does not match the Zap request"))
        }

        if (!current() || (isPrivate && relayUrls != privateRelays())) return invalid()
        // 5. Record zap recipient for transaction history display
        recordZap(bolt11, recipientPubkey)

        // 6. Pay via wallet
        if (pendingKey != null) {
            val hash = Bolt11.decode(bolt11)?.paymentHash?.takeIf { it.isNotBlank() } ?: return invalid()
            val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                storage?.edit()?.putString(pendingKey, hash)?.commit() == true
            }
            if (!saved || !current()) return invalid()
        }
        val payResult = wallet.payInvoice(bolt11)
        if (payResult.getOrNull()?.settlement != PaymentSettlement.COMPLETED) {
            if (pendingKey != null || payResult.isSuccess) return Result.failure(UnconfirmedZap())
            return payResult.map { }
        }
        if (pendingKey != null) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            storage?.edit()?.remove(pendingKey)?.commit()
        }
        return Result.success(Unit)
    }
}
