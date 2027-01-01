package com.my.dialer.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidglass.GlassMaterial
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.telecom.TelecomHelper
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.LiquidGlassIconButton
import com.my.dialer.ui.components.liquid.InteractiveHighlight
import com.my.dialer.ui.components.liquid.QweaBackdrop
import com.my.dialer.ui.components.liquid.QweaGlassBox
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

private data class KeypadSpec(val digit: String, val letters: String)

private val keypadRows = listOf(
    listOf(KeypadSpec("1", "VM"), KeypadSpec("2", "ABC"), KeypadSpec("3", "DEF")),
    listOf(KeypadSpec("4", "GHI"), KeypadSpec("5", "JKL"), KeypadSpec("6", "MNO")),
    listOf(KeypadSpec("7", "PQRS"), KeypadSpec("8", "TUV"), KeypadSpec("9", "WXYZ")),
    listOf(KeypadSpec("*", ""), KeypadSpec("0", "+"), KeypadSpec("#", ""))
)

/**
 * Crash-free Liquid Glass Keypad powered by QWEA0/Liquid-Glass-Android v2.0.11.
 * All 12 keys sample the sibling `QweaBackdrop` (zero self-layer recursion!) with real SDF lens
 * refraction, chromatic dispersion, edge highlight, and interactive jelly stretch sheen.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeypadScreen(
    state: DialerUiState,
    backdrop: QweaBackdrop?,
    onAppendDigit: (String) -> Unit,
    onSetNumber: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onCall: (name: String, phone: String, photoUri: String?) -> Unit,
    onCallVoicemail: () -> Unit,
    onSpeedDial: (String) -> Unit,
    onAddContact: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp)
            .padding(top = 12.dp, bottom = 98.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top display / T9 live match area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedContent(
                targetState = state.dialedNumber.isNotEmpty(),
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically { it / 6 }) togetherWith fadeOut(tween(150))
                },
                label = "dialDisplaySwitch"
            ) { hasDigits ->
                if (!hasDigits) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Keypad",
                            style = MaterialTheme.typography.headlineLarge,
                            color = palette.textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Hold 1 for voicemail · 0 for + · 2–9 for speed dial",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textTertiary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AnimatedVisibility(
                            visible = state.dialerMatches.isNotEmpty(),
                            enter = fadeIn(tween(180)) + expandVertically(),
                            exit = fadeOut(tween(140)) + shrinkVertically()
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                reverseLayout = true
                            ) {
                                items(state.dialerMatches, key = { "${it.id}_${it.phone}" }) { match ->
                                    QweaGlassBox(
                                        backdrop = backdrop,
                                        cornerRadius = 18.dp,
                                        material = GlassMaterial.REGULAR,
                                        tintColor = palette.surfaceGlass,
                                        tintStrength = if (palette.isDark) 0.56f else 0.72f,
                                        bevelWidth = 10.dp,
                                        refractionHeight = 8.dp,
                                        dispersionStrength = 0.06f,
                                        blurAmount = 14f,
                                        enableShadow = false,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem()
                                            .clickable { onSetNumber(match.phone) }
                                    ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        GlassAvatar(photoUri = match.photoUri, initial = match.initial(), size = 34.dp, fontSizeSp = 13f)
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = match.name,
                                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = DialerFormatter.formatForDisplay(match.phone),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.textSecondary,
                                                maxLines = 1
                                            )
                                        }
                                        Icon(
                                            painter = painterResource(R.drawable.ic_phone),
                                            contentDescription = "Call ${match.name}",
                                            tint = palette.accentBlue,
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .clickable { onCall(match.name, match.phone, match.photoUri) }
                                                .padding(6.dp)
                                        )
                                    }
                                    }
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = DialerFormatter.formatForDisplay(state.dialedNumber),
                            transitionSpec = {
                                (fadeIn(tween(110)) + scaleIn(
                                    spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessHigh),
                                    initialScale = 0.96f
                                )) togetherWith fadeOut(tween(80))
                            },
                            label = "digitDisplay"
                        ) { formatted ->
                            Text(
                                text = formatted,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = when {
                                        state.dialedNumber.length > 15 -> 26.sp
                                        state.dialedNumber.length > 11 -> 31.sp
                                        else -> 38.sp
                                    },
                                    fontWeight = FontWeight.Normal
                                ),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.StartEllipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        val exact = state.exactDialerMatch
                        if (exact != null) {
                            Text(
                                text = exact.name,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accentBlue
                            )
                        } else {
                            Text(
                                text = "Add to Contacts",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accentBlue,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onAddContact(state.dialedNumber) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Liquid Glass Keypad Grid (QWEA0 LiquidGlassView + InteractiveHighlight jelly physics)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            keypadRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    row.forEach { key ->
                        LiquidKeypadButton(
                            spec = key,
                            backdrop = backdrop,
                            onClick = {
                                TelecomHelper.playKeyFeedback(context, key.digit)
                                onAppendDigit(key.digit)
                            },
                            onLongClick = {
                                when (key.digit) {
                                    "0" -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onAppendDigit("+")
                                    }
                                    "1" -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onCallVoicemail()
                                    }
                                    in "2".."9" -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onSpeedDial(key.digit)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Bottom Add / Call / Backspace Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                LiquidGlassIconButton(
                    iconRes = R.drawable.ic_person_add,
                    contentDescription = "Save number to contacts",
                    backdrop = backdrop,
                    size = 50.dp,
                    iconSize = 21.dp,
                    tint = palette.textSecondary,
                    onClick = { onAddContact(state.dialedNumber) }
                )
            }

            // Glossy Liquid Green Call FAB
            val callScope = rememberCoroutineScope()
            val callHighlight = remember(callScope) { InteractiveHighlight(callScope) }
            val callInteraction = remember { MutableInteractionSource() }
            val callPressed by callInteraction.collectIsPressedAsState()
            val callScale by animateFloatAsState(
                targetValue = if (callPressed) 0.90f else 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.56f),
                label = "callFabScale"
            )
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .graphicsLayer {
                        val p = callHighlight.pressProgress
                        scaleX = callScale + 0.05f * p
                        scaleY = callScale + 0.05f * p
                    }
                    .shadow(18.dp, CircleShape, ambientColor = palette.accentGreen.copy(alpha = 0.55f), spotColor = palette.accentGreen.copy(alpha = 0.5f))
                    .clip(CircleShape)
                    .background(palette.accentGreen)
                    .border(1.1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .then(callHighlight.modifier)
                    .then(callHighlight.gestureModifier)
                    .clickable(
                        interactionSource = callInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Place call",
                        onClick = {
                            if (state.dialedNumber.isBlank()) {
                                val lastPhone = state.callLog.firstOrNull()?.phone.orEmpty()
                                if (lastPhone.isNotEmpty()) onSetNumber(lastPhone)
                            } else {
                                val match = state.exactDialerMatch
                                onCall(match?.name.orEmpty(), state.dialedNumber, match?.photoUri)
                            }
                        }
                    )
                    .semantics { contentDescription = "Place call" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_phone),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }

            Box(modifier = Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.dialedNumber.isNotEmpty(),
                    enter = fadeIn(tween(160)) + scaleIn(spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)),
                    exit = fadeOut(tween(120)) + scaleOut()
                ) {
                    val bsInteraction = remember { MutableInteractionSource() }
                    val bsPressed by bsInteraction.collectIsPressedAsState()
                    val bsScale by animateFloatAsState(
                        targetValue = if (bsPressed) 0.86f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.6f),
                        label = "backspaceScale"
                    )
                    QweaGlassBox(
                        backdrop = backdrop,
                        isCapsule = true,
                        material = GlassMaterial.CLEAR,
                        tintColor = palette.surfaceGlass,
                        tintStrength = if (palette.isDark) 0.44f else 0.68f,
                        bevelWidth = 10.dp,
                        refractionHeight = 8.dp,
                        dispersionStrength = 0.08f,
                        blurAmount = 10f,
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .graphicsLayer {
                                scaleX = bsScale
                                scaleY = bsScale
                            }
                            .combinedClickable(
                                interactionSource = bsInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onBackspace()
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onClear()
                                }
                            )
                            .semantics { contentDescription = "Delete digit, hold to clear" }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_backspace),
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LiquidKeypadButton(
    spec: KeypadSpec,
    backdrop: QweaBackdrop?,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = LocalDialerGlass.current
    val scope = rememberCoroutineScope()
    val highlight = remember(scope) { InteractiveHighlight(scope) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.58f),
        label = "keyScale_${spec.digit}"
    )

    QweaGlassBox(
        backdrop = backdrop,
        isCapsule = true,
        material = GlassMaterial.CLEAR,
        tintColor = if (pressed) palette.keypadPressed else palette.keypadSurface,
        tintStrength = if (pressed) 0.72f else if (palette.isDark) 0.44f else 0.68f,
        bevelWidth = 14.dp,
        refractionHeight = 11.dp,
        dispersionStrength = 0.12f,
        blurAmount = 12f,
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(76.dp)
            .graphicsLayer {
                val w = size.width.coerceAtLeast(1f)
                val p = highlight.pressProgress
                val offset = highlight.offset
                val maxOff = w * 0.4f
                translationX = maxOff * tanh(0.05f * offset.x / maxOff)
                translationY = maxOff * tanh(0.05f * offset.y / maxOff)
                val angle = atan2(offset.y, offset.x)
                val stretch = 0.06f * (abs(offset.x) + abs(offset.y)) / w
                scaleX = pressScale + 0.05f * p + stretch * abs(cos(angle))
                scaleY = pressScale + 0.05f * p + stretch * abs(sin(angle))
            }
            .then(highlight.modifier)
            .then(highlight.gestureModifier)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics {
                contentDescription = if (spec.letters.isNotEmpty()) "${spec.digit} ${spec.letters}" else spec.digit
            }
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = spec.digit,
                fontSize = 29.sp,
                fontWeight = FontWeight.Normal,
                color = palette.textPrimary,
                lineHeight = 31.sp
            )
            if (spec.letters.isNotEmpty()) {
                Text(
                    text = spec.letters,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}
