package com.rezkamodern.ui.screens.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rezkamodern.domain.model.CategoriesCatalog
import com.rezkamodern.ui.components.ErrorState
import com.rezkamodern.ui.components.bounceClick
import com.rezkamodern.ui.components.liquidGlassPulse
import com.rezkamodern.ui.navigation.RezkaUiPalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryFilterSheet(
    catalog: CategoriesCatalog?,
    isLoading: Boolean,
    errorMessage: String?,
    selectedCategoryPath: String?,
    onSelectCategory: (label: String, path: String) -> Unit,
    onClearCategory: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val surfaceColor = RezkaUiPalette.Surface
    val textPrimary = RezkaUiPalette.TextPrimary
    val textSecondary = RezkaUiPalette.TextSecondary
    val accent = RezkaUiPalette.Accent
    val borderColor = RezkaUiPalette.Border

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 560.dp,
        containerColor = surfaceColor,
        contentColor = textPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = textSecondary.copy(alpha = 0.45f)
            )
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
                    .heightIn(max = 580.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Жанры и подборки",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                    if (selectedCategoryPath != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.12f))
                                .bounceClick(
                                    scaleDown = 0.93f,
                                    onClick = {
                                        onClearCategory()
                                        onDismiss()
                                    }
                                )
                                .semantics { role = Role.Button }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Сбросить",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = accent
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = borderColor)
                Spacer(modifier = Modifier.height(14.dp))

                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = accent)
                        }
                    }

                    errorMessage != null -> {
                        ErrorState(
                            message = errorMessage,
                            onRetry = onRetry,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp)
                        )
                    }

                    catalog != null && catalog.groups.isNotEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            catalog.groups.forEach { group ->
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = group.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textPrimary
                                        )
                                        if (group.url.isNotBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .bounceClick(
                                                        scaleDown = 0.92f,
                                                        onClick = {
                                                            onSelectCategory(group.title, group.url)
                                                            onDismiss()
                                                        }
                                                    )
                                                    .semantics { role = Role.Button }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "Все",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = accent
                                                )
                                            }
                                        }
                                    }

                                    if (group.genres.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            group.genres.forEach { genre ->
                                                val isSelected = genre.url == selectedCategoryPath
                                                CategoryBounceChip(
                                                    label = genre.name,
                                                    selected = isSelected,
                                                    onClick = {
                                                        onSelectCategory(genre.name, genre.url)
                                                        onDismiss()
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Список жанров пуст",
                                color = textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBounceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val chipShape = RoundedCornerShape(12.dp)
    val accent = RezkaUiPalette.Accent
    val onAccent = RezkaUiPalette.OnAccent
    val elevated = RezkaUiPalette.Elevated
    val border = RezkaUiPalette.Border
    val textPrimary = RezkaUiPalette.TextPrimary

    val containerColor by animateColorAsState(
        targetValue = if (selected) accent else elevated,
        animationSpec = tween(durationMillis = 180),
        label = "category_chip_bg"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) onAccent else textPrimary,
        animationSpec = tween(durationMillis = 180),
        label = "category_chip_fg"
    )
    val strokeColor by animateColorAsState(
        targetValue = if (selected) accent else border,
        animationSpec = tween(durationMillis = 180),
        label = "category_chip_border"
    )

    Box(
        modifier = Modifier
            .bounceClick(scaleDown = 0.94f, onClick = onClick)
            .clip(chipShape)
            .background(containerColor)
            .border(width = 1.dp, color = strokeColor, shape = chipShape)
            .liquidGlassPulse(
                selected = selected,
                accentColor = accent,
                cornerRadius = 12.dp
            )
            .semantics {
                role = Role.Checkbox
                this.selected = selected
            }
            .padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = labelColor
        )
    }
}
