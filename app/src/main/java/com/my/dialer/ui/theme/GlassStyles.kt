package com.my.dialer.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.liquidglass.GlassMaterial

/**
 * Reusable QWEA0/Liquid-Glass-Android v2.0.11 optical presets used across the entire app UI.
 */
data class QweaGlassPreset(
    val material: GlassMaterial = GlassMaterial.REGULAR,
    val cornerRadius: Dp = 24.dp,
    val isCapsule: Boolean = false,
    val bevelWidth: Dp = 14.dp,
    val refractionHeight: Dp = 10.dp,
    val dispersionStrength: Float = 0.10f,
    val blurAmount: Float = 16f,
    val tintStrength: Float = 0.42f,
    val edgeHighlightOpacity: Float = 0.85f,
    val enableShadow: Boolean = true,
    val downsampleScale: Int = 4
)

object DialerGlassStyles {
    fun surface(cornerRadius: Dp = 24.dp) = QweaGlassPreset(
        material = GlassMaterial.REGULAR,
        cornerRadius = cornerRadius,
        bevelWidth = 14.dp,
        refractionHeight = 10.dp,
        dispersionStrength = 0.08f,
        blurAmount = 16f,
        tintStrength = 0.45f
    )

    fun circle() = QweaGlassPreset(
        material = GlassMaterial.CLEAR,
        isCapsule = true,
        bevelWidth = 12.dp,
        refractionHeight = 9.dp,
        dispersionStrength = 0.08f,
        blurAmount = 10f,
        tintStrength = 0.36f
    )

    fun modal(cornerRadius: Dp = 30.dp) = QweaGlassPreset(
        material = GlassMaterial.REGULAR,
        cornerRadius = cornerRadius,
        bevelWidth = 18.dp,
        refractionHeight = 14.dp,
        dispersionStrength = 0.12f,
        blurAmount = 22f,
        tintStrength = 0.68f,
        edgeHighlightOpacity = 0.92f
    )

    fun tintFor(palette: DialerGlassPalette, strong: Boolean = false): Color =
        if (strong) palette.surfaceGlassStrong else palette.surfaceGlass
}
