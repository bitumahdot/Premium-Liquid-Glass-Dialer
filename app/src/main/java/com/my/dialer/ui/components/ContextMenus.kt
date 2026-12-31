package com.my.dialer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.ui.theme.DialerGlassStyles
import com.my.dialer.ui.theme.LocalDialerGlass
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur

data class GlassMenuAction(
    val label: String,
    val iconRes: Int,
    val destructive: Boolean = false,
    val accentColor: Color? = null,
    val onClick: () -> Unit
)

/**
 * Floating Liquid Glass quick-action menu displayed on long-press of recents, contacts, or favorites.
 */
@Composable
fun GlassActionSheetDialog(
    title: String,
    subtitle: String,
    photoUri: String?,
    initial: String,
    actions: List<GlassMenuAction>,
    hazeState: HazeState,
    onDismiss: () -> Unit
) {
    val palette = LocalDialerGlass.current
    val shape = RoundedCornerShape(30.dp)
    val blurStyle = DialerGlassStyles.rememberFrostedBlur(palette, 28.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(shape)
                .hazeBlur(
                    input = HazeInput.Sources(hazeState),
                    style = blurStyle,
                    performanceMode = HazePerformanceMode.Balanced
                )
                .background(palette.surfaceGlassStrong)
                .border(0.9.dp, palette.cardBorderBrush, shape)
                .padding(vertical = 18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassAvatar(photoUri = photoUri, initial = initial, size = 48.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = DialerFormatter.formatForDisplay(subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    LiquidGlassIconButton(
                        iconRes = R.drawable.ic_close,
                        contentDescription = "Close menu",
                        size = 36.dp,
                        iconSize = 18.dp,
                        onClick = onDismiss
                    )
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(6.dp))

                actions.forEachIndexed { idx, action ->
                    val fg = when {
                        action.destructive -> palette.accentRed
                        action.accentColor != null -> action.accentColor
                        else -> palette.textPrimary
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                action.onClick()
                            }
                            .padding(horizontal = 20.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (action.destructive) palette.accentRedSoft
                                    else palette.accentBlueSoft.copy(alpha = 0.55f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(action.iconRes),
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = fg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (idx != actions.lastIndex) {
                        HorizontalDivider(
                            color = palette.divider.copy(alpha = 0.55f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 68.dp, end = 20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionRationaleCard(
    iconRes: Int,
    title: String,
    description: String,
    buttonLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current
    GlassRowCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(palette.accentBlueSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = palette.accentBlue,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(Modifier.height(16.dp))
            PillActionButton(
                label = buttonLabel,
                filled = true,
                onClick = onAction
            )
        }
    }
}
