package com.rezkamodern.ui.screens.downloads

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.rezkamodern.data.download.ExternalDownloadHelper
import com.rezkamodern.di.AppContainer
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.OfflineEpisodeRef
import com.rezkamodern.player.PlayerActivity
import com.rezkamodern.player.PlayerLaunchArgs
import com.rezkamodern.ui.components.EmptyState
import com.rezkamodern.ui.components.StaggeredEntrance
import com.rezkamodern.ui.navigation.LocalAdaptiveSpec
import com.rezkamodern.ui.navigation.LocalNavDockBottomPadding
import com.rezkamodern.ui.navigation.RezkaUiPalette
import com.rezkamodern.ui.navigation.formatBytesRu
import com.rezkamodern.ui.navigation.formatDownloadStatusSummary
import com.rezkamodern.ui.navigation.formatDurationMs
import com.rezkamodern.ui.navigation.singleViewModelFactory
import kotlinx.coroutines.launch

@Composable
fun DownloadsScreen(
    container: AppContainer,
    onFilmClick: (String) -> Unit
) {
    val viewModel: DownloadsViewModel = viewModel(
        factory = singleViewModelFactory {
            DownloadsViewModel(downloadFacade = container.downloadFacade)
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val adaptive = LocalAdaptiveSpec.current
    val isExpanded = adaptive.isExpanded
    val horizontalPadding = adaptive.horizontalPadding
    val navDockBottom = LocalNavDockBottomPadding.current

    var pendingDeleteTask by remember { mutableStateOf<DownloadTaskInfo?>(null) }
    var pendingDeleteWatchedFolder by remember { mutableStateOf<SeriesDownloadFolderUi?>(null) }
    var expandedFilmIds by rememberSaveable(
        stateSaver = listSaver<Set<Int>, Int>(
            save = { it.toList() },
            restore = { it.toSet() }
        )
    ) { mutableStateOf(emptySet()) }

    val needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    var notificationBannerDismissed by rememberSaveable { mutableStateOf(false) }
    var notificationRequestedOnce by rememberSaveable { mutableStateOf(false) }
    var hasNotificationPermission by remember {
        mutableStateOf(
            !needsNotificationPermission ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && needsNotificationPermission) {
                hasNotificationPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openAppNotificationSettings: () -> Unit = {
        runCatching {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.fromParts("package", context.packageName, null)
                }
            }
            context.startActivity(intent)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (!granted && notificationRequestedOnce) {
            openAppNotificationSettings()
        }
        notificationRequestedOnce = true
    }

    val playOffline: (DownloadTaskInfo, List<OfflineEpisodeRef>, String) -> Unit =
        { task, offlinePlaylist, filmUrl ->
            val localUri = task.contentUri ?: task.localFilePath
            if (localUri.isNullOrBlank()) {
                scope.launch {
                    snackbarHostState.showSnackbar("Локальный файл не найден")
                }
            } else {
                scope.launch {
                    val startPos = viewModel.getSavedPositionMs(task)
                    val args = PlayerLaunchArgs(
                        filmId = task.filmId,
                        filmUrl = filmUrl,
                        filmTitle = task.filmTitle,
                        posterUrl = task.posterUrl,
                        voiceId = task.voiceId,
                        voiceName = task.voiceName,
                        season = task.season,
                        episode = task.episode,
                        quality = task.quality,
                        streamUrl = localUri,
                        isHls = task.isHls,
                        isLocalFile = true,
                        subtitleUrl = task.subtitleLocalPath,
                        subtitleLang = task.subtitleLang,
                        startPositionMs = startPos,
                        offlinePlaylist = offlinePlaylist
                    )
                    context.startActivity(PlayerActivity.createIntent(context, args))
                }
            }
        }

    val openExternal: (DownloadTaskInfo) -> Unit = { task ->
        val uri = task.contentUri ?: task.localFilePath.orEmpty()
        if (uri.isNotBlank()) {
            val ok = ExternalDownloadHelper.openInExternalPlayer(
                context,
                task.filmTitle,
                uri,
                task.subtitleLocalPath
            )
            if (!ok) {
                scope.launch {
                    snackbarHostState.showSnackbar("Не найден внешний плеер")
                }
            }
        }
    }

    val showNotificationBanner =
        needsNotificationPermission && !hasNotificationPermission && !notificationBannerDismissed

    Scaffold(
        containerColor = RezkaUiPalette.Background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navDockBottom)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = RezkaUiPalette.Elevated,
                    contentColor = RezkaUiPalette.TextPrimary,
                    actionColor = RezkaUiPalette.Accent,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Text(
                text = "Загрузки",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = RezkaUiPalette.TextPrimary,
                modifier = Modifier.padding(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 12.dp,
                    bottom = 8.dp
                )
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(if (isExpanded) 2 else 1),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 4.dp,
                    bottom = 24.dp + navDockBottom
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (showNotificationBanner) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "notif_banner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .clip(RoundedCornerShape(14.dp))
                                .background(RezkaUiPalette.Elevated)
                                .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = null,
                                tint = RezkaUiPalette.Gold,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Разрешите уведомления, чтобы видеть прогресс загрузок в шторке",
                                color = RezkaUiPalette.TextPrimary,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    if (notificationRequestedOnce) {
                                        openAppNotificationSettings()
                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            ) {
                                Text(
                                    text = if (notificationRequestedOnce) "Настройки" else "Включить",
                                    color = RezkaUiPalette.Accent,
                                    fontSize = 12.sp
                                )
                            }
                            IconButton(
                                onClick = { notificationBannerDismissed = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Скрыть",
                                    tint = RezkaUiPalette.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }, key = "storage_meter") {
                    StaggeredEntrance(
                        index = 0,
                        modifier = Modifier.animateItem()
                    ) {
                        StorageMeterCard(
                            state = state,
                            isExpanded = isExpanded
                        )
                    }
                }

                if (state.activeTasks.isEmpty() && state.completedTasks.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "empty_downloads") {
                        EmptyState(
                            title = "Загрузок пока нет",
                            subtitle = "Нажмите «Скачать» на странице фильма или выберите целый сезон для просмотра офлайн",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 48.dp)
                        )
                    }
                } else {
                    if (state.activeTasks.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "active_hdr") {
                            val showBulkControls = (state.activeRunningCount + state.pausedCount) > 1
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .animateItem(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Активные загрузки",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = RezkaUiPalette.TextPrimary
                                )
                                if (showBulkControls) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (state.activeRunningCount > 0) {
                                            CompactBulkChip(
                                                label = "Пауза все",
                                                icon = Icons.Rounded.Pause,
                                                tint = RezkaUiPalette.TextPrimary,
                                                onClick = viewModel::pauseAll
                                            )
                                        }
                                        if (state.pausedCount > 0) {
                                            CompactBulkChip(
                                                label = "Продолжить все",
                                                icon = Icons.Rounded.PlayArrow,
                                                tint = RezkaUiPalette.Accent,
                                                onClick = viewModel::resumeAll
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        itemsIndexed(
                            items = state.activeTasks,
                            key = { _, it -> "act_${it.id}" }
                        ) { idx, task ->
                            StaggeredEntrance(
                                index = idx + 1,
                                modifier = Modifier.animateItem()
                            ) {
                                ActiveDownloadCard(
                                    task = task,
                                    isCompactCard = isExpanded,
                                    onPause = { viewModel.pause(task.id) },
                                    onResume = { viewModel.resume(task.id) },
                                    onRetry = { viewModel.retry(task.id) },
                                    onCancel = { pendingDeleteTask = task }
                                )
                            }
                        }
                    }

                    if (state.completedEntries.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "done_hdr") {
                            Text(
                                text = "Скачанные (офлайн)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RezkaUiPalette.TextPrimary,
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .animateItem()
                            )
                        }
                        val activeOffset = state.activeTasks.size + 1
                        itemsIndexed(
                            items = state.completedEntries,
                            key = { _, entry ->
                                when (entry) {
                                    is CompletedDownloadEntry.SeriesFolder -> "folder_${entry.folder.filmId}"
                                    is CompletedDownloadEntry.SingleItem -> "done_${entry.item.task.id}"
                                }
                            }
                        ) { idx, entry ->
                            StaggeredEntrance(
                                index = activeOffset + idx,
                                modifier = Modifier.animateItem()
                            ) {
                                when (entry) {
                                    is CompletedDownloadEntry.SeriesFolder -> {
                                        val folder = entry.folder
                                        val isFolderExpanded = folder.filmId in expandedFilmIds
                                        SeriesFolderCard(
                                            folder = folder,
                                            expanded = isFolderExpanded,
                                            isCompactCard = isExpanded,
                                            onToggleExpand = {
                                                expandedFilmIds = if (isFolderExpanded) {
                                                    expandedFilmIds - folder.filmId
                                                } else {
                                                    expandedFilmIds + folder.filmId
                                                }
                                            },
                                            onWatchNext = {
                                                val next = folder.nextEpisode
                                                playOffline(
                                                    next.task,
                                                    folder.offlinePlaylist,
                                                    next.progress?.filmUrl.orEmpty()
                                                )
                                            },
                                            onDeleteWatched = { pendingDeleteWatchedFolder = folder },
                                            onPlayEpisode = { episode ->
                                                playOffline(
                                                    episode.task,
                                                    folder.offlinePlaylist,
                                                    episode.progress?.filmUrl.orEmpty()
                                                )
                                            },
                                            onOpenExternal = { episode -> openExternal(episode.task) },
                                            onDeleteEpisode = { episode -> pendingDeleteTask = episode.task }
                                        )
                                    }

                                    is CompletedDownloadEntry.SingleItem -> {
                                        val item = entry.item
                                        SwipeableCompletedDownloadCard(
                                            item = item,
                                            isCompactCard = isExpanded,
                                            onPlay = {
                                                playOffline(
                                                    item.task,
                                                    entry.offlinePlaylist,
                                                    item.progress?.filmUrl.orEmpty()
                                                )
                                            },
                                            onOpenExternal = { openExternal(item.task) },
                                            onRequestDelete = { pendingDeleteTask = item.task }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteTask?.let { task ->
        val isCompleted = task.status == DownloadStatus.COMPLETED
        AlertDialog(
            onDismissRequest = { pendingDeleteTask = null },
            containerColor = RezkaUiPalette.Elevated,
            titleContentColor = RezkaUiPalette.TextPrimary,
            textContentColor = RezkaUiPalette.TextSecondary,
            title = { Text(if (isCompleted) "Удалить файл?" else "Отменить загрузку?") },
            text = {
                Text(
                    text = if (isCompleted) {
                        "«${task.filmTitle}» будет удалён с устройства."
                    } else {
                        "Загрузка «${task.filmTitle}» будет остановлена и удалена."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.cancelAndDelete(task.id)
                        pendingDeleteTask = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RezkaUiPalette.Accent,
                        contentColor = RezkaUiPalette.OnAccent
                    )
                ) {
                    Text(if (isCompleted) "Удалить" else "Отменить")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTask = null }) {
                    Text("Назад", color = RezkaUiPalette.TextSecondary)
                }
            }
        )
    }

    pendingDeleteWatchedFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { pendingDeleteWatchedFolder = null },
            containerColor = RezkaUiPalette.Elevated,
            titleContentColor = RezkaUiPalette.TextPrimary,
            textContentColor = RezkaUiPalette.TextSecondary,
            title = { Text("Удалить просмотренные серии?") },
            text = {
                Text(
                    text = "Будет удалено серий: ${folder.watchedTaskIds.size} («${folder.filmTitle}»). Непросмотренные файлы останутся на устройстве."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTasks(folder.watchedTaskIds)
                        pendingDeleteWatchedFolder = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RezkaUiPalette.Accent,
                        contentColor = RezkaUiPalette.OnAccent
                    )
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteWatchedFolder = null }) {
                    Text("Отмена", color = RezkaUiPalette.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun StorageMeterCard(
    state: DownloadsUiState,
    isExpanded: Boolean
) {
    val accentColor = RezkaUiPalette.Accent
    val isLight = RezkaUiPalette.IsLight
    val otherColor = RezkaUiPalette.TextSecondary.copy(alpha = if (isLight) 0.42f else 0.36f)
    val freeTrackColor = if (isLight) RezkaUiPalette.Border.copy(alpha = 0.65f) else RezkaUiPalette.Elevated

    val summaryText = buildString {
        append("RezkaFlow: ${formatBytesRu(state.totalDownloadedBytes)}")
        if (state.freeStorageBytes > 0L) {
            append(" • Свободно: ${formatBytesRu(state.freeStorageBytes)}")
            if (state.totalStorageBytes > 0L) {
                append(" из ${formatBytesRu(state.totalStorageBytes)}")
            }
        }
    }

    val barSection: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (state.totalStorageBytes > 0L) {
                val total = state.totalStorageBytes.coerceAtLeast(1L)
                val rezkaBytes = state.totalDownloadedBytes.coerceIn(0L, total)
                val freeBytes = state.freeStorageBytes.coerceIn(0L, total - rezkaBytes)
                val otherBytes = (total - freeBytes - rezkaBytes).coerceAtLeast(0L)

                val rawRezka = rezkaBytes.toFloat() / total.toFloat()
                val rawOther = otherBytes.toFloat() / total.toFloat()
                val rezkaFraction = when {
                    rezkaBytes <= 0L -> 0f
                    rawRezka < 0.02f -> 0.02f
                    else -> rawRezka
                }
                val otherFraction = rawOther.coerceAtMost((1f - rezkaFraction).coerceAtLeast(0f))

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(freeTrackColor)
                ) {
                    val gapPx = 2.dp.toPx()
                    val totalW = size.width
                    val h = size.height
                    val otherW = if (otherFraction > 0f) (totalW * otherFraction).coerceAtLeast(2.dp.toPx()) else 0f
                    val rezkaW = if (rezkaFraction > 0f) (totalW * rezkaFraction).coerceAtLeast(4.dp.toPx()) else 0f

                    var x = 0f
                    if (rezkaW > 0f) {
                        val drawW = rezkaW.coerceAtMost(totalW)
                        drawRect(
                            color = accentColor,
                            topLeft = Offset(x, 0f),
                            size = Size(drawW, h)
                        )
                        x += drawW + if (otherW > 0f) gapPx else 0f
                    }
                    if (otherW > 0f && x < totalW) {
                        val drawW = otherW.coerceAtMost(totalW - x)
                        drawRect(
                            color = otherColor,
                            topLeft = Offset(x, 0f),
                            size = Size(drawW, h)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StorageLegendDot(color = accentColor, label = "RezkaFlow")
                    StorageLegendDot(color = otherColor, label = "Система")
                    StorageLegendDot(color = freeTrackColor, label = "Свободно")
                }
            }
        }
    }

    val cardModifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(RezkaUiPalette.Surface)
        .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(14.dp))
        .padding(horizontal = 14.dp, vertical = 12.dp)

    if (isExpanded) {
        Row(
            modifier = cardModifier,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = RezkaUiPalette.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "Скачано: ${state.completedTasks.size} • В очереди: ${state.activeTasks.size} • Загрузки / RezkaFlow",
                    fontSize = 11.sp,
                    color = RezkaUiPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (state.totalStorageBytes > 0L) {
                barSection(Modifier.weight(1f))
            }
        }
    } else {
        Column(
            modifier = cardModifier,
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Storage,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = RezkaUiPalette.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            if (state.totalStorageBytes > 0L) {
                barSection(Modifier.fillMaxWidth())
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Скачано: ${state.completedTasks.size} • В очереди: ${state.activeTasks.size}",
                    fontSize = 11.sp,
                    color = RezkaUiPalette.TextSecondary
                )
                Text(
                    text = "Загрузки / RezkaFlow",
                    fontSize = 10.sp,
                    color = RezkaUiPalette.TextSecondary.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun StorageLegendDot(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = RezkaUiPalette.TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactBulkChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun SeriesFolderCard(
    folder: SeriesDownloadFolderUi,
    expanded: Boolean,
    isCompactCard: Boolean,
    onToggleExpand: () -> Unit,
    onWatchNext: () -> Unit,
    onDeleteWatched: () -> Unit,
    onPlayEpisode: (CompletedEpisodeUi) -> Unit,
    onOpenExternal: (CompletedEpisodeUi) -> Unit,
    onDeleteEpisode: (CompletedEpisodeUi) -> Unit
) {
    val watchedFraction = (folder.watchedCount.toFloat() / folder.episodes.size.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                AsyncImage(
                    model = folder.posterUrl,
                    contentDescription = folder.filmTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(if (isCompactCard) 50.dp else 56.dp)
                        .height(if (isCompactCard) 72.dp else 80.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(RezkaUiPalette.Elevated)
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = RezkaUiPalette.Accent,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "${folder.episodes.size}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = folder.filmTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = RezkaUiPalette.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${folder.episodes.size} сер. • ${formatBytesRu(folder.totalBytes)}",
                    fontSize = 11.sp,
                    color = RezkaUiPalette.TextSecondary
                )
                Text(
                    text = "Просмотрено: ${folder.watchedCount} из ${folder.episodes.size}",
                    fontSize = 11.sp,
                    color = if (folder.watchedCount >= folder.episodes.size) RezkaUiPalette.Success else RezkaUiPalette.TextSecondary,
                    fontWeight = FontWeight.Medium
                )
                LinearProgressIndicator(
                    progress = { watchedFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = if (folder.watchedCount >= folder.episodes.size) RezkaUiPalette.Success else RezkaUiPalette.Accent,
                    trackColor = RezkaUiPalette.Elevated
                )
            }

            IconButton(
                onClick = onToggleExpand,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Свернуть" else "Развернуть",
                    tint = RezkaUiPalette.TextSecondary
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onWatchNext,
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RezkaUiPalette.Accent,
                    contentColor = RezkaUiPalette.OnAccent
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                val nextTask = folder.nextEpisode.task
                val epLabel = if (!nextTask.season.isNullOrBlank() && !nextTask.episode.isNullOrBlank()) {
                    " • S${nextTask.season} E${nextTask.episode}"
                } else ""
                Text(
                    text = if (isCompactCard) "Дальше$epLabel" else "Смотреть дальше$epLabel",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (folder.watchedTaskIds.isNotEmpty()) {
                OutlinedButton(
                    onClick = onDeleteWatched,
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, RezkaUiPalette.Border)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Удалить просмотренные",
                        tint = RezkaUiPalette.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isCompactCard) {
                            "${folder.watchedTaskIds.size}"
                        } else {
                            "Удалить просмотренные"
                        },
                        color = RezkaUiPalette.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HorizontalDivider(color = RezkaUiPalette.Border)
                folder.episodes.forEach { ep ->
                    FolderEpisodeRow(
                        item = ep,
                        onPlay = { onPlayEpisode(ep) },
                        onOpenExternal = { onOpenExternal(ep) },
                        onDelete = { onDeleteEpisode(ep) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderEpisodeRow(
    item: CompletedEpisodeUi,
    onPlay: () -> Unit,
    onOpenExternal: () -> Unit,
    onDelete: () -> Unit
) {
    val task = item.task
    val progressFraction = if (item.progress != null && item.progress.durationMs > 0L) {
        (item.progress.positionMs.toFloat() / item.progress.durationMs.toFloat()).coerceIn(0f, 1f)
    } else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(RezkaUiPalette.Elevated)
            .clickable(onClick = onPlay)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = buildEpisodeTitle(task),
                        color = RezkaUiPalette.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.isWatched) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Просмотрено",
                            tint = RezkaUiPalette.Success,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = buildString {
                        append(task.voiceName.ifBlank { "Оригинал" })
                        append(" • ${task.quality}")
                        append(" • ${formatBytesRu(task.totalBytes.coerceAtLeast(task.downloadedBytes))}")
                        if (item.isWatched) {
                            append(" • Просмотрено")
                        } else if (item.isInProgress && item.progress != null) {
                            append(" • ${formatDurationMs(item.progress.positionMs)}")
                        }
                    },
                    color = RezkaUiPalette.TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPlay, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Воспроизвести",
                        tint = RezkaUiPalette.Accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onOpenExternal, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Внешний плеер",
                        tint = RezkaUiPalette.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Удалить",
                        tint = RezkaUiPalette.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        if (item.isInProgress && progressFraction != null) {
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = RezkaUiPalette.Accent,
                trackColor = RezkaUiPalette.Background
            )
        }
    }
}

@Composable
private fun ActiveDownloadCard(
    task: DownloadTaskInfo,
    isCompactCard: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    val errorColor = RezkaUiPalette.Error
    val statusColor = when (task.status) {
        DownloadStatus.DOWNLOADING -> RezkaUiPalette.Accent
        DownloadStatus.FAILED -> errorColor
        DownloadStatus.PAUSED -> RezkaUiPalette.Gold
        else -> RezkaUiPalette.TextSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RezkaUiPalette.Surface)
            .border(
                1.dp,
                if (task.status == DownloadStatus.FAILED) errorColor.copy(alpha = 0.45f) else RezkaUiPalette.Border,
                RoundedCornerShape(14.dp)
            )
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(if (isCompactCard) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = task.posterUrl,
            contentDescription = task.filmTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(if (isCompactCard) 46.dp else 50.dp)
                .height(if (isCompactCard) 68.dp else 72.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(RezkaUiPalette.Elevated)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = task.filmTitle,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = RezkaUiPalette.TextPrimary,
                maxLines = if (isCompactCard) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildTaskSubtitle(task),
                fontSize = 11.sp,
                color = RezkaUiPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatDownloadStatusSummary(task),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!task.errorMessage.isNullOrBlank()) {
                Text(
                    text = task.errorMessage,
                    fontSize = 10.sp,
                    color = if (task.status == DownloadStatus.FAILED) errorColor else RezkaUiPalette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        DownloadProgressRing(
            task = task,
            statusColor = statusColor,
            compact = isCompactCard
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when (task.status) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                    IconButton(onClick = onPause, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = "Пауза",
                            tint = RezkaUiPalette.TextPrimary
                        )
                    }
                }
                DownloadStatus.PAUSED -> {
                    IconButton(onClick = onResume, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Продолжить",
                            tint = RezkaUiPalette.Accent
                        )
                    }
                }
                DownloadStatus.FAILED -> {
                    IconButton(onClick = onRetry, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Повторить",
                            tint = RezkaUiPalette.Accent
                        )
                    }
                }
                else -> Unit
            }
            IconButton(onClick = onCancel, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Отменить",
                    tint = RezkaUiPalette.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun DownloadProgressRing(
    task: DownloadTaskInfo,
    statusColor: Color,
    compact: Boolean = false
) {
    val trackColor = if (RezkaUiPalette.IsLight) {
        RezkaUiPalette.Border.copy(alpha = 0.7f)
    } else {
        RezkaUiPalette.Elevated
    }
    val hasKnownTotal = task.totalBytes > 0L
    val targetProgress = if (hasKnownTotal) {
        (task.downloadedBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "dl_ring_progress"
    )
    val percent = if (hasKnownTotal) {
        ((task.downloadedBytes * 100L) / task.totalBytes).toInt().coerceIn(0, 100)
    } else {
        0
    }
    val ringSize = if (compact) 42.dp else 46.dp

    Box(
        modifier = Modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        if (hasKnownTotal) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 3.5.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                val arcSize = Size(diameter, diameter)
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth)
                )
                if (animatedProgress > 0f) {
                    drawArc(
                        color = statusColor,
                        startAngle = -90f,
                        sweepAngle = animatedProgress * 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }
            Text(
                text = "$percent%",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (task.status == DownloadStatus.DOWNLOADING) {
                    RezkaUiPalette.TextPrimary
                } else {
                    statusColor
                },
                maxLines = 1
            )
        } else if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.QUEUED) {
            CircularProgressIndicator(
                color = statusColor,
                trackColor = trackColor,
                strokeWidth = 3.5.dp,
                modifier = Modifier.size(ringSize - 4.dp)
            )
            Text(
                text = "…",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = statusColor
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 3.5.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                drawArc(
                    color = statusColor.copy(alpha = 0.35f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = strokeWidth)
                )
            }
            Icon(
                imageVector = if (task.status == DownloadStatus.FAILED) {
                    Icons.Rounded.PriorityHigh
                } else {
                    Icons.Rounded.Pause
                },
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableCompletedDownloadCard(
    item: CompletedEpisodeUi,
    isCompactCard: Boolean,
    onPlay: () -> Unit,
    onOpenExternal: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val errorColor = RezkaUiPalette.Error
    val onErrorColor = MaterialTheme.colorScheme.onError
    val idleSwipeBg = errorColor.copy(alpha = if (RezkaUiPalette.IsLight) 0.14f else 0.22f)

    val currentOnRequestDelete by rememberUpdatedState(onRequestDelete)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                currentOnRequestDelete()
            }
            // Snap back until user confirms deletion in the dialog
            false
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val isTriggered = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
            val bgColor by animateColorAsState(
                targetValue = if (isTriggered) errorColor else idleSwipeBg,
                label = "download_swipe_bg"
            )
            val iconTint by animateColorAsState(
                targetValue = if (isTriggered) onErrorColor else errorColor,
                label = "download_swipe_icon"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Удалить файл",
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    ) {
        CompletedDownloadCard(
            item = item,
            isCompactCard = isCompactCard,
            onPlay = onPlay,
            onOpenExternal = onOpenExternal,
            onDelete = onRequestDelete
        )
    }
}

@Composable
private fun CompletedDownloadCard(
    item: CompletedEpisodeUi,
    isCompactCard: Boolean,
    onPlay: () -> Unit,
    onOpenExternal: () -> Unit,
    onDelete: () -> Unit
) {
    val task = item.task
    val statusRow: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DownloadDone,
                contentDescription = null,
                tint = RezkaUiPalette.Success,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = formatBytesRu(task.totalBytes.coerceAtLeast(task.downloadedBytes)),
                fontSize = 11.sp,
                color = RezkaUiPalette.Success,
                fontWeight = FontWeight.Medium
            )
            if (item.isWatched) {
                Text(
                    text = "• Просмотрено",
                    fontSize = 10.sp,
                    color = RezkaUiPalette.Success
                )
            } else if (item.isInProgress && item.progress != null) {
                Text(
                    text = "• ${formatDurationMs(item.progress.positionMs)}",
                    fontSize = 10.sp,
                    color = RezkaUiPalette.Accent
                )
            }
            if (task.isHls) {
                Text(
                    text = "• TS/HLS",
                    fontSize = 10.sp,
                    color = RezkaUiPalette.TextSecondary
                )
            }
        }
    }

    val actionsRow: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPlay, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Воспроизвести",
                    tint = RezkaUiPalette.Accent
                )
            }
            IconButton(onClick = onOpenExternal, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Внешний плеер",
                    tint = RezkaUiPalette.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Удалить",
                    tint = RezkaUiPalette.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    if (isCompactCard) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(RezkaUiPalette.Surface)
                .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(14.dp))
                .clickable(onClick = onPlay)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = task.posterUrl,
                    contentDescription = task.filmTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(48.dp)
                        .height(68.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(RezkaUiPalette.Elevated)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = task.filmTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = RezkaUiPalette.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildTaskSubtitle(task),
                        fontSize = 11.sp,
                        color = RezkaUiPalette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.55f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    statusRow()
                }
                actionsRow()
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(RezkaUiPalette.Surface)
                .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(14.dp))
                .clickable(onClick = onPlay)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = task.posterUrl,
                contentDescription = task.filmTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(52.dp)
                    .height(74.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(RezkaUiPalette.Elevated)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = task.filmTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = RezkaUiPalette.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildTaskSubtitle(task),
                    fontSize = 11.sp,
                    color = RezkaUiPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                statusRow()
            }

            actionsRow()
        }
    }
}

private fun buildEpisodeTitle(task: DownloadTaskInfo): String = when {
    !task.season.isNullOrBlank() && !task.episode.isNullOrBlank() -> "Сезон ${task.season} • Серия ${task.episode}"
    !task.episode.isNullOrBlank() -> "Серия ${task.episode}"
    else -> task.filmTitle
}

private fun buildTaskSubtitle(task: DownloadTaskInfo): String = buildString {
    if (!task.season.isNullOrBlank() && !task.episode.isNullOrBlank()) {
        append("S${task.season} E${task.episode} • ")
    }
    append(task.voiceName.ifBlank { "Оригинал" })
    append(" • ${task.quality}")
}
