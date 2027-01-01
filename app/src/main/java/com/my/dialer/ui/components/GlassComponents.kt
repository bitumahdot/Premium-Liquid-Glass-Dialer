package com.my.dialer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.platform.LocalDensity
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
import com.example.liquidglass.GlassMaterial
import com.my.dialer.R
import com.my.dialer.data.DialerTab
import com.my.dialer.data.ImageLoader
import com.my.dialer.ui.components.liquid.InteractiveHighlight
import com.my.dialer.ui.components.liquid.LiquidBottomTab
import com.my.dialer.ui.components.liquid.LiquidBottomTabs
import com.my.dialer.ui.components.liquid.QweaBackdrop
import com.my.dialer.ui.components.liquid.QweaCapsuleShape
import com.my.dialer.ui.components.liquid.QweaGlassBox
import com.my.dialer.ui.theme.LocalDialerGlass
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * In-window modal overlay state so QWEA0 Liquid Glass dialogs & action sheets can
 * refract the live Activity backdrop behind them with smooth spring animations.
 */
class GlassModalHost {
    var activeContent by mutableStateOf<(@Composable (QweaBackdrop?, () -> Unit) -> Unit)?>(null)
        private set
    var isVisible by mutableStateOf(false)
        private set
    private var activeOwner: Any? = null
    private var dismissCallback: (() -> Unit)? = null

    fun show(owner: Any, onDismiss: () -> Unit, content: @Composable (QweaBackdrop?, () -> Unit) -> Unit) {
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
 * High-FPS frosted Liquid Glass row card with tactile spring press & elastic swipe-to-call reveal.
 * Pass [backdrop] only for non-scrolling / low-count cards so QWEA0 stays buttery smooth on 120Hz lists.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassRowCard(
    modifier: Modifier = Modifier,
    backdrop: QweaBackdrop? = null,
    shape: Shape = RoundedCornerShape(22.dp),
    cornerRadius: Dp = 22.dp,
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

    val cardClickModifier = if (onClick != null || onLongClick != null) {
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

        if (backdrop != null) {
            QweaGlassBox(
                backdrop = backdrop,
                cornerRadius = cornerRadius,
                material = GlassMaterial.REGULAR,
                tintColor = palette.surfaceGlass,
                tintStrength = if (palette.isDark) 0.56f else 0.72f,
                bevelWidth = 12.dp,
                refractionHeight = 8.dp,
                dispersionStrength = 0.08f,
                blurAmount = 14f,
                enableShadow = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(animatedDragX.roundToInt(), 0) }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .then(cardClickModifier),
                content = content
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(animatedDragX.roundToInt(), 0) }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(shape)
                    .background(palette.surfaceGlass)
                    .border(0.9.dp, palette.cardBorderBrush, shape)
                    .then(cardClickModifier),
                content = content
            )
        }
    }
}

/**
 * Genuine QWEA0/Liquid-Glass-Android v2.0.11 hero panel with SDF refraction, bevel & dispersion.
 */
@Composable
fun LiquidGlassPanel(
    backdrop: QweaBackdrop?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    tintColor: Color = Color.Unspecified,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalDialerGlass.current
    val resolvedTint = if (tintColor != Color.Unspecified) tintColor else palette.surfaceGlass
    QweaGlassBox(
        backdrop = backdrop,
        cornerRadius = cornerRadius,
        material = GlassMaterial.REGULAR,
        tintColor = resolvedTint,
        tintStrength = if (tintColor != Color.Unspecified) 0.36f else if (palette.isDark) 0.58f else 0.74f,
        bevelWidth = 16.dp,
        refractionHeight = 12.dp,
        dispersionStrength = 0.12f,
        blurAmount = 18f,
        edgeHighlightOpacity = 0.90f,
        modifier = modifier,
        content = content
    )
}

/**
 * Interactive QWEA0 Liquid Glass circular icon button with touch-tracking jelly stretch & specular sheen.
 */
@Composable
fun LiquidGlassIconButton(
    iconRes: Int,
    contentDescription: String,
    backdrop: QweaBackdrop? = null,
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

    if (backdrop != null && containerTint == null) {
        QweaGlassBox(
            backdrop = backdrop,
            isCapsule = true,
            material = GlassMaterial.CLEAR,
            tintColor = bg,
            tintStrength = if (palette.isDark) 0.44f else 0.68f,
            bevelWidth = 11.dp,
            refractionHeight = 9.dp,
            dispersionStrength = 0.08f,
            blurAmount = 10f,
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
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
                .then(interactiveHighlight.modifier)
                .then(interactiveHighlight.gestureModifier)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = contentDescription,
                    onClick = onClick
                )
                .semantics { this.contentDescription = contentDescription }
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .graphicsLayer {
                    scaleX = fallbackScale
                    scaleY = fallbackScale
                }
                .clip(CircleShape)
                .background(bg)
                .border(0.85.dp, palette.cardBorderBrush, CircleShape)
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
}

/**
 * Interactive QWEA0 Liquid Glass Search Bar with real optical lens refraction and animated focus ring.
 */
@Composable
fun LiquidGlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    backdrop: QweaBackdrop?,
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

    QweaGlassBox(
        backdrop = backdrop,
        isCapsule = true,
        material = GlassMaterial.REGULAR,
        tintColor = palette.surfaceGlass,
        tintStrength = if (palette.isDark) 0.56f else 0.76f,
        bevelWidth = 13.dp,
        refractionHeight = 10.dp,
        dispersionStrength = 0.08f,
        blurAmount = 16f,
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .graphicsLayer {
                scaleX = focusScale
                scaleY = focusScale
            }
            .border(1.dp, focusBorderColor, QweaCapsuleShape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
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
 * Floating iOS-26 Liquid Glass Bottom Navigation Bar backed by QWEA0/Liquid-Glass-Android
 * (outer QWEA0 capsule + sliding magnifying QWEA0 CLEAR droplet pill).
 */
@Composable
fun LiquidGlassBottomNav(
    selectedTab: DialerTab,
    backdrop: QweaBackdrop?,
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
            val iconScale by animateFloatAsState(
                targetValue = if (isSelected) 1.13f else 0.96f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium),
                label = "navIconScale"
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
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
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
 * In-window QWEA0 Liquid Glass Dialog rendered inside the root Activity window.
 */
@Composable
fun GlassDialogFrame(
    onDismiss: () -> Unit,
    title: String,
    content: @Composable () -> Unit
) {
    val modalHost = LocalGlassModalHost.current
    val palette = LocalDialerGlass.current
    val currentTitle by rememberUpdatedState(title)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentContent by rememberUpdatedState(content)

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
    backdrop: QweaBackdrop?,
    content: @Composable () -> Unit
) {
    val palette = LocalDialerGlass.current
    QweaGlassBox(
        backdrop = backdrop,
        cornerRadius = 30.dp,
        material = GlassMaterial.REGULAR,
        tintColor = palette.surfaceGlassStrong,
        tintStrength = if (palette.isDark) 0.72f else 0.86f,
        bevelWidth = 18.dp,
        refractionHeight = 14.dp,
        dispersionStrength = 0.12f,
        blurAmount = 22f,
        edgeHighlightOpacity = 0.92f,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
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
 * Floating QWEA0 Liquid Glass live banner (ongoing call return-to-call bar).
 */
@Composable
fun LiquidGlassBannerHost(
    visible: Boolean,
    title: String,
    subtitle: String,
    accentColor: Color,
    iconRes: Int,
    backdrop: QweaBackdrop?,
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
        QweaGlassBox(
            backdrop = backdrop,
            isCapsule = true,
            material = GlassMaterial.REGULAR,
            tintColor = accentColor,
            tintStrength = 0.24f,
            bevelWidth = 16.dp,
            refractionHeight = 12.dp,
            dispersionStrength = 0.12f,
            blurAmount = 18f,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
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
}

@Composable
fun GlassToastHost(
    message: String?,
    backdrop: QweaBackdrop?,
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
        QweaGlassBox(
            backdrop = backdrop,
            isCapsule = true,
            material = GlassMaterial.REGULAR,
            tintColor = palette.surfaceGlassStrong,
            tintStrength = if (palette.isDark) 0.74f else 0.88f,
            bevelWidth = 14.dp,
            refractionHeight = 10.dp,
            dispersionStrength = 0.10f,
            blurAmount = 18f,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
fun ScreenHeader(
    title: String,
    backdrop: QweaBackdrop?,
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
            .clip(QweaCapsuleShape)
            .background(bg)
            .then(
                if (!filled) Modifier.border(0.9.dp, palette.cardBorderBrush, QweaCapsuleShape) else Modifier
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

/**
 * QWEA0 Liquid Glass slide-to-confirm track (used by Confirm Outgoing Call dialog).
 */
@Composable
fun SlideToCallTrack(
    backdrop: QweaBackdrop?,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    promptLabel: String = "Slide to call"
) {
    val palette = LocalDialerGlass.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var dragPx by remember { mutableFloatStateOf(0f) }
    var triggeredHaptic by remember { mutableStateOf(false) }

    val animInf = rememberInfiniteTransition(label = "slideConfirm")
    val chevronPhase by animInf.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "chevronPhase"
    )
    val breath by animInf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "thumbBreath"
    )
    val cleanLabel = promptLabel.replace("›", "").trim()

    BoxWithConstraints(
        modifier = modifier.height(66.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val thumbPx = with(density) { 54.dp.toPx() }
        val padPx = with(density) { 6.dp.toPx() }
        val maxPx = (constraints.maxWidth.toFloat() - thumbPx - padPx * 2f).coerceAtLeast(1f)
        val animatedDrag by animateFloatAsState(
            targetValue = dragPx,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
            label = "confirmDrag"
        )
        val progress = (animatedDrag / maxPx).coerceIn(0f, 1f)

        QweaGlassBox(
            backdrop = backdrop,
            isCapsule = true,
            material = GlassMaterial.CLEAR,
            tintColor = palette.accentGreen,
            tintStrength = 0.22f + progress * 0.36f,
            bevelWidth = 14.dp,
            refractionHeight = 10.dp,
            dispersionStrength = 0.14f,
            blurAmount = 12f,
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 58.dp, end = 12.dp)
                    .graphicsLayer { alpha = (1f - progress * 1.45f).coerceIn(0f, 1f) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cleanLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textPrimary
                )
                Spacer(Modifier.width(5.dp))
                repeat(3) { idx ->
                    val dist = abs(chevronPhase - idx).coerceAtMost(3f - abs(chevronPhase - idx))
                    val cAlpha = (1f - dist * 0.65f).coerceIn(0.28f, 1f)
                    Text(
                        text = "›",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.accentGreen.copy(alpha = cAlpha)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .padding(start = 6.dp)
                    .offset { IntOffset((animatedDrag + (if (dragPx == 0f) breath * 4f else 0f)).roundToInt(), 0) }
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF42E87A), Color(0xFF1CB853))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .pointerInput(maxPx) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragPx >= maxPx * 0.72f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onConfirmed()
                                }
                                dragPx = 0f
                                triggeredHaptic = false
                            },
                            onDragCancel = {
                                dragPx = 0f
                                triggeredHaptic = false
                            },
                            onHorizontalDrag = { _, amt ->
                                dragPx = (dragPx + amt).coerceIn(0f, maxPx)
                                if (dragPx >= maxPx * 0.72f && !triggeredHaptic) {
                                    triggeredHaptic = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_phone),
                    contentDescription = "Slide to call",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
