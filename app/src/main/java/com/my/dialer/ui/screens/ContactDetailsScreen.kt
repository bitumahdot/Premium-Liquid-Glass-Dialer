package com.my.dialer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.my.dialer.R
import com.my.dialer.data.CallType
import com.my.dialer.data.ContactDetailTarget
import com.my.dialer.data.DialerFormatter
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.GlassRowCard
import com.my.dialer.ui.components.LiquidGlassIconButton
import com.my.dialer.ui.components.LiquidGlassPanel
import com.my.dialer.ui.components.PillActionButton
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState
import dev.chrisbanes.haze.HazeState

@Composable
fun ContactDetailsScreen(
    target: ContactDetailTarget,
    state: DialerUiState,
    hazeState: HazeState,
    onBack: () -> Unit,
    onCall: (name: String, phone: String, photoUri: String?) -> Unit,
    onMessage: (String) -> Unit,
    onToggleFavorite: (name: String, phone: String, photoUri: String?) -> Unit,
    onShare: (name: String, phone: String) -> Unit,
    onCopy: (String) -> Unit,
    onToggleBlock: (String) -> Unit,
    onEditSystemContact: (String) -> Unit,
    onAddContact: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val isFav = state.favorites.any { DialerFormatter.numbersMatch(it.phone, target.phone) }
    val isBlocked = state.blockedNumbers.any { DialerFormatter.numbersMatch(it, target.phone) }
    val matchingContactId = remember(target, state.contacts) {
        target.contactId ?: state.contacts.firstOrNull { DialerFormatter.numbersMatch(it.phone, target.phone) }?.id
    }
    val history = remember(state.callLog, target.phone) {
        state.callLog.filter { DialerFormatter.numbersMatch(it.phone, target.phone) }.take(10)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassIconButton(
                    iconRes = R.drawable.ic_arrow_back,
                    contentDescription = "Back",
                    hazeState = hazeState,
                    onClick = onBack
                )
                LiquidGlassIconButton(
                    iconRes = if (matchingContactId != null) R.drawable.ic_edit else R.drawable.ic_person_add,
                    contentDescription = if (matchingContactId != null) "Edit contact" else "Save contact",
                    hazeState = hazeState,
                    onClick = {
                        if (matchingContactId != null) onEditSystemContact(matchingContactId)
                        else onAddContact(target.phone)
                    }
                )
            }
        }

        item {
            LiquidGlassPanel(hazeState = hazeState, cornerRadius = 30.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 26.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GlassAvatar(
                        photoUri = target.photoUri,
                        initial = target.initial(),
                        size = 86.dp,
                        fontSizeSp = 32f
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = target.displayName(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = DialerFormatter.formatForDisplay(target.phone),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary
                    )
                    Spacer(Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        DetailQuickAction(
                            iconRes = R.drawable.ic_phone,
                            label = "Call",
                            tint = palette.accentGreen,
                            bg = palette.accentGreenSoft,
                            onClick = { onCall(target.displayName(), target.phone, target.photoUri) }
                        )
                        DetailQuickAction(
                            iconRes = R.drawable.ic_message,
                            label = "Message",
                            tint = palette.accentBlue,
                            bg = palette.accentBlueSoft,
                            onClick = { onMessage(target.phone) }
                        )
                        DetailQuickAction(
                            iconRes = if (isFav) R.drawable.ic_star_filled else R.drawable.ic_star_outline,
                            label = if (isFav) "Pinned" else "Favorite",
                            tint = if (isFav) palette.accentAmber else palette.textPrimary,
                            bg = palette.surfaceGlassElevated,
                            onClick = { onToggleFavorite(target.displayName(), target.phone, target.photoUri) }
                        )
                        DetailQuickAction(
                            iconRes = R.drawable.ic_share,
                            label = "Share",
                            tint = palette.textPrimary,
                            bg = palette.surfaceGlassElevated,
                            onClick = { onShare(target.displayName(), target.phone) }
                        )
                    }
                }
            }
        }

        item {
            GlassRowCard(onClick = { onCopy(target.phone) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Phone",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textTertiary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = DialerFormatter.formatForDisplay(target.phone),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.accentBlue
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_copy),
                        contentDescription = "Copy phone number",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Text(
                    text = "Recent History",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textSecondary,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                )
            }
            items(history, key = { it.id }) { call ->
                val typeLabel = when (call.type) {
                    CallType.MISSED -> "Missed"
                    CallType.INCOMING -> "Incoming"
                    CallType.OUTGOING -> "Outgoing"
                }
                val typeTint = when (call.type) {
                    CallType.MISSED -> palette.accentRed
                    CallType.INCOMING -> palette.accentGreen
                    CallType.OUTGOING -> palette.accentBlue
                }
                GlassRowCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = typeLabel,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = typeTint,
                            modifier = Modifier.weight(1f)
                        )
                        if (call.durationSeconds > 0) {
                            Text(
                                text = "${DialerFormatter.formatDuration(call.durationSeconds)} · ",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textTertiary
                            )
                        }
                        Text(
                            text = DialerFormatter.formatTimestamp(call.timestamp),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            PillActionButton(
                label = if (isBlocked) "Unblock Caller" else "Block Caller",
                iconRes = R.drawable.ic_block,
                destructive = !isBlocked,
                onClick = { onToggleBlock(target.phone) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DetailQuickAction(
    iconRes: Int,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    val palette = LocalDialerGlass.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(bg)
                .border(0.75.dp, palette.cardBorderBrush, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary
        )
    }
}
