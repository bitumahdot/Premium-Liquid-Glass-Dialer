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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.FavoriteItem
import com.my.dialer.ui.components.PrismAvatar
import com.my.dialer.ui.components.PrismCard
import com.my.dialer.ui.components.PrismDialogFrame
import com.my.dialer.ui.components.PrismIconOrb
import com.my.dialer.ui.components.PrismPillButton
import com.my.dialer.ui.theme.LocalPrismPalette
import com.my.dialer.ui.viewmodel.DialerUiState
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle

/**
 * Distinct Prism Favorites design:
 *  - Top "Quick Orbit" horizontal story-ring avatar carousel
 *  - Asymmetric "Bento Speed Grid" (featured wide hero tile + 2-column compact prism tiles)
 */
@Composable
fun PrismFavoritesScreen(
    state: DialerUiState,
    backdrop: PrismalBackdrop,
    onCall: (name: String, phone: String, photoUri: String?) -> Unit,
    onMessage: (String) -> Unit,
    onOpenDetails: (name: String, phone: String, photoUri: String?, contactId: String?) -> Unit,
    onAddFavorite: (name: String, phone: String, photoUri: String?, contactId: String?) -> Unit,
    onRemoveFavorite: (String) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PRISM DIALER",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentSecondary
                    )
                    Text(
                        text = "Favorites",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.textPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrismIconOrb(R.drawable.ic_search, "Search", backdrop = backdrop, onClick = onOpenSearch)
                    PrismIconOrb(R.drawable.ic_add, "Add favorite", backdrop = backdrop, onClick = { showAddDialog = true })
                }
            }
        }

        if (state.favorites.isEmpty()) {
            item {
                PrismCard(backdrop = backdrop, shape = PrismalRoundedRectangle(28.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(palette.prismAccentBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(painterResource(R.drawable.ic_star_filled), null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("Your Quick Orbit is empty", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Pin your closest people for one-tap Prism calling.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Spacer(Modifier.height(16.dp))
                        PrismPillButton("Pin Contact", iconRes = R.drawable.ic_add, isPrimary = true, onClick = { showAddDialog = true })
                    }
                }
            }
        } else {
            // Story-ring horizontal Quick Orbit carousel
            item {
                Column {
                    Text(
                        text = "QUICK ORBIT",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.favorites, key = { "orbit_${it.phone}" }) { fav ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(72.dp)
                                    .clickable { onCall(fav.name, fav.phone, fav.photoUri) }
                            ) {
                                PrismAvatar(
                                    photoUri = fav.photoUri,
                                    initial = fav.initial(),
                                    size = 64.dp,
                                    fontSizeSp = 22f,
                                    showPrismRing = true
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = fav.displayName().substringBefore(" "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Asymmetric Featured Bento Hero Tile (first favorite)
            val hero = state.favorites.first()
            item(key = "hero_${hero.phone}") {
                PrismCard(
                    backdrop = backdrop,
                    shape = PrismalRoundedRectangle(28.dp),
                    onClick = { onCall(hero.name, hero.phone, hero.photoUri) },
                    onLongClick = { onOpenDetails(hero.name, hero.phone, hero.photoUri, null) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(palette.accentPrimary.copy(alpha = 0.24f), Color.Transparent)
                                )
                            )
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PrismAvatar(photoUri = hero.photoUri, initial = hero.initial(), size = 62.dp, fontSizeSp = 24f, showPrismRing = true)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PRIMARY CONTACT", style = MaterialTheme.typography.labelSmall, color = palette.accentSecondary)
                            Text(hero.displayName(), style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary, maxLines = 1)
                            Text(DialerFormatter.formatForDisplay(hero.phone), style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.accentGreen)
                                .clickable { onCall(hero.name, hero.phone, hero.photoUri) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(painterResource(R.drawable.ic_phone), "Call", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }

            // Remaining favorites in crisp 2-column Bento Prism Grid
            val rest = state.favorites.drop(1).chunked(2)
            items(rest) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { fav ->
                        BentoFavoriteTile(
                            fav = fav,
                            backdrop = backdrop,
                            onCall = { onCall(fav.name, fav.phone, fav.photoUri) },
                            onMessage = { onMessage(fav.phone) },
                            onDetails = { onOpenDetails(fav.name, fav.phone, fav.photoUri, null) },
                            onRemove = { onRemoveFavorite(fav.phone) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    if (showAddDialog) {
        PrismDialogFrame(onDismiss = { showAddDialog = false }, title = "Pin to Quick Orbit") {
            val candidates = state.contacts.filter { c -> state.favorites.none { it.phone == c.phone } }.take(8)
            if (candidates.isEmpty()) {
                Text("All available contacts are already pinned.", color = palette.textSecondary)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height((candidates.size * 60).coerceAtMost(320).dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(candidates, key = { it.id + it.phone }) { contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.surfaceElevated)
                                .clickable {
                                    onAddFavorite(contact.name, contact.phone, contact.photoUri, contact.id)
                                    showAddDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PrismAvatar(photoUri = contact.photoUri, initial = contact.initial(), size = 38.dp, fontSizeSp = 15f)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, maxLines = 1)
                                Text(DialerFormatter.formatForDisplay(contact.phone), style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            }
                            Icon(painterResource(R.drawable.ic_add), null, tint = palette.accentSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            PrismPillButton("Done", onClick = { showAddDialog = false }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun BentoFavoriteTile(
    fav: FavoriteItem,
    backdrop: PrismalBackdrop,
    onCall: () -> Unit,
    onMessage: () -> Unit,
    onDetails: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    PrismCard(
        modifier = modifier,
        backdrop = backdrop,
        shape = PrismalRoundedRectangle(24.dp),
        onClick = onCall,
        onLongClick = onDetails
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                PrismAvatar(photoUri = fav.photoUri, initial = fav.initial(), size = 48.dp, fontSizeSp = 18f)
                Icon(
                    painterResource(R.drawable.ic_close),
                    "Unpin",
                    tint = palette.textTertiary,
                    modifier = Modifier.size(18.dp).clip(CircleShape).clickable(onClick = onRemove).padding(2.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(fav.displayName(), style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(DialerFormatter.formatForDisplay(fav.phone), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp), color = palette.textSecondary, maxLines = 1)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(12.dp)).background(palette.accentGreenSoft).clickable(onClick = onCall),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_phone), "Call", tint = palette.accentGreen, modifier = Modifier.size(16.dp))
                }
                Box(
                    modifier = Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(12.dp)).background(palette.accentSoft).clickable(onClick = onMessage),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_message), "Message", tint = palette.accentPrimary, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
