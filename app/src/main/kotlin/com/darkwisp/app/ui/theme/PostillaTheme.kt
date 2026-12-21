package com.darkwisp.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.Font
import com.darkwisp.app.R
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Postilla has exactly two appearances. The same small palette is used throughout
 * the application; selection, focus and important actions use orange, never a new hue.
 */
object PostillaPalette {
    val Ebony = Color(FormaTokens.Ebony)
    val EbonyRaised = Color(0xFF30312F)
    val EbonyInset = Color(0xFF373835)
    val EbonyBorder = Color(0xFF65615B)
    val EbonyMuted = Color(FormaTokens.MutedDark)

    val Ivory = Color(FormaTokens.Ivory)
    val IvoryRaised = Color(0xFFFFFBF4)
    val IvoryInset = Color(0xFFE8E1D5)
    val IvoryBorder = Color(0xFFA8A092)
    val IvoryMuted = Color(FormaTokens.MutedLight)

    val Orange = Color(FormaTokens.Dot)
    val Pigment = Color(FormaTokens.Pigment)
    val Stone = Color(FormaTokens.Stone)
    val Gold = Color(FormaTokens.Gold)
    val OrangeDark = Color(FormaTokens.AccentLight)
    val OrangeSoft = Color(0xFFFFD8B4)
}

/** Bundled Manrope; Android resolves absent CJK, symbols and emoji from system fallback. */
val FormaFont = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold)
)

private val PostillaTypography: Typography = run {
    fun style(size: Int, weight: FontWeight, line: Int, numeric: Boolean = false) =
        TextStyle(
            fontFamily = FormaFont,
            fontSize = size.sp,
            fontWeight = weight,
            lineHeight = line.sp,
            fontFeatureSettings = if (numeric) "tnum" else null
        )

    Typography(
        displayLarge = style(36, FontWeight.Normal, 44),
        displayMedium = style(32, FontWeight.SemiBold, 40, numeric = true),
        displaySmall = style(28, FontWeight.SemiBold, 36),
        headlineLarge = style(26, FontWeight.SemiBold, 34),
        headlineMedium = style(22, FontWeight.SemiBold, 30),
        headlineSmall = style(20, FontWeight.SemiBold, 28),
        titleLarge = style(20, FontWeight.SemiBold, 28),
        titleMedium = style(15, FontWeight.SemiBold, 22),
        titleSmall = style(14, FontWeight.Medium, 20),
        bodyLarge = style(16, FontWeight.Normal, 24),
        bodyMedium = style(14, FontWeight.Normal, 21),
        bodySmall = style(12, FontWeight.Normal, 18),
        labelLarge = style(14, FontWeight.Medium, 21),
        labelMedium = style(12, FontWeight.Medium, 17),
        labelSmall = style(11, FontWeight.Medium, 16, numeric = true)
    )
}

@Composable
fun PostillaTheme(
    isDarkTheme: Boolean,
    textSize: FormaTextSize = FormaTextSize.MEDIUM,
    content: @Composable () -> Unit
) {
    val p = PostillaPalette
    val scheme = if (isDarkTheme) {
        darkColorScheme(
            primary = p.Orange,
            onPrimary = p.Ebony,
            primaryContainer = p.EbonyInset,
            onPrimaryContainer = p.OrangeSoft,
            secondary = p.Orange,
            onSecondary = p.Ebony,
            secondaryContainer = p.EbonyInset,
            onSecondaryContainer = p.Ivory,
            tertiary = p.Gold,
            onTertiary = p.Ebony,
            tertiaryContainer = p.EbonyInset,
            onTertiaryContainer = p.Gold,
            surfaceContainerLowest = p.Ebony,
            surfaceContainerLow = p.EbonyRaised,
            surfaceContainer = p.EbonyRaised,
            surfaceContainerHigh = p.EbonyInset,
            surfaceContainerHighest = p.EbonyInset,
            inverseSurface = p.Ivory,
            inverseOnSurface = p.Ebony,
            inversePrimary = p.OrangeDark,
            background = p.Ebony,
            onBackground = p.Ivory,
            surface = p.EbonyRaised,
            onSurface = p.Ivory,
            surfaceVariant = p.EbonyInset,
            onSurfaceVariant = p.EbonyMuted,
            outline = p.EbonyBorder,
            outlineVariant = p.EbonyBorder,
            error = Color(FormaTokens.ErrorDark),
            onError = p.Ebony,
            errorContainer = Color(0xFF542B28),
            onErrorContainer = Color(FormaTokens.ErrorDark),
            surfaceTint = Color.Transparent
        )
    } else {
        lightColorScheme(
            primary = p.OrangeDark,
            onPrimary = p.IvoryRaised,
            primaryContainer = p.OrangeSoft,
            onPrimaryContainer = p.Ebony,
            secondary = p.OrangeDark,
            onSecondary = p.IvoryRaised,
            secondaryContainer = p.IvoryInset,
            onSecondaryContainer = p.Ebony,
            tertiary = p.OrangeDark,
            onTertiary = p.IvoryRaised,
            tertiaryContainer = p.IvoryInset,
            onTertiaryContainer = p.Ebony,
            surfaceContainerLowest = p.IvoryRaised,
            surfaceContainerLow = p.IvoryRaised,
            surfaceContainer = p.Ivory,
            surfaceContainerHigh = p.IvoryInset,
            surfaceContainerHighest = p.IvoryInset,
            inverseSurface = p.Ebony,
            inverseOnSurface = p.Ivory,
            inversePrimary = p.Orange,
            background = p.Ivory,
            onBackground = p.Ebony,
            surface = p.IvoryRaised,
            onSurface = p.Ebony,
            surfaceVariant = p.IvoryInset,
            onSurfaceVariant = p.IvoryMuted,
            outline = p.IvoryBorder,
            outlineVariant = p.IvoryBorder,
            error = Color(FormaTokens.ErrorLight),
            onError = p.IvoryRaised,
            errorContainer = Color(0xFFF9DDD6),
            onErrorContainer = Color(FormaTokens.ErrorLight),
            surfaceTint = Color.Transparent
        )
    }

    val muted = if (isDarkTheme) p.EbonyMuted else p.IvoryMuted
    val background = if (isDarkTheme) p.Ebony else p.Ivory
    val accent = if (isDarkTheme) p.Orange else p.OrangeDark

    // Only font scale changes: density, image cache, layout dp and gesture coordinates are unchanged.
    val systemDensity = LocalDensity.current
    val textDensity = remember(systemDensity, textSize) {
        if (textSize == FormaTextSize.MEDIUM) systemDensity
        else Density(systemDensity.density, systemDensity.fontScale * textSize.multiplier)
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = PostillaTypography,
        content = {
            CompositionLocalProvider(
                LocalDensity provides textDensity,
                LocalWispColors provides WispColors(
                    backgroundColor = background,
                    zapColor = accent,
                    repostColor = muted,
                    bookmarkColor = accent,
                    paidColor = accent
                ),
                content = content
            )
        }
    )
}
