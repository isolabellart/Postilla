package com.darkwisp.app.nostr

/** Only public signed source events. UI eligibility alone never authorizes a share. */
internal object StorySource {
    private val publicKinds = setOf(
        0, 1, 20, 21, 22, 1063, Nip88.KIND_POLL, Nip69.KIND_ZAP_POLL, 1111,
        Stories.KIND_STORY, Nip23.KIND_LONG_FORM, 34235, 34236, 1222, 1244,
        Nip99.KIND_LISTING, Nip99.KIND_LEGACY_PRODUCT, 30017, 30009,
        31922, 31923, 31989, 31990, 39089, 39092, 30004, 30005
    )
    private val sensitive = Regex("""(?i)(?:nsec1|ncryptsec1|nostr\+walletconnect:|nostrwalletconnect:|bunker:|nostrconnect:)""")

    fun eligible(event: NostrEvent, now: Long = System.currentTimeMillis() / 1000L): Boolean {
        if (event.kind !in publicKinds || event.created_at > now || event.created_at < 0) return false
        if (event.tags.any { it.firstOrNull() in setOf("private", "encrypted", "h", "-") }) return false
        val expires = event.tags.filter { it.firstOrNull() == "expiration" }
        if (expires.isNotEmpty() && (expires.singleOrNull()?.getOrNull(1)?.toLongOrNull() ?: 0L) <= now) return false
        if (Stories.isStoryEvent(event) && now - event.created_at >= Stories.WINDOW_SECONDS) return false
        if (Nip99.isMarketplaceKind(event.kind) && (Nip99.visibility(event) == "hidden" ||
                Nip99.status(event) !in setOf("active", "available", "pre-order", "sold"))) return false
        if (event.kind in setOf(30004, 30005, 39089, 39092) && event.content.isNotBlank()) return false
        return !sensitive.containsMatchIn(event.content) && event.tags.none { tag -> tag.any(sensitive::containsMatchIn) }
    }
}
