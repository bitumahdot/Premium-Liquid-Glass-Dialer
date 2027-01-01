package com.my.dialer.ui.components.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.example.liquidglass.GlassMaterial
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
 * Interactive Liquid Bottom Tab item with jelly scale synced to the sliding QWEA0 glass pill.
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
            .clip(QweaCapsuleShape)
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
 * Authentic iOS-26 Liquid Glass Bottom Tab Bar built with QWEA0/Liquid-Glass-Android v2.0.11.
 *
 * - Outer bar: genuine QWEA0 `LiquidGlassView` capsule sampling sibling aurora/wallpaper backdrop.
 * - Sliding droplet pill: genuine QWEA0 `LiquidGlassView` CLEAR lens with dispersion & bevel.
 * - Unified gesture handler eliminates direct-tap lag while preserving long-press + slide droplet physics:
 *   - Direct tap starts GPU spring glide immediately, waits 95ms, then switches tab once.
 *   - Long-press (>=125ms) or horizontal drag (>10dp) inflates the QWEA0 magnifying droplet with
 *     haptic ticks and commits tab selection on release.
 */
@Composable
fun LiquidBottomTabs(
    selectedTabIndex: Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: QweaBackdrop?,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalDialerGlass.current
    val haptic = LocalHapticFeedback.current
    val isDark = palette.isDark
    val containerTint = if (isDark) Color(0xFF101827) else Color(0xFFFFFFFF)
    val containerStrength = if (isDark) 0.56f else 0.72f
    val pillTint = if (isDark) palette.accentBlue else palette.accentBlue
    val pillStrength = if (isDark) 0.24f else 0.14f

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

        LaunchedEffect(selectedTabIndex) {
            if (!isGestureActive && abs(dampedDrag.targetValue - selectedTabIndex.toFloat()) > 0.01f) {
                dampedDrag.updateValue(selectedTabIndex.toFloat().fastCoerceIn(0f, maxIndexF))
            }
        }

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
                    } else if (!dragMode && abs(finalX - startX) > touchSlopPx) {
                        longPressJob.cancel()
                        dragMode = true
                        isGestureActive = true
                        dampedDrag.press()
                    }
                    if (dragMode) {
                        val idxF = xToIndexFloat(finalX)
                        val idxInt = idxF.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                        if (idxInt != lastHapticIdx) {
                            lastHapticIdx = idxInt
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        dampedDrag.updateValue(idxF)
                        change.consume()
                    }
                }
            }
        }

        val currentTabWidthPx = tabWidthPx
        val totalBarWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val tabScaleProvider: () -> Float = { lerp(1f, 1.15f, dampedDrag.pressProgress) }

        CompositionLocalProvider(LocalLiquidBottomTabScale provides tabScaleProvider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .then(unifiedGestureModifier)
            ) {
                // Layer 1: QWEA0 LiquidGlass outer capsule bar
                QweaGlassBox(
                    backdrop = backdrop,
                    isCapsule = true,
                    material = GlassMaterial.REGULAR,
                    tintColor = containerTint,
                    tintStrength = containerStrength,
                    bevelWidth = 18.dp,
                    refractionHeight = 14.dp,
                    dispersionStrength = 0.14f,
                    blurAmount = 22f,
                    edgeHighlightOpacity = if (isDark) 0.72f else 0.92f,
                    modifier = Modifier.fillMaxSize()
                ) {}

                // Layer 2: Active sliding QWEA0 CLEAR magnifying droplet indicator
                val pillWidthDp = with(density) { currentTabWidthPx.toDp() }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .fillMaxHeight()
                        .width(pillWidthDp)
                        .graphicsLayer {
                            val dir = if (isLtr) 1f else -1f
                            val slideX = dampedDrag.value * currentTabWidthPx * dir
                            val vel = dampedDrag.velocity
                            val stretch = (abs(vel) / 14f).fastCoerceAtMost(0.24f)
                            val press = dampedDrag.pressProgress
                            val scaleBase = lerp(1f, 1.14f, press)
                            translationX = slideX
                            scaleX = scaleBase + stretch
                            scaleY = (scaleBase - stretch * 0.45f).coerceAtLeast(0.86f)
                        }
                ) {
                    QweaGlassBox(
                        backdrop = backdrop,
                        isCapsule = true,
                        material = GlassMaterial.CLEAR,
                        tintColor = pillTint,
                        tintStrength = pillStrength,
                        bevelWidth = 18.dp,
                        refractionHeight = 16.dp,
                        dispersionStrength = 0.18f,
                        blurAmount = 8f,
                        enableShadow = true,
                        edgeHighlightOpacity = 0.96f,
                        modifier = Modifier
                            .fillMaxSize()
                            .border(
                                width = 0.85.dp,
                                color = if (isDark) Color.White.copy(alpha = 0.28f) else palette.accentBlue.copy(alpha = 0.22f),
                                shape = QweaCapsuleShape
                            )
                    ) {}
                }

                // Layer 3: Tab icons and labels synced smoothly to droplet press scale
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )

                // Soft glowing edge highlight while sliding across bar
                val glowAlpha by remember { derivedStateOf { (dampedDrag.pressProgress * 0.18f).coerceIn(0f, 0.18f) } }
                if (glowAlpha > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(QweaCapsuleShape)
                            .alpha(glowAlpha)
                            .background(Color.White)
                    )
                }
            }
        }
    }
}

/**
 * QWEA0 Liquid Glass Pill Button with spring press & touch-tracking specular sheen.
 */
@Composable
fun LiquidButton(
    onClick: () -> Unit,
    backdrop: QweaBackdrop?,
    modifier: Modifier = Modifier,
    isInteractive: Boolean = true,
    tint: Color = Color.Unspecified,
    surfaceColor: Color = Color.Unspecified,
    content: @Composable RowScope.() -> Unit
) {
    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = remember(animationScope) { InteractiveHighlight(animationScope) }
    val resolvedTint = when {
        tint.isSpecified -> tint
        surfaceColor.isSpecified -> surfaceColor
        else -> LocalDialerGlass.current.surfaceGlassElevated
    }

    QweaGlassBox(
        backdrop = backdrop,
        isCapsule = true,
        material = GlassMaterial.REGULAR,
        tintColor = resolvedTint,
        tintStrength = if (tint.isSpecified) 0.56f else 0.44f,
        bevelWidth = 14.dp,
        refractionHeight = 10.dp,
        dispersionStrength = 0.10f,
        blurAmount = 14f,
        modifier = modifier
            .graphicsLayer {
                if (isInteractive) {
                    val p = interactiveHighlight.pressProgress
                    val s = lerp(1f, 1.06f, p)
                    val off = interactiveHighlight.offset
                    val w = size.width.coerceAtLeast(1f)
                    val angle = atan2(off.y, off.x)
                    val stretch = 0.06f * (abs(off.x) + abs(off.y)) / w
                    scaleX = s + stretch * abs(cos(angle))
                    scaleY = s + stretch * abs(sin(angle))
                }
            }
            .then(if (isInteractive) interactiveHighlight.modifier else Modifier)
            .then(if (isInteractive) interactiveHighlight.gestureModifier else Modifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/**
 * QWEA0 Liquid Glass iOS Toggle Switch with spring-animated magnifying glass thumb.
 */
@Composable
fun LiquidToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    backdrop: QweaBackdrop?,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val haptic = LocalHapticFeedback.current
    val isLight = !palette.isDark
    val accentColor = palette.accentGreen
    val trackInactive = if (isLight) Color(0x33787880) else Color(0x55787880)

    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val dragWidthPx = with(density) { 24.dp.toPx() }
    val animationScope = rememberCoroutineScope()

    val dampedDrag = remember(animationScope) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = if (checked) 1f else 0f,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.32f
        )
    }

    LaunchedEffect(checked) {
        val target = if (checked) 1f else 0f
        if (abs(dampedDrag.targetValue - target) > 0.01f) {
            dampedDrag.animateToValue(target)
        }
    }

    val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
    val trackColor by remember(dampedDrag, accentColor, trackInactive) {
        derivedStateOf {
            lerp(trackInactive, accentColor, dampedDrag.value.fastCoerceIn(0f, 1f))
        }
    }

    Box(
        modifier = modifier
            .size(width = 56.dp, height = 32.dp)
            .clip(QweaCapsuleShape)
            .background(trackColor)
            .border(
                width = 0.8.dp,
                color = Color.White.copy(alpha = if (palette.isDark) 0.16f else 0.35f),
                shape = QweaCapsuleShape
            )
            .pointerInput(dragWidthPx, isLtr) {
                detectTapGestures {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnCheckedChange(!checked)
                }
            }
            .pointerInput(dragWidthPx, isLtr) {
                inspectDragGestures(
                    onDragStart = {
                        dampedDrag.press()
                    },
                    onDragEnd = {
                        val next = dampedDrag.value >= 0.5f
                        dampedDrag.release()
                        animationScope.launch { dampedDrag.animateToValue(if (next) 1f else 0f) }
                        if (next != checked) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnCheckedChange(next)
                        }
                    },
                    onDragCancel = {
                        dampedDrag.release()
                        animationScope.launch { dampedDrag.animateToValue(if (checked) 1f else 0f) }
                    }
                ) { change, dragAmount ->
                    val dir = if (isLtr) 1f else -1f
                    val next = (dampedDrag.targetValue + (dragAmount.x * dir) / dragWidthPx).fastCoerceIn(0f, 1f)
                    dampedDrag.updateValue(next)
                    change.consume()
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        QweaGlassBox(
            backdrop = backdrop,
            isCapsule = true,
            material = GlassMaterial.CLEAR,
            tintColor = Color.White,
            tintStrength = 0.88f,
            bevelWidth = 10.dp,
            refractionHeight = 8.dp,
            dispersionStrength = 0.14f,
            blurAmount = 6f,
            modifier = Modifier
                .padding(horizontal = 3.dp)
                .size(width = 26.dp, height = 26.dp)
                .graphicsLayer {
                    val dir = if (isLtr) 1f else -1f
                    val progress = dampedDrag.value.fastCoerceIn(0f, 1f)
                    val s = lerp(1f, 1.18f, dampedDrag.pressProgress)
                    translationX = progress * dragWidthPx * dir
                    scaleX = s
                    scaleY = s
                }
        ) {}
    }
}

/**
 * QWEA0 Liquid Glass Slider with magnifying glass droplet thumb.
 */
@Composable
fun LiquidSlider(
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    visibilityThreshold: Float,
    backdrop: QweaBackdrop?,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val accentColor = palette.accentBlue
    val trackColor = if (palette.isDark) Color(0x38FFFFFF) else Color(0x280B1220)
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    val dampedDrag = remember(animationScope, valueRange) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = value(),
            valueRange = valueRange,
            visibilityThreshold = visibilityThreshold,
            initialScale = 1f,
            pressedScale = 1.40f
        )
    }

    var isDraggingLocal by remember { mutableStateOf(false) }

    LaunchedEffect(dampedDrag) {
        snapshotFlow { value() }.collectLatest { ext ->
            if (!isDraggingLocal && abs(dampedDrag.targetValue - ext) > visibilityThreshold) {
                dampedDrag.updateValue(ext)
            }
        }
    }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val thumbWidthDp = 34.dp
    val thumbWidthPx = with(density) { thumbWidthDp.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidthPx = (constraints.maxWidth.toFloat() - thumbWidthPx).coerceAtLeast(1f)
        val fraction by remember { derivedStateOf { ((dampedDrag.value - valueRange.start) / span).fastCoerceIn(0f, 1f) } }

        val gestureMod = Modifier.pointerInput(trackWidthPx, isLtr, valueRange) {
            inspectDragGestures(
                onDragStart = { down ->
                    isDraggingLocal = true
                    dampedDrag.press()
                    val relX = (down.position.x - thumbWidthPx * 0.5f) / trackWidthPx
                    val frac = (if (isLtr) relX else 1f - relX).fastCoerceIn(0f, 1f)
                    val v = valueRange.start + frac * span
                    dampedDrag.updateValue(v)
                    currentOnValueChange(v)
                },
                onDragEnd = {
                    isDraggingLocal = false
                    dampedDrag.release()
                },
                onDragCancel = {
                    isDraggingLocal = false
                    dampedDrag.release()
                }
            ) { change, _ ->
                val relX = (change.position.x - thumbWidthPx * 0.5f) / trackWidthPx
                val frac = (if (isLtr) relX else 1f - relX).fastCoerceIn(0f, 1f)
                val v = valueRange.start + frac * span
                dampedDrag.updateValue(v)
                currentOnValueChange(v)
                change.consume()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(gestureMod),
            contentAlignment = Alignment.CenterStart
        ) {
            // Track background
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(QweaCapsuleShape)
                    .background(trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(QweaCapsuleShape)
                        .background(accentColor)
                )
            }

            // Magnifying QWEA0 Liquid Glass Thumb
            QweaGlassBox(
                backdrop = backdrop,
                isCapsule = true,
                material = GlassMaterial.CLEAR,
                tintColor = Color.White,
                tintStrength = 0.86f,
                bevelWidth = 10.dp,
                refractionHeight = 9.dp,
                dispersionStrength = 0.16f,
                blurAmount = 6f,
                modifier = Modifier
                    .size(width = thumbWidthDp, height = 24.dp)
                    .graphicsLayer {
                        val dir = if (isLtr) 1f else -1f
                        val s = lerp(1f, 1.24f, dampedDrag.pressProgress)
                        translationX = fraction * trackWidthPx * dir
                        scaleX = s
                        scaleY = s
                    }
            ) {}
        }
    }
}
