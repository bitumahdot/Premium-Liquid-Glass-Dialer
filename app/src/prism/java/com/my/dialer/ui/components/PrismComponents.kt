package com.my.dialer.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.my.dialer.R
import com.my.dialer.data.DialerTab
import com.my.dialer.data.ImageLoader
import com.my.dialer.ui.theme.LocalPrismPalette
import com.my.dialer.ui.theme.PrismGlassStyles.prismGlassCard
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.components.PrismalGlassBottomTab
import com.styropyr0.prismal.components.PrismalGlassBottomTabs
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import kotlin.math.roundToInt

class PrismModalHost {
    var activeContent by mutableStateOf<(@Composable (PrismalBackdrop, () -> Unit) -> Unit)?>(null)
        private set
    var isVisible by mutableStateOf(false)
        private set
    private var activeOwner: Any? = null
    private var dismissCallback: (() -> Unit)? = null

    fun show(owner: Any, onDismiss: () -> Unit, content: @Composable (PrismalBackdrop, () -> Unit) -> Unit) {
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

val LocalPrismModalHost = compositionLocalOf<PrismModalHost?> { null }

/**
 * Spatial Obsidian-Aurora / Porcelain-Quartz prism backdrop — static GPU-cached
 * for silky 120fps refraction across every PrismalAGSL surface.
 */
@Composable
fun PrismAuroraBackdrop(
    customBgUri: String?,
    isVideo: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(palette.auroraTop, palette.auroraMid, palette.auroraBottom)
                )
            )
            // Violet prism bloom top-right
            val p1 = Offset(size.width * 0.85f, size.height * 0.14f)
            drawCircle(
                brush = Brush.radialGradient(listOf(palette.orbViolet, Color.Transparent), p1, size.maxDimension * 0.56f),
                center = p1,
                radius = size.maxDimension * 0.56f
            )
            // Electric cyan prism bloom mid-left behind keypad / timeline
            val p2 = Offset(size.width * 0.12f, size.height * 0.48f)
            drawCircle(
                brush = Brush.radialGradient(listOf(palette.orbCyan, Color.Transparent), p2, size.maxDimension * 0.50f),
                center = p2,
                radius = size.maxDimension * 0.50f
            )
            // Emerald-teal prism bloom bottom-center behind PrismalGlassBottomTabs
            val p3 = Offset(size.width * 0.62f, size.height * 0.88f)
            drawCircle(
                brush = Brush.radialGradient(listOf(palette.orbEmerald, Color.Transparent), p3, size.maxDimension * 0.52f),
                center = p3,
                radius = size.maxDimension * 0.52f
            )
        }

        if (!customBgUri.isNullOrBlank()) {
            if (isVideo) {
                var vvRef by remember { mutableStateOf<VideoView?>(null) }
                DisposableEffect(lifecycleOwner, customBgUri) {
                    val obs = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> runCatching { vvRef?.start() }
                            Lifecycle.Event.ON_PAUSE -> runCatching { vvRef?.pause() }
                            Lifecycle.Event.ON_DESTROY -> runCatching { vvRef?.stopPlayback() }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(obs)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(obs)
                        runCatching { vvRef?.stopPlayback() }
                        vvRef = null
                    }
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setOnPreparedListener { mp -> mp.isLooping = true; mp.setVolume(0f, 0f); start() }
                            setOnErrorListener { _, _, _ -> true }
                            vvRef = this
                        }
                    },
                    update = { vv ->
                        vvRef = vv
                        if (vv.tag != customBgUri) {
                            vv.tag = customBgUri
                            runCatching { vv.setVideoURI(Uri.parse(customBgUri)) }
                        }
                    }
                )
            } else {
                var bmp by remember(customBgUri) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(customBgUri) {
                    bmp = ImageLoader.loadDownsampled(context, customBgUri, 1280)
                }
                bmp?.takeIf { !it.isRecycled }?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (palette.isDark) Color(0x7806070B) else Color(0x68F2F3FA))
            )
        }
    }
}

/**
 * Native styropyr0/PrismalAGSL bottom navigation bar featuring real AGSL magnifying droplet,
 * RGB chromatic dispersion, press glow, draggable scrubbing, and built-in haptics.
 */
@Composable
fun PrismBottomNav(
    selectedTab: DialerTab,
    backdrop: PrismalBackdrop,
    onSelectTab: (DialerTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    val tabs = remember {
        listOf(
            DialerTab.FAVORITES to R.drawable.ic_star_filled,
            DialerTab.RECENTS to R.drawable.ic_recents,
            DialerTab.CONTACTS to R.drawable.ic_contacts,
            DialerTab.KEYPAD to R.drawable.ic_keypad,
            DialerTab.SETTINGS to R.drawable.ic_settings
        )
    }

    PrismalGlassBottomTabs(
        selectedTabIndex = { selectedTab.ordinal },
        onTabSelected = { index ->
            tabs.getOrNull(index)?.first?.let { tab ->
                if (tab != selectedTab) onSelectTab(tab)
            }
        },
        backdrop = backdrop,
        tabsCount = tabs.size,
        tintDropletContent = true,
        dropletContentTint = palette.accentPrimary,
        blurRadius = 10.dp,
        refractionHeight = 14.dp,
        refractionAmount = 22.dp,
        dropletChromaticAberration = 0.65f,
        dropletRefractionHeight = 16.dp,
        dropletRefractionAmount = 22.dp,
        pressGlow = 0.85f,
        dropletContentScaleX = 0.90f,
        dropletContentScaleY = 0.90f,
        renderWithLowOverhead = true,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .height(66.dp)
    ) {
        tabs.forEach { (tab, iconRes) ->
            val isSelected = tab == selectedTab
            val fgColor by animateColorAsState(
                targetValue = if (isSelected) palette.accentSecondary else palette.navInactive,
                animationSpec = tween(180),
                label = "prismNavFg"
            )
            val iconScale by animateFloatAsState(
                targetValue = if (isSelected) 1.14f else 0.95f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium),
                label = "prismNavScale"
            )
            PrismalGlassBottomTab(
                onClick = { if (!isSelected) onSelectTab(tab) },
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
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PrismCard(
    modifier: Modifier = Modifier,
    backdrop: PrismalBackdrop? = null,
    shape: Shape = PrismalRoundedRectangle(22.dp),
    swipeEnabled: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onSwipeCall: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalPrismPalette.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.964f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.62f),
        label = "prismCardScale"
    )
    val enterAnim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enterAnim.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
    }

    var dragX by remember { mutableFloatStateOf(0f) }
    var triggered by remember { mutableStateOf(false) }
    val animDrag by animateFloatAsState(
        targetValue = dragX,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.72f),
        label = "prismSwipe"
    )

    val swipeMod = if (swipeEnabled && onSwipeCall != null) {
        Modifier.pointerInput(swipeEnabled, onSwipeCall) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    if (dragX > 140f) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSwipeCall()
                    }
                    dragX = 0f
                    triggered = false
                },
                onDragCancel = {
                    dragX = 0f
                    triggered = false
                },
                onHorizontalDrag = { _, amount ->
                    dragX = (dragX + amount).coerceIn(0f, 220f)
                    if (dragX > 140f && !triggered) {
                        triggered = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else if (dragX <= 140f) triggered = false
                }
            )
        }
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val e = enterAnim.value
                alpha = (0.35f + 0.65f * e).coerceIn(0f, 1f)
                translationY = (1f - e) * 20f
            }
            .then(swipeMod)
    ) {
        if (animDrag > 12f) {
            val progress = (animDrag / 140f).coerceIn(0f, 1.25f)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(if (dragX > 140f) palette.accentGreen.copy(alpha = 0.34f) else palette.accentGreenSoft),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(modifier = Modifier.padding(start = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .scale(progress.coerceIn(0.6f, 1.15f))
                            .clip(CircleShape)
                            .background(palette.accentGreen),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(painterResource(R.drawable.ic_phone), null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animDrag.roundToInt(), 0) }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .then(
                    if (backdrop != null) {
                        Modifier.prismGlassCard(
                            backdrop = backdrop,
                            palette = palette,
                            shape = shape,
                            blurRadius = 8.dp,
                            refractionHeight = 12.dp,
                            refractionAmount = 16.dp,
                            chromaticAberration = 0.35f,
                            shadowRadius = 8.dp
                        )
                    } else {
                        Modifier
                            .clip(shape)
                            .background(palette.surfaceFrost)
                            .border(0.9.dp, palette.prismRimBrush, shape)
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

@Composable
fun PrismAvatar(
    photoUri: String?,
    initial: String,
    size: Dp = 46.dp,
    fontSizeSp: Float = 17f,
    showPrismRing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    val context = LocalContext.current
    var bmp by remember(photoUri) { mutableStateOf(photoUri?.let { ImageLoader.getCached(it, 160) }) }

    LaunchedEffect(photoUri) {
        if (!photoUri.isNullOrBlank() && bmp == null) {
            bmp = ImageLoader.loadDownsampled(context, photoUri, 160)
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (showPrismRing) {
                    Modifier
                        .border(2.dp, palette.prismAccentBrush, RoundedCornerShape(size * 0.34f))
                        .padding(3.dp)
                } else Modifier
            )
            .clip(RoundedCornerShape(if (showPrismRing) size * 0.28f else size * 0.34f))
            .background(
                Brush.linearGradient(
                    listOf(palette.accentPrimary.copy(alpha = 0.32f), palette.accentSecondary.copy(alpha = 0.26f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bmp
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
                color = palette.textPrimary,
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun PrismIconOrb(
    iconRes: Int,
    contentDescription: String,
    backdrop: PrismalBackdrop? = null,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    tint: Color = LocalPrismPalette.current.textPrimary,
    containerTint: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium),
        label = "prismOrbScale"
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (backdrop != null && containerTint == null) {
                    Modifier.prismGlassCard(
                        backdrop = backdrop,
                        palette = palette,
                        shape = PrismalRoundedRectangle(size * 0.36f),
                        blurRadius = 7.dp,
                        refractionHeight = 11.dp,
                        refractionAmount = 16.dp,
                        chromaticAberration = 0.45f,
                        shadowRadius = 8.dp
                    )
                } else {
                    Modifier
                        .clip(RoundedCornerShape(size * 0.36f))
                        .background(containerTint ?: palette.surfaceElevated)
                        .border(0.9.dp, palette.prismRimBrush, RoundedCornerShape(size * 0.36f))
                }
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(iconRes), null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun PrismSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    backdrop: PrismalBackdrop,
    modifier: Modifier = Modifier,
    onSearchAction: (() -> Unit)? = null
) {
    val palette = LocalPrismPalette.current
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (focused) palette.accentSecondary.copy(alpha = 0.8f) else Color.Transparent,
        animationSpec = tween(220),
        label = "prismSearchBorder"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .prismGlassCard(
                backdrop = backdrop,
                palette = palette,
                shape = PrismalRoundedRectangle(18.dp),
                blurRadius = 10.dp,
                refractionHeight = 12.dp,
                refractionAmount = 18.dp,
                chromaticAberration = 0.40f
            )
            .border(1.2.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(R.drawable.ic_search),
            null,
            tint = if (focused) palette.accentSecondary else palette.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = palette.textTertiary, maxLines = 1)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                cursorBrush = SolidColor(palette.accentSecondary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchAction?.invoke() }),
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
            )
        }
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(tween(140)) + scaleIn(),
            exit = fadeOut(tween(120)) + scaleOut()
        ) {
            Icon(
                painterResource(R.drawable.ic_close),
                "Clear",
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp).clip(CircleShape).clickable { onQueryChange("") }.padding(2.dp)
            )
        }
    }
}

@Composable
fun PrismPillButton(
    label: String,
    iconRes: Int? = null,
    isPrimary: Boolean = false,
    tint: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "prismPillScale"
    )
    val bgBrush = when {
        tint != null -> Brush.horizontalGradient(listOf(tint, tint.copy(alpha = 0.85f)))
        isPrimary -> palette.prismAccentBrush
        else -> Brush.horizontalGradient(listOf(palette.surfaceElevated, palette.surfaceElevated))
    }
    val fg = if (isPrimary || tint != null) Color.White else palette.textPrimary

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(bgBrush)
            .then(if (!isPrimary && tint == null) Modifier.border(0.9.dp, palette.prismRimBrush, RoundedCornerShape(16.dp)) else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(painterResource(iconRes), null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = fg, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

@Composable
fun PrismDialogFrame(
    onDismiss: () -> Unit,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val modalHost = LocalPrismModalHost.current
    val curTitle by rememberUpdatedState(title)
    val curDismiss by rememberUpdatedState(onDismiss)
    val curContent by rememberUpdatedState(content)
    val palette = LocalPrismPalette.current

    if (modalHost != null) {
        val owner = remember { Any() }
        DisposableEffect(owner) {
            modalHost.show(owner, { curDismiss() }) { backdrop, _ ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .prismGlassCard(
                            backdrop = backdrop,
                            palette = palette,
                            shape = PrismalRoundedRectangle(30.dp),
                            blurRadius = 18.dp,
                            refractionHeight = 18.dp,
                            refractionAmount = 26.dp,
                            chromaticAberration = 0.6f,
                            surfaceColor = palette.surfaceStrong,
                            shadowRadius = 24.dp
                        )
                        .padding(22.dp)
                ) {
                    Text(curTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Spacer(Modifier.height(14.dp))
                    curContent()
                }
            }
            onDispose { modalHost.hideForOwner(owner) }
        }
    }
}

@Composable
fun PrismBannerHost(
    visible: Boolean,
    title: String,
    subtitle: String,
    accentColor: Color,
    backdrop: PrismalBackdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.72f)) { -it },
        exit = fadeOut(tween(140)) + slideOutVertically { -it },
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .prismGlassCard(
                    backdrop = backdrop,
                    palette = palette,
                    shape = PrismalCapsule(),
                    tint = accentColor,
                    surfaceColor = palette.surfaceStrong,
                    blurRadius = 14.dp,
                    chromaticAberration = 0.5f
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).background(accentColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(R.drawable.ic_phone), null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = palette.textPrimary, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary, maxLines = 1)
            }
        }
    }
}

@Composable
fun PrismToastHost(
    message: String?,
    backdrop: PrismalBackdrop,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(160)) + slideInVertically(spring(dampingRatio = 0.72f)) { it / 2 } + scaleIn(initialScale = 0.92f),
        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.94f),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .prismGlassCard(
                    backdrop = backdrop,
                    palette = palette,
                    shape = PrismalCapsule(),
                    surfaceColor = palette.surfaceStrong,
                    blurRadius = 14.dp,
                    chromaticAberration = 0.55f,
                    shadowRadius = 16.dp
                )
                .padding(horizontal = 18.dp, vertical = 11.dp)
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
