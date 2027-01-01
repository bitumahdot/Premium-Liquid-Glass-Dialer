package com.my.dialer.ui.screens

import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.Capsule
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.ImageLoader
import com.my.dialer.telecom.CallMotionTokens
import com.my.dialer.ui.components.GlassToastHost
import com.my.dialer.ui.components.liquid.InteractiveHighlight
import com.my.dialer.ui.theme.DialerGlassStyles.liquidGlassCallSurface
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class CallScreenMode {
    INCOMING,
    OUTGOING,
    ACTIVE
}

data class CallScreenUiModel(
    val mode: CallScreenMode,
    val name: String,
    val phone: String,
    val photoUri: String?,
    val callStartMs: Long,
    val speakerOn: Boolean,
    val bluetoothOn: Boolean,
    val bluetoothAvailable: Boolean,
    val mutedOn: Boolean,
    val onHold: Boolean,
    val isSilenced: Boolean,
    val isRecording: Boolean,
    val videoCapable: Boolean,
    val quickReplies: List<String>,
    val customBgUri: String?,
    val customBgIsVideo: Boolean,
    val bgBrightnessPct: Int,
    val toastMessage: String?,
    val isFromPopup: Boolean = false,
    val popupStartRect: RectF? = null,
    val isCollapsingToPopup: Boolean = false
) {
    fun displayName(): String = if (name.isNotBlank() && name != phone) name else {
        if (phone.isNotBlank()) DialerFormatter.formatForDisplay(phone) else "Unknown Caller"
    }
}

private class ReusableMorphClipShape : Shape {
    private var left = 0f
    private var top = 0f
    private var right = 1f
    private var bottom = 1f
    private var radius = 0f

    fun update(l: Float, t: Float, r: Float, b: Float, rad: Float) {
        left = l
        top = t
        right = r
        bottom = b
        radius = rad
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val l = left.coerceIn(0f, (size.width - 1f).coerceAtLeast(0f))
        val t = top.coerceIn(0f, (size.height - 1f).coerceAtLeast(0f))
        val r = right.coerceIn(l + 1f, size.width.coerceAtLeast(l + 1f))
        val b = bottom.coerceIn(t + 1f, size.height.coerceAtLeast(t + 1f))
        val rad = radius.coerceAtLeast(0f)
        return Outline.Rounded(RoundRect(l, t, r, b, CornerRadius(rad, rad)))
    }
}

/**
 * Exact restoration of the original NewProject20.zip / Dialer Incoming & Active Call UI,
 * upgraded ONLY to Kyant0/AndroidLiquidGlass (Backdrop 2.0.2) with seamless
 * Popup <-> Fullscreen shared-geometry morphing and original entrance choreography!
 */
@Composable
fun CallScreen(
    model: CallScreenUiModel,
    onAnswer: () -> Unit,
    onDeclineOrEnd: () -> Unit,
    onSilence: () -> Unit,
    onRemind: () -> Unit,
    onSendQuickReply: (String) -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleBluetooth: () -> Unit,
    onToggleHold: () -> Unit,
    onToggleRecord: () -> Unit,
    onAddCall: () -> Unit,
    onDtmfDigit: (Char) -> Unit,
    onBackCollapse: () -> Unit,
    onCollapseAnimationFinished: () -> Unit = {},
    onPopupTakeoverReady: () -> Unit = {}
) {
    val callBgBackdrop = rememberLayerBackdrop()
    val density = LocalDensity.current

    var showQuickReplies by remember { mutableStateOf(false) }
    var showExpandSheet by remember { mutableStateOf(false) }
    var showKeypadInSheet by remember { mutableStateOf(false) }
    var isVideoMode by remember { mutableStateOf(false) }
    var dtmfBuffer by remember { mutableStateOf("") }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }

    // Popup <-> Fullscreen shared-progress morph (uses Animatable so 0->1 and 1->0 ALWAYS run!)
    val morphAnim = remember { androidx.compose.animation.core.Animatable(if (model.isFromPopup) 0f else 1f) }

    // Rich staggered entrance choreography for normal (non-popup) launch
    var entranceReady by remember { mutableStateOf(model.isFromPopup) }
    val statusEntrance by animateFloatAsState(
        targetValue = if (entranceReady) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "statusEntrance"
    )
    val nameEntrance by animateFloatAsState(
        targetValue = if (entranceReady) 1f else 0f,
        animationSpec = tween(420, delayMillis = 60, easing = FastOutSlowInEasing),
        label = "nameEntrance"
    )
    val utilsEntrance by animateFloatAsState(
        targetValue = if (entranceReady) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "utilsEntrance"
    )
    val actionsEntrance by animateFloatAsState(
        targetValue = if (entranceReady) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow),
        label = "actionsEntrance"
    )

    LaunchedEffect(model.isFromPopup) {
        if (model.isFromPopup) {
            morphAnim.snapTo(0f)
            onPopupTakeoverReady()
            morphAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 240f)
            )
            entranceReady = true
        } else {
            delay(35L)
            entranceReady = true
        }
    }

    LaunchedEffect(model.isCollapsingToPopup) {
        if (model.isCollapsingToPopup) {
            morphAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            )
            onCollapseAnimationFinished()
        }
    }

    val p = if (model.isFromPopup || model.isCollapsingToPopup) morphAnim.value.coerceIn(0f, 1f) else 1f

    LaunchedEffect(model.mode, model.callStartMs, model.onHold) {
        if (model.mode == CallScreenMode.ACTIVE && !model.onHold) {
            while (true) {
                val base = if (model.callStartMs > 0L) model.callStartMs else System.currentTimeMillis()
                elapsedSeconds = ((System.currentTimeMillis() - base) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val fullW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val fullH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val statusBarApprox = with(density) { 36.dp.toPx() }
        val startRect = model.popupStartRect ?: RectF(
            with(density) { 14.dp.toPx() },
            statusBarApprox + with(density) { 10.dp.toPx() },
            fullW - with(density) { 14.dp.toPx() },
            statusBarApprox + with(density) { 132.dp.toPx() }
        )

        val bottomP = CallMotionTokens.phaseProgress(p, 0.00f, 0.56f)
        val bottomE = CallMotionTokens.primaryEaseOut.getInterpolation(bottomP)
        val horizE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.04f, 0.62f))
        val topE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.22f, 0.80f))
        val radE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.28f, 0.90f))

        val curL = startRect.left * (1f - horizE)
        val curR = startRect.right + (fullW - startRect.right) * horizE
        val curT = startRect.top * (1f - topE)
        val curB = startRect.bottom + (fullH - startRect.bottom) * bottomE
        val curRad = with(density) { CallMotionTokens.POPUP_CORNER_DP.dp.toPx() } * (1f - radE)

        val isMorphing = p < 0.995f
        val morphClipShape = remember { ReusableMorphClipShape() }
        if (isMorphing) {
            morphClipShape.update(curL, curT, curR, curB, curRad)
        }

        // Subtle dimming scrim behind expanding popup surface
        if (isMorphing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF05070C).copy(alpha = (p * 0.78f).coerceIn(0f, 0.78f)))
            )
        }

        // Single continuous expanding call surface (120fps zero-reallocation clip!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isMorphing) {
                        Modifier.graphicsLayer {
                            clip = true
                            shape = morphClipShape
                        }
                    } else Modifier
                )
                .background(Color(0xFF05070C))
        ) {
            // LAYER 0A: STATIC GPU-cached backdrop for glass refraction (ZERO 120Hz blur re-rasterization!)
            CallPosterBackdrop(
                posterUri = model.customBgUri ?: model.photoUri,
                isVideo = false,
                brightnessPct = model.bgBrightnessPct,
                morphProgress = 1f,
                animateKenBurns = false,
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(callBgBackdrop)
            )

            // LAYER 0B: LIVE animated full-bleed Contact Poster (hardware-composited Ken Burns drift + video!)
            CallPosterBackdrop(
                posterUri = model.customBgUri ?: model.photoUri,
                isVideo = model.customBgUri != null && model.customBgIsVideo,
                brightnessPct = model.bgBrightnessPct,
                morphProgress = p,
                animateKenBurns = true,
                modifier = Modifier.fillMaxSize()
            )

            // Subtle ambient breathing glow behind bottom actions when incoming call rings
            if (model.mode == CallScreenMode.INCOMING) {
                val glowInf = rememberInfiniteTransition(label = "incomingGlow")
                val glowAlpha by glowInf.animateFloat(
                    initialValue = 0.14f,
                    targetValue = 0.34f,
                    animationSpec = infiniteRepeatable(tween(1500, easing = EaseInOutSine), RepeatMode.Reverse),
                    label = "glowA"
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = glowAlpha }
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0x8030D158), Color.Transparent),
                                center = Offset(fullW * 0.65f, fullH * 0.90f),
                                radius = fullW * 0.72f
                            )
                        )
                )
            }

            // Foreground content matching NewProject20 activity_incoming_call.xml EXACT layout & spacing
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp)
                    .padding(top = 24.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // ===== TOP CONTACT POSTER HEADER (exact NewProject20 design — NO circular avatar!) =====
                val hdrE = if (isMorphing) CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.12f, 0.74f)) else nameEntrance
                val stE = if (isMorphing) hdrE else statusEntrance
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.graphicsLayer {
                            alpha = stE.coerceIn(0f, 1f)
                            translationY = -with(density) { 22.dp.toPx() } * (1f - stE)
                            scaleX = 0.86f + 0.14f * stE
                            scaleY = 0.86f + 0.14f * stE
                        }
                    ) {
                        OriginalStatusGlassPill(
                            mode = model.mode,
                            elapsedSeconds = elapsedSeconds,
                            isMuted = model.mutedOn,
                            isOnHold = model.onHold,
                            isRecording = model.isRecording,
                            backdrop = callBgBackdrop
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    val titleText = model.displayName()
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = when {
                                titleText.length > 18 -> 34.sp
                                titleText.length > 12 -> 42.sp
                                else -> 50.sp
                            },
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-1.6).sp,
                            lineHeight = when {
                                titleText.length > 18 -> 34.sp
                                titleText.length > 12 -> 40.sp
                                else -> 46.sp
                            },
                            shadow = Shadow(
                                color = Color(0x99000000),
                                offset = Offset(0f, 4f),
                                blurRadius = 22f
                            )
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer {
                            alpha = if (isMorphing) 0.82f + 0.18f * hdrE else hdrE.coerceIn(0f, 1f)
                            translationY = -with(density) { 16.dp.toPx() } * (1f - hdrE)
                            scaleX = 0.92f + 0.08f * hdrE
                            scaleY = 0.92f + 0.08f * hdrE
                        }
                    )

                    Spacer(Modifier.height(6.dp))

                    val subText = if (model.phone.isNotBlank()) {
                        "${DialerFormatter.formatForDisplay(model.phone)} • Mobile"
                    } else {
                        "Mobile • HD Voice"
                    }
                    Text(
                        text = subText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            shadow = Shadow(
                                color = Color(0x77000000),
                                offset = Offset(0f, 2f),
                                blurRadius = 10f
                            )
                        ),
                        color = Color(0xC7FFFFFF),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.graphicsLayer {
                            alpha = hdrE.coerceIn(0f, 1f)
                            translationY = with(density) { 10.dp.toPx() } * (1f - hdrE)
                        }
                    )
                }

                Spacer(Modifier.weight(1f))

                // Bottom Controls Container with staggered spring entrance
                val utilE = if (isMorphing) CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.22f, 0.82f)) else utilsEntrance
                val actE = if (isMorphing) CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.28f, 0.88f)) else actionsEntrance
                Box(modifier = Modifier.fillMaxWidth()) {
                    AnimatedContent(
                        targetState = model.mode,
                        transitionSpec = {
                            (fadeIn(tween(260)) + scaleIn(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.92f) +
                                slideInVertically(tween(280)) { it / 8 }) togetherWith
                                (fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.96f))
                        },
                        label = "callStateSwitch"
                    ) { mode ->
                        if (mode == CallScreenMode.INCOMING) {
                            // ===== STATE 1: EXACT ORIGINAL INCOMING CALL DESIGN =====
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Expandable Quick-Reply Glass Sheet
                                AnimatedVisibility(
                                    visible = showQuickReplies,
                                    enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.72f)) { it / 3 },
                                    exit = fadeOut(tween(150)) + slideOutVertically { it / 3 }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 14.dp)
                                            .liquidGlassCallSurface(
                                                backdrop = callBgBackdrop,
                                                shape = RoundedCornerShape(28.dp),
                                                surfaceColor = Color(0x5A121826),
                                                blurRadius = 14.dp,
                                                lensHeight = 14.dp,
                                                lensAmount = 20.dp
                                            )
                                            .padding(14.dp)
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = "QUICK REPLY",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    letterSpacing = 0.6.sp
                                                ),
                                                color = Color(0x99FFFFFF),
                                                modifier = Modifier.padding(start = 6.dp, bottom = 2.dp)
                                            )
                                            model.quickReplies.take(3).forEach { reply ->
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .background(Color(0x22FFFFFF))
                                                        .border(0.75.dp, Color(0x38FFFFFF), RoundedCornerShape(16.dp))
                                                        .clickable {
                                                            showQuickReplies = false
                                                            onSendQuickReply(reply)
                                                        }
                                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                                ) {
                                                    Text(reply, color = Color.White, fontSize = 14.sp)
                                                }
                                            }
                                        }
                                    }
                                }

                                // 3-Pill Clear Liquid Glass Utility Bar (Remind / Message / Silence)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 16.dp)
                                        .graphicsLayer {
                                            alpha = utilE.coerceIn(0f, 1f)
                                            translationY = with(density) { 26.dp.toPx() } * (1f - utilE)
                                            scaleX = 0.92f + 0.08f * utilE
                                            scaleY = 0.92f + 0.08f * utilE
                                        },
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OriginalIncomingPill(
                                        iconRes = R.drawable.ic_bell,
                                        label = "Remind",
                                        active = false,
                                        backdrop = callBgBackdrop,
                                        onClick = onRemind,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OriginalIncomingPill(
                                        iconRes = R.drawable.ic_message,
                                        label = "Message",
                                        active = showQuickReplies,
                                        backdrop = callBgBackdrop,
                                        onClick = { showQuickReplies = !showQuickReplies },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OriginalIncomingPill(
                                        iconRes = R.drawable.ic_silence,
                                        label = if (model.isSilenced) "Silenced" else "Silence",
                                        active = model.isSilenced,
                                        activeTint = Color(0xFFFF9F0A),
                                        backdrop = callBgBackdrop,
                                        onClick = onSilence,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Split Action Bar: 78dp Crimson Decline Glass Orb + Slide-to-Answer Track
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(82.dp)
                                        .graphicsLayer {
                                            alpha = actE.coerceIn(0f, 1f)
                                            translationY = with(density) { 36.dp.toPx() } * (1f - actE)
                                            scaleX = 0.90f + 0.10f * actE
                                            scaleY = 0.90f + 0.10f * actE
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    val decScope = rememberCoroutineScope()
                                    val decHighlight = remember(decScope) { InteractiveHighlight(decScope) }
                                    val decInteraction = remember { MutableInteractionSource() }
                                    val decPressed by decInteraction.collectIsPressedAsState()
                                    val decScale by animateFloatAsState(
                                        targetValue = if (decPressed) 1.05f else 1f,
                                        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                                        label = "declineOrbScale"
                                    )
                                    val decPulseInf = rememberInfiniteTransition(label = "decPulse")
                                    val decRing by decPulseInf.animateFloat(
                                        initialValue = 0f,
                                        targetValue = 1f,
                                        animationSpec = infiniteRepeatable(tween(1550, easing = FastOutSlowInEasing), RepeatMode.Restart),
                                        label = "decRing"
                                    )
                                    Box(
                                        modifier = Modifier.size(78.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(78.dp)
                                                .graphicsLayer {
                                                    val s = 1f + decRing * 0.28f
                                                    scaleX = s
                                                    scaleY = s
                                                    alpha = (1f - decRing) * 0.45f
                                                }
                                                .border(1.5.dp, Color(0xFFFF453A), CircleShape)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(78.dp)
                                                .graphicsLayer {
                                                    scaleX = decScale
                                                    scaleY = decScale
                                                }
                                                .liquidGlassCallSurface(
                                                    backdrop = callBgBackdrop,
                                                    shape = Capsule(),
                                                    tintColor = Color(0x8FFF3B30),
                                                    surfaceColor = Color(0x36FF3B30),
                                                    blurRadius = 9.dp,
                                                    lensHeight = 14.dp,
                                                    lensAmount = 20.dp,
                                                    shadowRadius = 14.dp
                                                )
                                                .then(decHighlight.modifier)
                                                .then(decHighlight.gestureModifier)
                                                .clickable(
                                                    interactionSource = decInteraction,
                                                    indication = null,
                                                    onClick = onDeclineOrEnd
                                                )
                                                .semantics { contentDescription = "Decline call" },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_call_decline),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }

                                    SlideToAnswerTrack(
                                        backdrop = callBgBackdrop,
                                        onAnswered = onAnswer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            // ===== STATE 2: EXACT ORIGINAL IN-CALL EXPANDABLE SHEET + 4-BTN DOCK =====
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AnimatedVisibility(
                                    visible = showExpandSheet,
                                    enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.72f)) { it / 3 },
                                    exit = fadeOut(tween(150)) + slideOutVertically { it / 3 }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 14.dp)
                                            .liquidGlassCallSurface(
                                                backdrop = callBgBackdrop,
                                                shape = RoundedCornerShape(32.dp),
                                                surfaceColor = Color(0x52121826),
                                                blurRadius = 14.dp,
                                                lensHeight = 15.dp,
                                                lensAmount = 22.dp
                                            )
                                            .padding(horizontal = 18.dp, vertical = 14.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            // Sheet Handle
                                            Box(
                                                modifier = Modifier
                                                    .width(38.dp)
                                                    .height(4.dp)
                                                    .clip(Capsule())
                                                    .background(Color(0x66FFFFFF))
                                            )
                                            Spacer(Modifier.height(16.dp))

                                            AnimatedContent(
                                                targetState = showKeypadInSheet,
                                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                                                label = "sheetPanelSwitch"
                                            ) { isKeypad ->
                                                if (!isKeypad) {
                                                    // Panel A: 3x2 Controls Grid (Record / Bluetooth / Add Call / Video / Hold / Keypad)
                                                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                                        Row(modifier = Modifier.fillMaxWidth()) {
                                                            OriginalDockSheetButton(
                                                                iconRes = R.drawable.ic_record,
                                                                label = if (model.isRecording) "Stop" else "Record",
                                                                active = model.isRecording,
                                                                activeBg = Color(0xFFFF453A),
                                                                enabled = mode == CallScreenMode.ACTIVE,
                                                                onClick = onToggleRecord,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            OriginalDockSheetButton(
                                                                iconRes = R.drawable.ic_bluetooth,
                                                                label = "Bluetooth",
                                                                active = model.bluetoothOn,
                                                                activeBg = Color.White,
                                                                enabled = model.bluetoothAvailable || model.bluetoothOn,
                                                                onClick = onToggleBluetooth,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            OriginalDockSheetButton(
                                                                iconRes = R.drawable.ic_add_call,
                                                                label = "Add Call",
                                                                active = false,
                                                                enabled = mode == CallScreenMode.ACTIVE,
                                                                onClick = onAddCall,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                        }
                                                        Row(modifier = Modifier.fillMaxWidth()) {
                                                            OriginalDockSheetButton(
                                                                iconRes = R.drawable.ic_video,
                                                                label = "Video",
                                                                active = isVideoMode,
                                                                activeBg = Color(0xFFAF52DE),
                                                                enabled = true,
                                                                onClick = { isVideoMode = !isVideoMode },
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            OriginalDockSheetButton(
                                                                iconRes = R.drawable.ic_hold,
                                                                label = if (model.onHold) "Resume" else "Hold",
                                                                active = model.onHold,
                                                                activeBg = Color(0xFFFF9F0A),
                                                                enabled = mode == CallScreenMode.ACTIVE,
                                                                onClick = onToggleHold,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            OriginalDockSheetButton(
                                                                iconRes = R.drawable.ic_keypad,
                                                                label = "Keypad",
                                                                active = false,
                                                                enabled = true,
                                                                onClick = { showKeypadInSheet = true },
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    // Panel B: Live In-Sheet DTMF Keypad
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(38.dp)
                                                                .padding(horizontal = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "‹ Back",
                                                                color = Color(0xCCFFFFFF),
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                modifier = Modifier.clickable { showKeypadInSheet = false }
                                                            )
                                                            Text(
                                                                text = dtmfBuffer,
                                                                color = Color.White,
                                                                fontSize = 22.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                textAlign = TextAlign.Center,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.StartEllipsis,
                                                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                                                            )
                                                            Icon(
                                                                painter = painterResource(R.drawable.ic_backspace),
                                                                contentDescription = "Backspace",
                                                                tint = Color.White,
                                                                modifier = Modifier
                                                                    .size(30.dp)
                                                                    .clickable { if (dtmfBuffer.isNotEmpty()) dtmfBuffer = dtmfBuffer.dropLast(1) }
                                                                    .padding(5.dp)
                                                            )
                                                        }
                                                        Spacer(Modifier.height(10.dp))
                                                        listOf(
                                                            listOf("1", "2", "3"),
                                                            listOf("4", "5", "6"),
                                                            listOf("7", "8", "9"),
                                                            listOf("*", "0", "#")
                                                        ).forEach { row ->
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(vertical = 5.dp),
                                                                horizontalArrangement = Arrangement.SpaceEvenly
                                                            ) {
                                                                row.forEach { d ->
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .size(56.dp)
                                                                            .clip(CircleShape)
                                                                            .background(Color(0x28FFFFFF))
                                                                            .border(0.75.dp, Color(0x3DFFFFFF), CircleShape)
                                                                            .clickable {
                                                                                dtmfBuffer += d
                                                                                onDtmfDigit(d.first())
                                                                            },
                                                                        contentAlignment = Alignment.Center
                                                                    ) {
                                                                        Text(d, fontSize = 22.sp, color = Color.White, fontWeight = FontWeight.Medium)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Floating Bottom Glass Capsule Dock (84dp, EXACT 4 Controls: Speaker, Mute, More ↑, End Call)
                                val dockTint = when {
                                    isVideoMode -> Color(0x3DAF52DE)
                                    model.speakerOn -> Color(0x380A84FF)
                                    else -> Color.Unspecified
                                }
                                val moreRot by animateFloatAsState(
                                    targetValue = if (showExpandSheet) 180f else 0f,
                                    animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
                                    label = "moreChevronRot"
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(84.dp)
                                        .graphicsLayer {
                                            alpha = actE.coerceIn(0f, 1f)
                                            translationY = with(density) { 30.dp.toPx() } * (1f - actE)
                                        }
                                        .liquidGlassCallSurface(
                                            backdrop = callBgBackdrop,
                                            shape = Capsule(),
                                            tintColor = dockTint,
                                            surfaceColor = Color(0x4D111827),
                                            blurRadius = 11.dp,
                                            lensHeight = 15.dp,
                                            lensAmount = 22.dp,
                                            shadowRadius = 18.dp
                                        )
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val endInteraction = remember { MutableInteractionSource() }
                                    val endPressed by endInteraction.collectIsPressedAsState()
                                    val endScale by animateFloatAsState(
                                        targetValue = if (endPressed) 0.88f else 1f,
                                        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
                                        label = "endCallScale"
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        OriginalDockCircleButton(
                                            iconRes = R.drawable.ic_speaker,
                                            contentDescription = "Speaker",
                                            active = model.speakerOn,
                                            onClick = onToggleSpeaker
                                        )
                                        OriginalDockCircleButton(
                                            iconRes = R.drawable.ic_mic_off,
                                            contentDescription = "Mute",
                                            active = model.mutedOn,
                                            onClick = onToggleMute
                                        )
                                        OriginalDockCircleButton(
                                            iconRes = R.drawable.ic_more_up,
                                            contentDescription = "More controls",
                                            active = showExpandSheet,
                                            iconRotation = moreRot,
                                            onClick = {
                                                showExpandSheet = !showExpandSheet
                                                if (!showExpandSheet) showKeypadInSheet = false
                                            }
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(58.dp)
                                                .graphicsLayer {
                                                    scaleX = endScale
                                                    scaleY = endScale
                                                }
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(listOf(Color(0xFFFF5449), Color(0xFFD9261C)))
                                                )
                                                .border(0.9.dp, Color(0x66FFFFFF), CircleShape)
                                                .clickable(
                                                    interactionSource = endInteraction,
                                                    indication = null,
                                                    onClick = onDeclineOrEnd
                                                )
                                                .semantics { contentDescription = "End call" },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_call_decline),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ColorOS 17 lower-border sweep accent tracking expanding bottom edge
            if (isMorphing && bottomP < 0.99f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .graphicsLayer {
                            translationY = (curB - with(density) { 3.dp.toPx() }).coerceIn(0f, fullH)
                            alpha = ((1f - bottomP) * 0.85f).coerceIn(0f, 0.85f)
                        }
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color(0xFF4C9AFF), Color(0xFF93C5FD), Color(0xFF4C9AFF), Color.Transparent)
                            )
                        )
                )
            }

            GlassToastHost(
                message = model.toastMessage,
                backdrop = callBgBackdrop,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = 128.dp)
            )
        }
    }
}

@Composable
private fun CallPosterBackdrop(
    posterUri: String?,
    isVideo: Boolean,
    brightnessPct: Int,
    morphProgress: Float,
    animateKenBurns: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Only animate Ken Burns on the visible layer — NEVER inside layerBackdrop!
    val kbScale: Float
    val kbShiftY: Float
    if (animateKenBurns) {
        val inf = rememberInfiniteTransition(label = "posterKenBurns")
        val kbT by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(7500, easing = EaseInOutSine), RepeatMode.Reverse),
            label = "kbT"
        )
        val morphScale = 1.035f - 0.035f * morphProgress.coerceIn(0f, 1f)
        kbScale = (1.02f + 0.09f * kbT) * morphScale
        kbShiftY = -18f + 36f * kbT
    } else {
        kbScale = 1.04f
        kbShiftY = 0f
    }

    val bScale = (brightnessPct / 100f).coerceIn(0.4f, 1.8f)
    val lift = if (brightnessPct > 100) (brightnessPct - 100) * 0.65f else 0f
    val colorFilter = remember(brightnessPct) {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    bScale, 0f, 0f, 0f, lift,
                    0f, bScale, 0f, 0f, lift,
                    0f, 0f, bScale, 0f, lift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    Box(modifier = modifier.background(Color(0xFF0A0D13))) {
        val mediaModifier = Modifier
            .fillMaxSize()
            .then(
                if (animateKenBurns) {
                    Modifier.graphicsLayer {
                        scaleX = kbScale
                        scaleY = kbScale
                        translationY = kbShiftY
                    }
                } else Modifier
            )

        if (!posterUri.isNullOrBlank()) {
            if (isVideo) {
                var vvRef by remember { mutableStateOf<VideoView?>(null) }
                DisposableEffect(lifecycleOwner, posterUri) {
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
                    modifier = mediaModifier,
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setOnPreparedListener { mp -> mp.isLooping = true; mp.setVolume(0f, 0f); start() }
                            setOnErrorListener { _, _, _ -> true }
                            vvRef = this
                        }
                    },
                    update = { vv ->
                        vvRef = vv
                        if (vv.tag != posterUri) {
                            vv.tag = posterUri
                            runCatching { vv.setVideoURI(Uri.parse(posterUri)) }
                        }
                    }
                )
            } else {
                var bitmap by remember(posterUri) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(posterUri) {
                    bitmap = ImageLoader.loadDownsampled(context, posterUri, 1280)
                }
                val bmp = bitmap
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = mediaModifier
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.caller_poster),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = mediaModifier
                    )
                }
            }
        } else {
            Image(
                painter = painterResource(R.drawable.caller_poster),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = mediaModifier
            )
        }

        // Exact original bg_poster_scrim.xml gradient (#94000000 -> #08000000 -> #AD000000)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x94000000), Color(0x08000000), Color(0xAD000000))
                    )
                )
        )
    }
}

@Composable
private fun OriginalStatusGlassPill(
    mode: CallScreenMode,
    elapsedSeconds: Long,
    isMuted: Boolean,
    isOnHold: Boolean,
    isRecording: Boolean,
    backdrop: Backdrop
) {
    val label = when {
        mode == CallScreenMode.INCOMING -> "Incoming Call • HD"
        mode == CallScreenMode.OUTGOING -> "Calling…"
        isOnHold -> "On Hold"
        isRecording -> "REC • ${DialerFormatter.formatDuration(elapsedSeconds)}"
        isMuted -> "Muted • ${DialerFormatter.formatDuration(elapsedSeconds)}"
        else -> DialerFormatter.formatDuration(elapsedSeconds)
    }
    val tintColor = when {
        isOnHold -> Color(0x5CFF9F0A)
        isMuted || isRecording -> Color(0x57FF453A)
        mode == CallScreenMode.ACTIVE -> Color(0x3D30D158)
        else -> Color.Unspecified
    }
    val pulse = rememberInfiniteTransition(label = "statusPulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "statusDotAlpha"
    )

    Row(
        modifier = Modifier
            .height(34.dp)
            .liquidGlassCallSurface(
                backdrop = backdrop,
                shape = Capsule(),
                tintColor = tintColor,
                surfaceColor = Color(0x280D131F),
                blurRadius = 8.dp,
                lensHeight = 9.dp,
                lensAmount = 14.dp,
                shadowRadius = 8.dp
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (mode == CallScreenMode.ACTIVE) {
            val paused = isMuted || isOnHold
            Row(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .height(14.dp)
                    .alpha(if (paused) 0.28f else 1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(6f, 12f, 8f, 10f).forEachIndexed { idx, peak ->
                    val h by pulse.animateFloat(
                        initialValue = 4f,
                        targetValue = peak,
                        animationSpec = infiniteRepeatable(tween(420 + idx * 110), RepeatMode.Reverse),
                        label = "wb_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height((if (paused) peak * 0.6f else h).dp)
                            .clip(Capsule())
                            .background(Color.White)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(7.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(Color(0xFF30D158))
            )
        }
        Text(
            text = label,
            color = Color(0xF2FFFFFF),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp
        )
    }
}

@Composable
private fun OriginalIncomingPill(
    iconRes: Int,
    label: String,
    active: Boolean,
    activeTint: Color = Color(0xFF0A84FF),
    backdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val highlight = remember(scope) { InteractiveHighlight(scope) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "incomingPillScale"
    )
    Row(
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlassCallSurface(
                backdrop = backdrop,
                shape = Capsule(),
                tintColor = if (active) activeTint.copy(alpha = 0.48f) else Color.Unspecified,
                surfaceColor = Color(0x280E1522),
                blurRadius = 8.dp,
                lensHeight = 10.dp,
                lensAmount = 16.dp,
                shadowRadius = 8.dp
            )
            .then(highlight.modifier)
            .then(highlight.gestureModifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun OriginalDockCircleButton(
    iconRes: Int,
    contentDescription: String,
    active: Boolean,
    iconRotation: Float = 0f,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "dockCircleScale"
    )
    Box(
        modifier = Modifier
            .size(58.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (active) Color.White else Color(0x24FFFFFF))
            .then(if (!active) Modifier.border(0.75.dp, Color(0x38FFFFFF), CircleShape) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (active) Color(0xFF0E1626) else Color.White,
            modifier = Modifier.size(24.dp).rotate(iconRotation)
        )
    }
}

@Composable
private fun OriginalDockSheetButton(
    iconRes: Int,
    label: String,
    active: Boolean,
    activeBg: Color = Color.White,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (active) activeBg else Color(0x28FFFFFF)
    val fg = if (active && activeBg == Color.White) Color(0xFF0E1626) else Color.White
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "sheetBtnScale"
    )
    Column(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.36f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(bg)
                .then(if (!active) Modifier.border(0.85.dp, Color(0x4AFFFFFF), CircleShape) else Modifier)
                .clickable(
                    enabled = enabled,
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(label, color = Color(0xE6FFFFFF), fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
fun SlideToAnswerTrack(
    backdrop: Backdrop,
    onAnswered: () -> Unit,
    modifier: Modifier = Modifier,
    promptLabel: String = "Slide to answer"
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var dragPx by remember { mutableFloatStateOf(0f) }
    var triggeredHaptic by remember { mutableStateOf(false) }

    val animInf = rememberInfiniteTransition(label = "slideAlive")
    val sonar1 by animInf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1550, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "sonar1"
    )
    val sonar2 by animInf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1550, delayMillis = 775, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "sonar2"
    )
    val chevronPhase by animInf.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "chevronPhase"
    )
    val thumbBreath by animInf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "thumbBreath"
    )

    val cleanLabel = promptLabel.replace("›", "").trim()

    BoxWithConstraints(
        modifier = modifier
            .height(78.dp)
            .liquidGlassCallSurface(
                backdrop = backdrop,
                shape = Capsule(),
                tintColor = Color(0x3230D158),
                surfaceColor = Color(0x2F0D1B14),
                blurRadius = 9.dp,
                lensHeight = 14.dp,
                lensAmount = 20.dp,
                shadowRadius = 14.dp
            )
            .padding(7.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val thumbPx = with(density) { 64.dp.toPx() }
        val maxPx = (constraints.maxWidth.toFloat() - thumbPx).coerceAtLeast(1f)
        val animatedDrag by animateFloatAsState(
            targetValue = dragPx,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.70f),
            label = "slideAnswer"
        )
        val progress = (animatedDrag / maxPx).coerceIn(0f, 1f)
        val textFade = (1f - progress * 1.45f).coerceIn(0f, 1f)

        // Progressive emerald fill trail behind sliding thumb
        if (progress > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = (progress * 0.85f + 0.15f).coerceIn(0.15f, 1f))
                    .height(64.dp)
                    .clip(Capsule())
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0x5230D158), Color(0x1830D158))
                        )
                    )
            )
        }

        // Animated label + sequential glowing chevrons › › ›
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 60.dp, end = 12.dp)
                .graphicsLayer { alpha = textFade },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = cleanLabel,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.35.sp,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1
            )
            Spacer(Modifier.width(5.dp))
            repeat(3) { idx ->
                val dist = kotlin.math.abs(chevronPhase - idx).coerceAtMost(3f - kotlin.math.abs(chevronPhase - idx))
                val cAlpha = (1f - dist * 0.65f).coerceIn(0.28f, 1f)
                Text(
                    text = "›",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF9EF7B6).copy(alpha = cAlpha),
                    modifier = Modifier.padding(horizontal = 0.5.dp)
                )
            }
        }

        // Dual expanding sonar rings behind emerald answer thumb while idle
        if (progress < 0.08f) {
            listOf(sonar1, sonar2).forEach { ring ->
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .graphicsLayer {
                            val s = 1f + ring * 0.52f
                            scaleX = s
                            scaleY = s
                            alpha = (1f - ring) * 0.52f
                        }
                        .border(1.8.dp, Color(0xFF4BE879), CircleShape)
                )
            }
        }

        // Breathing emerald answer orb thumb
        val thumbScale = if (dragPx > 1f) 1.07f else 1f + thumbBreath * 0.035f
        val nudgeX = if (dragPx <= 1f) thumbBreath * with(density) { 4.dp.toPx() } else 0f
        Box(
            modifier = Modifier
                .offset { IntOffset((animatedDrag + nudgeX).roundToInt(), 0) }
                .size(64.dp)
                .graphicsLayer {
                    scaleX = thumbScale
                    scaleY = thumbScale
                }
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF45F278), Color(0xFF1AA345))))
                .border(1.5.dp, Color(0xB3FFFFFF), CircleShape)
                .pointerInput(maxPx) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragPx >= maxPx * 0.72f) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onAnswered()
                            } else {
                                dragPx = 0f
                                triggeredHaptic = false
                            }
                        },
                        onDragCancel = {
                            dragPx = 0f
                            triggeredHaptic = false
                        },
                        onHorizontalDrag = { _, delta ->
                            dragPx = (dragPx + delta).coerceIn(0f, maxPx)
                            if (dragPx >= maxPx * 0.72f && !triggeredHaptic) {
                                triggeredHaptic = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    )
                }
                .semantics { contentDescription = promptLabel },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_call_accept),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .size(27.dp)
                    .graphicsLayer {
                        rotationZ = if (dragPx <= 1f) kotlin.math.sin(thumbBreath * Math.PI.toFloat()) * 10f else progress * -12f
                    }
            )
        }
    }
}
