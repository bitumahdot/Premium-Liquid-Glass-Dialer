package com.my.dialer.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.my.dialer.ui.components.liquid.QweaBackdrop
import com.my.dialer.ui.components.liquid.QweaCapsuleShape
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
import com.my.dialer.ui.components.PermissionRationaleCard
import com.my.dialer.ui.components.PillActionButton
import com.my.dialer.ui.components.ScreenHeader
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecentsScreen(
    state: DialerUiState,
    backdrop: QweaBackdrop?,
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
    val haptic = LocalHapticFeedback.current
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
            trailingContentDescription = "Search",
            onTrailingClick = onOpenSearch
        )

        // Authentic iOS Segmented Control with smoothly sliding active pill
        val filters = RecentsFilter.entries
        val selectedIndex = filters.indexOf(state.recentsFilter).coerceAtLeast(0)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .height(38.dp)
                .clip(QweaCapsuleShape)
                .background(if (palette.isDark) Color(0x521C2536) else Color(0x1E0F172A))
                .border(0.6.dp, palette.divider, QweaCapsuleShape)
                .padding(3.dp)
        ) {
            val segW = maxWidth / filters.size
            val thumbX by animateDpAsState(
                targetValue = segW * selectedIndex,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 500f),
                label = "iosSegThumb"
            )
            Box(
                modifier = Modifier
                    .offset(x = thumbX)
                    .width(segW)
                    .fillMaxHeight()
                    .clip(QweaCapsuleShape)
                    .background(if (palette.isDark) Color(0x5CFFFFFF) else Color.White)
            )
            Row(modifier = Modifier.fillMaxSize()) {
                filters.forEach { filter ->
                    val selected = filter == state.recentsFilter
                    val fg by animateColorAsState(
                        if (selected) palette.textPrimary else palette.textSecondary,
                        tween(160),
                        label = "segText"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(QweaCapsuleShape)
                            .clickable(interactionSource = null, indication = null) {
                                onSelectFilter(filter)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = fg,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            !state.hasCallLogPermission -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PermissionRationaleCard(
                        iconRes = R.drawable.ic_recents,
                        title = "Call History Access",
                        description = "Allow call log permission to display missed, incoming, and outgoing calls.",
                        buttonLabel = "Grant Permission",
                        onAction = onRequestPermission
                    )
                }
            }

            state.filteredRecents.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            painter = painterResource(R.drawable.ic_recents),
                            contentDescription = null,
                            tint = palette.textTertiary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (state.isLoading) "Loading calls…" else "No Recents",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            else -> {
                val entries = state.filteredRecents
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 108.dp)
                ) {
                    items(count = entries.size, key = { entries[it].id }) { idx ->
                        val item = entries[idx]
                        val isFirst = idx == 0
                        val isLast = idx == entries.lastIndex
                        val topR = if (isFirst) 24.dp else 0.dp
                        val botR = if (isLast) 24.dp else 0.dp
                        val rowShape = RoundedCornerShape(topStart = topR, topEnd = topR, bottomStart = botR, bottomEnd = botR)

                        SwipeableRecentRow(
                            item = item,
                            shape = rowShape,
                            showDivider = !isLast,
                            swipeEnabled = state.swipeCardsEnabled,
                            onCall = { onCall(item.displayName(), item.phone, item.photoUri) },
                            onOpenDetails = { onOpenDetails(ContactDetailTarget(item.displayName(), item.phone, item.photoUri)) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedMenuCall = item
                            },
                            onDelete = { onDeleteEntry(item.id) },
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(180),
                                fadeOutSpec = tween(180),
                                placementSpec = spring(dampingRatio = 0.80f, stiffness = 420f)
                            )
                        )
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SwipeableRecentRow(
    item: CallLogItem,
    shape: RoundedCornerShape,
    showDivider: Boolean,
    swipeEnabled: Boolean,
    onCall: () -> Unit,
    onOpenDetails: () -> Unit,
    onLongClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val haptic = LocalHapticFeedback.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val thresholdPx = with(density) { 88.dp.toPx() }
    val maxSwipePx = with(density) { 128.dp.toPx() }

    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.968f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = androidx.compose.animation.core.Spring.StiffnessMedium),
        label = "recentPressScale"
    )

    var dragX by remember(item.id) { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var hitHaptic by remember(item.id) { mutableStateOf(false) }
    var isDeleting by remember(item.id) { mutableStateOf(false) }
    val animX by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isDeleting) -1000f else dragX,
        animationSpec = if (isDeleting) tween(220) else spring(dampingRatio = 0.72f, stiffness = 460f),
        finishedListener = { v -> if (isDeleting && v <= -900f) onDelete() },
        label = "recentSwipeX"
    )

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

    androidx.compose.animation.AnimatedVisibility(
        visible = !isDeleting,
        exit = androidx.compose.animation.shrinkVertically(tween(200)) + androidx.compose.animation.fadeOut(tween(170)),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .then(
                    if (swipeEnabled) {
                        Modifier.pointerInput(item.id) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    when {
                                        dragX >= thresholdPx -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            dragX = 0f
                                            onCall()
                                        }
                                        dragX <= -thresholdPx -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            isDeleting = true
                                        }
                                        else -> dragX = 0f
                                    }
                                    hitHaptic = false
                                },
                                onDragCancel = { dragX = 0f; hitHaptic = false },
                                onHorizontalDrag = { _, delta ->
                                    dragX = (dragX + delta).coerceIn(-maxSwipePx, maxSwipePx)
                                    val crossed = kotlin.math.abs(dragX) >= thresholdPx
                                    if (crossed && !hitHaptic) {
                                        hitHaptic = true
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (!crossed) {
                                        hitHaptic = false
                                    }
                                }
                            )
                        }
                    } else Modifier
                )
        ) {
            // Swipe Reveal Background (Green Call on Right / Crimson Delete on Left)
            if (animX > 6f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(palette.accentGreen.copy(alpha = if (dragX >= thresholdPx) 0.90f else 0.30f)),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.padding(start = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_phone), null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Call", color = Color.White, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }
            } else if (animX < -6f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(palette.accentRed.copy(alpha = if (dragX <= -thresholdPx) 0.90f else 0.32f)),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Row(
                        modifier = Modifier.padding(end = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Delete", color = Color.White, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        Spacer(Modifier.width(6.dp))
                        Icon(painterResource(R.drawable.ic_close), null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = animX
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .background(palette.surfaceGlass)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = onCall,
                            onLongClick = onLongClick
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassAvatar(
                        photoUri = item.photoUri,
                        initial = item.initial(),
                        size = 42.dp,
                        fontSizeSp = 16f,
                        accentBackground = if (item.type == CallType.MISSED) palette.accentRedSoft else palette.accentBlueSoft,
                        accentText = if (item.type == CallType.MISSED) palette.accentRed else palette.accentBlue
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.displayName(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (item.type == CallType.MISSED) palette.accentRed else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(typeIcon), typeLabel, tint = typeTint, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "$typeLabel • ${DialerFormatter.formatForDisplay(item.phone)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = DialerFormatter.formatTimestamp(item.timestamp),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textTertiary
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenDetails),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(painterResource(R.drawable.ic_info), "Details", tint = palette.accentBlue, modifier = Modifier.size(18.dp))
                    }
                }
                if (showDivider) {
                    HorizontalDivider(
                        color = palette.divider,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 68.dp, end = 14.dp)
                    )
                }
            }
        }
    }
}
