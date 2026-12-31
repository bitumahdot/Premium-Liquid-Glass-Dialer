package com.my.dialer.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.my.dialer.R
import com.my.dialer.data.CallLogItem
import com.my.dialer.data.CallType
import com.my.dialer.data.ContactDetailTarget
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.RecentsFilter
import com.my.dialer.ui.components.GlassActionSheetDialog
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.GlassDialogFrame
import com.my.dialer.ui.components.GlassMenuAction
import com.my.dialer.ui.components.GlassRowCard
import com.my.dialer.ui.components.LiquidGlassIconButton
import com.my.dialer.ui.components.PermissionRationaleCard
import com.my.dialer.ui.components.PillActionButton
import com.my.dialer.ui.components.ScreenHeader
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState
import com.kyant.backdrop.Backdrop

@Composable
fun RecentsScreen(
    state: DialerUiState,
    backdrop: Backdrop,
    onSelectFilter: (RecentsFilter) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSearch: () -> Unit,
    onCall: (name: String, phone: String, photoUri: String?) -> Unit,
    onMessage: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (name: String, phone: String) -> Unit,
    onOpenDetails: (ContactDetailTarget) -> Unit,
    onToggleFavorite: (name: String, phone: String, photoUri: String?) -> Unit,
    onToggleBlock: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAllHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    var selectedMenuCall by remember { mutableStateOf<CallLogItem?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Recents",
            backdrop = backdrop,
            secondaryActionIcon = if (state.callLog.isNotEmpty()) R.drawable.ic_more_vert else null,
            secondaryContentDescription = "Clear call history",
            onSecondaryClick = { showClearConfirm = true },
            trailingActionIcon = R.drawable.ic_search,
            trailingContentDescription = "Search call history",
            onTrailingClick = onOpenSearch
        )

        // Animated filter pill strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RecentsFilter.entries.forEach { filter ->
                val selected = filter == state.recentsFilter
                val bgColor by animateColorAsState(
                    if (selected) palette.accentBlue else palette.surfaceGlass,
                    label = "chipBg"
                )
                val fgColor by animateColorAsState(
                    if (selected) Color.White else palette.textPrimary,
                    label = "chipFg"
                )
                val chipScale by animateFloatAsState(
                    targetValue = if (selected) 1.04f else 1f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                    label = "chipScale"
                )
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .graphicsLayer {
                            scaleX = chipScale
                            scaleY = chipScale
                        }
                        .clip(RoundedCornerShape(20.dp))
                        .background(bgColor)
                        .then(
                            if (!selected) Modifier.border(0.8.dp, palette.cardBorderBrush, RoundedCornerShape(20.dp))
                            else Modifier
                        )
                        .clickable { onSelectFilter(filter) }
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = fgColor
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        when {
            !state.hasCallLogPermission -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PermissionRationaleCard(
                        iconRes = R.drawable.ic_recents,
                        title = "Call history access",
                        description = "Allow call log permission to display missed, incoming, and outgoing calls.",
                        buttonLabel = "Grant Permission",
                        onAction = onRequestPermission
                    )
                }
            }

            state.filteredRecents.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceGlass),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_recents),
                                contentDescription = null,
                                tint = palette.textTertiary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (state.isLoading) "Loading calls…" else "No recent calls",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items(state.filteredRecents, key = { it.id }) { item ->
                        val typeIcon = when (item.type) {
                            CallType.MISSED -> R.drawable.ic_call_missed
                            CallType.INCOMING -> R.drawable.ic_call_incoming
                            CallType.OUTGOING -> R.drawable.ic_call_outgoing
                        }
                        val typeTint = when (item.type) {
                            CallType.MISSED -> palette.accentRed
                            CallType.INCOMING -> palette.accentGreen
                            CallType.OUTGOING -> palette.accentBlue
                        }
                        val typeLabel = when (item.type) {
                            CallType.MISSED -> "Missed"
                            CallType.INCOMING -> "Incoming"
                            CallType.OUTGOING -> "Outgoing"
                        }

                        GlassRowCard(
                            modifier = Modifier.animateItem(),
                            swipeEnabled = state.swipeCardsEnabled,
                            onClick = {
                                onOpenDetails(ContactDetailTarget(item.displayName(), item.phone, item.photoUri))
                            },
                            onLongClick = { selectedMenuCall = item },
                            onSwipeCall = { onCall(item.displayName(), item.phone, item.photoUri) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassAvatar(
                                    photoUri = item.photoUri,
                                    initial = item.initial(),
                                    size = 46.dp,
                                    accentBackground = if (item.type == CallType.MISSED) palette.accentRedSoft else palette.accentBlueSoft,
                                    accentText = if (item.type == CallType.MISSED) palette.accentRed else palette.accentBlue
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = item.displayName(),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (item.type == CallType.MISSED) palette.accentRed else palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = DialerFormatter.formatTimestamp(item.timestamp),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textTertiary
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            painter = painterResource(typeIcon),
                                            contentDescription = typeLabel,
                                            tint = typeTint,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "$typeLabel · ${DialerFormatter.formatForDisplay(item.phone)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                LiquidGlassIconButton(
                                    iconRes = R.drawable.ic_phone,
                                    contentDescription = "Call ${item.displayName()}",
                                    size = 40.dp,
                                    iconSize = 18.dp,
                                    tint = palette.accentBlue,
                                    containerTint = palette.accentBlueSoft,
                                    onClick = { onCall(item.displayName(), item.phone, item.photoUri) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedMenuCall?.let { call ->
        val isFav = state.favorites.any { DialerFormatter.numbersMatch(it.phone, call.phone) }
        val isBlocked = state.blockedNumbers.any { DialerFormatter.numbersMatch(it, call.phone) }
        GlassActionSheetDialog(
            title = call.displayName(),
            subtitle = call.phone,
            photoUri = call.photoUri,
            initial = call.initial(),
            onDismiss = { selectedMenuCall = null },
            actions = listOf(
                GlassMenuAction("Call back", R.drawable.ic_phone, accentColor = palette.accentBlue) {
                    onCall(call.displayName(), call.phone, call.photoUri)
                },
                GlassMenuAction("Send Message", R.drawable.ic_message) { onMessage(call.phone) },
                GlassMenuAction("View Details", R.drawable.ic_info) {
                    onOpenDetails(ContactDetailTarget(call.displayName(), call.phone, call.photoUri))
                },
                GlassMenuAction(
                    if (isFav) "Remove from Favorites" else "Add to Favorites",
                    if (isFav) R.drawable.ic_star_filled else R.drawable.ic_star_outline
                ) { onToggleFavorite(call.displayName(), call.phone, call.photoUri) },
                GlassMenuAction("Copy Number", R.drawable.ic_copy) { onCopy(call.phone) },
                GlassMenuAction("Share Number", R.drawable.ic_share) { onShare(call.displayName(), call.phone) },
                GlassMenuAction(
                    if (isBlocked) "Unblock Number" else "Block Number",
                    R.drawable.ic_block,
                    destructive = !isBlocked
                ) { onToggleBlock(call.phone) },
                GlassMenuAction("Delete from History", R.drawable.ic_close, destructive = true) {
                    onDeleteEntry(call.id)
                }
            )
        )
    }

    if (showClearConfirm) {
        GlassDialogFrame(
            title = "Clear call history?",
            onDismiss = { showClearConfirm = false }
        ) {
            Text(
                text = "This permanently removes entries from your device call log.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                PillActionButton(label = "Cancel", onClick = { showClearConfirm = false })
                PillActionButton(
                    label = "Clear",
                    filled = true,
                    destructive = true,
                    onClick = {
                        showClearConfirm = false
                        onClearAllHistory()
                    }
                )
            }
        }
    }
}
