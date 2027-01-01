package com.my.dialer.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.my.dialer.R
import com.my.dialer.data.ContactDetailTarget
import com.my.dialer.data.ContactItem
import com.my.dialer.data.DialerFormatter
import com.my.dialer.ui.components.GlassActionSheetDialog
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.GlassMenuAction
import com.my.dialer.ui.components.LiquidGlassSearchBar
import com.my.dialer.ui.components.PermissionRationaleCard
import com.my.dialer.ui.components.ScreenHeader
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactsScreen(
    state: DialerUiState,
    backdrop: Backdrop,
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
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var selectedMenuContact by remember { mutableStateOf<ContactItem?>(null) }

    val grouped = remember(state.filteredContacts) {
        state.filteredContacts.groupBy { c ->
            val first = c.name.trim().firstOrNull()?.uppercaseChar()
            if (first != null && first.isLetter()) first.toString() else "#"
        }.toSortedMap()
    }
    val letters = remember(grouped) { grouped.keys.toList() }

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Contacts",
            backdrop = backdrop,
            trailingActionIcon = R.drawable.ic_add,
            trailingContentDescription = "New contact",
            onTrailingClick = onAddContact
        )

        LiquidGlassSearchBar(
            query = state.contactsQuery,
            onQueryChange = onQueryChange,
            placeholder = "Search",
            backdrop = backdrop,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(10.dp))

        when {
            !state.hasContactsPermission -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PermissionRationaleCard(
                        iconRes = R.drawable.ic_contacts,
                        title = "Contacts Access",
                        description = "Allow contacts permission to browse, search, pin favorites, and place calls.",
                        buttonLabel = "Grant Permission",
                        onAction = onRequestPermission
                    )
                }
            }

            state.filteredContacts.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (state.isLoading) "Loading contacts…" else "No Contacts Found",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textSecondary
                    )
                }
            }

            else -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 28.dp, top = 2.dp, bottom = 108.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Authentic iOS "My Card" Profile Row
                        if (state.contactsQuery.isBlank()) {
                            item(key = "my_card") {
                                val cardShape = RoundedCornerShape(24.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(cardShape)
                                        .background(palette.surfaceGlass)
                                        .border(0.85.dp, palette.cardBorderBrush, cardShape)
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GlassAvatar(
                                        photoUri = null,
                                        initial = state.profileName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                                        size = 54.dp,
                                        fontSizeSp = 22f
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column {
                                        Text(
                                            text = state.profileName,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = "My Card",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // Inset Grouped A-Z Sections
                        grouped.forEach { (letter, list) ->
                            item(key = "sec_$letter") {
                                val secShape = RoundedCornerShape(22.dp)
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = letter,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        ),
                                        color = palette.textSecondary,
                                        modifier = Modifier.padding(start = 12.dp, bottom = 5.dp)
                                    )
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(secShape)
                                            .background(palette.surfaceGlass)
                                            .border(0.85.dp, palette.cardBorderBrush, secShape)
                                    ) {
                                        list.forEachIndexed { idx, contact ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .combinedClickable(
                                                        onClick = {
                                                            onOpenDetails(
                                                                ContactDetailTarget(contact.name, contact.phone, contact.photoUri, contact.id)
                                                            )
                                                        },
                                                        onLongClick = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            selectedMenuContact = contact
                                                        }
                                                    )
                                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                GlassAvatar(
                                                    photoUri = contact.photoUri,
                                                    initial = contact.initial(),
                                                    size = 38.dp,
                                                    fontSizeSp = 15f
                                                )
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
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(palette.accentBlueSoft)
                                                        .clickable { onCall(contact.name, contact.phone, contact.photoUri) },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        painter = painterResource(R.drawable.ic_phone),
                                                        contentDescription = "Call ${contact.name}",
                                                        tint = palette.accentBlue,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            if (idx != list.lastIndex) {
                                                HorizontalDivider(
                                                    color = palette.divider,
                                                    thickness = 0.5.dp,
                                                    modifier = Modifier.padding(start = 64.dp, end = 14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Right-Edge iOS A-Z Quick Index Rail
                    if (letters.size > 3) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 4.dp, bottom = 72.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            letters.forEachIndexed { idx, letter ->
                                Text(
                                    text = letter,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accentBlue,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val offset = if (state.contactsQuery.isBlank()) idx + 1 else idx
                                            scope.launch { listState.animateScrollToItem(offset) }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                )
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
