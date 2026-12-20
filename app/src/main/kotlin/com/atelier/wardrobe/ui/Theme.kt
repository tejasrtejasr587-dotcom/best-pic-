package com.atelier.wardrobe.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.ui.text.style.LineHeightStyle

// Locked palette — alabaster / obsidian base, white / charcoal tiles, frosted glass,
// focus blue accent, emerald success, amber caution.
object AtelierColors {
    val Alabaster = Color(0xFFF5F5F7)
    val Obsidian = Color(0xFF101014)
    val TileLight = Color(0xFFFFFFFF)
    val Charcoal = Color(0xFF1E1E24)
    val FrostedLight = Color(0xB3FFFFFF)   // white at 70%
    val FrostedDark = Color(0x9916161C)
    val FocusBlue = Color(0xFF2C6BED)
    val Emerald = Color(0xFF1FA97A)
    val Amber = Color(0xFFE0A23B)
    val Ink = Color(0xFF16161C)
    val Mist = Color(0xFF8A8A93)
    val BorderLight = Color(0xFFE3E3E8)
    val BorderDark = Color(0xFF2C2C34)
}

private val LightScheme = lightColorScheme(
    primary = AtelierColors.FocusBlue,
    onPrimary = Color.White,
    secondary = AtelierColors.Emerald,
    tertiary = AtelierColors.Amber,
    background = AtelierColors.Alabaster,
    onBackground = AtelierColors.Ink,
    surface = AtelierColors.TileLight,
    onSurface = AtelierColors.Ink,
    surfaceVariant = AtelierColors.FrostedLight,
    onSurfaceVariant = AtelierColors.Mist,
    outline = AtelierColors.BorderLight,
    error = Color(0xFFD64541)
)

private val DarkScheme = darkColorScheme(
    primary = AtelierColors.FocusBlue,
    onPrimary = Color.White,
    secondary = AtelierColors.Emerald,
    tertiary = AtelierColors.Amber,
    background = AtelierColors.Obsidian,
    onBackground = Color(0xFFF2F2F5),
    surface = AtelierColors.Charcoal,
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = AtelierColors.FrostedDark,
    onSurfaceVariant = AtelierColors.Mist,
    outline = AtelierColors.BorderDark,
    error = Color(0xFFE0645F)
)

private val AtelierTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium,
        fontSize = 17.sp, lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 24.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp
    ),
    // tabular numerals for counters (cost-per-wear, scores)
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 20.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun AtelierTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = AtelierTypography,
        content = content
    )
}
