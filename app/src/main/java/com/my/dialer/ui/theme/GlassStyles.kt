package com.my.dialer.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule

/**
 * Reusable Kyant0/AndroidLiquidGlass (Backdrop 2.0.2) modifier presets.
 *
 * CRITICAL RULE (prevents recursive layer crash!):
 * The provided `backdrop` MUST come from a sibling `Modifier.layerBackdrop(...)` node,
 * NEVER an ancestor wrapping the composable using these modifiers.
 */
object DialerGlassStyles {

    @Composable
    fun Modifier.liquidGlassSurface(
        backdrop: Backdrop,
        palette: DialerGlassPalette = LocalDialerGlass.current,
        shape: Shape = RoundedCornerShape(24.dp),
        blurRadius: Dp = 10.dp,
        lensHeight: Dp = 14.dp,
        lensAmount: Dp = 20.dp,
        tintColor: Color = Color.Unspecified,
        surfaceColor: Color = palette.surfaceGlass,
        shadowRadius: Dp = 14.dp,
        chromaticAberration: Boolean = true,
        innerShadowAlpha: Float = 0.08f
    ): Modifier = this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blurRadius.toPx())
            lens(
                refractionHeight = lensHeight.toPx(),
                refractionAmount = lensAmount.toPx(),
                depthEffect = true,
                chromaticAberration = chromaticAberration
            )
        },
        highlight = {
            Highlight.Default.copy(
                width = 0.85.dp,
                alpha = if (palette.isDark) 0.72f else 0.94f
            )
        },
        shadow = {
            if (shadowRadius > 0.dp) {
                Shadow(
                    radius = shadowRadius,
                    color = Color.Black.copy(alpha = if (palette.isDark) 0.34f else 0.11f)
                )
            } else null
        },
        innerShadow = {
            if (innerShadowAlpha > 0f) {
                InnerShadow(
                    radius = 8.dp,
                    color = Color.White.copy(alpha = if (palette.isDark) innerShadowAlpha else innerShadowAlpha * 1.6f),
                    alpha = 1f
                )
            } else null
        },
        onDrawSurface = {
            if (tintColor.isSpecified) {
                drawRect(tintColor, blendMode = BlendMode.Hue)
                drawRect(tintColor.copy(alpha = 0.32f))
            }
            drawRect(surfaceColor)
        }
    )

    @Composable
    fun Modifier.liquidGlassCircle(
        backdrop: Backdrop,
        palette: DialerGlassPalette = LocalDialerGlass.current,
        surfaceColor: Color = palette.surfaceGlassElevated,
        tintColor: Color = Color.Unspecified,
        blurRadius: Dp = 5.dp,
        lensHeight: Dp = 10.dp,
        lensAmount: Dp = 15.dp,
        shadowRadius: Dp = 8.dp
    ): Modifier = liquidGlassSurface(
        backdrop = backdrop,
        palette = palette,
        shape = Capsule(),
        blurRadius = blurRadius,
        lensHeight = lensHeight,
        lensAmount = lensAmount,
        tintColor = tintColor,
        surfaceColor = surfaceColor,
        shadowRadius = shadowRadius,
        chromaticAberration = false,
        innerShadowAlpha = 0.08f
    )

    @Composable
    fun Modifier.liquidGlassCallSurface(
        backdrop: Backdrop,
        shape: Shape,
        tintColor: Color = Color.Unspecified,
        surfaceColor: Color = Color(0x52121928),
        blurRadius: Dp = 12.dp,
        lensHeight: Dp = 16.dp,
        lensAmount: Dp = 24.dp,
        shadowRadius: Dp = 18.dp
    ): Modifier = this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blurRadius.toPx())
            lens(
                refractionHeight = lensHeight.toPx(),
                refractionAmount = lensAmount.toPx(),
                depthEffect = true,
                chromaticAberration = true
            )
        },
        highlight = {
            Highlight.Default.copy(width = 0.9.dp, alpha = 0.85f)
        },
        shadow = {
            Shadow(
                radius = shadowRadius,
                color = Color.Black.copy(alpha = 0.42f)
            )
        },
        innerShadow = {
            InnerShadow(
                radius = 10.dp,
                color = Color.White.copy(alpha = 0.12f)
            )
        },
        onDrawSurface = {
            if (tintColor.isSpecified) {
                drawRect(tintColor)
            }
            drawRect(surfaceColor)
        }
    )

    @Composable
    fun Modifier.liquidGlassModal(
        backdrop: Backdrop,
        palette: DialerGlassPalette = LocalDialerGlass.current,
        cornerRadius: Dp = 30.dp
    ): Modifier = liquidGlassSurface(
        backdrop = backdrop,
        palette = palette,
        shape = RoundedCornerShape(cornerRadius),
        blurRadius = 18.dp,
        lensHeight = 18.dp,
        lensAmount = 26.dp,
        surfaceColor = palette.surfaceGlassStrong,
        shadowRadius = 26.dp,
        chromaticAberration = true,
        innerShadowAlpha = 0.14f
    )
}
