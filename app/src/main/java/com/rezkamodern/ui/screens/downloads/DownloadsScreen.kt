package com.rezkamodern.ui.screens.downloads

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.rezkamodern.player.PlayerActivity
import com.rezkamodern.player.PlayerLaunchArgs
import com.rezkamodern.ui.components.EmptyState
import com.rezkamodern.ui.navigation.RezkaUiPalette
import com.rezkamodern.ui.navigation.formatBytesRu
import com.rezkamodern.ui.navigation.formatDownloadStatusSummary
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

    var pendingDeleteTask by remember { mutableStateOf<DownloadTaskInfo?>(null) }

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

    val playOffline: (DownloadTaskInfo) -> Unit = { task ->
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
                    filmUrl = "",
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
                    startPositionMs = startPos
                )
                context.startActivity(PlayerActivity.createIntent(context, args))
            }
        }
    }

    Scaffold(
        containerColor = RezkaUiPalette.Background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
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
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp)
            )

            // Non-blocking notification banner on API 33+
            if (needsNotificationPermission && !hasNotificationPermission && !notificationBannerDismissed) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RezkaUiPalette.Elevated)
                        .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(12.dp))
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

            // Storage summary card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(RezkaUiPalette.Surface)
                    .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = RezkaUiPalette.Accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Занято: ${formatBytesRu(state.totalDownloadedBytes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = RezkaUiPalette.TextPrimary
                        )
                        Text(
                            text = "Скачано: ${state.completedTasks.size} • В очереди: ${state.activeTasks.size}",
                            fontSize = 11.sp,
                            color = RezkaUiPalette.TextSecondary
                        )
                        Text(
                            text = "Сохраняется в Загрузки / RezkaFlow",
                            fontSize = 10.sp,
                            color = RezkaUiPalette.TextSecondary.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            if (state.activeTasks.isEmpty() && state.completedTasks.isEmpty()) {
                EmptyState(
                    title = "Загрузок пока нет",
                    subtitle = "Нажмите «Скачать» на странице фильма или выберите целый сезон для просмотра офлайн",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.activeTasks.isNotEmpty()) {
                        item(key = "active_hdr") {
                            Text(
                                text = "Активные загрузки",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RezkaUiPalette.TextPrimary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(state.activeTasks, key = { "act_${it.id}" }) { task ->
                            ActiveDownloadCard(
                                task = task,
                                onPause = { viewModel.pause(task.id) },
                                onResume = { viewModel.resume(task.id) },
                                onRetry = { viewModel.retry(task.id) },
                                onCancel = { pendingDeleteTask = task }
                            )
                        }
                    }

                    if (state.completedTasks.isNotEmpty()) {
                        item(key = "done_hdr") {
                            Text(
                                text = "Скачанные (офлайн)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RezkaUiPalette.TextPrimary,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                        items(state.completedTasks, key = { "done_${it.id}" }) { task ->
                            CompletedDownloadCard(
                                task = task,
                                onPlay = { playOffline(task) },
                                onOpenExternal = {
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
                                },
                                onDelete = { pendingDeleteTask = task }
                            )
                        }
                    }

                    item(key = "bottom_space") {
                        Spacer(modifier = Modifier.height(16.dp))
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
                        contentColor = Color.White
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
}

@Composable
private fun ActiveDownloadCard(
    task: DownloadTaskInfo,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    val progress = if (task.totalBytes > 0L) {
        (task.downloadedBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else null

    val statusColor = when (task.status) {
        DownloadStatus.DOWNLOADING -> RezkaUiPalette.Accent
        DownloadStatus.FAILED -> Color(0xFFFF6B6B)
        DownloadStatus.PAUSED -> RezkaUiPalette.Gold
        else -> RezkaUiPalette.TextSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(12.dp))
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildTaskSubtitle(task),
                fontSize = 11.sp,
                color = RezkaUiPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = statusColor,
                    trackColor = RezkaUiPalette.Elevated
                )
            } else if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.QUEUED) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = statusColor,
                    trackColor = RezkaUiPalette.Elevated
                )
            }

            Text(
                text = formatDownloadStatusSummary(task),
                fontSize = 10.sp,
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!task.errorMessage.isNullOrBlank()) {
                Text(
                    text = task.errorMessage,
                    fontSize = 10.sp,
                    color = if (task.status == DownloadStatus.FAILED) Color(0xFFFF8A80) else RezkaUiPalette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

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
private fun CompletedDownloadCard(
    task: DownloadTaskInfo,
    onPlay: () -> Unit,
    onOpenExternal: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(12.dp))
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
                if (task.isHls) {
                    Text(
                        text = "• TS/HLS",
                        fontSize = 10.sp,
                        color = RezkaUiPalette.TextSecondary
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPlay, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Воспроизвести",
                    tint = RezkaUiPalette.Accent
                )
            }
            IconButton(onClick = onOpenExternal, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = "Внешний плеер",
                    tint = RezkaUiPalette.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Удалить",
                    tint = RezkaUiPalette.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun buildTaskSubtitle(task: DownloadTaskInfo): String = buildString {
    if (!task.season.isNullOrBlank() && !task.episode.isNullOrBlank()) {
        append("S${task.season} E${task.episode} • ")
    }
    append(task.voiceName.ifBlank { "Оригинал" })
    append(" • ${task.quality}")
}
