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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.my.dialer.ui.components.liquid.QweaBackdrop
import com.my.dialer.R
import com.my.dialer.data.CallType
import com.my.dialer.data.ContactDetailTarget
import com.my.dialer.data.DialerFormatter
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.LiquidGlassIconButton
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState

@Composable
fun ContactDetailsScreen(
    target: ContactDetailTarget,
    state: DialerUiState,
    backdrop: QweaBackdrop?,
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
        state.callLog.filter { DialerFormatter.numbersMatch(it.phone, target.phone) }.take(12)
    }

    val cardShape = RoundedCornerShape(24.dp)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                    backdrop = backdrop,
                    onClick = onBack
                )
                LiquidGlassIconButton(
                    iconRes = if (matchingContactId != null) R.drawable.ic_edit else R.drawable.ic_person_add,
                    contentDescription = if (matchingContactId != null) "Edit contact" else "Save contact",
                    backdrop = backdrop,
                    onClick = {
                        if (matchingContactId != null) onEditSystemContact(matchingContactId)
                        else onAddContact(target.phone)
                    }
                )
            }
        }

        // Authentic iOS Contact Poster Card + 4 Quick Action Tiles
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(
                        Brush.verticalGradient(
                            if (palette.isDark) listOf(Color(0x66273957), palette.surfaceGlass)
                            else listOf(Color(0xAAFFFFFF), Color(0x88E5EEFB))
                        )
                    )
                    .border(0.9.dp, palette.cardBorderBrush, RoundedCornerShape(30.dp))
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GlassAvatar(
                    photoUri = target.photoUri,
                    initial = target.initial(),
                    size = 94.dp,
                    fontSizeSp = 36f
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = target.displayName(),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = DialerFormatter.formatForDisplay(target.phone),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IosPosterActionTile(
                        iconRes = R.drawable.ic_message,
                        label = "message",
                        tint = palette.accentBlue,
                        onClick = { onMessage(target.phone) },
                        modifier = Modifier.weight(1f)
                    )
                    IosPosterActionTile(
                        iconRes = R.drawable.ic_phone,
                        label = "call",
                        tint = palette.accentGreen,
                        onClick = { onCall(target.displayName(), target.phone, target.photoUri) },
                        modifier = Modifier.weight(1f)
                    )
                    IosPosterActionTile(
                        iconRes = if (isFav) R.drawable.ic_star_filled else R.drawable.ic_star_outline,
                        label = if (isFav) "pinned" else "favorite",
                        tint = if (isFav) palette.accentAmber else palette.accentBlue,
                        onClick = { onToggleFavorite(target.displayName(), target.phone, target.photoUri) },
                        modifier = Modifier.weight(1f)
                    )
                    IosPosterActionTile(
                        iconRes = R.drawable.ic_share,
                        label = "share",
                        tint = palette.accentBlue,
                        onClick = { onShare(target.displayName(), target.phone) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Inset Phone Row
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surfaceGlass)
                    .border(0.85.dp, palette.cardBorderBrush, cardShape)
                    .clickable { onCopy(target.phone) }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text("mobile", fontSize = 12.sp, color = palette.textTertiary, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = DialerFormatter.formatForDisplay(target.phone),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accentBlue,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_copy),
                        contentDescription = "Copy",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "RECENT CALLS",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textTertiary,
                        modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(palette.surfaceGlass)
                            .border(0.85.dp, palette.cardBorderBrush, cardShape)
                    ) {
                        history.forEachIndexed { idx, call ->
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
                                        text = "${DialerFormatter.formatDuration(call.durationSeconds)} • ",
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
                            if (idx != history.lastIndex) {
                                HorizontalDivider(
                                    color = palette.divider,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // iOS Block Caller Row
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surfaceGlass)
                    .border(0.85.dp, palette.cardBorderBrush, cardShape)
                    .clickable { onToggleBlock(target.phone) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_block),
                        contentDescription = null,
                        tint = if (isBlocked) palette.accentBlue else palette.accentRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (isBlocked) "Unblock this Caller" else "Block this Caller",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = if (isBlocked) palette.accentBlue else palette.accentRed
                    )
                }
            }
        }
    }
}

@Composable
private fun IosPosterActionTile(
    iconRes: Int,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.surfaceGlassElevated)
            .border(0.6.dp, palette.divider, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = tint
        )
    }
}
