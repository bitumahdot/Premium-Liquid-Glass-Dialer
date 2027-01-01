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
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.telecom.TelecomHelper
import com.my.dialer.ui.components.PrismAvatar
import com.my.dialer.ui.components.PrismIconOrb
import com.my.dialer.ui.theme.LocalPrismPalette
import com.my.dialer.ui.theme.PrismGlassStyles.prismGlassCard
import com.my.dialer.ui.viewmodel.DialerUiState
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle

private data class PrismKey(val digit: String, val letters: String)

private val prismKeypadRows = listOf(
    listOf(PrismKey("1", "VM"), PrismKey("2", "ABC"), PrismKey("3", "DEF")),
    listOf(PrismKey("4", "GHI"), PrismKey("5", "JKL"), PrismKey("6", "MNO")),
    listOf(PrismKey("7", "PQRS"), PrismKey("8", "TUV"), PrismKey("9", "WXYZ")),
    listOf(PrismKey("*", ""), PrismKey("0", "+"), PrismKey("#", ""))
)

/**
 * Distinct Prism Keypad design:
 *  - Squircle (PrismalRoundedRectangle(24.dp)) AGSL-refracting glass tiles instead of circles
 *  - Floating cyan-emerald gradient call capsule dock
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PrismKeypadScreen(
    state: DialerUiState,
    backdrop: PrismalBackdrop,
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
    val palette = LocalPrismPalette.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 100.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            AnimatedContent(
                targetState = state.dialedNumber.isNotEmpty(),
                transitionSpec = { fadeIn(tween(170)) togetherWith fadeOut(tween(120)) },
                label = "prismDialSwitch"
            ) { hasDigits ->
                if (!hasDigits) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 22.dp)) {
                        Text("PRISM AGSL", style = MaterialTheme.typography.labelSmall, color = palette.accentSecondary)
                        Text("Dialer", style = MaterialTheme.typography.headlineLarge, color = palette.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text("Hold 1 voicemail • 0 + • 2–9 speed dial", style = MaterialTheme.typography.bodyMedium, color = palette.textTertiary)
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 12.dp)) {
                        AnimatedVisibility(
                            visible = state.dialerMatches.isNotEmpty(),
                            enter = fadeIn(tween(160)) + expandVertically(),
                            exit = fadeOut(tween(120)) + shrinkVertically()
                        ) {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                reverseLayout = true
                            ) {
                                items(state.dialerMatches.take(2), key = { "${it.id}_${it.phone}" }) { match ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .prismGlassCard(
                                                backdrop = backdrop,
                                                palette = palette,
                                                shape = PrismalRoundedRectangle(18.dp),
                                                blurRadius = 8.dp,
                                                refractionHeight = 10.dp,
                                                refractionAmount = 14.dp
                                            )
                                            .clickable { onSetNumber(match.phone) }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PrismAvatar(photoUri = match.photoUri, initial = match.initial(), size = 34.dp, fontSizeSp = 13f)
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(match.name, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = palette.textPrimary, maxLines = 1)
                                            Text(DialerFormatter.formatForDisplay(match.phone), style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                                        }
                                        Icon(
                                            painterResource(R.drawable.ic_phone),
                                            "Call",
                                            tint = palette.accentGreen,
                                            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).clickable { onCall(match.name, match.phone, match.photoUri) }.padding(6.dp)
                                        )
                                    }
                                }
                            }
                        }
                        AnimatedContent(
                            targetState = DialerFormatter.formatForDisplay(state.dialedNumber),
                            transitionSpec = {
                                (fadeIn(tween(100)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessHigh), initialScale = 0.94f)) togetherWith fadeOut(tween(80))
                            },
                            label = "prismDigits"
                        ) { formatted ->
                            Text(
                                text = formatted,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = when {
                                        state.dialedNumber.length > 15 -> 25.sp
                                        state.dialedNumber.length > 11 -> 30.sp
                                        else -> 38.sp
                                    },
                                    letterSpacing = 0.5.sp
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
                            Text(exact.name, style = MaterialTheme.typography.labelMedium, color = palette.accentSecondary)
                        } else {
                            Text(
                                text = "+ Save Number",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentPrimary,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onAddContact(state.dialedNumber) }.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4×3 Squircle PrismalAGSL Keys
        Column(verticalArrangement = Arrangement.spacedBy(11.dp), modifier = Modifier.fillMaxWidth()) {
            prismKeypadRows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    row.forEach { spec ->
                        PrismSquircleKey(
                            spec = spec,
                            backdrop = backdrop,
                            onClick = {
                                TelecomHelper.playKeyFeedback(context, spec.digit)
                                onAppendDigit(spec.digit)
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                when (spec.digit) {
                                    "1" -> onCallVoicemail()
                                    "0" -> onAppendDigit("+")
                                    in "2".."9" -> onSpeedDial(spec.digit)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Floating Call Capsule Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PrismIconOrb(
                iconRes = R.drawable.ic_person_add,
                contentDescription = "Save number",
                backdrop = backdrop,
                size = 56.dp,
                tint = if (state.dialedNumber.isNotEmpty()) palette.accentSecondary else palette.textTertiary,
                onClick = { if (state.dialedNumber.isNotEmpty()) onAddContact(state.dialedNumber) }
            )

            val callInteraction = remember { MutableInteractionSource() }
            val callPressed by callInteraction.collectIsPressedAsState()
            val callScale by animateFloatAsState(
                targetValue = if (callPressed) 0.94f else 1f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium),
                label = "prismCallBtnScale"
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
                    .graphicsLayer {
                        scaleX = callScale
                        scaleY = callScale
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.horizontalGradient(listOf(palette.accentGreen, Color(0xFF00C2A8))))
                    .clickable(
                        interactionSource = callInteraction,
                        indication = null,
                        onClick = {
                            if (state.dialedNumber.isNotBlank()) {
                                val exact = state.exactDialerMatch
                                onCall(exact?.name.orEmpty(), state.dialedNumber, exact?.photoUri)
                            } else {
                                val last = state.callLog.firstOrNull()
                                if (last != null) onSetNumber(last.phone)
                            }
                        }
                    ),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(painterResource(R.drawable.ic_phone), null, tint = Color.White, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.dialedNumber.isNotBlank()) "CALL NOW" else "LAST CALL",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                    color = Color.White
                )
            }

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .prismGlassCard(
                        backdrop = backdrop,
                        palette = palette,
                        shape = PrismalRoundedRectangle(20.dp),
                        blurRadius = 7.dp,
                        chromaticAberration = 0.4f
                    )
                    .combinedClickable(
                        enabled = state.dialedNumber.isNotEmpty(),
                        onClick = onBackspace,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClear()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.ic_backspace),
                    "Delete",
                    tint = if (state.dialedNumber.isNotEmpty()) palette.textPrimary else palette.textTertiary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PrismSquircleKey(
    spec: PrismKey,
    backdrop: PrismalBackdrop,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessHigh),
        label = "sqKeyScale"
    )
    Column(
        modifier = modifier
            .height(66.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .prismGlassCard(
                backdrop = backdrop,
                palette = palette,
                shape = PrismalRoundedRectangle(22.dp),
                blurRadius = 8.dp,
                refractionHeight = 14.dp,
                refractionAmount = 18.dp,
                chromaticAberration = if (pressed) 0.95f else 0.48f,
                surfaceColor = if (pressed) palette.accentSoft else palette.surfaceFrost,
                shadowRadius = 8.dp
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = spec.digit,
            fontSize = 27.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            lineHeight = 28.sp
        )
        if (spec.letters.isNotEmpty()) {
            Text(
                text = spec.letters,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.4.sp),
                color = palette.accentSecondary.copy(alpha = 0.85f)
            )
        }
    }
}
