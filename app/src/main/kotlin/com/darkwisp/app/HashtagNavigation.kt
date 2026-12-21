package com.darkwisp.app

// Hashtag tags are case-sensitive on relays; keep the exact case and Unicode.
internal fun normalizeHashtag(raw: String): String? =
    raw.trim().removePrefix("#").trim().takeIf { it.isNotEmpty() }

internal fun hashtagRoute(tag: String): String =
    "hashtag/${java.net.URLEncoder.encode(tag, "UTF-8").replace("+", "%20")}"
