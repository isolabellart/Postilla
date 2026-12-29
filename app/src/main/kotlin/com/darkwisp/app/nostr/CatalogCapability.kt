package com.darkwisp.app.nostr

import com.darkwisp.app.relay.HttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.Dns
import okhttp3.Request
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Compatibility only. This never authenticates a site or authorizes a signature. */
internal fun catalogProtocol(origin: String, me: JsonObject, challenge: JsonObject): Boolean {
    if (me["pubkey"] != JsonPrimitive("") || me["isOwner"] != JsonPrimitive(false)) return false
    val domain = challenge["domain"] as? JsonPrimitive ?: return false
    val nonce = challenge["challenge"] as? JsonPrimitive ?: return false
    return domain.isString && nonce.isString &&
        domain.content.lowercase() == origin.removePrefix("https://") &&
        catalogTags(origin, nonce.content) != null
}

internal object PublicCatalogDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> =
        Dns.SYSTEM.lookup(hostname).filterNot {
            it.isAnyLocalAddress || it.isLoopbackAddress || it.isLinkLocalAddress ||
                it.isSiteLocalAddress || it.isMulticastAddress ||
                (it.address.size == 16 && (it.address[0].toInt() and 254) == 252) ||
                (it.address.size == 4 && it.address[0].toInt() == 100 && (it.address[1].toInt() and 192) == 64)
        }.ifEmpty { throw UnknownHostException() }
}

/** Only for the URL the owner chooses to save. Never probe a viewed profile.
 * No cookies, account information, user-supplied path, redirects or signer. */
internal suspend fun supportsCatalog(link: String): Boolean = withContext(Dispatchers.IO) {
    val origin = catalogOrigin(link) ?: return@withContext false
    try {
        val client = HttpClientFactory.getShortTimeoutClient().newBuilder()
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .dns(PublicCatalogDns).callTimeout(3, TimeUnit.SECONDS).build()
        fun read(path: String): JsonObject? {
            val request = Request.Builder().url(origin + "/api/nostr/" + path)
                .header("Accept", "application/json").header("Cache-Control", "no-store").build()
            return client.newCall(request).execute().use { response ->
                if (response.code != 200 || !response.header("Content-Type").orEmpty()
                        .substringBefore(';').trim().equals("application/json", true)) return@use null
                val data = response.peekBody(4097).bytes()
                if (data.size > 4096) return@use null
                Json.parseToJsonElement(data.decodeToString()) as? JsonObject
            }
        }
        val me = read("me") ?: return@withContext false
        if (me["pubkey"] != JsonPrimitive("") || me["isOwner"] != JsonPrimitive(false)) return@withContext false
        catalogProtocol(origin, me, read("login/challenge") ?: return@withContext false)
    } catch (_: java.io.IOException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }
}
