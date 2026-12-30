package com.rezkamodern.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.ui.theme.RezkaColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilmCard(
    film: FilmItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isBookmarked: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    sharedPosterKey: String? = null
) {
    val cornerRadius = 14.dp
    val cardShape = RoundedCornerShape(cornerRadius)
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "film_card_press_scale"
    )
    var imageError by remember(film.posterUrl) { mutableStateOf(false) }

    val subtitle = remember(film.year, film.country, film.genre) {
        val parts = listOf(film.year, film.country).filter { it.isNotBlank() }
        if (parts.isNotEmpty()) parts.joinToString(" • ") else film.genre
    }

    val isLight = RezkaColors.IsLight
    val innerRimBrush = remember(isLight) {
        Brush.verticalGradient(
            0.0f to if (isLight) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.22f),
            0.35f to if (isLight) Color.Transparent else Color.White.copy(alpha = 0.04f),
            1.0f to Color.Transparent
        )
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(cardShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = onLongClick?.let { handler ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        handler()
                    }
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .rezkaSharedPoster(sharedPosterKey, cornerRadius)
                .clip(cardShape)
                .background(RezkaColors.Surface)
                .border(width = 1.dp, color = RezkaColors.Border, shape = cardShape)
        ) {
            if (film.posterUrl.isBlank() || imageError) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = RezkaColors.TextSecondary.copy(alpha = 0.45f),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            if (film.posterUrl.isNotBlank() && !imageError) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(film.posterUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = film.title,
                    contentScale = ContentScale.Crop,
                    onError = { imageError = true },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Bottom gradient scrim for readable overlay text
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.52f to Color.Transparent,
                            1.0f to Color(0xD90A0C10)
                        )
                    )
            )

            // Subtle inner highlight rim for dimensional glass depth
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(width = 0.75.dp, brush = innerRimBrush, shape = cardShape)
            )

            // Top badges: HDRezka signature color-coded ribbon + KP rating badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (film.type != FilmType.ALL) {
                    FilmTypeRibbon(
                        type = film.type,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = if (film.ratingKp.isNotBlank()) 4.dp else 0.dp)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                if (film.ratingKp.isNotBlank()) {
                    RatingBadge(
                        label = "КП",
                        rating = film.ratingKp,
                        onPoster = true
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = isBookmarked,
                enter = scaleIn(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                ) + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC0D1117))
                        .border(0.5.dp, Color.White.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bookmark,
                        contentDescription = "В избранном",
                        tint = RezkaColors.Gold,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            if (film.subInfo.isNotBlank()) {
                Text(
                    text = film.subInfo,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(
                            start = 7.dp,
                            end = if (isBookmarked) 32.dp else 7.dp,
                            top = 6.dp,
                            bottom = 6.dp
                        )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = film.title,
            style = MaterialTheme.typography.titleSmall,
            color = RezkaColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = RezkaColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilmListRowCard(
    film: FilmItem,
    isBookmarked: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    sharedPosterKey: String? = null
) {
    val rowShape = RoundedCornerShape(14.dp)
    val posterCorner = 10.dp
    val posterShape = RoundedCornerShape(posterCorner)
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "film_row_press_scale"
    )
    var imageError by remember(film.posterUrl) { mutableStateOf(false) }

    val metaLine = remember(film.year, film.country, film.genre) {
        listOf(film.year, film.country, film.genre)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(rowShape)
            .background(RezkaColors.Surface)
            .border(width = 1.dp, color = RezkaColors.Border, shape = rowShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = onLongClick?.let { handler ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        handler()
                    }
                }
            )
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(68.dp)
                .height(102.dp)
                .rezkaSharedPoster(sharedPosterKey, posterCorner)
                .clip(posterShape)
                .background(RezkaColors.SurfaceElevated)
                .border(0.5.dp, RezkaColors.Border, posterShape),
            contentAlignment = Alignment.Center
        ) {
            if (film.posterUrl.isBlank() || imageError) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = RezkaColors.TextSecondary.copy(alpha = 0.45f),
                    modifier = Modifier.size(26.dp)
                )
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(film.posterUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = film.title,
                    contentScale = ContentScale.Crop,
                    onError = { imageError = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = film.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = RezkaColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = isBookmarked,
                    enter = scaleIn(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                    ) + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bookmark,
                        contentDescription = "В избранном",
                        tint = RezkaColors.Gold,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (film.type != FilmType.ALL) {
                    FilmTypeRibbon(type = film.type)
                }
                if (film.ratingKp.isNotBlank()) {
                    RatingBadge(
                        label = "КП",
                        rating = film.ratingKp,
                        onPoster = false
                    )
                }
            }

            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = RezkaColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (film.subInfo.isNotBlank()) {
                Text(
                    text = film.subInfo,
                    color = RezkaColors.AccentRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun FilmTypeRibbon(
    type: FilmType,
    modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(6.dp)
    Text(
        text = type.displayName,
        color = Color.White,
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(pillShape)
            .background(RezkaColors.filmTypeBadgeColor(type))
            .padding(horizontal = 6.dp, vertical = 2.5.dp)
    )
}
