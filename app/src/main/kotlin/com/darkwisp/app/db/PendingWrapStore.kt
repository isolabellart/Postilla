package com.darkwisp.app.db

import com.darkwisp.app.nostr.Nip17
import com.darkwisp.app.nostr.NostrEvent
import java.io.File
import java.io.FileOutputStream

/** Used exclusively by DmPersistence's serial worker. No rumor, relay or signer data. */
internal class PendingWrapStore(
    private val root: () -> File,
    private val seal: (DmMessageEntity) -> String = { DmVault.seal(it).content },
    private val open: (DmMessageEntity) -> String = { DmVault.openPending(it) },
    private val verify: (NostrEvent) -> Boolean = { it.verifySignature() }
) {
    private val hex = Regex("[0-9a-f]{64}")

    private fun folder(owner: String): File {
        require(hex.matches(owner))
        return File(root(), "pending-wraps/$owner")
    }

    // A distinct context binds the envelope to its kind, account and immutable event ID.
    private fun envelope(owner: String, id: String, payload: String) = DmMessageEntity(
        ownerPubkey = owner, giftWrapId = id, ownerPlusGiftWrap = "$owner|$id",
        conversationKey = "pending-1059", protocol = "pending-1059", content = payload
    )

    fun enqueue(owner: String, event: NostrEvent): Boolean {
        if (!hex.matches(event.id) || !Nip17.addressedTo(event, owner) || !verify(event)) return false
        val dir = folder(owner)
        val target = File(dir, event.id)
        if (target.isFile) return true
        val raw = event.toJson()
        if (raw.length > 128 * 1024) return false
        val bytes = seal(envelope(owner, event.id, raw)).toByteArray()
        if (bytes.size > MAX_ENTRY) return false
        check(dir.isDirectory || dir.mkdirs())
        val files = dir.listFiles() ?: return false
        // A full queue never evicts a previously accepted wrap. RAM delivery is independent.
        if (files.size >= MAX_WRAPS || files.sumOf { it.length() } + bytes.size > MAX_BYTES) return false
        val temp = File(dir, ".writing")
        try {
            FileOutputStream(temp).use { it.write(bytes); it.fd.sync() }
            return temp.renameTo(target)
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    fun restore(owner: String, skip: Set<String>): List<NostrEvent> {
        val files = folder(owner).listFiles() ?: return emptyList()
        val result = mutableListOf<NostrEvent>()
        var remaining = MAX_BYTES
        for (file in files.sortedBy { it.lastModified() }) {
            if (result.size >= MAX_WRAPS) break
            val id = file.name
            if (!hex.matches(id) || id in skip) continue
            val size = file.length()
            if (size !in 1L..minOf(remaining, MAX_ENTRY.toLong())) continue
            remaining -= size
            try {
                val json = open(envelope(owner, id, file.readText()))
                val event = NostrEvent.parseVerifiedOrNull(json, verify) ?: continue
                if (event.id == id && Nip17.addressedTo(event, owner)) result.add(event)
            } catch (_: Exception) {
                // A temporarily inaccessible Keystore entry must not erase other pending messages.
            }
        }
        return result
    }

    fun complete(owner: String, id: String) {
        if (hex.matches(id) && hex.matches(owner)) runCatching { File(folder(owner), id).delete() }
    }

    fun clear(owner: String) {
        folder(owner).listFiles()?.forEach {
            if (hex.matches(it.name) || it.name == ".writing") it.delete()
        }
    }

    private companion object {
        const val MAX_WRAPS = 1024
        const val MAX_ENTRY = 256 * 1024
        const val MAX_BYTES = 16L * 1024 * 1024
    }
}
