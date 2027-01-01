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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.my.dialer.R
import com.my.dialer.data.ContactDetailTarget
import com.my.dialer.data.DialerFormatter
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.GlassRowCard
import com.my.dialer.ui.components.LiquidGlassIconButton
import com.my.dialer.ui.components.LiquidGlassSearchBar
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState
import com.my.dialer.ui.components.liquid.QweaBackdrop

/**
 * Dedicated Liquid Glass Search interface searching Contacts, Recents, and T9 digits simultaneously.
 */
@Composable
fun SearchScreen(
    state: DialerUiState,
    backdrop: QweaBackdrop?,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onCall: (name: String, phone: String, photoUri: String?) -> Unit,
    onOpenDetails: (ContactDetailTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    val q = state.globalSearchQuery.trim()

    val contactResults = remember(state.contacts, q) {
        if (q.isEmpty()) state.contacts.take(6)
        else state.contacts.filter { DialerFormatter.matchesContactQuery(it.name, it.phone, q) }.take(30)
    }
    val recentResults = remember(state.callLog, q) {
        if (q.isEmpty()) state.callLog.take(5)
        else state.callLog.filter { DialerFormatter.matchesContactQuery(it.displayName(), it.phone, q) }.take(25)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidGlassIconButton(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = "Back",
                backdrop = backdrop,
                onClick = onClose
            )
            Spacer(Modifier.width(10.dp))
            LiquidGlassSearchBar(
                query = state.globalSearchQuery,
                onQueryChange = onQueryChange,
                placeholder = "Search contacts, history, or T9…",
                backdrop = backdrop,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        if (q.isNotEmpty() && DialerFormatter.isValidDialableNumber(q) && contactResults.isEmpty()) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                GlassRowCard(onClick = { onCall("", q, null) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassIconButton(
                            iconRes = R.drawable.ic_phone,
                            contentDescription = "Dial $q",
                            size = 40.dp,
                            iconSize = 18.dp,
                            tint = palette.accentGreen,
                            containerTint = palette.accentGreenSoft,
                            onClick = { onCall("", q, null) }
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Call ${DialerFormatter.formatForDisplay(q)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Direct dial",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (contactResults.isNotEmpty()) {
                item(key = "hdr_contacts") {
                    Text(
                        text = if (q.isEmpty()) "Suggested Contacts" else "Contacts (${contactResults.size})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accentBlue,
                        modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp)
                    )
                }
                items(contactResults, key = { "sc_${it.id}_${it.phone}" }) { contact ->
                    GlassRowCard(
                        onClick = {
                            onOpenDetails(ContactDetailTarget(contact.name, contact.phone, contact.photoUri, contact.id))
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassAvatar(photoUri = contact.photoUri, initial = contact.initial(), size = 42.dp)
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
                            LiquidGlassIconButton(
                                iconRes = R.drawable.ic_phone,
                                contentDescription = "Call ${contact.name}",
                                size = 38.dp,
                                iconSize = 18.dp,
                                tint = palette.accentBlue,
                                containerTint = palette.accentBlueSoft,
                                onClick = { onCall(contact.name, contact.phone, contact.photoUri) }
                            )
                        }
                    }
                }
            }

            if (recentResults.isNotEmpty()) {
                item(key = "hdr_recents") {
                    Text(
                        text = if (q.isEmpty()) "Recent Calls" else "History (${recentResults.size})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accentBlue,
                        modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 2.dp)
                    )
                }
                items(recentResults, key = { "sr_${it.id}" }) { item ->
                    GlassRowCard(
                        onClick = { onOpenDetails(ContactDetailTarget(item.displayName(), item.phone, item.photoUri)) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassAvatar(photoUri = item.photoUri, initial = item.initial(), size = 42.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.displayName(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${DialerFormatter.formatForDisplay(item.phone)} · ${DialerFormatter.formatTimestamp(item.timestamp)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            LiquidGlassIconButton(
                                iconRes = R.drawable.ic_phone,
                                contentDescription = "Call ${item.displayName()}",
                                size = 38.dp,
                                iconSize = 18.dp,
                                tint = palette.accentBlue,
                                containerTint = palette.accentBlueSoft,
                                onClick = { onCall(item.displayName(), item.phone, item.photoUri) }
                            )
                        }
                    }
                }
            }

            if (q.isNotEmpty() && contactResults.isEmpty() && recentResults.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matching contacts or calls",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}
