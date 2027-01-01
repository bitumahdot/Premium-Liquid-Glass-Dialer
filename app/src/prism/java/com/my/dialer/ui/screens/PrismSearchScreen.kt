package com.my.dialer.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.ui.components.PrismAvatar
import com.my.dialer.ui.components.PrismCard
import com.my.dialer.ui.components.PrismIconOrb
import com.my.dialer.ui.components.PrismSearchBar
import com.my.dialer.ui.theme.LocalPrismPalette
import com.my.dialer.ui.viewmodel.DialerUiState
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle

@Composable
fun PrismSearchScreen(
    state: DialerUiState,
    backdrop: PrismalBackdrop,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onCall: (name: String, phone: String, photoUri: String?) -> Unit,
    onOpenDetails: (name: String, phone: String, photoUri: String?, contactId: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    val matches = if (state.globalSearchQuery.isBlank()) state.contacts.take(30)
        else state.contacts.filter { DialerFormatter.matchesContactQuery(it.name, it.phone, state.globalSearchQuery) }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            PrismIconOrb(R.drawable.ic_arrow_back, "Back", backdrop = backdrop, onClick = onClose)
            Spacer(Modifier.width(10.dp))
            PrismSearchBar(
                query = state.globalSearchQuery,
                onQueryChange = onQueryChange,
                placeholder = "Search people or numbers…",
                backdrop = backdrop,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(14.dp))
        LazyColumn(
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(matches, key = { "${it.id}_${it.phone}" }) { contact ->
                PrismCard(
                    backdrop = backdrop,
                    shape = PrismalRoundedRectangle(20.dp),
                    onClick = { onOpenDetails(contact.name, contact.phone, contact.photoUri, contact.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PrismAvatar(photoUri = contact.photoUri, initial = contact.initial(), size = 42.dp, fontSizeSp = 16f)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(contact.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(DialerFormatter.formatForDisplay(contact.phone), style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                        PrismIconOrb(
                            R.drawable.ic_phone,
                            "Call",
                            size = 36.dp,
                            iconSize = 17.dp,
                            tint = palette.accentGreen,
                            containerTint = palette.accentGreenSoft,
                            onClick = { onCall(contact.name, contact.phone, contact.photoUri) }
                        )
                    }
                }
            }
        }
    }
}
