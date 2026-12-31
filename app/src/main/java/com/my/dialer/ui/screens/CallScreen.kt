package com.my.dialer.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.ImageLoader
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.GlassToastHost
import com.my.dialer.ui.theme.DialerGlassStyles
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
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
    val toastMessage: String?
) {
    fun displayName(): String = if (name.isNotBlank() && name != phone) name else {
        if (phone.isNotBlank()) DialerFormatter.formatForDisplay(phone) else "Unknown Caller"
    }
    fun initial(): String = displayName().trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
}

/**
 * Unified flagship Liquid Glass Call Screen covering:
 * - Incoming Call (slide-to-answer track with haptic threshold, Decline, Remind alarm, Quick-Reply sheet, Silence)
 * - Outgoing Call (pulsing dialing indicator, Speaker, Mute, Keypad, End Call)
 * - Active Call (live chronometer, waveform bars, Mute, Keypad with real DTMF, Speaker, Bluetooth, Hold, Record, Add Call, End Call)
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
    onBackCollapse: () -> Unit
) {
    val hazeState = rememberHazeState()
    var showQuickReplies by remember { mutableStateOf(false) }
    var showDtmfSheet by remember { mutableStateOf(false) }
    var dtmfBuffer by remember { mutableStateOf("") }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }

    LaunchedEffect(model.mode, model.callStartMs, model.onHold) {
        if (model.mode == CallScreenMode.ACTIVE && !model.onHold) {
            while (true) {
                val base = if (model.callStartMs > 0L) model.callStartMs else System.currentTimeMillis()
                elapsedSeconds = ((System.currentTimeMillis() - base) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A0D13))) {
        // Background layer marked as hazeSource for real refraction across call glass pills & sheets
        CallWallpaperBackdrop(
            posterUri = model.customBgUri ?: model.photoUri,
            isVideo = model.customBgUri != null && model.customBgIsVideo,
            brightnessPct = model.bgBrightnessPct,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState, zIndex = 0f)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with subtle collapse affordance + live status pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (model.mode == CallScreenMode.INCOMING) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF))
                            .clickable(onClick = onBackCollapse)
                            .semantics { contentDescription = "Minimize to banner" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Spacer(Modifier.size(40.dp))
                }

                CallStatusGlassPill(
                    mode = model.mode,
                    elapsedSeconds = elapsedSeconds,
                    isMuted = model.mutedOn,
                    isOnHold = model.onHold,
                    isRecording = model.isRecording,
                    hazeState = hazeState
                )
                Spacer(Modifier.size(40.dp))
            }

            Spacer(Modifier.height(34.dp))

            // Caller identity hero
            GlassAvatar(
                photoUri = model.photoUri,
                initial = model.initial(),
                size = 96.dp,
                fontSizeSp = 36f,
                accentBackground = Color(0x334C9AFF),
                accentText = Color.White,
                modifier = Modifier.border(1.5.dp, Color(0x55FFFFFF), CircleShape)
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = model.displayName(),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = if (model.displayName().length > 16) 26.sp else 34.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (model.name.isNotBlank() && model.name != model.phone && model.phone.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = DialerFormatter.formatForDisplay(model.phone),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xCCF1F5F9)
                )
            }

            Spacer(Modifier.weight(1f))

            // Quick-Reply Sheet (Incoming)
            AnimatedVisibility(
                visible = showQuickReplies && model.mode == CallScreenMode.INCOMING,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .hazeGlass(
                            input = HazeInput.Sources(hazeState),
                            style = DialerGlassStyles.rememberCallOverlayGlass(Color(0x28101828), 26.dp),
                            performanceMode = HazePerformanceMode.Balanced
                        )
                        .border(0.85.dp, Color(0x47FFFFFF), RoundedCornerShape(26.dp))
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Reply & Decline",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xCCFFFFFF),
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        model.quickReplies.forEach { reply ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0x22FFFFFF))
                                    .clickable {
                                        showQuickReplies = false
                                        onSendQuickReply(reply)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Text(reply, style = MaterialTheme.typography.bodyLarge, color = Color.White)
                            }
                        }
                    }
                }
            }

            // DTMF Keypad Sheet (Active/Outgoing)
            AnimatedVisibility(
                visible = showDtmfSheet && model.mode != CallScreenMode.INCOMING,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .hazeGlass(
                            input = HazeInput.Sources(hazeState),
                            style = DialerGlassStyles.rememberCallOverlayGlass(Color(0x2E0F172A), 28.dp),
                            performanceMode = HazePerformanceMode.Balanced
                        )
                        .border(0.9.dp, Color(0x47FFFFFF), RoundedCornerShape(28.dp))
                        .padding(16.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dtmfBuffer.ifEmpty { "Keypad" },
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.StartEllipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Hide",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF60A5FA),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showDtmfSheet = false }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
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
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x26FFFFFF))
                                            .border(0.7.dp, Color(0x40FFFFFF), CircleShape)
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

            // Bottom Mode Controls
            AnimatedContent(
                targetState = model.mode,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                label = "callModeControls"
            ) { mode ->
                if (mode == CallScreenMode.INCOMING) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            CallMiniGlassButton(
                                iconRes = R.drawable.ic_bell,
                                label = "Remind",
                                active = false,
                                hazeState = hazeState,
                                onClick = onRemind
                            )
                            CallMiniGlassButton(
                                iconRes = R.drawable.ic_message,
                                label = "Message",
                                active = showQuickReplies,
                                hazeState = hazeState,
                                onClick = { showQuickReplies = !showQuickReplies }
                            )
                            CallMiniGlassButton(
                                iconRes = R.drawable.ic_silence,
                                label = if (model.isSilenced) "Silenced" else "Silence",
                                active = model.isSilenced,
                                activeColor = Color(0xFFF59E0B),
                                hazeState = hazeState,
                                onClick = onSilence
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE53935))
                                    .clickable(onClick = onDeclineOrEnd)
                                    .semantics { contentDescription = "Decline call" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_call_decline),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            SlideToAnswerTrack(
                                hazeState = hazeState,
                                onAnswered = onAnswer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    // Outgoing / Active Call Liquid Glass Dock
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(30.dp))
                                .hazeGlass(
                                    input = HazeInput.Sources(hazeState),
                                    style = DialerGlassStyles.rememberCallOverlayGlass(
                                        tintColor = when {
                                            model.onHold -> Color(0x33F59E0B)
                                            model.speakerOn -> Color(0x2B4C9AFF)
                                            else -> Color(0x1FFFFFFF)
                                        },
                                        cornerRadius = 30.dp
                                    ),
                                    performanceMode = HazePerformanceMode.Balanced
                                )
                                .border(0.9.dp, Color(0x47FFFFFF), RoundedCornerShape(30.dp))
                                .padding(vertical = 18.dp, horizontal = 12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    CallDockButton(
                                        iconRes = R.drawable.ic_mic_off,
                                        label = if (model.mutedOn) "Unmute" else "Mute",
                                        active = model.mutedOn,
                                        enabled = mode == CallScreenMode.ACTIVE,
                                        onClick = onToggleMute
                                    )
                                    CallDockButton(
                                        iconRes = R.drawable.ic_keypad,
                                        label = "Keypad",
                                        active = showDtmfSheet,
                                        enabled = true,
                                        onClick = { showDtmfSheet = !showDtmfSheet }
                                    )
                                    CallDockButton(
                                        iconRes = R.drawable.ic_speaker,
                                        label = "Speaker",
                                        active = model.speakerOn,
                                        enabled = true,
                                        onClick = onToggleSpeaker
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    CallDockButton(
                                        iconRes = R.drawable.ic_bluetooth,
                                        label = "Bluetooth",
                                        active = model.bluetoothOn,
                                        enabled = model.bluetoothAvailable || model.bluetoothOn,
                                        onClick = onToggleBluetooth
                                    )
                                    CallDockButton(
                                        iconRes = R.drawable.ic_hold,
                                        label = if (model.onHold) "Resume" else "Hold",
                                        active = model.onHold,
                                        activeColor = Color(0xFFF59E0B),
                                        enabled = mode == CallScreenMode.ACTIVE,
                                        onClick = onToggleHold
                                    )
                                    CallDockButton(
                                        iconRes = R.drawable.ic_record,
                                        label = if (model.isRecording) "Stop" else "Record",
                                        active = model.isRecording,
                                        activeColor = Color(0xFFEF4444),
                                        enabled = mode == CallScreenMode.ACTIVE,
                                        onClick = onToggleRecord
                                    )
                                    CallDockButton(
                                        iconRes = R.drawable.ic_add_call,
                                        label = "Add",
                                        active = false,
                                        enabled = mode == CallScreenMode.ACTIVE,
                                        onClick = onAddCall
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE53935))
                                .clickable(onClick = onDeclineOrEnd)
                                .semantics { contentDescription = "End call" },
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
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        GlassToastHost(
            message = model.toastMessage,
            hazeState = hazeState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 112.dp)
        )
    }
}

@Composable
private fun CallWallpaperBackdrop(
    posterUri: String?,
    isVideo: Boolean,
    brightnessPct: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val scale = (brightnessPct / 100f).coerceIn(0.4f, 1.8f)
    val lift = if (brightnessPct > 100) (brightnessPct - 100) * 0.65f else 0f
    val colorFilter = remember(brightnessPct) {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    scale, 0f, 0f, 0f, lift,
                    0f, scale, 0f, 0f, lift,
                    0f, 0f, scale, 0f, lift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
    val scrimAlpha = when {
        brightnessPct >= 150 -> 0.24f
        brightnessPct > 100 -> 0.56f - ((brightnessPct - 100) / 50f) * 0.32f
        else -> 0.56f + ((100 - brightnessPct) / 60f) * 0.30f
    }.coerceIn(0.20f, 0.88f)

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(0xFF141C2B), Color(0xFF0E141F), Color(0xFF090C12))
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0x403B82F6), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.2f),
                    radius = size.maxDimension * 0.55f
                ),
                center = Offset(size.width * 0.2f, size.height * 0.2f),
                radius = size.maxDimension * 0.55f
            )
        }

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
                bitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = scrimAlpha * 0.85f),
                            Color.Black.copy(alpha = scrimAlpha),
                            Color.Black.copy(alpha = (scrimAlpha + 0.16f).coerceAtMost(0.92f))
                        )
                    )
                )
        )
    }
}

@Composable
private fun CallStatusGlassPill(
    mode: CallScreenMode,
    elapsedSeconds: Long,
    isMuted: Boolean,
    isOnHold: Boolean,
    isRecording: Boolean,
    hazeState: HazeState
) {
    val label = when {
        mode == CallScreenMode.INCOMING -> "Incoming Call"
        mode == CallScreenMode.OUTGOING -> "Calling…"
        isOnHold -> "On Hold"
        isRecording -> "REC · ${DialerFormatter.formatDuration(elapsedSeconds)}"
        isMuted -> "Muted · ${DialerFormatter.formatDuration(elapsedSeconds)}"
        else -> DialerFormatter.formatDuration(elapsedSeconds)
    }
    val dotColor = when {
        isOnHold -> Color(0xFFF59E0B)
        isRecording || isMuted -> Color(0xFFFF5A5F)
        mode == CallScreenMode.ACTIVE -> Color(0xFF34C759)
        else -> Color(0xFF4C9AFF)
    }
    val pulseTransition = rememberInfiniteTransition(label = "callPulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dotAlpha"
    )

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .hazeGlass(
                input = HazeInput.Sources(hazeState),
                style = DialerGlassStyles.rememberCallOverlayGlass(dotColor.copy(alpha = 0.16f), 22.dp),
                performanceMode = HazePerformanceMode.Balanced
            )
            .border(0.75.dp, Color(0x47FFFFFF), RoundedCornerShape(22.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .alpha(if (mode == CallScreenMode.ACTIVE && !isOnHold && !isRecording) 1f else dotAlpha)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
            color = Color.White
        )
    }
}

@Composable
private fun CallMiniGlassButton(
    iconRes: Int,
    label: String,
    active: Boolean,
    activeColor: Color = Color(0xFF4C9AFF),
    hazeState: HazeState,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .hazeGlass(
                    input = HazeInput.Sources(hazeState),
                    style = DialerGlassStyles.rememberCallOverlayGlass(
                        if (active) activeColor.copy(alpha = 0.42f) else Color(0x22FFFFFF),
                        28.dp
                    ),
                    performanceMode = HazePerformanceMode.Balanced
                )
                .border(0.8.dp, Color(0x47FFFFFF), CircleShape)
                .clickable(onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color(0xE0FFFFFF))
    }
}

@Composable
private fun CallDockButton(
    iconRes: Int,
    label: String,
    active: Boolean,
    enabled: Boolean,
    activeColor: Color = Color.White,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "dockBtnScale"
    )
    val bg = when {
        active && activeColor == Color.White -> Color.White
        active -> activeColor
        else -> Color(0x26FFFFFF)
    }
    val fg = if (active && activeColor == Color.White) Color(0xFF0E1626) else Color.White

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.alpha(if (enabled) 1f else 0.36f)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(bg)
                .border(0.75.dp, Color(0x40FFFFFF), CircleShape)
                .clickable(
                    enabled = enabled,
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick
                )
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xE6FFFFFF),
            maxLines = 1
        )
    }
}

@Composable
fun SlideToAnswerTrack(
    hazeState: HazeState,
    onAnswered: () -> Unit,
    modifier: Modifier = Modifier,
    promptLabel: String = "Slide to answer"
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var dragPx by remember { mutableFloatStateOf(0f) }
    var triggeredHaptic by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(32.dp))
            .hazeGlass(
                input = HazeInput.Sources(hazeState),
                style = DialerGlassStyles.rememberCallOverlayGlass(Color(0x3828B450), 32.dp),
                performanceMode = HazePerformanceMode.Balanced
            )
            .border(0.9.dp, Color(0x52FFFFFF), RoundedCornerShape(32.dp))
            .padding(5.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val thumbPx = with(density) { 54.dp.toPx() }
        val maxPx = (constraints.maxWidth.toFloat() - thumbPx).coerceAtLeast(1f)
        val animatedDrag by animateFloatAsState(
            targetValue = dragPx,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.78f),
            label = "slideAnswer"
        )
        val progress = (animatedDrag / maxPx).coerceIn(0f, 1f)

        Text(
            text = promptLabel,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = Color.White.copy(alpha = (1f - progress * 1.4f).coerceIn(0f, 0.92f)),
            modifier = Modifier.align(Alignment.Center).padding(start = 26.dp)
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(animatedDrag.roundToInt(), 0) }
                .size(54.dp)
                .clip(CircleShape)
                .background(Color(0xFF28B450))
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
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
