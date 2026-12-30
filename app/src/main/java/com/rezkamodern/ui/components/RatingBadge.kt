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
    modifier: Modifier = Modifier,
    onPoster: Boolean = true
) {
    if (rating.isBlank()) return

    val isLightSurface = !onPoster && RezkaColors.IsLight
    val labelColor = when {
        label.contains("IMDb", ignoreCase = true) ->
            if (isLightSurface) Color(0xFFB45309) else Color(0xFFF5C518)
        label.contains("KP", ignoreCase = true) || label.contains("КП", ignoreCase = true) ->
            if (isLightSurface) Color(0xFFC2410C) else Color(0xFFFF6B00)
        label.contains("HR", ignoreCase = true) || label.contains("Rezka", ignoreCase = true) ->
            if (isLightSurface) Color(0xFF0077A3) else Color(0xFF2CB5E8)
        else -> RezkaColors.Gold
    }

    val containerBg = if (onPoster) Color(0xCC0D1117) else RezkaColors.SurfaceElevated
    val borderColor = if (onPoster) Color.White.copy(alpha = 0.16f) else RezkaColors.Border
    val valueColor = if (onPoster) Color.White else RezkaColors.TextPrimary

    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(containerBg)
            .border(width = 0.5.dp, color = borderColor, shape = shape)
            .padding(horizontal = 6.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                color = labelColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = labelColor,
                modifier = Modifier.size(10.dp)
            )
        }
        Text(
            text = rating.trim(),
            color = valueColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
