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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.ui.components.PrismAvatar
import com.my.dialer.ui.components.PrismCard
import com.my.dialer.ui.components.PrismIconOrb
import com.my.dialer.ui.components.PrismPillButton
import com.my.dialer.ui.components.PrismSearchBar
import com.my.dialer.ui.theme.LocalPrismPalette
import com.my.dialer.ui.viewmodel.DialerUiState
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle

/**
 * Distinct Prism Contacts directory with grouped iridescent letter pills & card stacks.
 */
@Composable
fun PrismContactsScreen(
    state: DialerUiState,
    backdrop: PrismalBackdrop,
    onQueryChange: (String) -> Unit,
    onRequestPermission: () -> Unit,
    onAddContact: () -> Unit,
    onCall: (name: String, phone: String, photoUri: String?) -> Unit,
    onOpenDetails: (name: String, phone: String, photoUri: String?, contactId: String?) -> Unit,
    onToggleFavorite: (name: String, phone: String, photoUri: String?, contactId: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    val grouped = remember(state.filteredContacts) {
        state.filteredContacts.groupBy {
            it.name.trim().firstOrNull()?.uppercaseChar()?.takeIf { c -> c.isLetter() }?.toString() ?: "#"
        }.toSortedMap()
    }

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
                    Text("${state.contacts.size} PEOPLE", style = MaterialTheme.typography.labelSmall, color = palette.accentSecondary)
                    Text("Contacts", style = MaterialTheme.typography.headlineLarge, color = palette.textPrimary)
                }
                PrismIconOrb(R.drawable.ic_person_add, "Add contact", backdrop = backdrop, onClick = onAddContact)
            }
        }

        item {
            PrismSearchBar(
                query = state.contactsQuery,
                onQueryChange = onQueryChange,
                placeholder = "Find a contact…",
                backdrop = backdrop
            )
        }

        if (!state.hasContactsPermission) {
            item {
                PrismCard(backdrop = backdrop, shape = PrismalRoundedRectangle(26.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Contacts access needed", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text("Allow Contacts permission to search and dial your address book.", color = palette.textSecondary, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(14.dp))
                        PrismPillButton("Grant Access", isPrimary = true, onClick = onRequestPermission)
                    }
                }
            }
        } else if (state.filteredContacts.isEmpty()) {
            item {
                PrismCard(backdrop = backdrop, shape = PrismalRoundedRectangle(24.dp)) {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        Text("No matching contacts", color = palette.textSecondary)
                    }
                }
            }
        } else {
            grouped.forEach { (letter, list) ->
                item(key = "hdr_$letter") {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.prismAccentBrush)
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(letter, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f).height(1.dp).background(palette.divider))
                    }
                }
                items(list, key = { "${it.id}_${it.phone}" }) { contact ->
                    val isFav = state.favorites.any { it.phone == contact.phone }
                    PrismCard(
                        backdrop = backdrop,
                        shape = PrismalRoundedRectangle(20.dp),
                        swipeEnabled = state.swipeCardsEnabled,
                        onClick = { onOpenDetails(contact.name, contact.phone, contact.photoUri, contact.id) },
                        onSwipeCall = { onCall(contact.name, contact.phone, contact.photoUri) },
                        modifier = Modifier.animateItem()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PrismAvatar(photoUri = contact.photoUri, initial = contact.initial(), size = 44.dp, fontSizeSp = 16f)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(DialerFormatter.formatForDisplay(contact.phone), style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, maxLines = 1)
                            }
                            Icon(
                                painterResource(if (isFav) R.drawable.ic_star_filled else R.drawable.ic_star_outline),
                                "Favorite",
                                tint = if (isFav) palette.accentAmber else palette.textTertiary,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleFavorite(contact.name, contact.phone, contact.photoUri, contact.id) }
                                    .padding(7.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(palette.accentGreenSoft)
                                    .clickable { onCall(contact.name, contact.phone, contact.photoUri) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(painterResource(R.drawable.ic_phone), "Call", tint = palette.accentGreen, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
