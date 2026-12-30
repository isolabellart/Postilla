package com.darkwisp.app.nostr

import java.net.URI

/** Existing cookies allow a session check only. A signature needs a fresh tap. */
internal class CatalogConsent(private var permitted: Boolean) {
    fun consume(): Boolean {
        if (!permitted) return false
        permitted = false
        return true
    }
}

internal fun catalogOrigin(link: String): String? {
    val safe = catalogUrl(link) ?: return null
    val uri = URI(safe)
    val host = uri.host.lowercase()
    if (host.length > 253 || host.split('.').any { it.startsWith("xn--") }) return null
    if (uri.rawAuthority.lowercase() !in setOf(host, "$host:443")) return null
    return "https://$host"
}

/** Only the approved HTTPS origin may open a scripted top-level document.
 * A remembered grant permits session lookup, never a new signature. */
internal fun catalogScriptAllowed(
    origin: String, target: String, approved: Boolean, hasSessionGrant: Boolean
): Boolean = (approved || hasSessionGrant) && origin == catalogOrigin(target)

internal fun catalogTags(origin: String, challenge: String): List<List<String>>? {
    if (origin != catalogOrigin(origin) || !challenge.matches(Regex("[a-f0-9]{64}"))) return null
    return listOf(
        listOf("u", "$origin/api/nostr/login/verify"),
        listOf("method", "POST"),
        listOf("domain", origin.removePrefix("https://")),
        listOf("challenge", challenge)
    )
}

internal suspend fun signCatalogChallenge(signer: NostrSigner, origin: String, challenge: String): String {
    val tags = requireNotNull(catalogTags(origin, challenge))
    val now = System.currentTimeMillis() / 1000
    val event = signer.signEvent(27235, "", tags, now)
    require(event.kind == 27235 && event.pubkey == signer.pubkeyHex && event.content.isEmpty() &&
        event.tags == tags && event.created_at == now && event.verifySignature())
    return event.toJson()
}

/** A single in-memory document. Its message capability never appears in a URL. */
internal class CatalogDocument(origin: String) {
    val url = "$origin/.well-known/postilla-login-${java.util.UUID.randomUUID()}"
    val capability = java.util.UUID.randomUUID().toString()
    private val served = java.util.concurrent.atomic.AtomicBoolean()

    fun serve(target: String, method: String, main: Boolean): Boolean =
        main && method == "GET" && target == url && served.compareAndSet(false, true)

    fun message(target: String?, value: String): String? {
        val prefix = "$capability:"
        if (target != url || !served.get() || !value.startsWith(prefix)) return null
        return value.substring(prefix.length)
    }
}
