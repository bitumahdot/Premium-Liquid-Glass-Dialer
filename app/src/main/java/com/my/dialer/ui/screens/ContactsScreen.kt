package com.my.dialer.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.my.dialer.R
import com.my.dialer.data.ContactDetailTarget
import com.my.dialer.data.ContactItem
import com.my.dialer.data.DialerFormatter
import com.my.dialer.ui.components.GlassActionSheetDialog
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.GlassMenuAction
import com.my.dialer.ui.components.GlassRowCard
import com.my.dialer.ui.components.LiquidGlassIconButton
import com.my.dialer.ui.components.LiquidGlassSearchBar
import com.my.dialer.ui.components.PermissionRationaleCard
import com.my.dialer.ui.components.ScreenHeader
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState
import dev.chrisbanes.haze.HazeState

@Composable
fun ContactsScreen(
    state: DialerUiState,
    hazeState: HazeState,
    onQueryChange: (String) -> Unit,
    onRequestPermission: () -> Unit,
    onAddContact: () -> Unit,
    onCall: (name: String, phone: String, photoUri: String?) -> Unit,
    onMessage: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (name: String, phone: String) -> Unit,
    onOpenDetails: (ContactDetailTarget) -> Unit,
    onToggleFavorite: (name: String, phone: String, photoUri: String?) -> Unit,
    onToggleBlock: (String) -> Unit,
    onEditSystemContact: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    var selectedMenuContact by remember { mutableStateOf<ContactItem?>(null) }

    val grouped = remember(state.filteredContacts) {
        state.filteredContacts.groupBy { c ->
            val first = c.name.trim().firstOrNull()?.uppercaseChar()
            if (first != null && first.isLetter()) first.toString() else "#"
        }.toSortedMap()
    }

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Contacts",
            hazeState = hazeState,
            trailingActionIcon = R.drawable.ic_person_add,
            trailingContentDescription = "New contact",
            onTrailingClick = onAddContact
        )

        LiquidGlassSearchBar(
            query = state.contactsQuery,
            onQueryChange = onQueryChange,
            placeholder = "Search name, number, or T9…",
            hazeState = hazeState,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(10.dp))

        when {
            !state.hasContactsPermission -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PermissionRationaleCard(
                        iconRes = R.drawable.ic_contacts,
                        title = "Contacts access",
                        description = "Allow contacts permission to browse, search, pin favorites, and place calls.",
                        buttonLabel = "Grant Permission",
                        onAction = onRequestPermission
                    )
                }
            }

            state.filteredContacts.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (state.isLoading) "Loading contacts…" else "No contacts found",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textSecondary
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    grouped.forEach { (letter, list) ->
                        item(key = "hdr_$letter") {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accentBlue,
                                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 2.dp)
                            )
                        }
                        items(list, key = { "${it.id}_${it.phone}" }) { contact ->
                            GlassRowCard(
                                modifier = Modifier.animateItem(),
                                swipeEnabled = state.swipeCardsEnabled,
                                onClick = {
                                    onOpenDetails(
                                        ContactDetailTarget(contact.name, contact.phone, contact.photoUri, contact.id)
                                    )
                                },
                                onLongClick = { selectedMenuContact = contact },
                                onSwipeCall = { onCall(contact.name, contact.phone, contact.photoUri) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GlassAvatar(photoUri = contact.photoUri, initial = contact.initial(), size = 44.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = DialerFormatter.formatForDisplay(contact.phone),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    LiquidGlassIconButton(
                                        iconRes = R.drawable.ic_phone,
                                        contentDescription = "Call ${contact.name}",
                                        size = 40.dp,
                                        iconSize = 18.dp,
                                        tint = palette.accentBlue,
                                        containerTint = palette.accentBlueSoft,
                                        onClick = { onCall(contact.name, contact.phone, contact.photoUri) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedMenuContact?.let { contact ->
        val isFav = state.favorites.any { DialerFormatter.numbersMatch(it.phone, contact.phone) }
        val isBlocked = state.blockedNumbers.any { DialerFormatter.numbersMatch(it, contact.phone) }
        GlassActionSheetDialog(
            title = contact.name,
            subtitle = contact.phone,
            photoUri = contact.photoUri,
            initial = contact.initial(),
            hazeState = hazeState,
            onDismiss = { selectedMenuContact = null },
            actions = listOf(
                GlassMenuAction("Call", R.drawable.ic_phone, accentColor = palette.accentBlue) {
                    onCall(contact.name, contact.phone, contact.photoUri)
                },
                GlassMenuAction("Send Message", R.drawable.ic_message) { onMessage(contact.phone) },
                GlassMenuAction("View Details", R.drawable.ic_info) {
                    onOpenDetails(ContactDetailTarget(contact.name, contact.phone, contact.photoUri, contact.id))
                },
                GlassMenuAction(
                    if (isFav) "Remove from Favorites" else "Add to Favorites",
                    if (isFav) R.drawable.ic_star_filled else R.drawable.ic_star_outline
                ) { onToggleFavorite(contact.name, contact.phone, contact.photoUri) },
                GlassMenuAction("Edit Contact", R.drawable.ic_edit) { onEditSystemContact(contact.id) },
                GlassMenuAction("Copy Number", R.drawable.ic_copy) { onCopy(contact.phone) },
                GlassMenuAction("Share Contact", R.drawable.ic_share) { onShare(contact.name, contact.phone) },
                GlassMenuAction(
                    if (isBlocked) "Unblock Number" else "Block Number",
                    R.drawable.ic_block,
                    destructive = !isBlocked
                ) { onToggleBlock(contact.phone) }
            )
        )
    }
}
