package com.rezkamodern.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rezkamodern.ui.theme.RezkaColors

@Composable
fun RatingBadge(
    label: String,
    rating: String,
    modifier: Modifier = Modifier
) {
    if (rating.isBlank()) return

    val labelColor = when {
        label.contains("IMDb", ignoreCase = true) -> Color(0xFFF5C518)
        label.contains("KP", ignoreCase = true) || label.contains("КП", ignoreCase = true) -> Color(0xFFFF8A3D)
        label.contains("HR", ignoreCase = true) || label.contains("Rezka", ignoreCase = true) -> RezkaColors.AccentRed
        else -> RezkaColors.Gold
    }

    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(RezkaColors.PillBackground)
            .border(width = 0.5.dp, color = Color.White.copy(alpha = 0.14f), shape = shape)
            .padding(horizontal = 5.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                color = labelColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = RezkaColors.Gold,
                modifier = Modifier.size(10.dp)
            )
        }
        Text(
            text = rating.trim(),
            color = RezkaColors.TextPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
