package com.my.dialer.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.depth.PrismalDepthInset
import com.styropyr0.prismal.depth.PrismalDepthShadow
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.drawPrismalGlassTint
import com.styropyr0.prismal.effects.applyPrismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.specular.PrismalSpecular

/**
 * Reusable styropyr0/PrismalAGSL modifier presets featuring real AGSL rounded-rect SDF refraction,
 * RGB chromatic dispersion, directional/ambient specular highlights, and 3-tier automatic fallback.
 *
 * `backdrop` MUST come from a sibling `Modifier.prismalGlassLayer(...)` node (zero recursion).
 */
object PrismGlassStyles {

    @Composable
    fun Modifier.prismGlassCard(
        backdrop: PrismalBackdrop,
        palette: PrismPalette = LocalPrismPalette.current,
        shape: Shape = PrismalRoundedRectangle(24.dp),
        blurRadius: Dp = 11.dp,
        refractionHeight: Dp = 16.dp,
        refractionAmount: Dp = 24.dp,
        chromaticAberration: Float = 0.50f,
        tint: Color = Color.Unspecified,
        surfaceColor: Color = palette.surfaceFrost,
        shadowRadius: Dp = 14.dp
    ): Modifier {
        val density = LocalDensity.current
        return this.drawPrismalGlass(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                applyPrismalGlassEffects(
                    density = density,
                    adaptiveLuminance = false,
                    luminance = if (palette.isDark) 0.25f else 0.78f,
                    blurRadiusPx = with(density) { blurRadius.toPx() },
                    refractionHeightPx = with(density) { refractionHeight.toPx() },
                    refractionAmountPx = with(density) { refractionAmount.toPx() },
                    depthEffect = true,
                    chromaticAberration = chromaticAberration,
                    useVibrancy = true
                )
            },
            specular = {
                PrismalSpecular.Default.copy(
                    width = 0.9.dp,
                    alpha = if (palette.isDark) 0.85f else 0.95f
                )
            },
            depthShadow = {
                if (shadowRadius > 0.dp) {
                    PrismalDepthShadow(
                        radius = shadowRadius,
                        color = Color.Black.copy(alpha = if (palette.isDark) 0.36f else 0.11f)
                    )
                } else null
            },
            depthInset = {
                PrismalDepthInset(
                    radius = 6.dp,
                    color = Color.White.copy(alpha = if (palette.isDark) 0.10f else 0.28f),
                    alpha = 0.8f
                )
            },
            onDrawSurface = {
                if (tint.isSpecified) {
                    drawPrismalGlassTint(tint, 0.38f)
                }
                if (surfaceColor.isSpecified) {
                    drawRect(surfaceColor)
                }
            }
        )
    }

    @Composable
    fun Modifier.prismGlassCallSurface(
        backdrop: PrismalBackdrop,
        shape: Shape = PrismalCapsule(),
        tint: Color = Color.Unspecified,
        surfaceColor: Color = Color(0x4F0E1020),
        blurRadius: Dp = 10.dp,
        refractionHeight: Dp = 15.dp,
        refractionAmount: Dp = 22.dp,
        chromaticAberration: Float = 0.58f,
        shadowRadius: Dp = 16.dp
    ): Modifier {
        val density = LocalDensity.current
        return this.drawPrismalGlass(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                applyPrismalGlassEffects(
                    density = density,
                    adaptiveLuminance = false,
                    luminance = 0.22f,
                    blurRadiusPx = with(density) { blurRadius.toPx() },
                    refractionHeightPx = with(density) { refractionHeight.toPx() },
                    refractionAmountPx = with(density) { refractionAmount.toPx() },
                    depthEffect = true,
                    chromaticAberration = chromaticAberration,
                    useVibrancy = true
                )
            },
            specular = {
                PrismalSpecular.Ambient.copy(width = 1.0.dp, alpha = 0.90f)
            },
            depthShadow = {
                PrismalDepthShadow(
                    radius = shadowRadius,
                    color = Color.Black.copy(alpha = 0.44f)
                )
            },
            depthInset = {
                PrismalDepthInset(
                    radius = 8.dp,
                    color = Color.White.copy(alpha = 0.14f),
                    alpha = 1f
                )
            },
            onDrawSurface = {
                if (tint.isSpecified) {
                    drawRect(tint)
                }
                drawRect(surfaceColor)
            }
        )
    }
}
