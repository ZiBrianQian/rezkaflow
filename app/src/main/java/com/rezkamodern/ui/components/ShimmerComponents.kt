package com.rezkamodern.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.rezkamodern.ui.theme.RezkaColors

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_translate"
    )

    val brush = Brush.linearGradient(
        colors = listOf(
            RezkaColors.ShimmerBase,
            RezkaColors.ShimmerHighlight,
            RezkaColors.ShimmerBase
        ),
        start = Offset(translateAnim, 0f),
        end = Offset(translateAnim + 350f, 350f)
    )

    Box(modifier = modifier.background(brush))
}

@Composable
fun ShimmerFilmGrid(
    columns: Int = 3,
    itemCount: Int = 12,
    modifier: Modifier = Modifier
) {
    val safeColumns = columns.coerceAtLeast(1)
    val rowCount = (itemCount + safeColumns - 1) / safeColumns
    val cardShape = RoundedCornerShape(12.dp)
    val barShape = RoundedCornerShape(6.dp)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        for (row in 0 until rowCount) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (col in 0 until safeColumns) {
                    val index = row * safeColumns + col
                    if (index < itemCount) {
                        Column(modifier = Modifier.weight(1f)) {
                            ShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f)
                                    .clip(cardShape)
                                    .border(1.dp, RezkaColors.Border.copy(alpha = 0.5f), cardShape)
                            )
                            Spacer(modifier = Modifier.height(7.dp))
                            ShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth(0.88f)
                                    .height(12.dp)
                                    .clip(barShape)
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            ShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth(0.55f)
                                    .height(10.dp)
                                    .clip(barShape)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
