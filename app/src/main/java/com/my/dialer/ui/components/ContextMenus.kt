package com.my.dialer.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.liquidglass.GlassMaterial
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.ui.components.liquid.QweaBackdrop
import com.my.dialer.ui.components.liquid.QweaGlassBox
import com.my.dialer.ui.theme.LocalDialerGlass

data class GlassMenuAction(
    val label: String,
    val iconRes: Int,
    val destructive: Boolean = false,
    val accentColor: Color? = null,
    val onClick: () -> Unit
)

/**
 * Floating in-window QWEA0 Liquid Glass quick-action sheet displayed on long-press of recents,
 * contacts, or favorites.
 */
@Composable
fun GlassActionSheetDialog(
    title: String,
    subtitle: String,
    photoUri: String?,
    initial: String,
    actions: List<GlassMenuAction>,
    onDismiss: () -> Unit
) {
    val modalHost = LocalGlassModalHost.current
    val currentTitle by rememberUpdatedState(title)
    val currentSubtitle by rememberUpdatedState(subtitle)
    val currentPhotoUri by rememberUpdatedState(photoUri)
    val currentInitial by rememberUpdatedState(initial)
    val currentActions by rememberUpdatedState(actions)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    if (modalHost != null) {
        val owner = remember { Any() }
        DisposableEffect(owner) {
            modalHost.show(owner = owner, onDismiss = { currentOnDismiss() }) { backdrop, _ ->
                ActionSheetBody(
                    title = currentTitle,
                    subtitle = currentSubtitle,
                    photoUri = currentPhotoUri,
                    initial = currentInitial,
                    actions = currentActions,
                    backdrop = backdrop,
                    onDismiss = { currentOnDismiss() }
                )
            }
            onDispose { modalHost.hideForOwner(owner) }
        }
    }
}

@Composable
private fun ActionSheetBody(
    title: String,
    subtitle: String,
    photoUri: String?,
    initial: String,
    actions: List<GlassMenuAction>,
    backdrop: QweaBackdrop?,
    onDismiss: () -> Unit
) {
    val palette = LocalDialerGlass.current
    QweaGlassBox(
        backdrop = backdrop,
        cornerRadius = 30.dp,
        material = GlassMaterial.REGULAR,
        tintColor = palette.surfaceGlassStrong,
        tintStrength = if (palette.isDark) 0.72f else 0.86f,
        bevelWidth = 18.dp,
        refractionHeight = 14.dp,
        dispersionStrength = 0.12f,
        blurAmount = 22f,
        edgeHighlightOpacity = 0.92f,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp)
        ) {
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
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.97f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.65f),
                    label = "sheetRowScale"
                )
                val fg = when {
                    action.destructive -> palette.accentRed
                    action.accentColor != null -> action.accentColor
                    else -> palette.textPrimary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = {
                                onDismiss()
                                action.onClick()
                            }
                        )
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
