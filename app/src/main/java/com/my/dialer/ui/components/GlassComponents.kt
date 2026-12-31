package com.my.dialer.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.Capsule
import com.my.dialer.R
import com.my.dialer.data.DialerTab
import com.my.dialer.data.ImageLoader
import com.my.dialer.ui.components.liquid.InteractiveHighlight
import com.my.dialer.ui.components.liquid.LiquidBottomTab
import com.my.dialer.ui.components.liquid.LiquidBottomTabs
import com.my.dialer.ui.theme.DialerGlassStyles.liquidGlassCircle
import com.my.dialer.ui.theme.DialerGlassStyles.liquidGlassModal
import com.my.dialer.ui.theme.DialerGlassStyles.liquidGlassSurface
import com.my.dialer.ui.theme.LocalDialerGlass
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * In-window modal overlay state so Glass dialogs & action sheets can genuinely refract
 * and blur the live Activity content behind them (avoiding separate-Window Dialog black/flat backdrops).
 */
class GlassModalHost {
    var activeContent by mutableStateOf<(@Composable (Backdrop, () -> Unit) -> Unit)?>(null)
        private set
    var isVisible by mutableStateOf(false)
        private set
    private var activeOwner: Any? = null
    private var dismissCallback: (() -> Unit)? = null

    fun show(owner: Any, onDismiss: () -> Unit, content: @Composable (Backdrop, () -> Unit) -> Unit) {
        activeOwner = owner
        dismissCallback = onDismiss
        activeContent = content
        isVisible = true
    }

    fun requestDismiss() {
        val cb = dismissCallback
        isVisible = false
        dismissCallback = null
        activeOwner = null
        cb?.invoke()
    }

    fun hideForOwner(owner: Any) {
        if (activeOwner === owner) {
            isVisible = false
            dismissCallback = null
            activeOwner = null
        }
    }

    fun clearIfHidden() {
        if (!isVisible) activeContent = null
    }
}

val LocalGlassModalHost = compositionLocalOf<GlassModalHost?> { null }

/**
 * Luminous animated Liquid Glass aurora backdrop supporting custom image or looping video wallpaper.
 * Soft drifting color orbs create unmistakable optical refraction, chromatic dispersion, and depth
 * through every Kyant0/AndroidLiquidGlass lens surface.
 */
@Composable
fun AmbientLiquidBackdrop(
    customBgUri: String?,
    isVideo: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val infinite = rememberInfiniteTransition(label = "liquidAurora")
    val driftA by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14000, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "driftA"
    )
    val driftB by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(18000, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "driftB"
    )
    val driftC by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(11000, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "driftC"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(palette.ambientTop, palette.ambientMid, palette.ambientBottom)
                )
            )
            // Upper-left luminous sapphire orb
            val cA = Offset(
                x = size.width * (0.14f + 0.16f * driftA),
                y = size.height * (0.12f + 0.10f * driftB)
            )
            val rA = size.maxDimension * 0.56f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientAccentA, Color.Transparent),
                    center = cA,
                    radius = rA
                ),
                center = cA,
                radius = rA
            )
            // Mid-right indigo orb (sits behind keypad & list edges for vivid refraction)
            val cB = Offset(
                x = size.width * (0.86f - 0.18f * driftB),
                y = size.height * (0.62f + 0.14f * driftA)
            )
            val rB = size.maxDimension * 0.54f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientAccentB, Color.Transparent),
                    center = cB,
                    radius = rB
                ),
                center = cB,
                radius = rB
            )
            // Lower cyan glow orb (sits directly behind the floating liquid tab bar!)
            val cC = Offset(
                x = size.width * (0.30f + 0.36f * driftC),
                y = size.height * (0.88f - 0.08f * driftA)
            )
            val rC = size.maxDimension * 0.44f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientAccentC, Color.Transparent),
                    center = cC,
                    radius = rC
                ),
                center = cC,
                radius = rC
            )
        }

        if (!customBgUri.isNullOrBlank()) {
            if (isVideo) {
                var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
                DisposableEffect(lifecycleOwner, customBgUri) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> runCatching { videoViewRef?.start() }
                            Lifecycle.Event.ON_PAUSE -> runCatching { videoViewRef?.pause() }
                            Lifecycle.Event.ON_DESTROY -> runCatching { videoViewRef?.stopPlayback() }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        runCatching { videoViewRef?.stopPlayback() }
                        videoViewRef = null
                    }
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                mp.setVolume(0f, 0f)
                                start()
                            }
                            setOnErrorListener { _, _, _ -> true }
                            videoViewRef = this
                        }
                    },
                    update = { vv ->
                        videoViewRef = vv
                        val parsed = runCatching { Uri.parse(customBgUri) }.getOrNull()
                        if (parsed != null && vv.tag != customBgUri) {
                            vv.tag = customBgUri
                            runCatching { vv.setVideoURI(parsed) }
                        }
                    }
                )
            } else {
                var bitmap by remember(customBgUri) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(customBgUri) {
                    bitmap = ImageLoader.loadDownsampled(context, customBgUri, 1280)
                }
                bitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (palette.isDark) Color(0x6E080B12) else Color(0x62F3F7FD))
            )
        }
    }
}

/**
 * High-FPS frosted Liquid Glass row card with tactile spring press & elastic swipe-to-call reveal.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassRowCard(
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    shape: Shape = RoundedCornerShape(22.dp),
    swipeEnabled: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onSwipeCall: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalDialerGlass.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.968f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.65f),
        label = "rowScale"
    )
    var dragX by remember { mutableFloatStateOf(0f) }
    var triggeredThreshold by remember { mutableStateOf(false) }
    val animatedDragX by animateFloatAsState(
        targetValue = dragX,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.72f),
        label = "swipeOffset"
    )

    val swipeModifier = if (swipeEnabled && onSwipeCall != null) {
        Modifier.pointerInput(swipeEnabled, onSwipeCall) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    if (dragX > 140f) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSwipeCall()
                    }
                    dragX = 0f
                    triggeredThreshold = false
                },
                onDragCancel = {
                    dragX = 0f
                    triggeredThreshold = false
                },
                onHorizontalDrag = { _, amount ->
                    dragX = (dragX + amount).coerceIn(0f, 220f)
                    if (dragX > 140f && !triggeredThreshold) {
                        triggeredThreshold = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else if (dragX <= 140f) {
                        triggeredThreshold = false
                    }
                }
            )
        }
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(swipeModifier)
    ) {
        if (animatedDragX > 12f) {
            val progress = (animatedDragX / 140f).coerceIn(0f, 1.25f)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(
                        if (dragX > 140f) palette.accentGreen.copy(alpha = 0.32f)
                        else palette.accentGreenSoft
                    ),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.padding(start = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .scale(progress.coerceIn(0.6f, 1.15f))
                            .clip(CircleShape)
                            .background(palette.accentGreen),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_phone),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (progress > 0.7f) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (dragX > 140f) "Release to call" else "Swipe",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accentGreen
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedDragX.roundToInt(), 0) }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .then(
                    if (backdrop != null) {
                        Modifier.liquidGlassSurface(
                            backdrop = backdrop,
                            palette = palette,
                            shape = shape,
                            blurRadius = 8.dp,
                            lensHeight = 10.dp,
                            lensAmount = 16.dp,
                            shadowRadius = 8.dp
                        )
                    } else {
                        Modifier
                            .clip(shape)
                            .background(palette.surfaceGlass)
                            .border(0.9.dp, palette.cardBorderBrush, shape)
                    }
                )
                .then(
                    if (onClick != null || onLongClick != null) {
                        Modifier.combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onClick?.invoke() },
                            onLongClick = onLongClick?.let { cb ->
                                {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    cb()
                                }
                            }
                        )
                    } else Modifier
                ),
            content = content
        )
    }
}

/**
 * True Kyant0/AndroidLiquidGlass hero card with optical lens refraction & chromatic dispersion.
 */
@Composable
fun LiquidGlassPanel(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    tintColor: Color = Color.Unspecified,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalDialerGlass.current
    Box(
        modifier = modifier.liquidGlassSurface(
            backdrop = backdrop,
            palette = palette,
            shape = RoundedCornerShape(cornerRadius),
            blurRadius = 12.dp,
            lensHeight = 18.dp,
            lensAmount = 24.dp,
            tintColor = tintColor,
            surfaceColor = palette.surfaceGlass,
            shadowRadius = 18.dp,
            innerShadowAlpha = 0.12f
        ),
        content = content
    )
}

/**
 * Interactive Liquid Glass circular icon button with touch-tracking jelly stretch & lens refraction.
 */
@Composable
fun LiquidGlassIconButton(
    iconRes: Int,
    contentDescription: String,
    backdrop: Backdrop? = null,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    tint: Color = LocalDialerGlass.current.textPrimary,
    containerTint: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = remember(animationScope) { InteractiveHighlight(animationScope) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val fallbackScale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.58f),
        label = "iconBtnScale"
    )
    val bg = containerTint ?: palette.surfaceGlassElevated

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (backdrop != null && containerTint == null) {
                    Modifier
                        .graphicsLayer {
                            val w = size.toPx().coerceAtLeast(1f)
                            val p = interactiveHighlight.pressProgress
                            val baseScale = 1f + 0.08f * p
                            val offset = interactiveHighlight.offset
                            val maxOff = w * 0.6f
                            translationX = maxOff * tanh(0.06f * offset.x / maxOff)
                            translationY = maxOff * tanh(0.06f * offset.y / maxOff)
                            val angle = atan2(offset.y, offset.x)
                            val stretch = 0.08f * (abs(offset.x) + abs(offset.y)) / w
                            scaleX = baseScale + stretch * abs(cos(angle))
                            scaleY = baseScale + stretch * abs(sin(angle))
                        }
                        .liquidGlassCircle(
                            backdrop = backdrop,
                            palette = palette,
                            surfaceColor = bg,
                            blurRadius = 6.dp,
                            lensHeight = 11.dp,
                            lensAmount = 18.dp,
                            shadowRadius = 8.dp
                        )
                        .then(interactiveHighlight.modifier)
                        .then(interactiveHighlight.gestureModifier)
                } else {
                    Modifier
                        .graphicsLayer {
                            scaleX = fallbackScale
                            scaleY = fallbackScale
                        }
                        .clip(CircleShape)
                        .background(bg)
                        .border(0.85.dp, palette.cardBorderBrush, CircleShape)
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Interactive Liquid Glass Search Bar with real optical lens refraction and animated focus ring.
 */
@Composable
fun LiquidGlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    onSearchAction: (() -> Unit)? = null
) {
    val palette = LocalDialerGlass.current
    var focused by remember { mutableStateOf(false) }
    val focusScale by animateFloatAsState(
        targetValue = if (focused) 1.012f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.7f),
        label = "searchFocusScale"
    )
    val focusBorderColor by animateColorAsState(
        targetValue = if (focused) palette.accentBlue.copy(alpha = 0.65f) else Color.Transparent,
        animationSpec = tween(220),
        label = "searchBorder"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .graphicsLayer {
                scaleX = focusScale
                scaleY = focusScale
            }
            .liquidGlassSurface(
                backdrop = backdrop,
                palette = palette,
                shape = Capsule(),
                blurRadius = 10.dp,
                lensHeight = 12.dp,
                lensAmount = 18.dp,
                surfaceColor = palette.surfaceGlass,
                shadowRadius = 10.dp
            )
            .border(1.dp, focusBorderColor, Capsule())
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = if (focused) palette.accentBlue else palette.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                cursorBrush = SolidColor(palette.accentBlue),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchAction?.invoke() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(tween(150)) + scaleIn(spring(stiffness = Spring.StiffnessMedium)),
            exit = fadeOut(tween(120)) + scaleOut()
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = "Clear search",
                tint = palette.textSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") }
                    .padding(2.dp)
            )
        }
    }
}

@Composable
fun GlassAvatar(
    photoUri: String?,
    initial: String,
    size: Dp = 46.dp,
    fontSizeSp: Float = 17f,
    accentBackground: Color = LocalDialerGlass.current.accentBlueSoft,
    accentText: Color = LocalDialerGlass.current.accentBlue,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(photoUri) { mutableStateOf(photoUri?.let { ImageLoader.getCached(it, 160) }) }

    LaunchedEffect(photoUri) {
        if (!photoUri.isNullOrBlank() && bitmap == null) {
            bitmap = ImageLoader.loadDownsampled(context, photoUri, 160)
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(accentBackground),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null && !loaded.isRecycled) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initial,
                color = accentText,
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Floating iOS-26 Liquid Glass Bottom Navigation Bar backed by Kyant0/AndroidLiquidGlass
 * `LiquidBottomTabs` (spring-damped jelly pill with drag scrubbing and chromatic dispersion).
 */
@Composable
fun LiquidGlassBottomNav(
    selectedTab: DialerTab,
    backdrop: Backdrop,
    onSelectTab: (DialerTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val haptic = LocalHapticFeedback.current

    val tabs = remember {
        listOf(
            DialerTab.FAVORITES to R.drawable.ic_star_filled,
            DialerTab.RECENTS to R.drawable.ic_recents,
            DialerTab.CONTACTS to R.drawable.ic_contacts,
            DialerTab.KEYPAD to R.drawable.ic_keypad,
            DialerTab.SETTINGS to R.drawable.ic_settings
        )
    }

    LiquidBottomTabs(
        selectedTabIndex = selectedTab.ordinal,
        onTabSelected = { index ->
            tabs.getOrNull(index)?.first?.let { tab ->
                if (tab != selectedTab) {
                    onSelectTab(tab)
                }
            }
        },
        backdrop = backdrop,
        tabsCount = tabs.size,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        tabs.forEach { (tab, iconRes) ->
            val isSelected = tab == selectedTab
            val fgColor by animateColorAsState(
                targetValue = if (isSelected) palette.accentBlue else palette.navInactive,
                animationSpec = tween(180),
                label = "navFg"
            )
            LiquidBottomTab(
                onClick = {
                    if (!isSelected) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(tab)
                    }
                },
                modifier = Modifier.semantics { contentDescription = tab.label }
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = tab.label,
                    color = fgColor,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        letterSpacing = 0.1.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

/**
 * In-window Liquid Glass Dialog that renders inside the root Activity window so Kyant0
 * Backdrop genuinely blurs & refracts the live app behind the modal with spring animation!
 */
@Composable
fun GlassDialogFrame(
    onDismiss: () -> Unit,
    title: String,
    content: @Composable () -> Unit
) {
    val modalHost = LocalGlassModalHost.current
    val palette = LocalDialerGlass.current
    val currentTitle by androidx.compose.runtime.rememberUpdatedState(title)
    val currentOnDismiss by androidx.compose.runtime.rememberUpdatedState(onDismiss)
    val currentContent by androidx.compose.runtime.rememberUpdatedState(content)

    if (modalHost != null) {
        val owner = remember { Any() }
        DisposableEffect(owner) {
            modalHost.show(owner = owner, onDismiss = { currentOnDismiss() }) { backdrop, _ ->
                GlassModalCardBody(title = currentTitle, backdrop = backdrop) {
                    currentContent()
                }
            }
            onDispose {
                modalHost.hideForOwner(owner)
            }
        }
    } else {
        // Fallback when used standalone (e.g. previews)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x66000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(palette.surfaceGlassStrong)
                    .border(0.9.dp, palette.cardBorderBrush, RoundedCornerShape(30.dp))
                    .padding(22.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(14.dp))
                content()
            }
        }
    }
}

@Composable
internal fun GlassModalCardBody(
    title: String,
    backdrop: Backdrop,
    content: @Composable () -> Unit
) {
    val palette = LocalDialerGlass.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .liquidGlassModal(backdrop = backdrop, palette = palette, cornerRadius = 30.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(22.dp)
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

/**
 * Floating Liquid Glass live banner (used for ongoing call return-to-call bar & incoming previews).
 */
@Composable
fun LiquidGlassBannerHost(
    visible: Boolean,
    title: String,
    subtitle: String,
    accentColor: Color,
    iconRes: Int,
    backdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulse = rememberInfiniteTransition(label = "bannerPulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(720, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bannerDot"
    )
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + slideInVertically(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) { -it },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { -it },
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .liquidGlassSurface(
                    backdrop = backdrop,
                    shape = Capsule(),
                    blurRadius = 14.dp,
                    lensHeight = 16.dp,
                    lensAmount = 22.dp,
                    tintColor = accentColor.copy(alpha = 0.18f),
                    surfaceColor = if (LocalDialerGlass.current.isDark) Color(0x99121B2B) else Color(0xBFFFFFFF),
                    shadowRadius = 16.dp
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.90f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = LocalDialerGlass.current.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalDialerGlass.current.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
    }
}

@Composable
fun GlassToastHost(
    message: String?,
    backdrop: Backdrop,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current

    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(180)) +
            scaleIn(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), initialScale = 0.88f) +
            slideInVertically(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) { it / 2 },
        exit = fadeOut(tween(150)) + scaleOut(tween(160), targetScale = 0.92f) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .liquidGlassSurface(
                    backdrop = backdrop,
                    palette = palette,
                    shape = Capsule(),
                    blurRadius = 14.dp,
                    lensHeight = 14.dp,
                    lensAmount = 22.dp,
                    surfaceColor = palette.surfaceGlassStrong,
                    shadowRadius = 16.dp
                )
                .padding(horizontal = 22.dp, vertical = 12.dp)
        ) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ScreenHeader(
    title: String,
    backdrop: Backdrop,
    trailingActionIcon: Int? = null,
    trailingContentDescription: String = "",
    onTrailingClick: (() -> Unit)? = null,
    secondaryActionIcon: Int? = null,
    secondaryContentDescription: String = "",
    onSecondaryClick: (() -> Unit)? = null
) {
    val palette = LocalDialerGlass.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        if (secondaryActionIcon != null && onSecondaryClick != null) {
            LiquidGlassIconButton(
                iconRes = secondaryActionIcon,
                contentDescription = secondaryContentDescription,
                backdrop = backdrop,
                onClick = onSecondaryClick
            )
            Spacer(Modifier.width(8.dp))
        }
        if (trailingActionIcon != null && onTrailingClick != null) {
            LiquidGlassIconButton(
                iconRes = trailingActionIcon,
                contentDescription = trailingContentDescription,
                backdrop = backdrop,
                onClick = onTrailingClick
            )
        }
    }
}

@Composable
fun PillActionButton(
    label: String,
    iconRes: Int? = null,
    filled: Boolean = false,
    destructive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.62f),
        label = "pillBtnScale"
    )
    val bg = when {
        destructive && filled -> palette.accentRed
        destructive -> palette.accentRedSoft
        filled -> palette.accentBlue
        else -> palette.surfaceGlassElevated
    }
    val fg = when {
        filled -> Color.White
        destructive -> palette.accentRed
        else -> palette.textPrimary
    }

    Row(
        modifier = modifier
            .height(46.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(Capsule())
            .background(bg)
            .then(
                if (!filled) Modifier.border(0.9.dp, palette.cardBorderBrush, Capsule()) else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1
        )
    }
}
