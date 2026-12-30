package com.rezkamodern.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.ui.theme.RezkaColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickPreviewSheet(
    film: FilmItem,
    isBookmarked: Boolean,
    onOpen: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var imageError by remember(film.posterUrl) { mutableStateOf(false) }
    var bookmarkSparkleTrigger by remember(film.url) { mutableIntStateOf(0) }

    val openInteraction = remember { MutableInteractionSource() }
    val openPressed by openInteraction.collectIsPressedAsState()
    val openScale by animateFloatAsState(
        targetValue = if (openPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "quick_preview_open_scale"
    )
    val bookmarkInteraction = remember { MutableInteractionSource() }
    val bookmarkPressed by bookmarkInteraction.collectIsPressedAsState()
    val bookmarkScale by animateFloatAsState(
        targetValue = if (bookmarkPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "quick_preview_bookmark_scale"
    )
    val shareInteraction = remember { MutableInteractionSource() }
    val sharePressed by shareInteraction.collectIsPressedAsState()
    val shareScale by animateFloatAsState(
        targetValue = if (sharePressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "quick_preview_share_scale"
    )

    val metaLine = remember(film.year, film.country, film.genre) {
        listOf(film.year, film.country, film.genre)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 560.dp,
        containerColor = RezkaColors.Surface,
        contentColor = RezkaColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = RezkaColors.TextSecondary.copy(alpha = 0.45f))
        }
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    val posterShape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .width(100.dp)
                            .height(150.dp)
                            .clip(posterShape)
                            .background(RezkaColors.SurfaceElevated)
                            .border(1.dp, RezkaColors.Border, posterShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (film.posterUrl.isBlank() || imageError) {
                            Icon(
                                imageVector = Icons.Rounded.Movie,
                                contentDescription = null,
                                tint = RezkaColors.TextSecondary.copy(alpha = 0.45f),
                                modifier = Modifier.size(32.dp)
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = film.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = RezkaColors.TextPrimary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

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
                                style = MaterialTheme.typography.bodyMedium,
                                color = RezkaColors.TextSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (film.subInfo.isNotBlank()) {
                            Text(
                                text = film.subInfo,
                                style = MaterialTheme.typography.labelMedium,
                                color = RezkaColors.AccentRed,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpen()
                        },
                        interactionSource = openInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .graphicsLayer {
                                scaleX = openScale
                                scaleY = openScale
                            },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RezkaColors.AccentRed,
                            contentColor = RezkaColors.OnAccent
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Открыть",
                            style = MaterialTheme.typography.labelLarge,
                            color = RezkaColors.OnAccent
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val bookmarkContainer = if (isBookmarked) {
                            RezkaColors.AccentRed.copy(alpha = 0.16f)
                        } else {
                            RezkaColors.SurfaceElevated
                        }
                        val bookmarkContent = if (isBookmarked) {
                            RezkaColors.AccentRed
                        } else {
                            RezkaColors.TextPrimary
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            FilledTonalButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (!isBookmarked) {
                                        bookmarkSparkleTrigger++
                                    }
                                    onToggleBookmark()
                                },
                                interactionSource = bookmarkInteraction,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .graphicsLayer {
                                        scaleX = bookmarkScale
                                        scaleY = bookmarkScale
                                    },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isBookmarked) RezkaColors.AccentRed.copy(alpha = 0.5f) else RezkaColors.Border
                                ),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = bookmarkContainer,
                                    contentColor = bookmarkContent
                                )
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) {
                                        Icons.Rounded.Bookmark
                                    } else {
                                        Icons.Rounded.BookmarkBorder
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isBookmarked) "В избранном" else "В избранное",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = bookmarkContent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BookmarkSparkleOverlay(
                                trigger = bookmarkSparkleTrigger,
                                color = RezkaColors.Gold,
                                modifier = Modifier.matchParentSize()
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onShare()
                            },
                            interactionSource = shareInteraction,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .graphicsLayer {
                                    scaleX = shareScale
                                    scaleY = shareScale
                                },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RezkaColors.Border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = RezkaColors.TextPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Поделиться",
                                style = MaterialTheme.typography.labelLarge,
                                color = RezkaColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
