package com.my.dialer.ui.screens

import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.ImageLoader
import com.my.dialer.telecom.CallMotionTokens
import com.my.dialer.ui.components.PrismToastHost
import com.my.dialer.ui.theme.PrismGlassStyles.prismGlassCallSurface
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

enum class CallScreenMode { INCOMING, OUTGOING, ACTIVE }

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

private class PrismMorphClipShape : Shape {
    private var l = 0f; private var t = 0f; private var r = 1f; private var b = 1f; private var rad = 0f
    fun update(left: Float, top: Float, right: Float, bottom: Float, radius: Float) {
        l = left; t = top; r = right; b = bottom; rad = radius
    }
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cl = l.coerceIn(0f, (size.width - 1f).coerceAtLeast(0f))
        val ct = t.coerceIn(0f, (size.height - 1f).coerceAtLeast(0f))
        val cr = r.coerceIn(cl + 1f, size.width.coerceAtLeast(cl + 1f))
        val cb = b.coerceIn(ct + 1f, size.height.coerceAtLeast(ct + 1f))
        return Outline.Rounded(RoundRect(cl, ct, cr, cb, CornerRadius(rad.coerceAtLeast(0f), rad.coerceAtLeast(0f))))
    }
}

/**
 * Exact NewProject20.zip Incoming & Active Call UI layout powered by styropyr0/PrismalAGSL:
 *  - Decoupled static GPU-cached prismalGlassLayer (zero 120Hz blur re-rasterization!)
 *  - Working Animatable Popup <-> Fullscreen shared-geometry morph
 *  - Full sonar pulse rings, sequential chevrons, breathing orbs, staggered entrance, and live equalizer
 */
@Composable
fun PrismCallScreen(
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
    onCollapseAnimationFinished: () -> Unit = {},
    onPopupTakeoverReady: () -> Unit = {}
) {
    val callBgBackdrop = rememberPrismalGlassLayer()
    val density = LocalDensity.current

    var showQuickReplies by remember { mutableStateOf(false) }
    var showExpandSheet by remember { mutableStateOf(false) }
    var showKeypadInSheet by remember { mutableStateOf(false) }
    var isVideoMode by remember { mutableStateOf(false) }
    var dtmfBuffer by remember { mutableStateOf("") }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }

    val morphAnim = remember { Animatable(if (model.isFromPopup) 0f else 1f) }
    var entranceReady by remember { mutableStateOf(model.isFromPopup) }
    val statusE by animateFloatAsState(if (entranceReady) 1f else 0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), label = "stE")
    val nameE by animateFloatAsState(if (entranceReady) 1f else 0f, tween(420, delayMillis = 55, easing = FastOutSlowInEasing), label = "nmE")
    val utilE by animateFloatAsState(if (entranceReady) 1f else 0f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow), label = "utE")
    val actE by animateFloatAsState(if (entranceReady) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow), label = "acE")

    LaunchedEffect(model.isFromPopup) {
        if (model.isFromPopup) {
            morphAnim.snapTo(0f)
            onPopupTakeoverReady()
            morphAnim.animateTo(1f, spring(dampingRatio = 0.84f, stiffness = 240f))
            entranceReady = true
        } else {
            delay(35L)
            entranceReady = true
        }
    }
    LaunchedEffect(model.isCollapsingToPopup) {
        if (model.isCollapsingToPopup) {
            morphAnim.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
            onCollapseAnimationFinished()
        }
    }
    LaunchedEffect(model.mode, model.callStartMs, model.onHold) {
        if (model.mode == CallScreenMode.ACTIVE && !model.onHold) {
            while (true) {
                val base = if (model.callStartMs > 0L) model.callStartMs else System.currentTimeMillis()
                elapsedSeconds = ((System.currentTimeMillis() - base) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    val p = if (model.isFromPopup || model.isCollapsingToPopup) morphAnim.value.coerceIn(0f, 1f) else 1f

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val fullW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val fullH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val topBase = with(density) { 46.dp.toPx() }
        val startRect = model.popupStartRect ?: RectF(with(density) { 14.dp.toPx() }, topBase, fullW - with(density) { 14.dp.toPx() }, topBase + with(density) { 122.dp.toPx() })
        val bottomE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.0f, 0.56f))
        val horizE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.04f, 0.62f))
        val topE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.22f, 0.80f))
        val radE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.28f, 0.90f))
        val curL = startRect.left * (1f - horizE)
        val curR = startRect.right + (fullW - startRect.right) * horizE
        val curT = startRect.top * (1f - topE)
        val curB = startRect.bottom + (fullH - startRect.bottom) * bottomE
        val curRad = with(density) { CallMotionTokens.POPUP_CORNER_DP.dp.toPx() } * (1f - radE)
        val isMorphing = p < 0.995f
        val clipShape = remember { PrismMorphClipShape() }
        if (isMorphing) clipShape.update(curL, curT, curR, curB, curRad)

        if (isMorphing) {
            Box(Modifier.fillMaxSize().background(Color(0xFF06070B).copy(alpha = (p * 0.8f).coerceIn(0f, 0.8f))))
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isMorphing) Modifier.graphicsLayer { clip = true; shape = clipShape } else Modifier)
                .background(Color(0xFF06070B))
        ) {
            // Static cached layer for PrismalAGSL shaders
            PrismPosterLayer(
                posterUri = model.customBgUri ?: model.photoUri,
                isVideo = false,
                brightnessPct = model.bgBrightnessPct,
                animateKenBurns = false,
                modifier = Modifier.fillMaxSize().prismalGlassLayer(callBgBackdrop)
            )
            // Visible hardware-animated Ken Burns poster layer
            PrismPosterLayer(
                posterUri = model.customBgUri ?: model.photoUri,
                isVideo = model.customBgUri != null && model.customBgIsVideo,
                brightnessPct = model.bgBrightnessPct,
                animateKenBurns = true,
                modifier = Modifier.fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp)
                    .padding(top = 24.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header (exact NewProject20 layout)
                val hdrP = if (isMorphing) CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.12f, 0.74f)) else nameE
                Box(modifier = Modifier.graphicsLayer {
                    val v = if (isMorphing) hdrP else statusE
                    alpha = v.coerceIn(0f, 1f); translationY = -with(density) { 20.dp.toPx() } * (1f - v)
                    scaleX = 0.88f + 0.12f * v; scaleY = 0.88f + 0.12f * v
                }) {
                    PrismCallStatusPill(model.mode, elapsedSeconds, model.mutedOn, model.onHold, model.isRecording, callBgBackdrop)
                }
                Spacer(Modifier.height(12.dp))
                val title = model.displayName()
                Text(
                    text = title,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = when { title.length > 18 -> 34.sp; title.length > 12 -> 42.sp; else -> 50.sp },
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1.6).sp,
                        lineHeight = when { title.length > 18 -> 34.sp; title.length > 12 -> 40.sp; else -> 46.sp },
                        shadow = Shadow(Color(0x99000000), Offset(0f, 4f), 22f)
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        alpha = hdrP.coerceIn(0f, 1f); translationY = -with(density) { 14.dp.toPx() } * (1f - hdrP)
                    }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (model.phone.isNotBlank()) "${DialerFormatter.formatForDisplay(model.phone)} • Mobile" else "Mobile • HD Voice",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp, shadow = Shadow(Color(0x77000000), Offset(0f, 2f), 10f)),
                    color = Color(0xC7FFFFFF),
                    modifier = Modifier.graphicsLayer { alpha = hdrP.coerceIn(0f, 1f) }
                )

                Spacer(Modifier.weight(1f))

                // Bottom Controls (exact NewProject20 layout)
                val uP = if (isMorphing) hdrP else utilE
                val aP = if (isMorphing) hdrP else actE
                AnimatedContent(
                    targetState = model.mode,
                    transitionSpec = {
                        (fadeIn(tween(240)) + scaleIn(spring(dampingRatio = 0.72f), initialScale = 0.93f)) togetherWith fadeOut(tween(170))
                    },
                    label = "prismCallMode"
                ) { mode ->
                    if (mode == CallScreenMode.INCOMING) {
                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            AnimatedVisibility(
                                visible = showQuickReplies,
                                enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.72f)) { it / 3 },
                                exit = fadeOut(tween(140)) + slideOutVertically { it / 3 }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 14.dp)
                                        .prismGlassCallSurface(callBgBackdrop, PrismalRoundedRectangle(28.dp), chromaticAberration = 0.55f)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("QUICK REPLY", style = MaterialTheme.typography.labelSmall, color = Color(0x99FFFFFF), modifier = Modifier.padding(start = 6.dp))
                                    model.quickReplies.take(3).forEach { reply ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(Color(0x26FFFFFF))
                                                .border(0.8.dp, Color(0x42FFFFFF), RoundedCornerShape(16.dp))
                                                .clickable { showQuickReplies = false; onSendQuickReply(reply) }
                                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                        ) { Text(reply, color = Color.White, fontSize = 14.sp) }
                                    }
                                }
                            }
                            // Remind / Message / Silence
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp)
                                    .graphicsLayer { alpha = uP.coerceIn(0f, 1f); translationY = with(density) { 24.dp.toPx() } * (1f - uP) },
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PrismIncomingPill(R.drawable.ic_bell, "Remind", false, callBgBackdrop, onRemind, Modifier.weight(1f))
                                PrismIncomingPill(R.drawable.ic_message, "Message", showQuickReplies, callBgBackdrop, { showQuickReplies = !showQuickReplies }, Modifier.weight(1f))
                                PrismIncomingPill(R.drawable.ic_silence, if (model.isSilenced) "Silenced" else "Silence", model.isSilenced, callBgBackdrop, onSilence, Modifier.weight(1f), Color(0xFFFF9F0A))
                            }
                            // 78dp Decline Orb + Slide-to-Answer Track
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(82.dp)
                                    .graphicsLayer { alpha = aP.coerceIn(0f, 1f); translationY = with(density) { 34.dp.toPx() } * (1f - aP) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                val decInt = remember { MutableInteractionSource() }
                                val decPressed by decInt.collectIsPressedAsState()
                                val decScale by animateFloatAsState(if (decPressed) 1.06f else 1f, spring(dampingRatio = 0.6f), label = "pdScale")
                                val inf = rememberInfiniteTransition(label = "pDecInf")
                                val ring by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1550, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "pDecRing")
                                Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(78.dp).graphicsLayer { val s = 1f + ring * 0.28f; scaleX = s; scaleY = s; alpha = (1f - ring) * 0.45f }.border(1.5.dp, Color(0xFFFF453A), CircleShape))
                                    Box(
                                        modifier = Modifier
                                            .size(78.dp)
                                            .graphicsLayer { scaleX = decScale; scaleY = decScale }
                                            .prismGlassCallSurface(callBgBackdrop, PrismalCapsule(), tint = Color(0x99FF3B30), surfaceColor = Color(0x38FF3B30))
                                            .clickable(interactionSource = decInt, indication = null, onClick = onDeclineOrEnd)
                                            .semantics { contentDescription = "Decline call" },
                                        contentAlignment = Alignment.Center
                                    ) { Icon(painterResource(R.drawable.ic_call_decline), null, tint = Color.White, modifier = Modifier.size(30.dp)) }
                                }
                                PrismSlideToAnswerTrack(callBgBackdrop, onAnswer, Modifier.weight(1f))
                            }
                        }
                    } else {
                        // Active Call: Exact 3x2 Expandable Sheet + 84dp 4-Button Capsule Dock (Speaker, Mute, More ↑, End Call)
                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            AnimatedVisibility(
                                visible = showExpandSheet,
                                enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.72f)) { it / 3 },
                                exit = fadeOut(tween(140)) + slideOutVertically { it / 3 }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 14.dp)
                                        .prismGlassCallSurface(callBgBackdrop, PrismalRoundedRectangle(32.dp), surfaceColor = Color(0x52121528))
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(Modifier.width(38.dp).height(4.dp).clip(CircleShape).background(Color(0x66FFFFFF)))
                                    Spacer(Modifier.height(16.dp))
                                    if (!showKeypadInSheet) {
                                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                            Row(Modifier.fillMaxWidth()) {
                                                PrismSheetBtn(R.drawable.ic_record, if (model.isRecording) "Stop" else "Record", model.isRecording, Color(0xFFFF453A), mode == CallScreenMode.ACTIVE, onToggleRecord, Modifier.weight(1f))
                                                PrismSheetBtn(R.drawable.ic_bluetooth, "Bluetooth", model.bluetoothOn, Color.White, model.bluetoothAvailable || model.bluetoothOn, onToggleBluetooth, Modifier.weight(1f))
                                                PrismSheetBtn(R.drawable.ic_add_call, "Add Call", false, Color.White, mode == CallScreenMode.ACTIVE, onAddCall, Modifier.weight(1f))
                                            }
                                            Row(Modifier.fillMaxWidth()) {
                                                PrismSheetBtn(R.drawable.ic_video, "Video", isVideoMode, Color(0xFFAF52DE), true, { isVideoMode = !isVideoMode }, Modifier.weight(1f))
                                                PrismSheetBtn(R.drawable.ic_hold, if (model.onHold) "Resume" else "Hold", model.onHold, Color(0xFFFF9F0A), mode == CallScreenMode.ACTIVE, onToggleHold, Modifier.weight(1f))
                                                PrismSheetBtn(R.drawable.ic_keypad, "Keypad", false, Color.White, true, { showKeypadInSheet = true }, Modifier.weight(1f))
                                            }
                                        }
                                    } else {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text("‹ Back", color = Color(0xCCFFFFFF), fontSize = 14.sp, modifier = Modifier.clickable { showKeypadInSheet = false })
                                                Text(dtmfBuffer, color = Color.White, fontSize = 22.sp, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f))
                                                Icon(painterResource(R.drawable.ic_backspace), "Delete", tint = Color.White, modifier = Modifier.size(28.dp).clickable { if (dtmfBuffer.isNotEmpty()) dtmfBuffer = dtmfBuffer.dropLast(1) }.padding(4.dp))
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("*", "0", "#")).forEach { row ->
                                                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                                    row.forEach { d ->
                                                        Box(
                                                            modifier = Modifier.size(56.dp).clip(CircleShape).background(Color(0x28FFFFFF)).border(0.8.dp, Color(0x42FFFFFF), CircleShape)
                                                                .clickable { dtmfBuffer += d; onDtmfDigit(d.first()) },
                                                            contentAlignment = Alignment.Center
                                                        ) { Text(d, fontSize = 22.sp, color = Color.White) }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            val moreRot by animateFloatAsState(if (showExpandSheet) 180f else 0f, spring(dampingRatio = 0.7f), label = "pMoreRot")
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(84.dp)
                                    .graphicsLayer { alpha = aP.coerceIn(0f, 1f); translationY = with(density) { 28.dp.toPx() } * (1f - aP) }
                                    .prismGlassCallSurface(
                                        backdrop = callBgBackdrop,
                                        shape = PrismalCapsule(),
                                        tint = if (model.speakerOn) Color(0x380A84FF) else Color.Unspecified,
                                        surfaceColor = Color(0x4D111428),
                                        chromaticAberration = 0.65f
                                    )
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                                    PrismDockCircle(R.drawable.ic_speaker, "Speaker", model.speakerOn, 0f, onToggleSpeaker)
                                    PrismDockCircle(R.drawable.ic_mic_off, "Mute", model.mutedOn, 0f, onToggleMute)
                                    PrismDockCircle(R.drawable.ic_more_up, "More", showExpandSheet, moreRot) { showExpandSheet = !showExpandSheet; if (!showExpandSheet) showKeypadInSheet = false }
                                    Box(
                                        modifier = Modifier.size(58.dp).clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(Color(0xFFFF5449), Color(0xFFD9261C))))
                                            .border(0.9.dp, Color(0x66FFFFFF), CircleShape)
                                            .clickable(onClick = onDeclineOrEnd),
                                        contentAlignment = Alignment.Center
                                    ) { Icon(painterResource(R.drawable.ic_call_decline), "End", tint = Color.White, modifier = Modifier.size(26.dp)) }
                                }
                            }
                        }
                    }
                }
            }

            PrismToastHost(
                message = model.toastMessage,
                backdrop = callBgBackdrop,
                modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom = 128.dp)
            )
        }
    }
}

@Composable
private fun PrismPosterLayer(posterUri: String?, isVideo: Boolean, brightnessPct: Int, animateKenBurns: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val kbScale: Float; val kbShiftY: Float
    if (animateKenBurns) {
        val inf = rememberInfiniteTransition(label = "pKb")
        val kbT by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(7500, easing = EaseInOutSine), RepeatMode.Reverse), label = "pKbT")
        kbScale = 1.02f + 0.09f * kbT; kbShiftY = -18f + 36f * kbT
    } else { kbScale = 1.04f; kbShiftY = 0f }
    val bScale = (brightnessPct / 100f).coerceIn(0.4f, 1.8f)
    val lift = if (brightnessPct > 100) (brightnessPct - 100) * 0.65f else 0f
    val filter = remember(brightnessPct) { ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(bScale, 0f, 0f, 0f, lift, 0f, bScale, 0f, 0f, lift, 0f, 0f, bScale, 0f, lift, 0f, 0f, 0f, 1f, 0f))) }

    Box(modifier.background(Color(0xFF06070B))) {
        val mediaMod = Modifier.fillMaxSize().then(if (animateKenBurns) Modifier.graphicsLayer { scaleX = kbScale; scaleY = kbScale; translationY = kbShiftY } else Modifier)
        if (!posterUri.isNullOrBlank() && isVideo) {
            var vvRef by remember { mutableStateOf<VideoView?>(null) }
            DisposableEffect(lifecycleOwner, posterUri) {
                val obs = LifecycleEventObserver { _, e -> when (e) { Lifecycle.Event.ON_RESUME -> runCatching { vvRef?.start() }; Lifecycle.Event.ON_PAUSE -> runCatching { vvRef?.pause() }; Lifecycle.Event.ON_DESTROY -> runCatching { vvRef?.stopPlayback() }; else -> Unit } }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs); runCatching { vvRef?.stopPlayback() }; vvRef = null }
            }
            AndroidView(modifier = mediaMod, factory = { ctx -> VideoView(ctx).apply { setOnPreparedListener { mp -> mp.isLooping = true; mp.setVolume(0f, 0f); start() }; setOnErrorListener { _, _, _ -> true }; vvRef = this } }, update = { vv -> vvRef = vv; if (vv.tag != posterUri) { vv.tag = posterUri; runCatching { vv.setVideoURI(Uri.parse(posterUri)) } } })
        } else {
            var bmp by remember(posterUri) { mutableStateOf<Bitmap?>(null) }
            LaunchedEffect(posterUri) { if (!posterUri.isNullOrBlank()) bmp = ImageLoader.loadDownsampled(context, posterUri, 1280) }
            val loaded = bmp
            if (loaded != null && !loaded.isRecycled) Image(loaded.asImageBitmap(), null, contentScale = ContentScale.Crop, colorFilter = filter, modifier = mediaMod)
            else Image(painterResource(R.drawable.caller_poster), null, contentScale = ContentScale.Crop, colorFilter = filter, modifier = mediaMod)
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x94000000), Color(0x08000000), Color(0xAD000000)))))
    }
}

@Composable
private fun PrismCallStatusPill(mode: CallScreenMode, elapsedSeconds: Long, isMuted: Boolean, isOnHold: Boolean, isRecording: Boolean, backdrop: PrismalBackdrop) {
    val label = when {
        mode == CallScreenMode.INCOMING -> "Incoming Call • HD"
        mode == CallScreenMode.OUTGOING -> "Calling…"
        isOnHold -> "On Hold"
        isRecording -> "REC • ${DialerFormatter.formatDuration(elapsedSeconds)}"
        isMuted -> "Muted • ${DialerFormatter.formatDuration(elapsedSeconds)}"
        else -> DialerFormatter.formatDuration(elapsedSeconds)
    }
    val tint = when { isOnHold -> Color(0x5CFF9F0A); isMuted || isRecording -> Color(0x57FF453A); mode == CallScreenMode.ACTIVE -> Color(0x3D16E096); else -> Color.Unspecified }
    val pulse = rememberInfiniteTransition(label = "pSt")
    val dotA by pulse.animateFloat(0.25f, 1f, infiniteRepeatable(tween(750), RepeatMode.Reverse), label = "pDot")
    Row(
        modifier = Modifier.height(34.dp).prismGlassCallSurface(backdrop, PrismalCapsule(), tint = tint, surfaceColor = Color(0x280D1020), blurRadius = 8.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (mode == CallScreenMode.ACTIVE) {
            Row(Modifier.padding(end = 8.dp).height(14.dp).alpha(if (isMuted || isOnHold) 0.3f else 1f), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(6f, 12f, 8f, 10f).forEachIndexed { i, peak ->
                    val h by pulse.animateFloat(4f, peak, infiniteRepeatable(tween(420 + i * 110), RepeatMode.Reverse), label = "pwb$i")
                    Box(Modifier.width(2.5.dp).height(h.dp).clip(CircleShape).background(Color.White))
                }
            }
        } else {
            Box(Modifier.padding(end = 8.dp).size(7.dp).alpha(dotA).clip(CircleShape).background(Color(0xFF16E096)))
        }
        Text(label, color = Color(0xF2FFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PrismIncomingPill(iconRes: Int, label: String, active: Boolean, backdrop: PrismalBackdrop, onClick: () -> Unit, modifier: Modifier = Modifier, activeTint: Color = Color(0xFFA86BFF)) {
    val int = remember { MutableInteractionSource() }
    val pressed by int.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 1.05f else 1f, spring(dampingRatio = 0.62f), label = "pPillS")
    Row(
        modifier = modifier.height(44.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .prismGlassCallSurface(backdrop, PrismalCapsule(), tint = if (active) activeTint.copy(alpha = 0.50f) else Color.Unspecified, surfaceColor = Color(0x280E1222), blurRadius = 8.dp)
            .clickable(interactionSource = int, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(iconRes), null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun PrismDockCircle(iconRes: Int, desc: String, active: Boolean, iconRot: Float, onClick: () -> Unit) {
    val int = remember { MutableInteractionSource() }
    val pressed by int.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, spring(dampingRatio = 0.6f), label = "pDockS")
    Box(
        modifier = Modifier.size(58.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
            .background(if (active) Color.White else Color(0x26FFFFFF))
            .then(if (!active) Modifier.border(0.85.dp, Color(0x45FFFFFF), CircleShape) else Modifier)
            .clickable(interactionSource = int, indication = null, onClick = onClick)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center
    ) { Icon(painterResource(iconRes), null, tint = if (active) Color(0xFF0E1224) else Color.White, modifier = Modifier.size(24.dp).rotate(iconRot)) }
}

@Composable
private fun PrismSheetBtn(iconRes: Int, label: String, active: Boolean, activeBg: Color, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val fg = if (active && activeBg == Color.White) Color(0xFF0E1224) else Color.White
    Column(modifier.alpha(if (enabled) 1f else 0.36f), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(58.dp).clip(CircleShape).background(if (active) activeBg else Color(0x28FFFFFF))
                .then(if (!active) Modifier.border(0.85.dp, Color(0x48FFFFFF), CircleShape) else Modifier)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Icon(painterResource(iconRes), label, tint = fg, modifier = Modifier.size(24.dp)) }
        Spacer(Modifier.height(7.dp))
        Text(label, color = Color(0xE6FFFFFF), fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
fun PrismSlideToAnswerTrack(backdrop: PrismalBackdrop, onAnswered: () -> Unit, modifier: Modifier = Modifier, promptLabel: String = "Slide to answer") {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var dragPx by remember { mutableFloatStateOf(0f) }
    var triggered by remember { mutableStateOf(false) }
    val inf = rememberInfiniteTransition(label = "pSlide")
    val sonar1 by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1550, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "ps1")
    val sonar2 by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1550, delayMillis = 775, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "ps2")
    val chev by inf.animateFloat(0f, 3f, infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart), label = "pch")
    val breath by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = EaseInOutSine), RepeatMode.Reverse), label = "pbr")

    BoxWithConstraints(
        modifier = modifier.height(78.dp)
            .prismGlassCallSurface(backdrop, PrismalCapsule(), tint = Color(0x3216E096), surfaceColor = Color(0x2F0D1B18), chromaticAberration = 0.65f)
            .padding(7.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val thumbPx = with(density) { 64.dp.toPx() }
        val maxPx = (constraints.maxWidth.toFloat() - thumbPx).coerceAtLeast(1f)
        val animDrag by animateFloatAsState(dragPx, spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.70f), label = "pSlDrag")
        val progress = (animDrag / maxPx).coerceIn(0f, 1f)
        Row(Modifier.fillMaxWidth().padding(start = 60.dp, end = 12.dp).graphicsLayer { alpha = (1f - progress * 1.45f).coerceIn(0f, 1f) }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text(promptLabel, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.9f), maxLines = 1)
            Spacer(Modifier.width(5.dp))
            repeat(3) { i ->
                val d = abs(chev - i).coerceAtMost(3f - abs(chev - i))
                Text("›", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6EF7C5).copy(alpha = (1f - d * 0.65f).coerceIn(0.28f, 1f)))
            }
        }
        if (progress < 0.08f) {
            listOf(sonar1, sonar2).forEach { r ->
                Box(Modifier.size(64.dp).graphicsLayer { val s = 1f + r * 0.52f; scaleX = s; scaleY = s; alpha = (1f - r) * 0.5f }.border(1.8.dp, Color(0xFF16E096), CircleShape))
            }
        }
        val nudgeX = if (dragPx <= 1f) breath * with(density) { 4.dp.toPx() } else 0f
        Box(
            modifier = Modifier.offset { IntOffset((animDrag + nudgeX).roundToInt(), 0) }.size(64.dp)
                .graphicsLayer { val s = if (dragPx > 1f) 1.07f else 1f + breath * 0.035f; scaleX = s; scaleY = s }
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF28F5A6), Color(0xFF059E6E))))
                .border(1.5.dp, Color(0xB3FFFFFF), CircleShape)
                .pointerInput(maxPx) {
                    detectHorizontalDragGestures(
                        onDragEnd = { if (dragPx >= maxPx * 0.72f) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onAnswered() } else { dragPx = 0f; triggered = false } },
                        onDragCancel = { dragPx = 0f; triggered = false },
                        onHorizontalDrag = { _, d -> dragPx = (dragPx + d).coerceIn(0f, maxPx); if (dragPx >= maxPx * 0.72f && !triggered) { triggered = true; haptic.performHapticFeedback(HapticFeedbackType.LongPress) } }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(R.drawable.ic_call_accept), null, tint = Color.White, modifier = Modifier.size(27.dp).graphicsLayer { rotationZ = if (dragPx <= 1f) sin(breath * Math.PI.toFloat()) * 10f else progress * -12f })
        }
    }
}
