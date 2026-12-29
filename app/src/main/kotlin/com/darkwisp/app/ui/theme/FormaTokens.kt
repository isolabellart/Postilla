package com.darkwisp.app.ui.theme

/** Pure, testable design policy. dp is independent of text / Android's font scale. */
object FormaTokens {
    const val Ivory = 0xFFF5F0E6
    const val Ebony = 0xFF292B2A
    const val Pigment = 0xFFB8734F
    const val Stone = 0xFF817C70
    const val Gold = 0xFFD8B363
    const val Dot = 0xFFF08331

    // Derived only for accessible foregrounds; retain the five approved pigment swatches.
    const val AccentLight = 0xFF8C4B31
    const val AccentDark = Dot
    const val MutedLight = 0xFF625D54
    const val MutedDark = 0xFFB8B1A5
    const val ErrorLight = 0xFF9E3029
    const val ErrorDark = 0xFFFF9A90
    const val IconDp = 24
    const val TouchDp = 48
    const val StrokeDp = 1.75f
    const val FloatingSurfaceAlpha = 0.88f
    const val MenuSurfaceAlpha = 0.94f
    const val SelectionAlpha = 0.15f
    const val HeaderPigmentAlpha = 0.68f
    const val HeaderActionPigmentAlpha = 0.62f
    const val HeaderControlBackingAlpha = 0.78f
}

enum class FormaTextSize(val key: String, val multiplier: Float) {
    SMALL("small", 0.875f),
    MEDIUM("medium", 1f),
    LARGE("large", 1.125f);

    companion object {
        /** Legacy boolean remains readable, so an upgrade does not reset accessibility preferences. */
        fun fromStored(key: String?, legacyLarge: Boolean): FormaTextSize =
            entries.firstOrNull { it.key == key } ?: if (legacyLarge) LARGE else MEDIUM
    }
}

/** Three appearances. The legacy Boolean maps to the original Dark or Light. */
enum class FormaAppearance(val key: String, val isDark: Boolean) {
    LIGHT("light", false),
    SEMI_DARK("semi_dark", true),
    DARK("dark", true);

    fun next(): FormaAppearance = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromStored(key: String?, legacyDark: Boolean): FormaAppearance =
            entries.firstOrNull { it.key == key } ?: if (legacyDark) DARK else LIGHT
    }
}
