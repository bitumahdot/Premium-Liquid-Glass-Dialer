package com.my.dialer.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.my.dialer.R
import com.my.dialer.data.CallType
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.RecentsFilter
import com.my.dialer.ui.components.PrismAvatar
import com.my.dialer.ui.components.PrismCard
import com.my.dialer.ui.components.PrismIconOrb
import com.my.dialer.ui.components.PrismPillButton
import com.my.dialer.ui.theme.LocalPrismPalette
import com.my.dialer.ui.viewmodel.DialerUiState
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.components.PrismalSegmentedControl
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle

/**
 * Distinct Prism Recents design:
 *  - Native PrismalSegmentedControl filter pill (All / Missed / In / Out)
 *  - Editorial Timeline rail with glowing call-state node & bold typographic cards
 */
@Composable
fun PrismRecentsScreen(
    state: DialerUiState,
    backdrop: PrismalBackdrop,
    onSelectFilter: (RecentsFilter) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSearch: () -> Unit,
    onCall: (name: String, phone: String, photoUri: String?) -> Unit,
    onOpenDetails: (name: String, phone: String, photoUri: String?, contactId: String?) -> Unit,
    onClearAllHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    val filters = listOf(RecentsFilter.ALL, RecentsFilter.MISSED, RecentsFilter.INCOMING, RecentsFilter.OUTGOING)
    val labels = listOf("All", "Missed", "In", "Out")
    val entries = state.filteredRecents

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("TIMELINE", style = MaterialTheme.typography.labelSmall, color = palette.accentPrimary)
                    Text("Recents", style = MaterialTheme.typography.headlineLarge, color = palette.textPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrismIconOrb(R.drawable.ic_search, "Search", backdrop = backdrop, onClick = onOpenSearch)
                    if (state.callLog.isNotEmpty()) {
                        PrismIconOrb(R.drawable.ic_close, "Clear", backdrop = backdrop, onClick = onClearAllHistory)
                    }
                }
            }
        }

        item {
            PrismalSegmentedControl(
                labels = labels,
                selectedIndex = filters.indexOf(state.recentsFilter).coerceAtLeast(0),
                onSelected = { idx -> filters.getOrNull(idx)?.let(onSelectFilter) },
                backdrop = backdrop,
                textColor = palette.textPrimary,
                height = 42.dp,
                chromaticAberration = 0.45f,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            )
        }

        if (!state.hasCallLogPermission) {
            item {
                PrismCard(backdrop = backdrop, shape = PrismalRoundedRectangle(26.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Timeline permission needed", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text("Allow Call Log access to show your recent calls.", color = palette.textSecondary, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(14.dp))
                        PrismPillButton("Grant Access", isPrimary = true, onClick = onRequestPermission)
                    }
                }
            }
        } else if (entries.isEmpty()) {
            item {
                PrismCard(backdrop = backdrop, shape = PrismalRoundedRectangle(24.dp)) {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        Text("No calls in this timeline.", color = palette.textSecondary, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                val accent = when (entry.type) {
                    CallType.MISSED -> palette.accentRed
                    CallType.INCOMING -> palette.accentSecondary
                    CallType.OUTGOING -> palette.accentGreen
                }
                val badgeText = when (entry.type) {
                    CallType.MISSED -> "MISSED"
                    CallType.INCOMING -> "INCOMING"
                    CallType.OUTGOING -> "OUTGOING"
                }
                Row(
                    modifier = Modifier.fillMaxWidth().animateItem(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Glowing vertical editorial timeline marker
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(20.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    PrismCard(
                        backdrop = backdrop,
                        shape = PrismalRoundedRectangle(22.dp),
                        swipeEnabled = state.swipeCardsEnabled,
                        onClick = { onCall(entry.displayName(), entry.phone, entry.photoUri) },
                        onLongClick = { onOpenDetails(entry.displayName(), entry.phone, entry.photoUri, null) },
                        onSwipeCall = { onCall(entry.displayName(), entry.phone, entry.photoUri) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PrismAvatar(photoUri = entry.photoUri, initial = entry.initial(), size = 44.dp, fontSizeSp = 16f)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.displayName(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (entry.type == CallType.MISSED) palette.accentRed else palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(accent.copy(alpha = 0.16f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(badgeText, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp), color = accent)
                                    }
                                    Text(
                                        text = DialerFormatter.formatTimestamp(entry.timestamp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textTertiary,
                                        maxLines = 1
                                    )
                                }
                            }
                            Icon(
                                painterResource(R.drawable.ic_info),
                                "Details",
                                tint = palette.textSecondary,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenDetails(entry.displayName(), entry.phone, entry.photoUri, null) }
                                    .padding(7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
