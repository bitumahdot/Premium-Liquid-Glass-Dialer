package com.my.dialer.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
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
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.telecom.TelecomHelper
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.LiquidGlassIconButton
import com.my.dialer.ui.theme.DialerGlassStyles
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.hazeGlass

private data class KeypadSpec(val digit: String, val letters: String)

private val keypadRows = listOf(
    listOf(KeypadSpec("1", "VM"), KeypadSpec("2", "ABC"), KeypadSpec("3", "DEF")),
    listOf(KeypadSpec("4", "GHI"), KeypadSpec("5", "JKL"), KeypadSpec("6", "MNO")),
    listOf(KeypadSpec("7", "PQRS"), KeypadSpec("8", "TUV"), KeypadSpec("9", "WXYZ")),
    listOf(KeypadSpec("*", ""), KeypadSpec("0", "+"), KeypadSpec("#", ""))
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeypadScreen(
    state: DialerUiState,
    hazeState: HazeState,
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
    val keyGlassStyle = DialerGlassStyles.rememberKeypadGlass(palette)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp)
            .padding(top = 12.dp, bottom = 96.dp),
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
                transitionSpec = { fadeIn() togetherWith fadeOut() },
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
                        if (state.dialerMatches.isNotEmpty()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                reverseLayout = true
                            ) {
                                items(state.dialerMatches, key = { "${it.id}_${it.phone}" }) { match ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(palette.surfaceGlass)
                                            .border(0.75.dp, palette.cardBorderBrush, RoundedCornerShape(18.dp))
                                            .clickable {
                                                onSetNumber(match.phone)
                                            }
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
                            Spacer(Modifier.height(10.dp))
                        }

                        Text(
                            text = DialerFormatter.formatForDisplay(state.dialedNumber),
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

        // Liquid Glass Keypad Grid
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            keypadRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    row.forEach { key ->
                        val interaction = remember { MutableInteractionSource() }
                        val pressed by interaction.collectIsPressedAsState()
                        val scale by animateFloatAsState(
                            targetValue = if (pressed) 0.92f else 1f,
                            animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = 0.65f),
                            label = "keyScale_${key.digit}"
                        )
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .scale(scale)
                                .clip(CircleShape)
                                .hazeGlass(
                                    input = HazeInput.Sources(hazeState),
                                    style = keyGlassStyle,
                                    performanceMode = HazePerformanceMode.Balanced,
                                    interactionSource = interaction
                                )
                                .border(0.85.dp, palette.cardBorderBrush, CircleShape)
                                .combinedClickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.Button,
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
                                .semantics {
                                    contentDescription = if (key.letters.isNotEmpty()) "${key.digit} ${key.letters}" else key.digit
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = key.digit,
                                    fontSize = 29.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = palette.textPrimary,
                                    lineHeight = 31.sp
                                )
                                if (key.letters.isNotEmpty()) {
                                    Text(
                                        text = key.letters,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Bottom Call / Add / Backspace Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                LiquidGlassIconButton(
                    iconRes = R.drawable.ic_person_add,
                    contentDescription = "Save number to contacts",
                    hazeState = hazeState,
                    size = 48.dp,
                    iconSize = 21.dp,
                    tint = palette.textSecondary,
                    onClick = { onAddContact(state.dialedNumber) }
                )
            }

            // Glass Call FAB
            val callInteraction = remember { MutableInteractionSource() }
            val callPressed by callInteraction.collectIsPressedAsState()
            val callScale by animateFloatAsState(
                targetValue = if (callPressed) 0.92f else 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.6f),
                label = "callFabScale"
            )
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .scale(callScale)
                    .shadow(14.dp, CircleShape, ambientColor = palette.accentGreen.copy(alpha = 0.45f))
                    .clip(CircleShape)
                    .background(palette.accentGreen)
                    .clickable(
                        interactionSource = callInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Place call",
                        onClick = {
                            if (state.dialedNumber.isBlank()) {
                                val lastPhone = state.callLog.firstOrNull()?.phone.orEmpty()
                                if (lastPhone.isNotEmpty()) {
                                    onSetNumber(lastPhone)
                                }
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
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    val bsInteraction = remember { MutableInteractionSource() }
                    val bsPressed by bsInteraction.collectIsPressedAsState()
                    val bsScale by animateFloatAsState(
                        targetValue = if (bsPressed) 0.88f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "backspaceScale"
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .scale(bsScale)
                            .clip(CircleShape)
                            .background(palette.surfaceGlass)
                            .border(0.8.dp, palette.cardBorderBrush, CircleShape)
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
                            .semantics { contentDescription = "Delete digit, hold to clear" },
                        contentAlignment = Alignment.Center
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
