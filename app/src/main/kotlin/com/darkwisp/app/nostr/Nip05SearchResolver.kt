package com.darkwisp.app.nostr

import com.darkwisp.app.relay.HttpClientFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.Request
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Resolve an explicitly entered NIP-05 ID. No redirects, local hosts, or unlimited response bodies. */
internal object Nip05SearchResolver {
    private val key = Regex("[0-9a-fA-F]{64}")

    private fun publicAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
            address.isSiteLocalAddress || address.isMulticastAddress) return false
        val bytes = address.address.map { it.toInt() and 255 }
        return if (bytes.size == 4) {
            bytes[0] !in listOf(0, 10, 127) &&
                !(bytes[0] == 169 && bytes[1] == 254) &&
                !(bytes[0] == 192 && (bytes[1] == 168 || (bytes[1] == 0 && bytes[2] in listOf(0, 2)))) &&
                !(bytes[0] == 198 && (bytes[1] in 18..19 || (bytes[1] == 51 && bytes[2] == 100))) &&
                !(bytes[0] == 203 && bytes[1] == 0 && bytes[2] == 113) &&
                !(bytes[0] == 100 && bytes[1] in 64..127) &&
                !(bytes[0] == 172 && bytes[1] in 16..31) && bytes[0] < 224
        } else {
            // Only globally scoped IPv6 unicast; no local, mapped or transition addresses.
            bytes.size == 16 && bytes[0] in 0x20..0x3f && !(bytes[0] == 0x20 && bytes[1] == 0x02)
        }
    }

    suspend fun resolve(target: SearchTarget.Nip05): String? = withContext(Dispatchers.IO) {
        try {
            val client = HttpClientFactory.getGeneralClient().newBuilder()
                .connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS))
                .followRedirects(false).followSslRedirects(false)
                .callTimeout(5, TimeUnit.SECONDS)
                .dns(object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> =
                        Dns.SYSTEM.lookup(hostname).filter(::publicAddress).ifEmpty { throw UnknownHostException(hostname) }
                }).build()
            val url = HttpUrl.Builder().scheme("https").host(target.domain)
                .addPathSegment(".well-known").addPathSegment("nostr.json").addQueryParameter("name", target.name).build()
            client.newCall(Request.Builder().url(url).header("Accept", "application/json").build()).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val source = response.body?.source() ?: return@withContext null
                if (source.request(65537L)) return@withContext null
                val names = Json.parseToJsonElement(source.readUtf8()).jsonObject["names"]?.jsonObject
                    ?: return@withContext null
                val value = names.entries.firstOrNull { it.key.equals(target.name, ignoreCase = true) }?.value?.jsonPrimitive?.content
                value?.takeIf { key.matches(it) }?.lowercase()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
}
