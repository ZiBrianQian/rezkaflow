package com.rezkamodern.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rezkamodern.ui.theme.RezkaColors

@Composable
private fun AmbientIconBadge(
    icon: ImageVector,
    tint: Color,
    ringAccent: Color
) {
    val transition = rememberInfiniteTransition(label = "state_badge_breath")
    val bobOffsetDp by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "state_badge_bob"
    )
    val haloScale by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "state_badge_halo_scale"
    )
    val haloAlpha by transition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "state_badge_halo_alpha"
    )
    val bobPx = with(LocalDensity.current) { bobOffsetDp.dp.toPx() }

    Box(
        modifier = Modifier
            .size(92.dp)
            .graphicsLayer {
                translationY = bobPx
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .graphicsLayer {
                    scaleX = haloScale
                    scaleY = haloScale
                }
                .clip(CircleShape)
                .background(ringAccent.copy(alpha = haloAlpha))
                .border(1.dp, ringAccent.copy(alpha = haloAlpha + 0.1f), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(RezkaColors.SurfaceElevated)
                .border(1.dp, RezkaColors.Border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val retryInteraction = remember { MutableInteractionSource() }
    val retryPressed by retryInteraction.collectIsPressedAsState()
    val retryScale by animateFloatAsState(
        targetValue = if (retryPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "error_retry_scale"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AmbientIconBadge(
            icon = Icons.Rounded.CloudOff,
            tint = RezkaColors.AccentRed,
            ringAccent = RezkaColors.AccentRed
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Не удалось загрузить данные",
            style = MaterialTheme.typography.titleMedium,
            color = RezkaColors.TextPrimary,
            textAlign = TextAlign.Center
        )

        if (message.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = RezkaColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onRetry()
            },
            interactionSource = retryInteraction,
            modifier = Modifier.graphicsLayer {
                scaleX = retryScale
                scaleY = retryScale
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RezkaColors.AccentRed,
                contentColor = RezkaColors.OnAccent
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = "Повторить",
                style = MaterialTheme.typography.labelLarge,
                color = RezkaColors.OnAccent
            )
        }

        if (!secondaryActionLabel.isNullOrBlank() && onSecondaryAction != null) {
            val secondaryInteraction = remember { MutableInteractionSource() }
            val secondaryPressed by secondaryInteraction.collectIsPressedAsState()
            val secondaryScale by animateFloatAsState(
                targetValue = if (secondaryPressed) 0.95f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "error_secondary_scale"
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSecondaryAction()
                },
                interactionSource = secondaryInteraction,
                modifier = Modifier.graphicsLayer {
                    scaleX = secondaryScale
                    scaleY = secondaryScale
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, RezkaColors.Border),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = RezkaColors.TextPrimary
                )
            ) {
                Text(
                    text = secondaryActionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = RezkaColors.TextPrimary
                )
            }
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    subtitle: String = "",
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Inbox
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AmbientIconBadge(
            icon = icon,
            tint = RezkaColors.AccentRed,
            ringAccent = RezkaColors.AccentRed
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = RezkaColors.TextPrimary,
            textAlign = TextAlign.Center
        )

        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = RezkaColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
