package com.my.dialer.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.glass.GlassStyle

/**
 * Reusable Haze 2.2.0 Liquid Glass & Blur styles.
 * Styles are remembered so modifier nodes reuse renderers without frame-by-frame allocations.
 */
object DialerGlassStyles {

    @Composable
    fun rememberFloatingBarGlass(palette: DialerGlassPalette): GlassStyle = remember(palette.isDark) {
        GlassStyle.regular.then {
            shape(RoundedCornerShape(32.dp))
            backgroundColor(
                if (palette.isDark) Color(0x9E161B25) else Color(0xBBFFFFFF)
            )
            tint(
                if (palette.isDark) Color(0x14FFFFFF) else Color(0x12007AFF)
            )
            edgeOutline(
                color = if (palette.isDark) Color(0x47FFFFFF) else Color(0xCCFFFFFF),
                width = 1.dp
            )
            specularIntensity(if (palette.isDark) 0.55f else 0.72f)
            ambientResponse(0.8f)
            lightPosition(Alignment.TopStart)
            edgeShadow(if (palette.isDark) Color(0x55000000) else Color(0x1A0F172A))
        }
    }

    @Composable
    fun rememberSurfaceGlass(
        palette: DialerGlassPalette,
        cornerRadius: Dp = 24.dp,
        tintOverride: Color = Color.Unspecified
    ): GlassStyle = remember(palette.isDark, cornerRadius, tintOverride) {
        GlassStyle.regular.then {
            shape(RoundedCornerShape(cornerRadius))
            backgroundColor(
                if (palette.isDark) Color(0x96181E2A) else Color(0xB8FFFFFF)
            )
            if (tintOverride != Color.Unspecified) {
                tint(tintOverride)
            } else {
                tint(if (palette.isDark) Color(0x0EFFFFFF) else Color(0x0CFFFFFF))
            }
            edgeOutline(
                color = if (palette.isDark) Color(0x3DFFFFFF) else Color(0xD9FFFFFF),
                width = 1.dp
            )
            specularIntensity(if (palette.isDark) 0.42f else 0.58f)
            lightPosition(Alignment.TopStart)
            edgeShadow(if (palette.isDark) Color(0x3D000000) else Color(0x140F172A))
        }
    }

    @Composable
    fun rememberKeypadGlass(palette: DialerGlassPalette): GlassStyle = remember(palette.isDark) {
        GlassStyle.regular.then {
            shape(RoundedCornerShape(percent = 50))
            backgroundColor(
                if (palette.isDark) Color(0x8E1D2331) else Color(0xB8FFFFFF)
            )
            tint(if (palette.isDark) Color(0x12FFFFFF) else Color(0x10FFFFFF))
            edgeOutline(
                color = if (palette.isDark) Color(0x3BFFFFFF) else Color(0xE0FFFFFF),
                width = 1.dp
            )
            specularIntensity(if (palette.isDark) 0.45f else 0.65f)
            lightPosition(Alignment.TopStart)
            pressed {
                scale(0.94f)
                lightingIntensity(1.35f)
                whitePointDelta(if (palette.isDark) 0.08f else 0.04f)
            }
        }
    }

    @Composable
    fun rememberCallOverlayGlass(
        tintColor: Color = Color(0x1FFFFFFF),
        cornerRadius: Dp = 28.dp
    ): GlassStyle = remember(tintColor, cornerRadius) {
        GlassStyle.regular.then {
            shape(RoundedCornerShape(cornerRadius))
            backgroundColor(Color(0x6E121620))
            tint(tintColor)
            edgeOutline(
                color = Color(0x52FFFFFF),
                width = 1.dp
            )
            specularIntensity(0.70f)
            lightPosition(Alignment.TopStart)
            edgeShadow(Color(0x4D000000))
            pressed {
                scale(0.95f)
                lightingIntensity(1.3f)
            }
        }
    }

    @Composable
    fun rememberFrostedBlur(palette: DialerGlassPalette, radius: Dp = 20.dp): HazeBlurStyle =
        remember(palette.isDark, radius) {
            HazeBlurStyle {
                blurRadius(radius)
                backgroundColor(
                    if (palette.isDark) Color(0xB5141923) else Color(0xCCFFFFFF)
                )
                noiseFactor(if (palette.isDark) 0.02f else 0.015f)
            }
        }
}
