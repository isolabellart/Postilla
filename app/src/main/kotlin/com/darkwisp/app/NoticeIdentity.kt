package com.darkwisp.app

/** The service must never display an envelope key or another account's stored profile. */
internal object NoticeIdentity {
    fun name(display: String?, handle: String?): String? = sequenceOf(display, handle)
        .filterNotNull().map { it.trim().replace(Regex("[\\s\\p{Cc}\\p{Cf}]+"), " ").trim().take(48) }
        .firstOrNull { it.isNotBlank() && !it.equals("null", true) }

    fun relays(source: String, kind: Int, reads: List<String>, connected: Set<String>): List<String> {
        val candidates = if (kind == 1059 || kind == 4 || kind == 9) listOf(source) else listOf(source) + reads
        return candidates.asSequence().distinct().filter { it in connected }.take(3).toList()
    }
}
