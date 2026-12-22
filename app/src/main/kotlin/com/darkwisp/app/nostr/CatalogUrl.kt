package com.darkwisp.app.nostr

import java.net.URI

/** Public kind-0 extension. No credentials, ambiguous authorities or local addresses. */
internal fun catalogUrl(input: String?): String? {
    val value = input?.trim()?.takeIf { it.length in 10..2048 } ?: return null
    if (value.contains('\\') || value.contains("nsec1", ignoreCase = true)) return null
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    val host = uri.host ?: return null
    if (!uri.scheme.equals("https", true) || uri.rawUserInfo != null ||
        uri.port !in listOf(-1, 443) || !host.contains('.') ||
        !host.last().isLetter() || host.endsWith(".local", true) ||
        host.endsWith(".localhost", true) || host.endsWith(".internal", true)) return null
    return uri.toASCIIString()
}
