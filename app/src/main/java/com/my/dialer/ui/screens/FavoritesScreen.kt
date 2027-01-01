package com.my.dialer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.my.dialer.ui.components.liquid.QweaBackdrop
import com.my.dialer.R
import com.my.dialer.data.ContactDetailTarget
import com.my.dialer.data.ContactItem
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.FavoriteItem
import com.my.dialer.ui.components.GlassActionSheetDialog
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.GlassDialogFrame
import com.my.dialer.ui.components.GlassMenuAction
import com.my.dialer.ui.components.LiquidGlassPanel
import com.my.dialer.ui.components.PillActionButton
import com.my.dialer.ui.components.ScreenHeader
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavoritesScreen(
    state: DialerUiState,
    backdrop: QweaBackdrop?,
    onCall: (name: String, phone: String, photoUri: String?) -> Unit,
    onMessage: (String) -> Unit,
    onShare: (name: String, phone: String) -> Unit,
    onCopy: (String) -> Unit,
    onOpenDetails: (ContactDetailTarget) -> Unit,
    onAddFavorite: (ContactItem) -> Unit,
    onRemoveFavorite: (String) -> Unit,
    onToggleBlock: (String) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val haptic = LocalHapticFeedback.current
    var showAddPicker by remember { mutableStateOf(false) }
    var selectedMenuFav by remember { mutableStateOf<FavoriteItem?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Favorites",
            backdrop = backdrop,
            secondaryActionIcon = R.drawable.ic_search,
            secondaryContentDescription = "Search",
            onSecondaryClick = onOpenSearch,
            trailingActionIcon = R.drawable.ic_add,
            trailingContentDescription = "Add favorite",
            onTrailingClick = { showAddPicker = true }
        )

        if (state.favorites.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassPanel(backdrop = backdrop, cornerRadius = 30.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(palette.accentBlueSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_star_filled),
                                contentDescription = null,
                                tint = palette.accentBlue,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "No Favorites",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Pin close contacts here for instant one-tap calling.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(20.dp))
                        PillActionButton(
                            label = "Add Favorite",
                            iconRes = R.drawable.ic_add,
                            filled = true,
                            onClick = { showAddPicker = true }
                        )
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.favorites, key = { it.phone }) { fav ->
                    val shape = RoundedCornerShape(24.dp)
                    val favInt = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val favPressed by favInt.collectIsPressedAsState()
                    val favScale by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (favPressed) 0.94f else 1f,
                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = androidx.compose.animation.core.Spring.StiffnessMedium),
                        label = "favTileScale"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .graphicsLayer {
                                scaleX = favScale
                                scaleY = favScale
                            }
                            .clip(shape)
                            .background(palette.surfaceGlass)
                            .border(0.85.dp, palette.cardBorderBrush, shape)
                            .combinedClickable(
                                interactionSource = favInt,
                                indication = null,
                                onClick = { onCall(fav.displayName(), fav.phone, fav.photoUri) },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedMenuFav = fav
                                }
                            )
                            .padding(14.dp)
                    ) {
                        // Top-right subtle iOS info badge
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceGlassSubtle)
                                .clickable {
                                    onOpenDetails(ContactDetailTarget(fav.displayName(), fav.phone, fav.photoUri))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_info),
                                contentDescription = "Details",
                                tint = palette.accentBlue,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            GlassAvatar(
                                photoUri = fav.photoUri,
                                initial = fav.initial(),
                                size = 62.dp,
                                fontSizeSp = 22f
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = fav.displayName(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = DialerFormatter.formatForDisplay(fav.phone),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.accentBlueSoft)
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_phone),
                                    contentDescription = null,
                                    tint = palette.accentBlue,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "Call",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accentBlue
                                )
                            }
                        }
                    }
                }

                // Quick "+ Add" Glass Tile
                item(key = "add_tile") {
                    val shape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(shape)
                            .background(palette.surfaceGlassSubtle)
                            .border(0.85.dp, palette.cardBorderBrush, shape)
                            .clickable { showAddPicker = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentBlueSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_add),
                                    contentDescription = "Add Favorite",
                                    tint = palette.accentBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Add Favorite",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accentBlue
                            )
                        }
                    }
                }
            }
        }
    }

    selectedMenuFav?.let { fav ->
        val isBlocked = state.blockedNumbers.any { DialerFormatter.numbersMatch(it, fav.phone) }
        GlassActionSheetDialog(
            title = fav.displayName(),
            subtitle = fav.phone,
            photoUri = fav.photoUri,
            initial = fav.initial(),
            onDismiss = { selectedMenuFav = null },
            actions = listOf(
                GlassMenuAction("Call", R.drawable.ic_phone, accentColor = palette.accentBlue) {
                    onCall(fav.displayName(), fav.phone, fav.photoUri)
                },
                GlassMenuAction("Send Message", R.drawable.ic_message) { onMessage(fav.phone) },
                GlassMenuAction("View Details", R.drawable.ic_info) {
                    onOpenDetails(ContactDetailTarget(fav.displayName(), fav.phone, fav.photoUri))
                },
                GlassMenuAction("Copy Number", R.drawable.ic_copy) { onCopy(fav.phone) },
                GlassMenuAction("Share Contact", R.drawable.ic_share) { onShare(fav.displayName(), fav.phone) },
                GlassMenuAction("Remove from Favorites", R.drawable.ic_star_outline, destructive = true) {
                    onRemoveFavorite(fav.phone)
                },
                GlassMenuAction(
                    if (isBlocked) "Unblock Number" else "Block Number",
                    R.drawable.ic_block,
                    destructive = !isBlocked
                ) { onToggleBlock(fav.phone) }
            )
        )
    }

    if (showAddPicker) {
        GlassDialogFrame(
            title = "Add Favorite",
            onDismiss = { showAddPicker = false }
        ) {
            if (state.contacts.isEmpty()) {
                Text(
                    text = "No contacts available yet. Grant Contacts permission or add a contact first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.contacts, key = { "${it.id}_${it.phone}" }) { contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.surfaceGlassSubtle)
                                .border(0.7.dp, palette.cardBorderBrush, RoundedCornerShape(18.dp))
                                .clickable {
                                    onAddFavorite(contact)
                                    showAddPicker = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassAvatar(photoUri = contact.photoUri, initial = contact.initial(), size = 38.dp, fontSizeSp = 14f)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = contact.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = DialerFormatter.formatForDisplay(contact.phone),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                PillActionButton(label = "Close", onClick = { showAddPicker = false })
            }
        }
    }
}
