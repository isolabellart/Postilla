package com.darkwisp.app.repo

import com.darkwisp.app.nostr.Nip23
import com.darkwisp.app.nostr.NostrEvent

/** An article keeps the same payment ledger across edits, including the empty d-tag. */
internal object ZapTarget {
    fun key(post: NostrEvent): String = if (post.kind == Nip23.KIND_LONG_FORM)
        "30023:${post.pubkey}:${Nip23.dTag(post)}" else post.id

    fun articles(posts: Iterable<NostrEvent>) =
        posts.filter { it.kind == Nip23.KIND_LONG_FORM }.associate { it.id to key(it) }

    fun target(receipt: NostrEvent, post: NostrEvent?, fallback: () -> String?): String? {
        val recipient = receipt.tags.singleOrNull { it.firstOrNull() == "p" }?.getOrNull(1) ?: return null
        val address = receipt.tags.singleOrNull { it.firstOrNull() == "a" }?.getOrNull(1)
        val id = receipt.tags.singleOrNull { it.firstOrNull() == "e" }?.getOrNull(1)
        if (address?.startsWith("30023:") == true) {
            if (!address.startsWith("30023:$recipient:") || (post != null && key(post) != address)) return null
            return address
        }
        if (post?.kind == Nip23.KIND_LONG_FORM) {
            if (post.pubkey != recipient || address != null) return null
            return key(post)
        }
        if (post != null && post.kind == 1 && post.pubkey != recipient) return null
        return id ?: fallback()
    }
}
