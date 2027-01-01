package com.my.dialer.ui.components.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.my.dialer.ui.theme.LocalDialerGlass
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tanh

internal val LocalLiquidBottomTabScale = staticCompositionLocalOf { { 1f } }

/**
 * Interactive Liquid Bottom Tab item with jelly scale synced to the sliding glass pill.
 * Clicks are handled centrally by [LiquidBottomTabs] so direct-tap and long-press-slide
 * NEVER double-fire or fight over the same touch event.
 */
@Composable
fun RowScope.LiquidBottomTab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalLiquidBottomTabScale.current
    Column(
        modifier
            .clip(Capsule())
            .fillMaxHeight()
            .weight(1f)
            .semantics { role = Role.Tab }
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

/**
 * Authentic iOS-26 Liquid Glass Bottom Tab Bar built with Kyant0/AndroidLiquidGlass (Backdrop 2.0.2).
 *
 * Fixes the direct-tap lag glitch while keeping silky Long-Press + Slide droplet physics:
 * - ONE single unified gesture detector handles BOTH direct tap AND long-press + slide
 *   (no competing child `.clickable()` double-firing `onTabSelected`!).
 * - Direct tap immediately launches the GPU spring glide (`translationX` + jelly pop + icon bounce),
 *   waits ~95ms so the glide animation starts at locked 120fps, then switches the screen cleanly!
 * - Long-press / horizontal slide inflates the real magnifying `lens + chromaticAberration` droplet
 *   with haptic ticks and switches tab once on release (zero mid-drag rebuild jank!).
 */
@Composable
fun LiquidBottomTabs(
    selectedTabIndex: Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalDialerGlass.current
    val haptic = LocalHapticFeedback.current
    val isDark = palette.isDark
    val containerColor = if (isDark) Color(0x8A101827) else Color(0xB3FFFFFF)
    val pillBaseFill = if (isDark) Color(0x38FFFFFF) else Color(0xF0FFFFFF)
    val pillTint = if (isDark) palette.accentBlue.copy(alpha = 0.24f) else palette.accentBlue.copy(alpha = 0.11f)
    val tabsBackdrop = rememberLayerBackdrop()

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val barPaddingPx = with(density) { 4.dp.toPx() }
        val innerWidthPx = (constraints.maxWidth.toFloat() - barPaddingPx * 2f).coerceAtLeast(1f)
        val tabWidthPx = innerWidthPx / tabsCount
        val maxIndexF = (tabsCount - 1).coerceAtLeast(1).toFloat()

        val scope = rememberCoroutineScope()
        val currentOnTabSelected by rememberUpdatedState(onTabSelected)
        val currentSelectedIndex by rememberUpdatedState(selectedTabIndex)

        var pendingSwitchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
        var isGestureActive by remember { mutableStateOf(false) }

        val dampedDrag = remember(scope, tabsCount) {
            DampedDragAnimation(
                animationScope = scope,
                initialValue = selectedTabIndex.toFloat(),
                valueRange = 0f..maxIndexF,
                visibilityThreshold = 0.002f,
                initialScale = 1f,
                pressedScale = 1.24f
            )
        }

        // Only sync externally when tab changed outside the bar (e.g., tel: deep link or Back)
        LaunchedEffect(selectedTabIndex) {
            if (!isGestureActive && abs(dampedDrag.targetValue - selectedTabIndex.toFloat()) > 0.01f) {
                dampedDrag.updateValue(selectedTabIndex.toFloat().fastCoerceIn(0f, maxIndexF))
            }
        }

        // Unified zero-conflict Tap + Long-Press + Slide gesture handler
        val touchSlopPx = with(density) { 10.dp.toPx() }
        val unifiedGestureModifier = Modifier.pointerInput(tabsCount, tabWidthPx, isLtr) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val startX = down.position.x
                var dragMode = false
                var longPressJob: kotlinx.coroutines.Job? = null
                var lastHapticIdx = currentSelectedIndex
                pendingSwitchJob?.cancel()

                fun xToIndexFloat(x: Float): Float {
                    val raw = ((x - barPaddingPx) / tabWidthPx) - 0.5f
                    val ltr = if (isLtr) raw else maxIndexF - raw
                    return ltr.fastCoerceIn(0f, maxIndexF)
                }

                fun xToIndexInt(x: Float): Int {
                    val raw = ((x - barPaddingPx) / tabWidthPx).let { if (isLtr) it else tabsCount - it }
                    return raw.toInt().fastCoerceIn(0, tabsCount - 1)
                }

                // Inflate magnifying droplet only on genuine long-press hold (>= 125ms) or drag
                longPressJob = scope.launch {
                    kotlinx.coroutines.delay(125L)
                    dragMode = true
                    isGestureActive = true
                    dampedDrag.press()
                    val touchIdx = xToIndexInt(startX)
                    if (touchIdx != lastHapticIdx) {
                        lastHapticIdx = touchIdx
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    dampedDrag.updateValue(touchIdx.toFloat())
                }

                var finalX = startX
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    finalX = change.position.x
                    if (!change.pressed) {
                        // Pointer lifted
                        longPressJob.cancel()
                        if (dragMode) {
                            val targetIdx = dampedDrag.targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                            dampedDrag.updateValue(targetIdx.toFloat())
                            dampedDrag.release()
                            isGestureActive = false
                            if (targetIdx != currentSelectedIndex) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                pendingSwitchJob = scope.launch {
                                    kotlinx.coroutines.delay(45L)
                                    currentOnTabSelected(targetIdx)
                                }
                            }
                        } else {
                            // Direct crisp tap! Launch smooth GPU glide FIRST, then switch screen after 95ms
                            val tappedIdx = xToIndexInt(finalX)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dampedDrag.updateValue(tappedIdx.toFloat())
                            if (tappedIdx != currentSelectedIndex) {
                                pendingSwitchJob = scope.launch {
                                    kotlinx.coroutines.delay(95L)
                                    currentOnTabSelected(tappedIdx)
                                }
                            }
                        }
                        break
                    } else if (!dragMode && abs(change.position.x - startX) > touchSlopPx) {
                        // Transition smoothly into live scrubbing mode on horizontal drag
                        longPressJob.cancel()
                        dragMode = true
                        isGestureActive = true
                        dampedDrag.press()
                        lastHapticIdx = xToIndexInt(change.position.x)
                        dampedDrag.updateValue(xToIndexFloat(change.position.x))
                        change.consume()
                    } else if (dragMode) {
                        val nextF = xToIndexFloat(change.position.x)
                        dampedDrag.updateValue(nextF)
                        val hoverIdx = nextF.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                        if (hoverIdx != lastHapticIdx) {
                            lastHapticIdx = hoverIdx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        change.consume()
                    }
                }
            }
        }

        // Subtle tab icon bounce synced to the sliding droplet
        val tabScaleProvider: () -> Float = remember(dampedDrag) {
            {
                val p = dampedDrag.pressProgress
                lerp(1f, 0.94f, p)
            }
        }

        val barShape = Capsule()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
        ) {
            // 1. Base Liquid Glass Capsule Bar (1 GPU-cached pass)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { barShape },
                        effects = {
                            vibrancy()
                            blur(10.dp.toPx())
                            lens(11.dp.toPx(), 15.dp.toPx())
                        },
                        highlight = {
                            Highlight.Default.copy(
                                width = 0.85.dp,
                                alpha = if (isDark) 0.78f else 0.96f
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = 20.dp,
                                color = Color.Black.copy(alpha = if (isDark) 0.44f else 0.14f)
                            )
                        },
                        innerShadow = {
                            InnerShadow(
                                radius = 6.dp,
                                color = Color.White.copy(alpha = if (isDark) 0.10f else 0.40f)
                            )
                        },
                        onDrawSurface = { drawRect(containerColor) }
                    )
            )

            // 2. Resting Glossy Active Pill Indicator (glides smoothly on direct taps with zero shader cost!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(1f / tabsCount)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val idx = dampedDrag.value
                            val p = dampedDrag.pressProgress
                            translationX = if (isLtr) idx * tabWidthPx else (maxIndexF - idx) * tabWidthPx
                            alpha = (1f - p * 0.72f).coerceIn(0.28f, 1f)
                            val vel = (dampedDrag.velocity / 13f).fastCoerceIn(-0.18f, 0.18f)
                            scaleX = dampedDrag.scaleX * (1f + abs(vel))
                            scaleY = dampedDrag.scaleY * (1f - abs(vel) * 0.38f)
                        }
                        .clip(barShape)
                        .background(pillBaseFill)
                        .background(pillTint)
                        .drawBehind {
                            drawRect(
                                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (isDark) 0.30f else 0.72f),
                                        Color.Transparent
                                    )
                                )
                            )
                        }
                )
            }

            // 3. Base Tab Icons & Labels (captured into sibling tabsBackdrop for optical droplet magnification!)
            CompositionLocalProvider(LocalLiquidBottomTabScale provides tabScaleProvider) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                        .layerBackdrop(tabsBackdrop),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }

            // 4. Unified Gesture Layer + iOS-26 Long-Press/Slide Magnifying Liquid Glass Droplet
            val combinedDropletBackdrop = rememberCombinedBackdrop(
                backdrop,
                rememberBackdrop(tabsBackdrop) { drawBackdrop ->
                    val p = dampedDrag.pressProgress
                    val mag = lerp(1.0f, 1.18f, p)
                    scale(mag, mag) {
                        drawBackdrop()
                    }
                }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(unifiedGestureModifier)
                    .padding(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(1f / tabsCount)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val idx = dampedDrag.value
                            val p = dampedDrag.pressProgress
                            translationX = if (isLtr) idx * tabWidthPx else (maxIndexF - idx) * tabWidthPx
                            val vel = (dampedDrag.velocity / 12f).fastCoerceIn(-0.18f, 0.18f)
                            scaleX = lerp(1f, dampedDrag.scaleX, p) * (1f + abs(vel))
                            scaleY = lerp(1f, dampedDrag.scaleY * 1.09f, p) * (1f - abs(vel) * 0.42f)
                            alpha = p.coerceIn(0f, 1f)
                        }
                        .drawBackdrop(
                            backdrop = combinedDropletBackdrop,
                            shape = { barShape },
                            effects = {
                                val p = dampedDrag.pressProgress
                                if (p > 0.02f) {
                                    vibrancy()
                                    blur(1.5.dp.toPx() * (1f - p))
                                    lens(
                                        refractionHeight = 13.dp.toPx() * p,
                                        refractionAmount = 22.dp.toPx() * p,
                                        depthEffect = true,
                                        chromaticAberration = true
                                    )
                                }
                            },
                            highlight = {
                                val p = dampedDrag.pressProgress
                                Highlight.Ambient.copy(
                                    width = 1.1.dp,
                                    alpha = p * if (isDark) 0.95f else 1f
                                )
                            },
                            shadow = {
                                val p = dampedDrag.pressProgress
                                Shadow(
                                    radius = 12.dp * p,
                                    color = Color.Black.copy(alpha = 0.24f * p)
                                )
                            },
                            innerShadow = {
                                val p = dampedDrag.pressProgress
                                InnerShadow(
                                    radius = 6.dp * p,
                                    color = Color.White.copy(alpha = 0.34f * p),
                                    alpha = p
                                )
                            },
                            onDrawSurface = {
                                val p = dampedDrag.pressProgress
                                if (p > 0.02f) {
                                    drawRect(
                                        color = palette.accentBlue.copy(alpha = if (isDark) 0.16f * p else 0.08f * p),
                                        blendMode = BlendMode.Plus
                                    )
                                    drawRect(Color.White.copy(alpha = if (isDark) 0.10f * p else 0.20f * p))
                                }
                            }
                        )
                )
            }
        }
    }
}

/**
 * Interactive Liquid Glass Button with real backdrop lens refraction, vibrancy, and jelly touch stretch.
 */
@Composable
fun LiquidButton(
    onClick: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    isInteractive: Boolean = true,
    tint: Color = Color.Unspecified,
    surfaceColor: Color = Color.Unspecified,
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalDialerGlass.current
    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = remember(animationScope) { InteractiveHighlight(animationScope) }
    val resolvedSurface = if (surfaceColor.isSpecified) surfaceColor else {
        if (palette.isDark) Color(0x42182030) else Color(0x70FFFFFF)
    }

    Row(
        modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { Capsule() },
                effects = {
                    vibrancy()
                    blur(4.dp.toPx())
                    lens(12.dp.toPx(), 22.dp.toPx(), chromaticAberration = true)
                },
                highlight = {
                    Highlight.Default.copy(
                        width = 0.75.dp,
                        alpha = if (palette.isDark) 0.7f else 0.92f
                    )
                },
                shadow = {
                    Shadow(
                        radius = 12.dp,
                        color = Color.Black.copy(alpha = if (palette.isDark) 0.30f else 0.10f)
                    )
                },
                layerBlock = if (isInteractive) {
                    {
                        val width = size.width.coerceAtLeast(1f)
                        val heightPx = size.height.coerceAtLeast(1f)
                        val progress = interactiveHighlight.pressProgress
                        val baseScale = lerp(1f, 1f + 4.dp.toPx() / heightPx, progress)

                        val maxOffset = size.minDimension.coerceAtLeast(1f)
                        val offset = interactiveHighlight.offset
                        translationX = maxOffset * tanh(0.05f * offset.x / maxOffset)
                        translationY = maxOffset * tanh(0.05f * offset.y / maxOffset)

                        val maxDragScale = 4.dp.toPx() / heightPx
                        val offsetAngle = atan2(offset.y, offset.x)
                        scaleX = baseScale +
                            maxDragScale * abs(cos(offsetAngle) * offset.x / size.maxDimension.coerceAtLeast(1f)) *
                            (width / heightPx).fastCoerceAtMost(1f)
                        scaleY = baseScale +
                            maxDragScale * abs(sin(offsetAngle) * offset.y / size.maxDimension.coerceAtLeast(1f)) *
                            (heightPx / width).fastCoerceAtMost(1f)
                    }
                } else null,
                onDrawSurface = {
                    if (tint.isSpecified) {
                        drawRect(tint, blendMode = BlendMode.Hue)
                        drawRect(tint.copy(alpha = 0.72f))
                    }
                    drawRect(resolvedSurface)
                }
            )
            .clickable(
                interactionSource = null,
                indication = if (isInteractive) null else LocalIndication.current,
                role = Role.Button,
                onClick = onClick
            )
            .then(
                if (isInteractive) {
                    Modifier
                        .then(interactiveHighlight.modifier)
                        .then(interactiveHighlight.gestureModifier)
                } else Modifier
            )
            .height(height)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * Authentic iOS-26 Liquid Glass Toggle with draggable jelly glass thumb.
 */
@Composable
fun LiquidToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val haptic = LocalHapticFeedback.current
    val accentColor = palette.accentGreen
    val trackColor = if (palette.isDark) Color(0x5C787880) else Color(0x38787880)

    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val dragWidth = with(density) { 20.dp.toPx() }
    val animationScope = rememberCoroutineScope()
    val currentChecked by rememberUpdatedState(checked)
    val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
    var didDrag by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }

    val dampedDragAnimation = remember(animationScope) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = fraction,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.42f,
            onDragStopped = {
                if (didDrag) {
                    val next = targetValue >= 0.5f
                    fraction = if (next) 1f else 0f
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnCheckedChange(next)
                    didDrag = false
                } else {
                    val next = !currentChecked
                    fraction = if (next) 1f else 0f
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnCheckedChange(next)
                }
            },
            onDrag = { _, dragAmount ->
                if (!didDrag && dragAmount.x != 0f) didDrag = true
                val delta = dragAmount.x / dragWidth
                fraction = if (isLtr) (fraction + delta).fastCoerceIn(0f, 1f)
                else (fraction - delta).fastCoerceIn(0f, 1f)
            }
        )
    }

    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { fraction }.collectLatest { dampedDragAnimation.updateValue(it) }
    }
    LaunchedEffect(checked) {
        val target = if (checked) 1f else 0f
        if (abs(target - fraction) > 0.01f) {
            fraction = target
            dampedDragAnimation.animateToValue(target)
        }
    }

    val trackBackdrop = rememberLayerBackdrop()

    Box(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .layerBackdrop(trackBackdrop)
                .clip(Capsule())
                .drawBehind {
                    drawRect(lerp(trackColor, accentColor, dampedDragAnimation.value))
                }
                .size(62.dp, 28.dp)
        )

        Box(
            Modifier
                .graphicsLayer {
                    val f = dampedDragAnimation.value
                    val padding = 2.dp.toPx()
                    translationX = if (isLtr) lerp(padding, padding + dragWidth, f)
                    else lerp(-padding, -(padding + dragWidth), f)
                }
                .semantics { role = Role.Switch }
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(
                        backdrop,
                        rememberBackdrop(trackBackdrop) { drawBackdrop ->
                            val progress = dampedDragAnimation.pressProgress
                            scale(lerp(2f / 3f, 0.78f, progress), lerp(0f, 0.78f, progress)) {
                                drawBackdrop()
                            }
                        }
                    ),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        blur(8.dp.toPx() * (1f - progress))
                        lens(
                            5.dp.toPx() * progress,
                            10.dp.toPx() * progress,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.5f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                            alpha = progress
                        )
                    },
                    shadow = {
                        Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.14f))
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(radius = 4.dp * progress, alpha = progress)
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 50f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(Color.White.copy(alpha = 1f - progress * 0.85f))
                    }
                )
                .size(38.dp, 24.dp)
        )
    }
}

/**
 * Authentic iOS-26 Liquid Glass Slider with magnifying jelly lens thumb.
 */
@Composable
fun LiquidSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    visibilityThreshold: Float = 0.5f
) {
    val palette = LocalDialerGlass.current
    val accentColor = palette.accentBlue
    val trackColor = if (palette.isDark) Color(0x5C787880) else Color(0x38787880)
    val trackBackdrop = rememberLayerBackdrop()

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidth = constraints.maxWidth.coerceAtLeast(1)
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        val currentOnValueChange by rememberUpdatedState(onValueChange)
        var didDrag by remember { mutableStateOf(false) }

        val dampedDragAnimation = remember(animationScope, trackWidth, isLtr) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = value,
                valueRange = valueRange,
                visibilityThreshold = visibilityThreshold,
                initialScale = 1f,
                pressedScale = 1.45f,
                onDragStopped = {
                    if (didDrag) {
                        currentOnValueChange(targetValue)
                        didDrag = false
                    }
                },
                onDrag = { _, dragAmount ->
                    if (!didDrag && dragAmount.x != 0f) didDrag = true
                    val delta = (valueRange.endInclusive - valueRange.start) * (dragAmount.x / trackWidth)
                    currentOnValueChange(
                        if (isLtr) (targetValue + delta).coerceIn(valueRange)
                        else (targetValue - delta).coerceIn(valueRange)
                    )
                }
            )
        }

        LaunchedEffect(value, dampedDragAnimation) {
            if (abs(dampedDragAnimation.targetValue - value) > visibilityThreshold) {
                dampedDragAnimation.updateValue(value)
            }
        }

        Box(Modifier.layerBackdrop(trackBackdrop)) {
            Box(
                Modifier
                    .clip(Capsule())
                    .background(trackColor)
                    .pointerInput(animationScope, trackWidth) {
                        detectTapGestures { position ->
                            val delta = (valueRange.endInclusive - valueRange.start) * (position.x / trackWidth)
                            val target = (if (isLtr) valueRange.start + delta else valueRange.endInclusive - delta)
                                .coerceIn(valueRange)
                            dampedDragAnimation.animateToValue(target)
                            onValueChange(target)
                        }
                    }
                    .height(6.dp)
                    .fillMaxWidth()
            )
            Box(
                Modifier
                    .clip(Capsule())
                    .background(accentColor)
                    .height(6.dp)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val w = (constraints.maxWidth * dampedDragAnimation.progress).fastRoundToInt()
                        layout(w, placeable.height) {
                            placeable.place(0, 0)
                        }
                    }
            )
        }

        Box(
            Modifier
                .graphicsLayer {
                    translationX = (-size.width / 2f + trackWidth * dampedDragAnimation.progress)
                        .fastCoerceIn(-size.width / 4f, trackWidth - size.width * 3f / 4f) *
                        if (isLtr) 1f else -1f
                }
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(
                        backdrop,
                        rememberBackdrop(trackBackdrop) { drawBackdrop ->
                            val progress = dampedDragAnimation.pressProgress
                            scale(lerp(2f / 3f, 1f, progress), lerp(0f, 1f, progress)) {
                                drawBackdrop()
                            }
                        }
                    ),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        blur(8.dp.toPx() * (1f - progress))
                        lens(
                            10.dp.toPx() * progress,
                            14.dp.toPx() * progress,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.5f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                            alpha = progress
                        )
                    },
                    shadow = {
                        Shadow(radius = 5.dp, color = Color.Black.copy(alpha = 0.14f))
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(radius = 4.dp * progress, alpha = progress)
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(Color.White.copy(alpha = 1f - progress * 0.85f))
                    }
                )
                .size(40.dp, 24.dp)
        )
    }
}
