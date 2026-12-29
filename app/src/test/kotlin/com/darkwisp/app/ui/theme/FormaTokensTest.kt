package com.darkwisp.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class FormaTokensTest {
    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val value = ((argb shr shift) and 255L).toDouble() / 255.0
            return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        return channel(16) * 0.2126 + channel(8) * 0.7152 + channel(0) * 0.0722
    }

    private fun contrast(a: Long, b: Long): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    @Test fun paletteAndGeometryAreStable() {
        assertEquals(0xFFF5F0E6, FormaTokens.Ivory)
        assertEquals(0xFF292B2A, FormaTokens.Ebony)
        assertEquals(0xFFB8734F, FormaTokens.Pigment)
        assertEquals(0xFF817C70, FormaTokens.Stone)
        assertEquals(0xFFD8B363, FormaTokens.Gold)
        assertEquals(24, FormaTokens.IconDp)
        assertEquals(48, FormaTokens.TouchDp)
        assertEquals(1.75f, FormaTokens.StrokeDp, 0.001f)
    }

    @Test fun textAndSemanticForegroundsMeetNormalTextContrast() {
        val darkSurfaces = listOf(FormaTokens.Ebony, 0xFF30312F, 0xFF373835)
        val lightSurfaces = listOf(FormaTokens.Ivory, 0xFFFFFBF4, 0xFFE8E1D5)
        for (surface in darkSurfaces) {
            assertTrue(contrast(FormaTokens.Ivory, surface) >= 4.5)
            assertTrue(contrast(FormaTokens.MutedDark, surface) >= 4.5)
            assertTrue(contrast(FormaTokens.ErrorDark, surface) >= 4.5)
        }
        for (surface in lightSurfaces) {
            assertTrue(contrast(FormaTokens.Ebony, surface) >= 4.5)
            assertTrue(contrast(FormaTokens.MutedLight, surface) >= 4.5)
            assertTrue(contrast(FormaTokens.AccentLight, surface) >= 4.5)
            assertTrue(contrast(FormaTokens.ErrorLight, surface) >= 4.5)
        }
        assertTrue(contrast(FormaTokens.AccentDark, FormaTokens.Ebony) >= 4.5)
        assertTrue(contrast(FormaTokens.AccentDark, 0xFF30312F) >= 4.5)
    }

    @Test fun threeAppearancesPersistAndCycleWithoutLosingLegacyChoice() {
        assertEquals(FormaAppearance.DARK, FormaAppearance.fromStored(null, true))
        assertEquals(FormaAppearance.LIGHT, FormaAppearance.fromStored(null, false))
        for (appearance in FormaAppearance.entries) {
            assertEquals(appearance, FormaAppearance.fromStored(appearance.key, !appearance.isDark))
            assertEquals(appearance, appearance.next().next().next())
        }
        assertEquals(FormaAppearance.SEMI_DARK, FormaAppearance.LIGHT.next())
        assertEquals(FormaAppearance.DARK, FormaAppearance.SEMI_DARK.next())
        assertEquals(FormaAppearance.LIGHT, FormaAppearance.DARK.next())
        assertTrue(FormaAppearance.SEMI_DARK.isDark)
    }

    @Test fun bodyTextSizesAndPriorPreferenceMigrateWithoutReset() {
        assertEquals(14f, 16f * FormaTextSize.SMALL.multiplier, 0.001f)
        assertEquals(16f, 16f * FormaTextSize.MEDIUM.multiplier, 0.001f)
        assertEquals(18f, 16f * FormaTextSize.LARGE.multiplier, 0.001f)
        assertEquals(FormaTextSize.MEDIUM, FormaTextSize.fromStored(null, false))
        assertEquals(FormaTextSize.LARGE, FormaTextSize.fromStored(null, true))
        assertEquals(FormaTextSize.SMALL, FormaTextSize.fromStored("small", true))
        assertEquals(FormaTextSize.MEDIUM, FormaTextSize.fromStored("medium", true))
        assertEquals(FormaTextSize.LARGE, FormaTextSize.fromStored("large", false))
        assertEquals(FormaTextSize.LARGE, FormaTextSize.fromStored("unknown", true))
    }
}
