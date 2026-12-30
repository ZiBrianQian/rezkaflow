package com.rezkamodern.ui.screens.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rezkamodern.domain.model.CategoriesCatalog
import com.rezkamodern.ui.components.ErrorState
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = RezkaUiPalette.Elevated,
        contentColor = RezkaUiPalette.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = RezkaUiPalette.TextSecondary.copy(alpha = 0.45f)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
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
                    color = RezkaUiPalette.TextPrimary
                )
                if (selectedCategoryPath != null) {
                    TextButton(
                        onClick = {
                            onClearCategory()
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = RezkaUiPalette.Accent
                        )
                    ) {
                        Text(
                            text = "Сбросить",
                            fontWeight = FontWeight.SemiBold,
                            color = RezkaUiPalette.Accent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = RezkaUiPalette.Border)
            Spacer(modifier = Modifier.height(12.dp))

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = RezkaUiPalette.Accent)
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
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        catalog.groups.forEach { group ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = group.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = RezkaUiPalette.TextPrimary
                                    )
                                    if (group.url.isNotBlank()) {
                                        TextButton(
                                            onClick = {
                                                onSelectCategory(group.title, group.url)
                                                onDismiss()
                                            },
                                            colors = ButtonDefaults.textButtonColors(
                                                contentColor = RezkaUiPalette.Accent
                                            )
                                        ) {
                                            Text(
                                                text = "Все",
                                                fontWeight = FontWeight.SemiBold,
                                                color = RezkaUiPalette.Accent
                                            )
                                        }
                                    }
                                }

                                if (group.genres.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        group.genres.forEach { genre ->
                                            val isSelected = genre.url == selectedCategoryPath
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    onSelectCategory(genre.name, genre.url)
                                                    onDismiss()
                                                },
                                                label = {
                                                    Text(
                                                        text = genre.name,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = RezkaUiPalette.Surface,
                                                    labelColor = RezkaUiPalette.TextPrimary,
                                                    selectedContainerColor = RezkaUiPalette.Accent,
                                                    selectedLabelColor = RezkaUiPalette.OnAccent
                                                ),
                                                border = BorderStroke(
                                                    width = 1.dp,
                                                    color = if (isSelected) RezkaUiPalette.Accent else RezkaUiPalette.Border
                                                )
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
                            color = RezkaUiPalette.TextSecondary
                        )
                    }
                }
            }
        }
    }
}
