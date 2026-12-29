package com.darkwisp.app.repo

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * Based on Marc26z's contribution (Postilla PR #66).
 * Configure the SDK to recover the address from the new provider domain;
 * never invent a payable address by replacing a suffix in cached data.
 */
object BreezLightningAddress {
    const val LEGACY_DOMAIN = "breez.tips"
    const val CURRENT_DOMAIN = "breez.cash"
    const val SUFFIX = "@$CURRENT_DOMAIN"

    private fun username(address: String?, domain: String): String? {
        val parts = address?.split('@') ?: return null
        if (parts.size != 2 || !parts[1].equals(domain, ignoreCase = true)) return null
        // Match the provider's unquoted RFC 5322 local-part rules (64 chars,
        // no leading, trailing or consecutive dots).
        return parts[0].takeIf { user ->
            user.length in 1..64 && user.split('.').all { segment ->
                segment.isNotEmpty() && segment.all { c ->
                    c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' ||
                        c.code == 36 || c in "!#%&'*+/=?^_`{|}~-"
                }
            }
        }
    }

    fun isLegacy(address: String?): Boolean = username(address, LEGACY_DOMAIN) != null
    fun isCurrent(address: String?): Boolean = username(address, CURRENT_DOMAIN) != null

    /** Only an SDK-confirmed modern address and the same exact legacy username qualify. */
    fun profileMigration(walletAddress: String?, profileAddress: String?): String? {
        val walletUser = username(walletAddress, CURRENT_DOMAIN) ?: return null
        val profileUser = username(profileAddress, LEGACY_DOMAIN) ?: return null
        return walletAddress.takeIf { walletUser == profileUser }
    }

    fun profileAddress(content: String): String? =
        ((parseProfile(content)?.get("lud16") as? JsonPrimitive)
            ?.takeIf { it.isString })?.content

    private fun parseProfile(content: String): JsonObject? =
        runCatching { Json.parseToJsonElement(content) as? JsonObject }.getOrNull()

    /** Fail closed on malformed content; preserve unknown fields, never rebuild from a model. */
    fun profileContentWithAddress(content: String, address: String): String? {
        if (!isCurrent(address)) return null
        val profile = parseProfile(content) ?: return null
        return buildJsonObject {
            profile.forEach { (key, value) -> put(key, value) }
            put("lud16", JsonPrimitive(address))
        }.toString()
    }
}
