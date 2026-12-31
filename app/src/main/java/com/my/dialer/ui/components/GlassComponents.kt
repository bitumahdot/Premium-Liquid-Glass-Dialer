package com.my.dialer.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.my.dialer.R
import com.my.dialer.data.DialerTab
import com.my.dialer.data.ImageLoader
import com.my.dialer.ui.theme.DialerGlassStyles
import com.my.dialer.ui.theme.LocalDialerGlass
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.hazeGlass
import kotlin.math.roundToInt

/**
 * Calm iOS-inspired ambient backdrop supporting custom photo or looping video wallpaper
 * with proper Lifecycle/DisposableEffect teardown (fixes VideoView leak H-03).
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

    Box(modifier = modifier.fillMaxSize()) {
        // Base calm gradient with soft translucent radial light blooms for Haze refraction
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(palette.ambientTop, palette.ambientMid, palette.ambientBottom)
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientAccentA, Color.Transparent),
                    center = Offset(size.width * 0.16f, size.height * 0.14f),
                    radius = size.maxDimension * 0.55f
                ),
                center = Offset(size.width * 0.16f, size.height * 0.14f),
                radius = size.maxDimension * 0.55f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientAccentB, Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.78f),
                    radius = size.maxDimension * 0.5f
                ),
                center = Offset(size.width * 0.88f, size.height * 0.78f),
                radius = size.maxDimension * 0.5f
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
                    .background(if (palette.isDark) Color(0x880B0E14) else Color(0x80F5F8FC))
            )
        }
    }
}

/**
 * High-FPS frosted glass row card for scrolling lists (avoids per-row GPU refraction shaders).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassRowCard(
    modifier: Modifier = Modifier,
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
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "rowScale"
    )
    var dragX by remember { mutableFloatStateOf(0f) }
    val animatedDragX by animateFloatAsState(
        targetValue = dragX,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.8f),
        label = "swipeOffset"
    )

    val swipeModifier = if (swipeEnabled && onSwipeCall != null) {
        Modifier.pointerInput(swipeEnabled, onSwipeCall) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    if (dragX > 150f) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSwipeCall()
                    }
                    dragX = 0f
                },
                onDragCancel = { dragX = 0f },
                onHorizontalDrag = { _, amount ->
                    dragX = (dragX + amount).coerceIn(0f, 210f)
                }
            )
        }
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(swipeModifier)
    ) {
        if (animatedDragX > 18f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(palette.accentGreenSoft),
                contentAlignment = Alignment.CenterStart
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_phone),
                    contentDescription = null,
                    tint = palette.accentGreen,
                    modifier = Modifier
                        .padding(start = 20.dp)
                        .size(20.dp)
                        .scale((animatedDragX / 150f).coerceIn(0.6f, 1.15f))
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedDragX.roundToInt(), 0) }
                .scale(scale)
                .clip(shape)
                .background(palette.surfaceGlass)
                .border(0.85.dp, palette.cardBorderBrush, shape)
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
 * True Haze 2.2.0 Liquid Glass card for hero panels, dialogs, and sheets.
 */
@Composable
fun LiquidGlassPanel(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    tintOverride: Color = Color.Unspecified,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalDialerGlass.current
    val shape = RoundedCornerShape(cornerRadius)
    val style = DialerGlassStyles.rememberSurfaceGlass(palette, cornerRadius, tintOverride)
    Box(
        modifier = modifier
            .shadow(
                elevation = if (palette.isDark) 12.dp else 10.dp,
                shape = shape,
                ambientColor = Color(0x180F172A),
                spotColor = Color(0x180F172A)
            )
            .clip(shape)
            .hazeGlass(
                input = HazeInput.Sources(hazeState),
                style = style,
                performanceMode = HazePerformanceMode.Balanced
            )
            .border(0.8.dp, palette.cardBorderBrush, shape),
        content = content
    )
}

@Composable
fun LiquidGlassIconButton(
    iconRes: Int,
    contentDescription: String,
    hazeState: HazeState? = null,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    tint: Color = LocalDialerGlass.current.textPrimary,
    containerTint: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.65f),
        label = "iconBtnScale"
    )
    val bg = containerTint ?: palette.surfaceGlassElevated
    val blurStyle = DialerGlassStyles.rememberFrostedBlur(palette, 16.dp)

    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .then(
                if (hazeState != null && containerTint == null) {
                    Modifier.hazeBlur(
                        input = HazeInput.Sources(hazeState),
                        style = blurStyle,
                        performanceMode = HazePerformanceMode.Balanced
                    )
                } else Modifier
            )
            .background(bg)
            .border(0.8.dp, palette.cardBorderBrush, CircleShape)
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

@Composable
fun LiquidGlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    onSearchAction: (() -> Unit)? = null
) {
    val palette = LocalDialerGlass.current
    val shape = RoundedCornerShape(24.dp)
    val blurStyle = DialerGlassStyles.rememberFrostedBlur(palette, 18.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .hazeBlur(
                input = HazeInput.Sources(hazeState),
                style = blurStyle,
                performanceMode = HazePerformanceMode.Balanced
            )
            .background(palette.surfaceGlass)
            .border(0.85.dp, palette.cardBorderBrush, shape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = palette.textSecondary,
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
                modifier = Modifier.fillMaxWidth()
            )
        }
        AnimatedVisibility(visible = query.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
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

@Composable
fun LiquidGlassBottomNav(
    selectedTab: DialerTab,
    hazeState: HazeState,
    onSelectTab: (DialerTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val haptic = LocalHapticFeedback.current
    val barShape = RoundedCornerShape(32.dp)
    val glassStyle = DialerGlassStyles.rememberFloatingBarGlass(palette)

    val tabs = remember {
        listOf(
            DialerTab.FAVORITES to R.drawable.ic_star_filled,
            DialerTab.RECENTS to R.drawable.ic_recents,
            DialerTab.CONTACTS to R.drawable.ic_contacts,
            DialerTab.KEYPAD to R.drawable.ic_keypad,
            DialerTab.SETTINGS to R.drawable.ic_settings
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .height(66.dp)
            .shadow(
                elevation = if (palette.isDark) 18.dp else 14.dp,
                shape = barShape,
                ambientColor = Color(0x240F172A),
                spotColor = Color(0x220F172A)
            )
            .clip(barShape)
            .hazeGlass(
                input = HazeInput.Sources(hazeState),
                style = glassStyle,
                performanceMode = HazePerformanceMode.Balanced
            )
            .border(0.9.dp, palette.cardBorderBrush, barShape)
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { (tab, iconRes) ->
                val isSelected = tab == selectedTab
                val itemInteraction = remember { MutableInteractionSource() }
                val isPressed by itemInteraction.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = when {
                        isPressed -> 0.90f
                        isSelected -> 1.03f
                        else -> 1f
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.65f),
                    label = "navItemScale"
                )
                val pillPadding by animateDpAsState(
                    targetValue = if (isSelected) 0.dp else 4.dp,
                    animationSpec = tween(160),
                    label = "navPillPad"
                )
                val fgColor = if (isSelected) palette.accentBlue else palette.navInactive
                val pillBg = if (isSelected) {
                    if (palette.isDark) Color(0x2B4C9AFF) else Color(0x1C007AFF)
                } else Color.Transparent

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 1.dp, vertical = pillPadding)
                        .scale(scale)
                        .clip(RoundedCornerShape(26.dp))
                        .background(pillBg)
                        .clickable(
                            interactionSource = itemInteraction,
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tab)
                                }
                            }
                        )
                        .semantics { contentDescription = tab.label },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(2.dp))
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
    }
}

@Composable
fun GlassDialogFrame(
    onDismiss: () -> Unit,
    title: String,
    hazeState: HazeState? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalDialerGlass.current
    val shape = RoundedCornerShape(28.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .shadow(24.dp, shape, ambientColor = Color(0x40000000))
                .clip(shape)
                .then(
                    if (hazeState != null) {
                        Modifier.hazeBlur(
                            input = HazeInput.Sources(hazeState),
                            style = DialerGlassStyles.rememberFrostedBlur(palette, 26.dp),
                            performanceMode = HazePerformanceMode.Balanced
                        )
                    } else Modifier
                )
                .background(palette.surfaceGlassStrong)
                .border(0.9.dp, palette.cardBorderBrush, shape)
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
}

@Composable
fun GlassToastHost(
    message: String?,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val shape = RoundedCornerShape(24.dp)
    val style = DialerGlassStyles.rememberSurfaceGlass(palette, 24.dp)

    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .shadow(14.dp, shape, ambientColor = Color(0x28000000))
                .clip(shape)
                .hazeGlass(
                    input = HazeInput.Sources(hazeState),
                    style = style,
                    performanceMode = HazePerformanceMode.Balanced
                )
                .background(palette.surfaceGlassStrong)
                .border(0.85.dp, palette.cardBorderBrush, shape)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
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
    hazeState: HazeState,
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
                hazeState = hazeState,
                onClick = onSecondaryClick
            )
            Spacer(Modifier.width(8.dp))
        }
        if (trailingActionIcon != null && onTrailingClick != null) {
            LiquidGlassIconButton(
                iconRes = trailingActionIcon,
                contentDescription = trailingContentDescription,
                hazeState = hazeState,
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
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.7f),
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
    val shape = RoundedCornerShape(24.dp)

    Row(
        modifier = modifier
            .height(46.dp)
            .scale(scale)
            .clip(shape)
            .background(bg)
            .then(
                if (!filled) Modifier.border(0.85.dp, palette.cardBorderBrush, shape) else Modifier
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
