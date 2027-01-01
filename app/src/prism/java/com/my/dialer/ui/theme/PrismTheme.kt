package com.my.dialer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.my.dialer.data.ThemeMode

/**
 * Spatial Obsidian-Aurora & Porcelain-Quartz Prism palette for the PrismalAGSL edition.
 * Intentionally distinct from the Original iOS-blue sapphire edition.
 */
@Immutable
data class PrismPalette(
    val isDark: Boolean,
    val base: Color,
    val auroraTop: Color,
    val auroraMid: Color,
    val auroraBottom: Color,
    val orbViolet: Color,
    val orbCyan: Color,
    val orbEmerald: Color,
    val surfaceFrost: Color,
    val surfaceElevated: Color,
    val surfaceStrong: Color,
    val rimLight: Color,
    val rimShadow: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentSoft: Color,
    val accentGreen: Color,
    val accentGreenSoft: Color,
    val accentRed: Color,
    val accentRedSoft: Color,
    val accentAmber: Color,
    val divider: Color,
    val navInactive: Color
) {
    val prismRimBrush: Brush
        get() = Brush.linearGradient(
            listOf(rimLight, accentPrimary.copy(alpha = 0.25f), accentSecondary.copy(alpha = 0.20f), rimShadow)
        )

    val prismAccentBrush: Brush
        get() = Brush.linearGradient(listOf(accentPrimary, accentSecondary))
}

val DarkPrismPalette = PrismPalette(
    isDark = true,
    base = Color(0xFF06070B),
    auroraTop = Color(0xFF0D0A1A),
    auroraMid = Color(0xFF080A12),
    auroraBottom = Color(0xFF05080D),
    orbViolet = Color(0x889B5CFF),
    orbCyan = Color(0x7000E5FF),
    orbEmerald = Color(0x5210F0A0),
    surfaceFrost = Color(0x4D131524),
    surfaceElevated = Color(0x6E1A1E33),
    surfaceStrong = Color(0xB8101320),
    rimLight = Color(0x66FFFFFF),
    rimShadow = Color(0x18FFFFFF),
    textPrimary = Color(0xFFF6F7FF),
    textSecondary = Color(0xFFA9B0C9),
    textTertiary = Color(0xFF6F7896),
    accentPrimary = Color(0xFFA86BFF),
    accentSecondary = Color(0xFF18E2F7),
    accentSoft = Color(0x30A86BFF),
    accentGreen = Color(0xFF16E096),
    accentGreenSoft = Color(0x2816E096),
    accentRed = Color(0xFFFF4D6A),
    accentRedSoft = Color(0x2EFF4D6A),
    accentAmber = Color(0xFFFFB547),
    divider = Color(0x22FFFFFF),
    navInactive = Color(0xFFB8C0DB)
)

val LightPrismPalette = PrismPalette(
    isDark = false,
    base = Color(0xFFF2F3FA),
    auroraTop = Color(0xFFFAF8FF),
    auroraMid = Color(0xFFEEF3FC),
    auroraBottom = Color(0xFFE9F7F6),
    orbViolet = Color(0x6E9B70FF),
    orbCyan = Color(0x6430D8F5),
    orbEmerald = Color(0x4A3FE6AD),
    surfaceFrost = Color(0x78FFFFFF),
    surfaceElevated = Color(0xA6FFFFFF),
    surfaceStrong = Color(0xD9FFFFFF),
    rimLight = Color(0xF5FFFFFF),
    rimShadow = Color(0x388A94B8),
    textPrimary = Color(0xFF121324),
    textSecondary = Color(0xFF4F5673),
    textTertiary = Color(0xFF7D85A3),
    accentPrimary = Color(0xFF7C3AED),
    accentSecondary = Color(0xFF009EC2),
    accentSoft = Color(0x1E7C3AED),
    accentGreen = Color(0xFF059E6E),
    accentGreenSoft = Color(0x20059E6E),
    accentRed = Color(0xFFDC264A),
    accentRedSoft = Color(0x20DC264A),
    accentAmber = Color(0xFFD97706),
    divider = Color(0x18121324),
    navInactive = Color(0xFF3E4563)
)

val LocalPrismPalette = staticCompositionLocalOf { DarkPrismPalette }

private val PrismTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-1.0).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.25.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 9.5.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.85.sp
    )
)

@Composable
fun PrismDialerTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    forceDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = forceDark || when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (isDark) DarkPrismPalette else LightPrismPalette
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.accentPrimary,
            onPrimary = Color.White,
            secondary = palette.accentSecondary,
            background = palette.base,
            onBackground = palette.textPrimary,
            surface = palette.surfaceFrost,
            onSurface = palette.textPrimary,
            error = palette.accentRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.accentPrimary,
            onPrimary = Color.White,
            secondary = palette.accentSecondary,
            background = palette.base,
            onBackground = palette.textPrimary,
            surface = palette.surfaceFrost,
            onSurface = palette.textPrimary,
            error = palette.accentRed,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalPrismPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PrismTypography,
            content = content
        )
    }
}
