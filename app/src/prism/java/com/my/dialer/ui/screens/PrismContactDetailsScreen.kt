package com.my.dialer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.my.dialer.R
import com.my.dialer.data.ContactDetailTarget
import com.my.dialer.data.DialerFormatter
import com.my.dialer.ui.components.PrismAvatar
import com.my.dialer.ui.components.PrismCard
import com.my.dialer.ui.components.PrismIconOrb
import com.my.dialer.ui.components.PrismPillButton
import com.my.dialer.ui.theme.LocalPrismPalette
import com.my.dialer.ui.viewmodel.DialerUiState
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle

@Composable
fun PrismContactDetailsScreen(
    target: ContactDetailTarget,
    state: DialerUiState,
    backdrop: PrismalBackdrop,
    onBack: () -> Unit,
    onCall: (name: String, phone: String, photoUri: String?) -> Unit,
    onMessage: (String) -> Unit,
    onToggleFavorite: (name: String, phone: String, photoUri: String?, contactId: String?) -> Unit,
    onShare: (name: String, phone: String) -> Unit,
    onCopy: (String) -> Unit,
    onToggleBlock: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    val isFav = state.favorites.any { it.phone == target.phone }
    val isBlocked = state.blockedNumbers.contains(DialerFormatter.normalizeNumber(target.phone))

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                PrismIconOrb(R.drawable.ic_arrow_back, "Back", backdrop = backdrop, onClick = onBack)
                PrismIconOrb(
                    if (isFav) R.drawable.ic_star_filled else R.drawable.ic_star_outline,
                    "Favorite",
                    backdrop = backdrop,
                    tint = if (isFav) palette.accentAmber else palette.textPrimary,
                    onClick = { onToggleFavorite(target.displayName(), target.phone, target.photoUri, target.contactId) }
                )
            }
        }
        item {
            PrismCard(backdrop = backdrop, shape = PrismalRoundedRectangle(30.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PrismAvatar(photoUri = target.photoUri, initial = target.initial(), size = 92.dp, fontSizeSp = 36f, showPrismRing = true)
                    Spacer(Modifier.height(14.dp))
                    Text(target.displayName(), style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                    Text(DialerFormatter.formatForDisplay(target.phone), style = MaterialTheme.typography.bodyLarge, color = palette.textSecondary)
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        PrismPillButton("Call", R.drawable.ic_phone, tint = palette.accentGreen, onClick = { onCall(target.displayName(), target.phone, target.photoUri) }, modifier = Modifier.weight(1f))
                        PrismPillButton("SMS", R.drawable.ic_message, isPrimary = true, onClick = { onMessage(target.phone) }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            PrismCard(backdrop = backdrop, shape = PrismalRoundedRectangle(24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PrismPillButton("Copy", R.drawable.ic_copy, onClick = { onCopy(target.phone) }, modifier = Modifier.weight(1f))
                    PrismPillButton("Share", R.drawable.ic_share, onClick = { onShare(target.displayName(), target.phone) }, modifier = Modifier.weight(1f))
                    PrismPillButton(if (isBlocked) "Unblock" else "Block", R.drawable.ic_block, tint = if (isBlocked) palette.accentRed else null, onClick = { onToggleBlock(target.phone) }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
