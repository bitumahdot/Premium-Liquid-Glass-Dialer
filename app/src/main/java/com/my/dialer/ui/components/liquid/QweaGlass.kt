package com.my.dialer.ui.components.liquid

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.VideoView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.liquidglass.GlassMaterial
import com.example.liquidglass.LiquidGlassView
import com.my.dialer.data.ImageLoader
import com.my.dialer.ui.theme.DialerGlassPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * Shared handle to the sibling Android backdrop View sampled by every QWEA0
 * [LiquidGlassView] across the Compose UI. Keeping the backdrop as a sibling
 * view strictly underneath the ComposeView prevents recursive capture loops.
 */
@Stable
data class QweaBackdrop(
    val sourceView: View,
    val isVideo: Boolean = false,
    val version: Int = 0
)

val LocalQweaBackdrop = compositionLocalOf<QweaBackdrop?> { null }

/**
 * QWEA0 [LiquidGlassView] subclass that renders SDF refraction, bevel, blur,
 * chromatic dispersion, and edge highlights strictly as a visual backdrop layer
 * without ever intercepting Compose clicks, long-presses, or horizontal swipes.
 */
class NonInterceptingLiquidGlassView(context: Context) : LiquidGlassView(context) {
    var autoCapsuleRadius: Boolean = false

    init {
        isClickable = false
        isFocusable = false
        enablePressEffect = false
        enableOptimizedCapture = true
        collectFrameStats = false
        useHardwareBlurWhenPossible = true
    }

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = false

    override fun onTouchEvent(event: MotionEvent): Boolean = false

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (autoCapsuleRadius && w > 0 && h > 0) {
            cornerRadius = min(w, h) * 0.5f
        }
    }
}

/**
 * Reusable Compose surface backed by a genuine QWEA0 [LiquidGlassView].
 */
@Composable
fun QweaGlassBox(
    modifier: Modifier = Modifier,
    backdrop: QweaBackdrop? = LocalQweaBackdrop.current,
    cornerRadius: Dp = 24.dp,
    isCapsule: Boolean = false,
    material: GlassMaterial = GlassMaterial.REGULAR,
    tintColor: Color = Color.Unspecified,
    tintStrength: Float = 0.28f,
    bevelWidth: Dp = 14.dp,
    refractionHeight: Dp = 10.dp,
    dispersionStrength: Float = 0.10f,
    blurAmount: Float = 16f,
    enableBackdropBlur: Boolean = true,
    enableEdgeHighlight: Boolean = true,
    edgeHighlightOpacity: Float = 0.85f,
    enableShadow: Boolean = true,
    enableAdaptiveTint: Boolean = true,
    enableSensorHighlight: Boolean = false,
    dynamicBackground: Boolean = backdrop?.isVideo == true,
    downsampleScale: Int = 4,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val cornerPx = with(density) { cornerRadius.toPx() }
    val bevelPx = with(density) { bevelWidth.toPx() }
    val refractionPx = with(density) { refractionHeight.toPx() }
    val tintArgb = if (tintColor.isSpecified) tintColor.toArgb() else android.graphics.Color.TRANSPARENT
    val effectiveStrength = if (tintColor.isSpecified) tintStrength.coerceIn(0f, 1f) else 0f

    Box(modifier = modifier, contentAlignment = contentAlignment) {
        AndroidView(
            modifier = Modifier.matchParentSize(),
            factory = { ctx ->
                NonInterceptingLiquidGlassView(ctx).apply {
                    this.autoCapsuleRadius = isCapsule
                    this.material = material
                    this.enableBackdropBlur = enableBackdropBlur
                    this.enableChromaticDispersion = dispersionStrength > 0.001f
                    this.dispersionStrength = dispersionStrength
                    this.enableChromaticAberration = dispersionStrength >= 0.08f
                    this.enableEdgeHighlight = enableEdgeHighlight
                    this.edgeHighlightOpacity = edgeHighlightOpacity
                    this.enableShadow = enableShadow
                    this.enableAdaptiveTint = enableAdaptiveTint
                    this.enableSensorHighlight = enableSensorHighlight
                    this.enableDynamicBackground = dynamicBackground
                    this.downsampleScale = downsampleScale
                    this.blurAmount = blurAmount
                    this.bevelWidth = bevelPx
                    this.refractionHeight = refractionPx
                    this.refractionFalloff = 2.0f
                    this.cornerRadius = if (isCapsule) 9999f else cornerPx
                    this.backdropSource = backdrop?.sourceView
                    this.setGlassTint(tintArgb, effectiveStrength)
                }
            },
            update = { view ->
                view.autoCapsuleRadius = isCapsule
                if (isCapsule && view.width > 0 && view.height > 0) {
                    view.cornerRadius = min(view.width, view.height) * 0.5f
                } else if (!isCapsule) {
                    view.cornerRadius = cornerPx
                }
                if (view.material != material) view.material = material
                if (view.enableBackdropBlur != enableBackdropBlur) view.enableBackdropBlur = enableBackdropBlur
                if (view.enableEdgeHighlight != enableEdgeHighlight) view.enableEdgeHighlight = enableEdgeHighlight
                if (view.edgeHighlightOpacity != edgeHighlightOpacity) view.edgeHighlightOpacity = edgeHighlightOpacity
                if (view.enableShadow != enableShadow) view.enableShadow = enableShadow
                if (view.enableAdaptiveTint != enableAdaptiveTint) view.enableAdaptiveTint = enableAdaptiveTint
                if (view.enableSensorHighlight != enableSensorHighlight) view.enableSensorHighlight = enableSensorHighlight
                if (view.enableDynamicBackground != dynamicBackground) view.enableDynamicBackground = dynamicBackground
                if (view.downsampleScale != downsampleScale) view.downsampleScale = downsampleScale
                if (view.blurAmount != blurAmount) view.blurAmount = blurAmount
                if (view.bevelWidth != bevelPx) view.bevelWidth = bevelPx
                if (view.refractionHeight != refractionPx) view.refractionHeight = refractionPx
                if (view.dispersionStrength != dispersionStrength) {
                    view.dispersionStrength = dispersionStrength
                    view.enableChromaticDispersion = dispersionStrength > 0.001f
                    view.enableChromaticAberration = dispersionStrength >= 0.08f
                }
                if (view.backdropSource !== backdrop?.sourceView) {
                    view.backdropSource = backdrop?.sourceView
                }
                view.setGlassTint(tintArgb, effectiveStrength)
                if (backdrop != null && !dynamicBackground && view.tag != backdrop.version) {
                    view.tag = backdrop.version
                    view.invalidate()
                }
            }
        )
        content()
    }
}

/**
 * Pure Android View rendering the multi-bloom iOS 26 aurora gradient + optional custom
 * photo or looping video wallpaper so QWEA0 [LiquidGlassView] instances throughout Compose
 * refract genuine pixels from a sibling Android view with zero recursion.
 */
class QweaBackdropHostView(context: Context) : FrameLayout(context) {
    private val auroraView = AuroraGradientView(context)
    private val imageView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        visibility = View.GONE
    }
    private val videoView = VideoView(context).apply {
        visibility = View.GONE
        setOnPreparedListener { mp ->
            mp.isLooping = true
            mp.setVolume(0f, 0f)
            start()
        }
        setOnErrorListener { _, _, _ ->
            visibility = View.GONE
            true
        }
    }
    private val scrimView = View(context).apply {
        visibility = View.GONE
    }

    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var currentUri: String? = null
    private var currentIsVideo: Boolean = false
    private var currentIsDark: Boolean? = null

    init {
        val full = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        addView(auroraView, full)
        addView(imageView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        addView(videoView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        addView(scrimView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    /**
     * Updates aurora palette and optional wallpaper; returns true when visual pixels changed
     * so cached QWEA0 [LiquidGlassView] surfaces know to re-sample.
     */
    fun applyState(palette: DialerGlassPalette, customBgUri: String?, isVideo: Boolean): Boolean {
        var changed = false
        if (currentIsDark != palette.isDark) {
            currentIsDark = palette.isDark
            auroraView.updatePalette(palette)
            changed = true
        }
        if (currentUri != customBgUri || currentIsVideo != isVideo) {
            currentUri = customBgUri
            currentIsVideo = isVideo
            changed = true
            if (customBgUri.isNullOrBlank()) {
                runCatching { videoView.stopPlayback() }
                videoView.visibility = View.GONE
                imageView.setImageDrawable(null)
                imageView.visibility = View.GONE
                scrimView.visibility = View.GONE
            } else if (isVideo) {
                imageView.setImageDrawable(null)
                imageView.visibility = View.GONE
                videoView.visibility = View.VISIBLE
                scrimView.setBackgroundColor(if (palette.isDark) 0x6E080B12 else 0x62F3F7FD)
                scrimView.visibility = View.VISIBLE
                runCatching {
                    videoView.setVideoURI(Uri.parse(customBgUri))
                }
            } else {
                runCatching { videoView.stopPlayback() }
                videoView.visibility = View.GONE
                scrimView.setBackgroundColor(if (palette.isDark) 0x6E080B12 else 0x62F3F7FD)
                scrimView.visibility = View.VISIBLE
                val targetUri = customBgUri
                bgScope.launch {
                    val bmp = withContext(Dispatchers.IO) {
                        ImageLoader.loadDownsampled(context, targetUri, 1280)
                    }
                    if (currentUri == targetUri && !currentIsVideo && bmp != null) {
                        imageView.setImageBitmap(bmp)
                        imageView.visibility = View.VISIBLE
                    }
                }
            }
        } else if (!customBgUri.isNullOrBlank()) {
            scrimView.setBackgroundColor(if (palette.isDark) 0x6E080B12 else 0x62F3F7FD)
        }
        return changed
    }

    fun onResume() {
        if (currentIsVideo && !currentUri.isNullOrBlank()) {
            runCatching { videoView.start() }
        }
    }

    fun onPause() {
        if (currentIsVideo) {
            runCatching { videoView.pause() }
        }
    }

    fun onDestroy() {
        runCatching { videoView.stopPlayback() }
    }
}

private class AuroraGradientView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var topColor = 0xFF0A1120.toInt()
    private var midColor = 0xFF0E1A30.toInt()
    private var bottomColor = 0xFF090F1D.toInt()
    private var accentA = 0x552A7BFF
    private var accentB = 0x447B5CFF
    private var accentC = 0x441EC8E8

    private var baseShader: Shader? = null
    private var bloomA: Shader? = null
    private var bloomB: Shader? = null
    private var bloomC: Shader? = null

    fun updatePalette(palette: DialerGlassPalette) {
        topColor = palette.ambientTop.toArgb()
        midColor = palette.ambientMid.toArgb()
        bottomColor = palette.ambientBottom.toArgb()
        accentA = palette.ambientAccentA.toArgb()
        accentB = palette.ambientAccentB.toArgb()
        accentC = palette.ambientAccentC.toArgb()
        rebuildShaders(width, height)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShaders(w, h)
    }

    private fun rebuildShaders(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val wf = w.toFloat()
        val hf = h.toFloat()
        val maxDim = max(wf, hf)
        baseShader = LinearGradient(
            0f, 0f, 0f, hf,
            intArrayOf(topColor, midColor, bottomColor),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        bloomA = RadialGradient(
            wf * 0.16f, hf * 0.12f, maxDim * 0.56f,
            intArrayOf(accentA, 0x00000000),
            null,
            Shader.TileMode.CLAMP
        )
        bloomB = RadialGradient(
            wf * 0.86f, hf * 0.58f, maxDim * 0.54f,
            intArrayOf(accentB, 0x00000000),
            null,
            Shader.TileMode.CLAMP
        )
        bloomC = RadialGradient(
            wf * 0.36f, hf * 0.90f, maxDim * 0.48f,
            intArrayOf(accentC, 0x00000000),
            null,
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        baseShader?.let { paint.shader = it; canvas.drawRect(0f, 0f, w, h, paint) }
        bloomA?.let { paint.shader = it; canvas.drawRect(0f, 0f, w, h, paint) }
        bloomB?.let { paint.shader = it; canvas.drawRect(0f, 0f, w, h, paint) }
        bloomC?.let { paint.shader = it; canvas.drawRect(0f, 0f, w, h, paint) }
        paint.shader = null
    }
}

val QweaCapsuleShape: Shape = RoundedCornerShape(percent = 50)
