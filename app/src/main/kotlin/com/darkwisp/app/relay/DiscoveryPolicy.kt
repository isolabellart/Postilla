package com.darkwisp.app.relay

import com.darkwisp.app.nostr.*
import java.net.InetAddress
import java.net.URI
import java.net.UnknownHostException
import okhttp3.Dns
import okhttp3.OkHttpClient

internal object DiscoveryPolicy {
    const val SCRUPLE = "wss://marketplace.scruple.money/ws"
    val markets = listOf(SCRUPLE, "wss://relay.barattolo.store", "wss://relay.plebeian.market", "wss://relay.conduit.market")
    private val domain = Regex("""(?:[A-Za-z0-9-]+\.)+[A-Za-z]{2,63}""")
    private val reserved = listOf(".local", ".lan", ".internal", ".localhost", ".home.arpa", ".onion", ".invalid", ".test")
    fun url(raw: String): String? = runCatching {
        require(raw.length in 8..512)
        val uri = URI(raw.trim())
        val host = requireNotNull(uri.host).lowercase()
        require(uri.scheme == "wss" && uri.rawAuthority.equals(host, true) && domain.matches(host))
        require(reserved.none { host.endsWith(it) })
        require(uri.rawQuery == null && uri.rawFragment == null && uri.rawPath.matches(Regex("""[/A-Za-z0-9._~-]*""")))
        // URI.normalize() can retain leading parent segments above the root.
        require(uri.rawPath.split('/').none { it == "." || it == ".." })
        require(uri.normalize() == uri)
        "wss://" + host + uri.rawPath.removeSuffixIfRoot()
    }.getOrNull()

    private fun String.removeSuffixIfRoot() = if (this == "/") "" else this

    fun routable(ip: InetAddress): Boolean {
        if (ip.isAnyLocalAddress || ip.isLoopbackAddress || ip.isSiteLocalAddress ||
            ip.isLinkLocalAddress || ip.isMulticastAddress) return false
        val b = ip.address.map { it.toInt() and 255 }
        if (b.size == 16) return b[0] in 32..63 &&
            !(b[0] == 32 && (b[1] == 2 || b[1] == 1 &&
                (b[2] < 2 || b[2] == 13 && b[3] == 184))) &&
            !(b[0] == 63 && b[1] == 255 && b[2] < 16)
        return b.size == 4 && b[0] in 1..223 && !(b[0] == 100 && b[1] in 64..127) &&
            !(b[0] == 192 && (b[1] == 0 || b[1] == 88 && b[2] == 99)) &&
            !(b[0] == 198 && (b[1] in 18..19 || b[1] == 51 && b[2] == 100)) &&
            !(b[0] == 203 && b[1] == 0 && b[2] == 113)
    }

    // Validate the actual answers used by OkHttp on every connection. No separate DNS preflight.
    fun client(base: OkHttpClient): OkHttpClient = base.newBuilder()
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> =
                base.dns.lookup(hostname).also {
                    if (it.isEmpty() || !it.all(DiscoveryPolicy::routable)) throw UnknownHostException("Non-public destination")
                }
        })
        .proxySelector(object : java.net.ProxySelector() {
            override fun select(uri: URI): List<java.net.Proxy> {
                val route = base.proxySelector.select(uri)
                if (route.any { it.type() != java.net.Proxy.Type.DIRECT }) throw java.io.IOException("Proxy route unavailable")
                return route
            }
            override fun connectFailed(uri: URI, sa: java.net.SocketAddress, ioe: java.io.IOException) = Unit
        })
        .addInterceptor { chain ->
            // A remote DNS proxy prevents address validation. Never fall back to direct DNS.
            if (HttpClientFactory.torSocksFlow.value != HttpClientFactory.TorSocks.Off ||
                base.proxy?.type()?.let { it != java.net.Proxy.Type.DIRECT } == true) {
                throw java.io.IOException("Public route unavailable")
            }
            chain.proceed(chain.request())
        }.build()

    private val nonPublicKinds = setOf(4, 13, 14, 1059, 1060, 23194, 23195, 24133)
    fun accepts(e: NostrEvent, filter: Filter, now: Long): Boolean =
        e.created_at in 0L..(now + 30L) && e.kind !in nonPublicKinds &&
            filter.authors?.contains(e.pubkey) != false && filter.ids?.contains(e.id) != false &&
            filter.kinds?.contains(e.kind) != false &&
            (filter.until == null || e.created_at <= filter.until) &&
            (filter.dTags == null || e.tags.firstOrNull { it.firstOrNull() == "d" }?.getOrNull(1)
                ?.let { it in filter.dTags } == true)

    fun searchText(value: String): String? {
        val text = value.trim()
        return text.takeIf { it.length in 3..96 && it.all { c -> c.isLetterOrDigit() || c in " -._" } &&
            !Regex("(?i)(?:nsec|ncryptsec|npub|naddr|note|nevent|nprofile|lnbc|lnurl)1|[0-9a-f]{64}").containsMatchIn(it) }
    }
}
