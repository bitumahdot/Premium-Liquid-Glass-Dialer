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

@Immutable
data class DialerGlassPalette(
    val isDark: Boolean,
    val backgroundBase: Color,
    val ambientTop: Color,
    val ambientMid: Color,
    val ambientBottom: Color,
    val ambientAccentA: Color,
    val ambientAccentB: Color,
    val ambientAccentC: Color,
    val surfaceGlass: Color,
    val surfaceGlassElevated: Color,
    val surfaceGlassSubtle: Color,
    val surfaceGlassStrong: Color,
    val glassBorderHighlight: Color,
    val glassBorderBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accentBlue: Color,
    val accentBlueSoft: Color,
    val accentGreen: Color,
    val accentGreenSoft: Color,
    val accentRed: Color,
    val accentRedSoft: Color,
    val accentAmber: Color,
    val divider: Color,
    val navInactive: Color,
    val keypadSurface: Color,
    val keypadPressed: Color
) {
    val cardBorderBrush: Brush
        get() = Brush.verticalGradient(listOf(glassBorderHighlight, glassBorderBottom))
}

val LightGlassPalette = DialerGlassPalette(
    isDark = false,
    backgroundBase = Color(0xFFEAF1FB),
    ambientTop = Color(0xFFF6F9FF),
    ambientMid = Color(0xFFE8F0FC),
    ambientBottom = Color(0xFFDDE8FA),
    ambientAccentA = Color(0x8874B4FF),
    ambientAccentB = Color(0x6E95B8FF),
    ambientAccentC = Color(0x5CA8E6FF),
    surfaceGlass = Color(0x8CFFFFFF),
    surfaceGlassElevated = Color(0xB8FFFFFF),
    surfaceGlassSubtle = Color(0x66FFFFFF),
    surfaceGlassStrong = Color(0xCCFFFFFF),
    glassBorderHighlight = Color(0xF2FFFFFF),
    glassBorderBottom = Color(0x4594A3B8),
    textPrimary = Color(0xFF0E1626),
    textSecondary = Color(0xFF515E76),
    textTertiary = Color(0xFF7D8AA0),
    accentBlue = Color(0xFF007AFF),
    accentBlueSoft = Color(0x22007AFF),
    accentGreen = Color(0xFF28B450),
    accentGreenSoft = Color(0x2428B450),
    accentRed = Color(0xFFE53935),
    accentRedSoft = Color(0x22E53935),
    accentAmber = Color(0xFFE68A00),
    divider = Color(0x1C0F172A),
    navInactive = Color(0xFF2C3A50),
    keypadSurface = Color(0x6EFFFFFF),
    keypadPressed = Color(0xB8DCEBFF)
)

val DarkGlassPalette = DialerGlassPalette(
    isDark = true,
    backgroundBase = Color(0xFF090D16),
    ambientTop = Color(0xFF0F172A),
    ambientMid = Color(0xFF0A101E),
    ambientBottom = Color(0xFF070B14),
    ambientAccentA = Color(0x703B82F6),
    ambientAccentB = Color(0x586366F1),
    ambientAccentC = Color(0x4806B6D4),
    surfaceGlass = Color(0x66162033),
    surfaceGlassElevated = Color(0x851E293E),
    surfaceGlassSubtle = Color(0x4D131C2D),
    surfaceGlassStrong = Color(0xAD131B2C),
    glassBorderHighlight = Color(0x59FFFFFF),
    glassBorderBottom = Color(0x1AFFFFFF),
    textPrimary = Color(0xFFF4F7FD),
    textSecondary = Color(0xFFA6B2C8),
    textTertiary = Color(0xFF71809A),
    accentBlue = Color(0xFF4C9AFF),
    accentBlueSoft = Color(0x334C9AFF),
    accentGreen = Color(0xFF34C759),
    accentGreenSoft = Color(0x2E34C759),
    accentRed = Color(0xFFFF5A5F),
    accentRedSoft = Color(0x2EFF5A5F),
    accentAmber = Color(0xFFFFB340),
    divider = Color(0x24FFFFFF),
    navInactive = Color(0xFFCDD6E6),
    keypadSurface = Color(0x541B263B),
    keypadPressed = Color(0x9930405C)
)

val LocalDialerGlass = staticCompositionLocalOf { LightGlassPalette }

private val DialerTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 38.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.5.sp,
        lineHeight = 21.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.9.sp
    )
)

@Composable
fun PremiumDialerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    forceDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = forceDark || when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (isDark) DarkGlassPalette else LightGlassPalette
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.accentBlue,
            onPrimary = Color.White,
            primaryContainer = palette.accentBlueSoft,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.textSecondary,
            background = palette.backgroundBase,
            onBackground = palette.textPrimary,
            surface = palette.surfaceGlass,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceGlassSubtle,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
            error = palette.accentRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.accentBlue,
            onPrimary = Color.White,
            primaryContainer = palette.accentBlueSoft,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.textSecondary,
            background = palette.backgroundBase,
            onBackground = palette.textPrimary,
            surface = palette.surfaceGlass,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceGlassSubtle,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
            error = palette.accentRed,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalDialerGlass provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DialerTypography,
            content = content
        )
    }
}
