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
    backgroundBase = Color(0xFFF3F6FB),
    ambientTop = Color(0xFFF9FBFF),
    ambientMid = Color(0xFFEEF3FA),
    ambientBottom = Color(0xFFE7EEF8),
    ambientAccentA = Color(0x389EC5FF),
    ambientAccentB = Color(0x28C7DBFF),
    surfaceGlass = Color(0xB8FFFFFF),
    surfaceGlassElevated = Color(0xD6FFFFFF),
    surfaceGlassSubtle = Color(0x8FFFFFFF),
    surfaceGlassStrong = Color(0xEBF8FAFE),
    glassBorderHighlight = Color(0xE6FFFFFF),
    glassBorderBottom = Color(0x3394A3B8),
    textPrimary = Color(0xFF0E1626),
    textSecondary = Color(0xFF5A677D),
    textTertiary = Color(0xFF8A96AA),
    accentBlue = Color(0xFF007AFF),
    accentBlueSoft = Color(0x1E007AFF),
    accentGreen = Color(0xFF28B450),
    accentGreenSoft = Color(0x1F28B450),
    accentRed = Color(0xFFE53935),
    accentRedSoft = Color(0x1FE53935),
    accentAmber = Color(0xFFE68A00),
    divider = Color(0x1A0F172A),
    navInactive = Color(0xFF334155),
    keypadSurface = Color(0x9CFFFFFF),
    keypadPressed = Color(0xD9DDE9F8)
)

val DarkGlassPalette = DialerGlassPalette(
    isDark = true,
    backgroundBase = Color(0xFF0B0E14),
    ambientTop = Color(0xFF10151F),
    ambientMid = Color(0xFF0C1017),
    ambientBottom = Color(0xFF090C12),
    ambientAccentA = Color(0x2A3B82F6),
    ambientAccentB = Color(0x1A60A5FA),
    surfaceGlass = Color(0x9E191F2B),
    surfaceGlassElevated = Color(0xB8212836),
    surfaceGlassSubtle = Color(0x73151A24),
    surfaceGlassStrong = Color(0xDC171D28),
    glassBorderHighlight = Color(0x3DFFFFFF),
    glassBorderBottom = Color(0x14FFFFFF),
    textPrimary = Color(0xFFF3F6FB),
    textSecondary = Color(0xFF9EA9BC),
    textTertiary = Color(0xFF6B778C),
    accentBlue = Color(0xFF4C9AFF),
    accentBlueSoft = Color(0x2B4C9AFF),
    accentGreen = Color(0xFF34C759),
    accentGreenSoft = Color(0x2934C759),
    accentRed = Color(0xFFFF5A5F),
    accentRedSoft = Color(0x29FF5A5F),
    accentAmber = Color(0xFFFFB340),
    divider = Color(0x1FFFFFFF),
    navInactive = Color(0xFFC5CEDC),
    keypadSurface = Color(0x8A1C2230),
    keypadPressed = Color(0xCC2B3447)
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
