package com.darkwisp.app.nostr

/** Explicit references never reach a full-text search endpoint. */
sealed class SearchTarget {
    data class Text(val query: String) : SearchTarget()
    data class Nip05(val name: String, val domain: String) : SearchTarget()
    data class Profile(val pubkey: String, val relays: List<String>) : SearchTarget()
    data class Event(val id: String, val author: String?, val relays: List<String>, val kind: Int? = null) : SearchTarget()
    data class Address(val kind: Int, val author: String, val d: String, val relays: List<String>) : SearchTarget()
    object Invalid : SearchTarget()

    companion object {
        private val hex = Regex("[0-9a-fA-F]{64}")
        private val prefixes = listOf("npub1", "nprofile1", "note1", "nevent1", "naddr1", "nsec1", "ncryptsec1")

        fun parse(input: String, preferProfile: Boolean): SearchTarget {
            val trimmed = input.trim()
            val uri = trimmed.startsWith("nostr:", ignoreCase = true)
            val body = if (uri) trimmed.substring(6) else trimmed
            val lower = body.lowercase()
            if (hex.matches(body)) return if (preferProfile) Profile(lower, emptyList()) else Event(lower, null, emptyList())
            if (!uri && prefixes.none { lower.startsWith(it) }) {
                val parts = trimmed.split("@")
                if (parts.size == 2 && parts[0].matches(Regex("[a-zA-Z0-9._-]{1,64}")) &&
                    parts[1].matches(Regex("(?i)[a-z0-9](?:[a-z0-9.-]{0,251}[a-z0-9])?\\.[a-z]{2,63}"))) {
                    return Nip05(parts[0].lowercase(), parts[1].lowercase())
                }
                return Text(trimmed)
            }
            if (body.length > 4096 || (body != lower && body != body.uppercase())) return Invalid
            return runCatching {
                val (hrp, bytes) = Nip19.bech32Decode(lower)
                require(Nip19.bech32Encode(hrp, bytes) == lower)
                var eventKind: Int? = null
                when (hrp) {
                    "npub", "note" -> require(bytes.size == 32)
                    "nprofile", "nevent", "naddr" -> {
                        var i = 0
                        val fields = mutableSetOf<Int>()
                        while (i < bytes.size) {
                            require(i + 2 <= bytes.size)
                            val type = bytes[i++].toInt() and 255
                            val length = bytes[i++].toInt() and 255
                            require(i + length <= bytes.size)
                            if (type in listOf(0, 2, 3)) {
                                require(fields.add(type))
                                if (type == 0 && hrp != "naddr" || type == 2) require(length == 32)
                                if (type == 3) {
                                    require(length == 4)
                                    if (hrp == "nevent") eventKind = java.nio.ByteBuffer.wrap(bytes, i, 4).int
                                }
                            }
                            i += length
                        }
                        require(0 in fields)
                        if (hrp == "naddr") require(2 in fields && 3 in fields)
                    }
                    else -> return Invalid
                }
                when (val ref = Nip19.decodeNostrUri(lower)) {
                    is NostrUriData.ProfileRef -> Profile(ref.pubkey, ref.relays)
                    is NostrUriData.NoteRef -> Event(ref.eventId, ref.author, ref.relays, eventKind)
                    is NostrUriData.AddressRef -> {
                        val kind = requireNotNull(ref.kind)
                        val author = requireNotNull(ref.author)
                        require(kind == 0 || kind == 3 || kind in 10000..19999 || kind in 30000..39999)
                        require(kind in 30000..39999 || ref.dTag.isEmpty())
                        Address(kind, author, ref.dTag, ref.relays)
                    }
                    else -> Invalid
                }
            }.getOrDefault(Invalid)
        }
    }

    fun matches(event: NostrEvent): Boolean = when (this) {
        is Profile -> event.kind == 0 && event.pubkey == pubkey
        is Event -> event.id == id && (author == null || author == event.pubkey) && (kind == null || kind == event.kind)
        is Address -> event.kind == kind && event.pubkey == author &&
            (kind !in 30000..39999 || event.tags.firstOrNull { it.size >= 2 && it[0] == "d" }?.get(1) == d)
        is Text -> true
        is Nip05 -> false
        Invalid -> false
    }

    fun filter(): Filter? = when (this) {
        is Profile -> Filter(kinds = listOf(0), authors = listOf(pubkey), limit = 10)
        is Event -> Filter(ids = listOf(id), limit = 1)
        is Address -> Filter(kinds = listOf(kind), authors = listOf(author), dTags = if (kind in 30000..39999) listOf(d) else null, limit = 20)
        else -> null
    }
}

internal fun matchesSearchText(event: NostrEvent, query: String): Boolean {
    val fields = if (event.kind == Nip23.KIND_LONG_FORM) listOf(event.content, Nip23.title(event), Nip23.summary(event))
        else listOf(event.content)
    return query.trim().split(Regex("\\s+")).all { term -> fields.any { field -> field.contains(term, ignoreCase = true) } }
}
