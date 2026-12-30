package com.rezkamodern.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rezkamodern.di.AppContainer
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.ThemeMode
import com.rezkamodern.domain.model.VideoStream
import com.rezkamodern.ui.components.AnimatedThemeToggleIcon
import com.rezkamodern.ui.components.LocalDockAmbientColor
import com.rezkamodern.ui.components.LocalRouletteRequest
import com.rezkamodern.ui.components.bounceClick
import com.rezkamodern.ui.components.liquidGlassPulse
import com.rezkamodern.ui.screens.browse.BrowseListScreen
import com.rezkamodern.ui.screens.detail.FilmDetailScreen
import com.rezkamodern.ui.screens.downloads.DownloadsScreen
import com.rezkamodern.ui.screens.home.HomeScreen
import com.rezkamodern.ui.screens.library.LibraryScreen
import com.rezkamodern.ui.screens.search.SearchScreen
import com.rezkamodern.ui.screens.settings.SettingsScreen
import com.rezkamodern.ui.theme.RezkaColors
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

internal object NavRoutes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val DOWNLOADS = "downloads"
    const val SETTINGS = "settings"
    const val DETAIL_PATTERN = "detail?url={url}&key={key}"
    const val BROWSE_PATTERN = "browse?title={title}&url={url}"

    fun detail(filmUrl: String, sharedKey: String = ""): String =
        "detail?url=${Uri.encode(filmUrl)}&key=${Uri.encode(sharedKey)}"

    fun browse(title: String, url: String): String =
        "browse?title=${Uri.encode(title)}&url=${Uri.encode(url)}"
}

val LocalNavDockBottomPadding = compositionLocalOf { 0.dp }

private data class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topLevelDestinations = listOf(
    TopLevelDestination(
        route = NavRoutes.HOME,
        label = "Главная",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    TopLevelDestination(
        route = NavRoutes.SEARCH,
        label = "Поиск",
        selectedIcon = Icons.Rounded.Search,
        unselectedIcon = Icons.Outlined.Search
    ),
    TopLevelDestination(
        route = NavRoutes.LIBRARY,
        label = "Библиотека",
        selectedIcon = Icons.Rounded.Bookmark,
        unselectedIcon = Icons.Outlined.BookmarkBorder
    ),
    TopLevelDestination(
        route = NavRoutes.DOWNLOADS,
        label = "Загрузки",
        selectedIcon = Icons.Rounded.Download,
        unselectedIcon = Icons.Outlined.Download
    )
)

private fun topLevelTabIndex(route: String?): Int =
    topLevelDestinations.indexOfFirst { it.route == route }

internal object RezkaUiPalette {
    val IsLight: Boolean
        @Composable @ReadOnlyComposable get() = RezkaColors.IsLight
    val Background: Color
        @Composable @ReadOnlyComposable get() = RezkaColors.Background
    val Surface: Color
        @Composable @ReadOnlyComposable get() = RezkaColors.Surface
    val Elevated: Color
        @Composable @ReadOnlyComposable get() = RezkaColors.SurfaceElevated
    val Border: Color
        @Composable @ReadOnlyComposable get() = RezkaColors.Border
    val Accent: Color
        @Composable @ReadOnlyComposable get() = RezkaColors.AccentRed
    val OnAccent: Color
        @Composable @ReadOnlyComposable get() = RezkaColors.OnAccent
    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = RezkaColors.TextPrimary
    val TextSecondary: Color
        @Composable @ReadOnlyComposable get() = RezkaColors.TextSecondary
    val Gold: Color
        @Composable @ReadOnlyComposable get() = RezkaColors.Gold
    val Success: Color
        @Composable @ReadOnlyComposable get() = RezkaColors.Success
    val Error: Color
        @Composable @ReadOnlyComposable get() = RezkaColors.Error
    val DockBackground: Color
        @Composable @ReadOnlyComposable get() = RezkaColors.DockBackground
}

internal fun adaptiveGridColumns(screenWidthDp: Int): Int = when {
    screenWidthDp >= 840 -> 5
    screenWidthDp >= 600 -> 4
    else -> 3
}

internal fun buildWatchProgressKey(
    filmId: Int,
    voiceId: String,
    season: String?,
    episode: String?
): String = "${filmId}_${voiceId}_${season ?: "movie"}_${episode ?: "0"}"

internal fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

internal fun formatBytesRu(bytes: Long): String {
    if (bytes <= 0L) return "0 Б"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.2f ГБ", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f МБ", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f КБ", bytes / kb)
        else -> "$bytes Б"
    }
}

internal fun formatSpeedRu(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return ""
    val kb = 1024.0
    val mb = kb * 1024.0
    return when {
        bytesPerSec >= mb -> String.format(Locale.US, "%.1f МБ/с", bytesPerSec / mb)
        bytesPerSec >= kb -> String.format(Locale.US, "%.0f КБ/с", bytesPerSec / kb)
        else -> "$bytesPerSec Б/с"
    }
}

internal fun formatEtaRu(remainingBytes: Long, speedBytesPerSec: Long): String {
    if (remainingBytes <= 0L || speedBytesPerSec <= 0L) return ""
    val sec = (remainingBytes / speedBytesPerSec).coerceAtLeast(1L)
    return when {
        sec < 60L -> "~$sec с"
        sec < 3600L -> "~${(sec + 30L) / 60L} мин"
        else -> {
            val h = sec / 3600L
            val m = ((sec % 3600L) + 30L) / 60L
            "~$h ч $m мин"
        }
    }
}

internal fun formatDownloadStatusSummary(task: DownloadTaskInfo): String {
    return when (task.status) {
        DownloadStatus.QUEUED -> {
            if (task.downloadedBytes > 0L && task.totalBytes > 0L) {
                val pct = ((task.downloadedBytes * 100L) / task.totalBytes).toInt().coerceIn(0, 100)
                "В очереди • $pct% • ${formatBytesRu(task.downloadedBytes)} / ${formatBytesRu(task.totalBytes)}"
            } else {
                "В очереди"
            }
        }
        DownloadStatus.DOWNLOADING -> {
            when {
                task.downloadedBytes <= 0L && task.totalBytes <= 0L -> "Подключение к серверу..."
                task.totalBytes > 0L && task.downloadedBytes >= task.totalBytes -> "Сохранение..."
                else -> {
                    val parts = mutableListOf<String>()
                    if (task.totalBytes > 0L) {
                        val pct = ((task.downloadedBytes * 100L) / task.totalBytes).toInt().coerceIn(0, 100)
                        parts.add("$pct%")
                        parts.add("${formatBytesRu(task.downloadedBytes)} / ${formatBytesRu(task.totalBytes)}")
                    } else {
                        parts.add(formatBytesRu(task.downloadedBytes))
                    }
                    val speed = formatSpeedRu(task.speedBytesPerSec)
                    if (speed.isNotBlank()) {
                        parts.add(speed)
                        if (task.totalBytes > task.downloadedBytes) {
                            val eta = formatEtaRu(task.totalBytes - task.downloadedBytes, task.speedBytesPerSec)
                            if (eta.isNotBlank()) parts.add(eta)
                        }
                    }
                    parts.joinToString(" • ")
                }
            }
        }
        DownloadStatus.PAUSED -> {
            if (task.totalBytes > 0L) {
                val pct = ((task.downloadedBytes * 100L) / task.totalBytes).toInt().coerceIn(0, 100)
                "Пауза • $pct% (${formatBytesRu(task.downloadedBytes)} / ${formatBytesRu(task.totalBytes)})"
            } else if (task.downloadedBytes > 0L) {
                "Пауза • ${formatBytesRu(task.downloadedBytes)}"
            } else {
                "Пауза"
            }
        }
        DownloadStatus.FAILED -> "Ошибка"
        DownloadStatus.COMPLETED -> "Скачано • ${formatBytesRu(task.totalBytes.coerceAtLeast(task.downloadedBytes))}"
        DownloadStatus.CANCELED -> "Отменено"
    }
}

internal fun pickPreferredStream(
    streams: List<VideoStream>,
    preferredQuality: String
): VideoStream? {
    if (streams.isEmpty()) return null
    val unlocked = streams.filter { !it.isPremiumLocked && (it.mp4Url != null || it.hlsUrl != null) }
    val candidates = unlocked.ifEmpty { streams.filter { it.mp4Url != null || it.hlsUrl != null } }
    if (candidates.isEmpty()) return streams.firstOrNull()

    if (preferredQuality.isNotBlank() && preferredQuality != "Авто") {
        val exact = candidates.firstOrNull {
            it.quality.equals(preferredQuality, ignoreCase = true)
        }
        if (exact != null) return exact
        val partial = candidates.firstOrNull {
            it.quality.contains(preferredQuality, ignoreCase = true)
        }
        if (partial != null) return partial
    }

    val qualityRank = listOf("1080p Ultra", "1080p", "720p", "480p", "360p")
    for (q in qualityRank) {
        val match = candidates.firstOrNull { it.quality.equals(q, ignoreCase = true) }
        if (match != null) return match
    }
    return candidates.lastOrNull()
}

internal fun <VM : ViewModel> singleViewModelFactory(
    creator: () -> VM
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = creator() as T
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun RezkaNavHost(
    container: AppContainer,
    pendingRoute: String? = null,
    onPendingRouteConsumed: () -> Unit = {},
    pendingFilmUrl: String? = null,
    onPendingFilmUrlConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentRoute = currentDestination?.route
    val coroutineScope = rememberCoroutineScope()

    val downloads by container.downloadFacade.downloadsFlow.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )
    val activeDownloads = downloads.filter {
        it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING
    }
    val primaryActive = activeDownloads.firstOrNull { it.status == DownloadStatus.DOWNLOADING }
        ?: activeDownloads.firstOrNull()
    val activeDownloadCount = activeDownloads.size
    val miniBarTask = if (currentRoute != NavRoutes.DOWNLOADS) primaryActive else null
    val showMiniBar = miniBarTask != null

    val isTopLevelRoute = topLevelDestinations.any { it.route == currentRoute }
    val config = LocalConfiguration.current
    val adaptiveSpec = remember(config.screenWidthDp, config.screenHeightDp) {
        computeAdaptiveSpec(config.screenWidthDp, config.screenHeightDp)
    }
    val isExpanded = adaptiveSpec.isExpanded
    val currentRoutes = currentDestination?.hierarchy?.mapNotNull { it.route }?.toSet() ?: emptySet()
    val isLight = RezkaUiPalette.IsLight

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openDownloads: () -> Unit = {
        navigateTopLevel(NavRoutes.DOWNLOADS)
    }

    val navigateToFilm: (FilmItem?, String, String) -> Unit = { film, url, sharedKey ->
        if (url.isNotBlank()) {
            film?.let { container.previewCache.put(it) }
            navController.navigate(NavRoutes.detail(url, sharedKey))
        }
    }

    val openDetail: (String) -> Unit = { url ->
        navigateToFilm(null, url, "")
    }

    val openBrowse: (String, String) -> Unit = { title, url ->
        if (url.isNotBlank()) {
            navController.navigate(NavRoutes.browse(title, url))
        }
    }

    val openSettings: () -> Unit = {
        navController.navigate(NavRoutes.SETTINGS) {
            launchSingleTop = true
        }
    }

    val toggleThemeMode: () -> Unit = {
        val nextMode = if (isLight) ThemeMode.DARK.key else ThemeMode.LIGHT.key
        coroutineScope.launch {
            container.appSettings.setThemeMode(nextMode)
        }
    }

    LaunchedEffect(pendingRoute) {
        if (pendingRoute == NavRoutes.DOWNLOADS) {
            openDownloads()
            onPendingRouteConsumed()
        } else if (!pendingRoute.isNullOrBlank()) {
            onPendingRouteConsumed()
        }
    }

    LaunchedEffect(pendingFilmUrl) {
        val target = pendingFilmUrl
        if (!target.isNullOrBlank()) {
            navController.navigate(NavRoutes.detail(target)) {
                launchSingleTop = true
            }
            onPendingFilmUrlConsumed()
        }
    }

    val dockAmbientColor = remember { mutableStateOf(Color.Transparent) }
    val rouletteRequest = remember { mutableIntStateOf(0) }
    val animatedAmbientColor by animateColorAsState(
        targetValue = if (dockAmbientColor.value.alpha > 0.01f) {
            dockAmbientColor.value
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "dock_ambient_bleed"
    )
    val showRouletteOrb = currentRoute == NavRoutes.HOME || currentRoute == NavRoutes.SEARCH
    val onRequestRoulette: () -> Unit = {
        rouletteRequest.intValue += 1
    }

    val bottomDockPadding = if (isExpanded) {
        if (showMiniBar) 68.dp else 0.dp
    } else {
        (if (isTopLevelRoute) 96.dp else 0.dp) + (if (showMiniBar) 62.dp else 0.dp)
    }

    SharedTransitionLayout {
        CompositionLocalProvider(
            LocalAdaptiveSpec provides adaptiveSpec,
            LocalSharedTransitionScope provides this@SharedTransitionLayout,
            LocalNavigateToFilm provides navigateToFilm,
            LocalNavDockBottomPadding provides bottomDockPadding,
            LocalDockAmbientColor provides dockAmbientColor,
            LocalRouletteRequest provides rouletteRequest
        ) {
            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(RezkaUiPalette.Background)
                ) {
                    AnimatedVisibility(
                        visible = isTopLevelRoute,
                        enter = slideInHorizontally(
                            animationSpec = spring(
                                dampingRatio = 0.82f,
                                stiffness = 360f
                            )
                        ) { -it } + expandHorizontally(
                            expandFrom = Alignment.Start,
                            animationSpec = tween(220, easing = FastOutSlowInEasing)
                        ) + fadeIn(tween(200)),
                        exit = slideOutHorizontally(
                            animationSpec = tween(200, easing = FastOutSlowInEasing)
                        ) { -it } + shrinkHorizontally(
                            shrinkTowards = Alignment.Start,
                            animationSpec = tween(200, easing = FastOutSlowInEasing)
                        ) + fadeOut(tween(150))
                    ) {
                        RezkaFloatingSideRail(
                            destinations = topLevelDestinations,
                            currentDestinationRoute = currentRoutes,
                            activeDownloadCount = activeDownloadCount,
                            isLight = isLight,
                            ambientColor = animatedAmbientColor,
                            showRouletteOrb = showRouletteOrb,
                            onRequestRoulette = onRequestRoulette,
                            onNavigate = navigateTopLevel,
                            onToggleTheme = toggleThemeMode,
                            onOpenSettings = openSettings
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        RezkaNavGraph(
                            navController = navController,
                            container = container,
                            isExpanded = true,
                            onOpenDetail = openDetail,
                            onOpenBrowse = openBrowse,
                            onOpenDownloads = openDownloads,
                            onOpenSettings = openSettings,
                            onBack = { navController.popBackStack() }
                        )

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showMiniBar,
                            enter = slideInVertically(tween(240)) { it } + fadeIn(tween(180)),
                            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(140)),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .widthIn(max = 380.dp)
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            if (miniBarTask != null) {
                                ActiveDownloadMiniBar(
                                    task = miniBarTask,
                                    extraCount = (activeDownloadCount - 1).coerceAtLeast(0),
                                    onClick = openDownloads
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(RezkaUiPalette.Background)
                ) {
                    RezkaNavGraph(
                        navController = navController,
                        container = container,
                        isExpanded = false,
                        onOpenDetail = openDetail,
                        onOpenBrowse = openBrowse,
                        onOpenDownloads = openDownloads,
                        onOpenSettings = openSettings,
                        onBack = { navController.popBackStack() }
                    )

                    if (showMiniBar || isTopLevelRoute) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AnimatedVisibility(
                                visible = showMiniBar,
                                enter = slideInVertically(tween(240)) { it / 2 } + fadeIn(tween(180)),
                                exit = slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(140))
                            ) {
                                if (miniBarTask != null) {
                                    ActiveDownloadMiniBar(
                                        task = miniBarTask,
                                        extraCount = (activeDownloadCount - 1).coerceAtLeast(0),
                                        onClick = openDownloads
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = isTopLevelRoute,
                                enter = slideInVertically(
                                    animationSpec = spring(
                                        dampingRatio = 0.85f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { it } + fadeIn(tween(180)),
                                exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(140))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        RezkaFloatingBottomDock(
                                            destinations = topLevelDestinations,
                                            currentDestinationRoute = currentRoutes,
                                            activeDownloadCount = activeDownloadCount,
                                            ambientColor = animatedAmbientColor,
                                            onNavigate = navigateTopLevel
                                        )
                                    }
                                    AnimatedVisibility(
                                        visible = showRouletteOrb,
                                        enter = scaleIn(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            ),
                                            initialScale = 0.45f
                                        ) + fadeIn(tween(180)) + expandHorizontally(
                                            expandFrom = Alignment.End,
                                            animationSpec = spring(
                                                dampingRatio = 0.78f,
                                                stiffness = 340f
                                            )
                                        ),
                                        exit = scaleOut(
                                            animationSpec = tween(160),
                                            targetScale = 0.45f
                                        ) + fadeOut(tween(130)) + shrinkHorizontally(
                                            shrinkTowards = Alignment.End,
                                            animationSpec = tween(180, easing = FastOutSlowInEasing)
                                        )
                                    ) {
                                        RouletteActionOrb(
                                            size = 54.dp,
                                            ambientColor = animatedAmbientColor,
                                            onClick = onRequestRoulette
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
}

@Composable
private fun ActiveDownloadMiniBar(
    task: DownloadTaskInfo,
    extraCount: Int,
    onClick: () -> Unit
) {
    val progress = if (task.totalBytes > 0L) {
        (task.downloadedBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else null

    val title = buildString {
        append(task.filmTitle)
        if (!task.season.isNullOrBlank() && !task.episode.isNullOrBlank()) {
            append(" • S${task.season} E${task.episode}")
        }
        if (extraCount > 0) {
            append(" (+$extraCount)")
        }
    }

    val pillShape = RoundedCornerShape(20.dp)
    val shadowColor = if (RezkaUiPalette.IsLight) {
        Color.Black.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.45f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = pillShape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(pillShape)
            .background(RezkaUiPalette.DockBackground)
            .border(1.dp, RezkaUiPalette.Border, pillShape)
            .clickable(onClick = onClick)
    ) {
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = RezkaUiPalette.Accent,
                trackColor = RezkaUiPalette.Border.copy(alpha = 0.6f)
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = RezkaUiPalette.Accent,
                trackColor = RezkaUiPalette.Border.copy(alpha = 0.6f)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = RezkaUiPalette.Accent,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = RezkaUiPalette.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatDownloadStatusSummary(task),
                    color = RezkaUiPalette.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(RezkaUiPalette.Accent.copy(alpha = 0.14f))
                    .border(1.dp, RezkaUiPalette.Accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Открыть",
                    color = RezkaUiPalette.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = RezkaUiPalette.Accent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun RezkaFloatingBottomDock(
    destinations: List<TopLevelDestination>,
    currentDestinationRoute: Set<String>,
    activeDownloadCount: Int,
    ambientColor: Color,
    onNavigate: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val dockShape = RoundedCornerShape(28.dp)
    val pillShape = RoundedCornerShape(22.dp)
    val isLight = RezkaUiPalette.IsLight
    val dockBackground = RezkaUiPalette.DockBackground
    val borderColor = RezkaUiPalette.Border
    val accent = RezkaUiPalette.Accent
    val textPrimary = RezkaUiPalette.TextPrimary
    val textSecondary = RezkaUiPalette.TextSecondary
    val shadowColor = if (isLight) {
        Color.Black.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.55f)
    }
    val selectedIndex = destinations.indexOfFirst { it.route in currentDestinationRoute }
        .coerceAtLeast(0)
    val activePillBg = accent.copy(alpha = if (isLight) 0.14f else 0.22f)
    val activePillBorder = accent.copy(alpha = if (isLight) 0.22f else 0.30f)
    val glassRimBrush = remember(isLight, borderColor) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = if (isLight) 0.72f else 0.28f),
            0.35f to borderColor.copy(alpha = if (isLight) 0.85f else 0.65f),
            1.0f to borderColor.copy(alpha = if (isLight) 0.55f else 0.35f)
        )
    }
    val ambientAlpha = (ambientColor.alpha * if (isLight) 0.16f else 0.24f).coerceIn(0f, 0.28f)
    val specularTopSheen = Brush.verticalGradient(
        0.0f to Color.White.copy(alpha = if (isLight) 0.32f else 0.11f),
        0.38f to Color.Transparent
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = dockShape,
                ambientColor = if (ambientAlpha > 0.01f) ambientColor else shadowColor,
                spotColor = shadowColor
            )
            .clip(dockShape)
            .background(dockBackground)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        ambientColor.copy(alpha = ambientAlpha),
                        Color.Transparent
                    ),
                    radius = 520f
                )
            )
            .background(specularTopSheen)
            .border(1.dp, glassRimBrush, dockShape)
            .padding(horizontal = 6.dp, vertical = 7.dp)
    ) {
        val slotWidth = maxWidth / destinations.size.coerceAtLeast(1)
        val indicatorOffsetX by animateDpAsState(
            targetValue = slotWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = 360f
            ),
            label = "dock_gliding_pill_x"
        )

        Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffsetX)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp)
                    .clip(pillShape)
                    .background(activePillBg)
                    .border(0.75.dp, activePillBorder, pillShape)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { dest ->
                    val selected = dest.route in currentDestinationRoute
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) accent else textSecondary,
                        animationSpec = tween(180),
                        label = "dock_item_tint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "dock_icon_scale"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(pillShape)
                            .liquidGlassPulse(
                                selected = selected,
                                accentColor = accent,
                                cornerRadius = 22.dp
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onNavigate(dest.route)
                                }
                            )
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                        ) {
                            NavTabIcon(
                                dest = dest,
                                selected = selected,
                                activeDownloadCount = activeDownloadCount,
                                tint = contentColor
                            )
                        }
                        Text(
                            text = dest.label,
                            color = if (selected) textPrimary else textSecondary,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RezkaFloatingSideRail(
    destinations: List<TopLevelDestination>,
    currentDestinationRoute: Set<String>,
    activeDownloadCount: Int,
    isLight: Boolean,
    ambientColor: Color,
    showRouletteOrb: Boolean,
    onRequestRoulette: () -> Unit,
    onNavigate: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val railShape = RoundedCornerShape(28.dp)
    val pillShape = RoundedCornerShape(20.dp)
    val slotHeight = 62.dp
    val dockBackground = RezkaUiPalette.DockBackground
    val borderColor = RezkaUiPalette.Border
    val elevated = RezkaUiPalette.Elevated
    val accent = RezkaUiPalette.Accent
    val onAccent = RezkaUiPalette.OnAccent
    val textPrimary = RezkaUiPalette.TextPrimary
    val textSecondary = RezkaUiPalette.TextSecondary
    val shadowColor = if (isLight) {
        Color.Black.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.55f)
    }
    val selectedIndex = destinations.indexOfFirst { it.route in currentDestinationRoute }
        .coerceAtLeast(0)
    val indicatorOffsetY by animateDpAsState(
        targetValue = slotHeight * selectedIndex,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 360f
        ),
        label = "rail_gliding_pill_y"
    )
    val activePillBg = accent.copy(alpha = if (isLight) 0.14f else 0.22f)
    val activePillBorder = accent.copy(alpha = if (isLight) 0.22f else 0.30f)
    val glassRimBrush = remember(isLight, borderColor) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = if (isLight) 0.72f else 0.28f),
            0.28f to borderColor.copy(alpha = if (isLight) 0.85f else 0.65f),
            1.0f to borderColor.copy(alpha = if (isLight) 0.55f else 0.35f)
        )
    }
    val ambientAlpha = (ambientColor.alpha * if (isLight) 0.15f else 0.24f).coerceIn(0f, 0.26f)
    val specularTopSheen = Brush.verticalGradient(
        0.0f to Color.White.copy(alpha = if (isLight) 0.30f else 0.10f),
        0.22f to Color.Transparent
    )

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)
            )
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .width(84.dp)
                .fillMaxHeight()
                .shadow(
                    elevation = 16.dp,
                    shape = railShape,
                    ambientColor = if (ambientAlpha > 0.01f) ambientColor else shadowColor,
                    spotColor = shadowColor
                )
                .clip(railShape)
                .background(dockBackground)
                .background(
                    Brush.verticalGradient(
                        0.0f to ambientColor.copy(alpha = ambientAlpha * 0.9f),
                        0.45f to Color.Transparent,
                        1.0f to ambientColor.copy(alpha = ambientAlpha * 0.45f)
                    )
                )
                .background(specularTopSheen)
                .border(1.dp, glassRimBrush, railShape)
                .padding(horizontal = 6.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top: Glowing RezkaFlow Brand Emblem
            Box(
                modifier = Modifier.size(52.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = if (isLight) 0.24f else 0.36f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(14.dp),
                            ambientColor = accent,
                            spotColor = accent
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    accent,
                                    RezkaColors.AccentRedDark
                                )
                            )
                        )
                        .border(
                            width = 0.75.dp,
                            color = Color.White.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "RF",
                        color = onAccent,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            // Middle: 4 destinations with vertically gliding spring pill capsule
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(slotHeight * destinations.size)
            ) {
                Box(
                    modifier = Modifier
                        .offset(y = indicatorOffsetY)
                        .fillMaxWidth()
                        .height(slotHeight)
                        .padding(vertical = 3.dp, horizontal = 2.dp)
                        .clip(pillShape)
                        .background(activePillBg)
                        .border(0.75.dp, activePillBorder, pillShape)
                )

                Column(modifier = Modifier.fillMaxSize()) {
                    destinations.forEach { dest ->
                        val selected = dest.route in currentDestinationRoute
                        val contentColor by animateColorAsState(
                            targetValue = if (selected) accent else textSecondary,
                            animationSpec = tween(180),
                            label = "rail_item_tint"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.12f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "rail_icon_scale"
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(slotHeight)
                                .clip(pillShape)
                                .liquidGlassPulse(
                                    selected = selected,
                                    accentColor = accent,
                                    cornerRadius = 20.dp
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {
                                        if (!selected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onNavigate(dest.route)
                                    }
                                )
                                .padding(horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier.graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                            ) {
                                NavTabIcon(
                                    dest = dest,
                                    selected = selected,
                                    activeDownloadCount = activeDownloadCount,
                                    tint = contentColor
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = dest.label,
                                color = if (selected) textPrimary else textSecondary,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Bottom: Contextual Cinema Roulette orb + Light/Dark toggle + Settings
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(
                    visible = showRouletteOrb,
                    enter = scaleIn(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialScale = 0.4f
                    ) + fadeIn(tween(180)) + expandVertically(
                        expandFrom = Alignment.Bottom,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = 340f
                        )
                    ),
                    exit = scaleOut(
                        animationSpec = tween(150),
                        targetScale = 0.4f
                    ) + fadeOut(tween(120)) + shrinkVertically(
                        shrinkTowards = Alignment.Bottom,
                        animationSpec = tween(170, easing = FastOutSlowInEasing)
                    )
                ) {
                    RouletteActionOrb(
                        size = 46.dp,
                        ambientColor = ambientColor,
                        onClick = onRequestRoulette
                    )
                }
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(1.dp)
                        .background(borderColor)
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .bounceClick(scaleDown = 0.9f, onClick = onToggleTheme)
                        .clip(CircleShape)
                        .background(elevated.copy(alpha = if (isLight) 0.9f else 0.72f))
                        .border(0.75.dp, borderColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedThemeToggleIcon(
                        isLight = isLight,
                        tint = textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .bounceClick(scaleDown = 0.9f, onClick = onOpenSettings)
                        .clip(CircleShape)
                        .background(elevated.copy(alpha = if (isLight) 0.9f else 0.72f))
                        .border(0.75.dp, borderColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Настройки",
                        tint = textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RouletteActionOrb(
    size: Dp,
    ambientColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLight = RezkaUiPalette.IsLight
    val dockBackground = RezkaUiPalette.DockBackground
    val borderColor = RezkaUiPalette.Border
    val accent = RezkaUiPalette.Accent
    val ambientAlpha = (ambientColor.alpha * if (isLight) 0.22f else 0.34f).coerceIn(0f, 0.36f)
    val rimBrush = remember(isLight, accent, borderColor) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = if (isLight) 0.78f else 0.36f),
            0.45f to accent.copy(alpha = if (isLight) 0.42f else 0.50f),
            1.0f to borderColor.copy(alpha = 0.7f)
        )
    }
    val shadowColor = if (isLight) {
        accent.copy(alpha = 0.24f)
    } else {
        accent.copy(alpha = 0.42f)
    }

    Box(
        modifier = modifier
            .size(size)
            .bounceClick(scaleDown = 0.88f, onClick = onClick)
            .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                ambientColor = if (ambientAlpha > 0.01f) ambientColor else shadowColor,
                spotColor = shadowColor
            )
            .clip(CircleShape)
            .background(dockBackground)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (isLight) 0.22f else 0.30f),
                        ambientColor.copy(alpha = ambientAlpha * 0.7f),
                        Color.Transparent
                    )
                )
            )
            .background(
                Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = if (isLight) 0.38f else 0.16f),
                    0.48f to Color.Transparent
                )
            )
            .border(1.dp, rimBrush, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Casino,
            contentDescription = "Кино-рулетка",
            tint = accent,
            modifier = Modifier.size((size * 0.46f).coerceIn(20.dp, 26.dp))
        )
    }
}

@Composable
private fun NavTabIcon(
    dest: TopLevelDestination,
    selected: Boolean,
    activeDownloadCount: Int,
    tint: Color
) {
    val iconVector = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest.route == NavRoutes.DOWNLOADS && activeDownloadCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = RezkaUiPalette.Accent,
                    contentColor = RezkaUiPalette.OnAccent
                ) {
                    Text(
                        text = if (activeDownloadCount > 99) "99+" else activeDownloadCount.toString(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        ) {
            Icon(
                imageVector = iconVector,
                contentDescription = dest.label,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    } else {
        Icon(
            imageVector = iconVector,
            contentDescription = dest.label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

private fun pushEnterTransition() =
    slideInHorizontally(animationSpec = tween(260)) { it / 5 } +
        fadeIn(animationSpec = tween(220)) +
        scaleIn(initialScale = 0.97f, animationSpec = tween(260))

private fun pushExitTransition() =
    fadeOut(animationSpec = tween(160)) +
        scaleOut(targetScale = 0.98f, animationSpec = tween(220))

private fun pushPopEnterTransition() =
    slideInHorizontally(animationSpec = tween(220)) { -it / 8 } +
        fadeIn(animationSpec = tween(200))

private fun pushPopExitTransition() =
    slideOutHorizontally(animationSpec = tween(240)) { it / 5 } +
        fadeOut(animationSpec = tween(180)) +
        scaleOut(targetScale = 0.97f, animationSpec = tween(220))

@Composable
private fun RezkaNavGraph(
    navController: NavHostController,
    container: AppContainer,
    isExpanded: Boolean,
    onOpenDetail: (String) -> Unit,
    onOpenBrowse: (String, String) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    NavHost(
        navController = navController,
        startDestination = NavRoutes.HOME,
        enterTransition = {
            val fromIdx = topLevelTabIndex(initialState.destination.route)
            val toIdx = topLevelTabIndex(targetState.destination.route)
            if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                val dir = if (toIdx > fromIdx) 1 else -1
                if (isExpanded) {
                    slideInVertically(tween(260, easing = FastOutSlowInEasing)) {
                        (it * 0.05f * dir).roundToInt()
                    } + fadeIn(tween(220))
                } else {
                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) {
                        (it * 0.08f * dir).roundToInt()
                    } + fadeIn(tween(220))
                }
            } else {
                fadeIn(animationSpec = tween(200))
            }
        },
        exitTransition = {
            val fromIdx = topLevelTabIndex(initialState.destination.route)
            val toIdx = topLevelTabIndex(targetState.destination.route)
            if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                val dir = if (toIdx > fromIdx) 1 else -1
                if (isExpanded) {
                    slideOutVertically(tween(220, easing = FastOutSlowInEasing)) {
                        -(it * 0.05f * dir).roundToInt()
                    } + fadeOut(tween(170))
                } else {
                    slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) {
                        -(it * 0.08f * dir).roundToInt()
                    } + fadeOut(tween(170))
                }
            } else {
                fadeOut(animationSpec = tween(150))
            }
        },
        popEnterTransition = {
            val fromIdx = topLevelTabIndex(initialState.destination.route)
            val toIdx = topLevelTabIndex(targetState.destination.route)
            if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                val dir = if (toIdx > fromIdx) 1 else -1
                if (isExpanded) {
                    slideInVertically(tween(260, easing = FastOutSlowInEasing)) {
                        (it * 0.05f * dir).roundToInt()
                    } + fadeIn(tween(220))
                } else {
                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) {
                        (it * 0.08f * dir).roundToInt()
                    } + fadeIn(tween(220))
                }
            } else {
                fadeIn(animationSpec = tween(180))
            }
        },
        popExitTransition = {
            val fromIdx = topLevelTabIndex(initialState.destination.route)
            val toIdx = topLevelTabIndex(targetState.destination.route)
            if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                val dir = if (toIdx > fromIdx) 1 else -1
                if (isExpanded) {
                    slideOutVertically(tween(220, easing = FastOutSlowInEasing)) {
                        -(it * 0.05f * dir).roundToInt()
                    } + fadeOut(tween(170))
                } else {
                    slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) {
                        -(it * 0.08f * dir).roundToInt()
                    } + fadeOut(tween(170))
                }
            } else {
                fadeOut(animationSpec = tween(150))
            }
        }
    ) {
        composable(NavRoutes.HOME) {
            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                HomeScreen(
                    container = container,
                    onFilmClick = onOpenDetail,
                    onSettingsClick = onOpenSettings
                )
            }
        }
        composable(NavRoutes.SEARCH) {
            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                SearchScreen(
                    container = container,
                    onFilmClick = onOpenDetail,
                    onOpenBrowse = onOpenBrowse
                )
            }
        }
        composable(NavRoutes.LIBRARY) {
            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                LibraryScreen(
                    container = container,
                    onFilmClick = onOpenDetail,
                    onOpenSettings = onOpenSettings
                )
            }
        }
        composable(NavRoutes.DOWNLOADS) {
            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                DownloadsScreen(
                    container = container,
                    onFilmClick = onOpenDetail
                )
            }
        }
        composable(
            route = NavRoutes.DETAIL_PATTERN,
            arguments = listOf(
                navArgument("url") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("key") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            ),
            enterTransition = { fadeIn(animationSpec = tween(260)) },
            exitTransition = { fadeOut(animationSpec = tween(200)) },
            popEnterTransition = { fadeIn(animationSpec = tween(220)) },
            popExitTransition = { fadeOut(animationSpec = tween(200)) }
        ) { entry ->
            val encodedUrl = entry.arguments?.getString("url").orEmpty()
            val encodedKey = entry.arguments?.getString("key").orEmpty()
            val filmUrl = Uri.decode(encodedUrl)
            val sharedPosterKey = Uri.decode(encodedKey)
            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                FilmDetailScreen(
                    filmUrl = filmUrl,
                    container = container,
                    onBack = onBack,
                    onFilmClick = onOpenDetail,
                    onOpenDownloads = onOpenDownloads,
                    onOpenSettings = onOpenSettings,
                    onOpenBrowse = onOpenBrowse,
                    sharedPosterKey = sharedPosterKey
                )
            }
        }
        composable(
            route = NavRoutes.BROWSE_PATTERN,
            arguments = listOf(
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("url") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            ),
            enterTransition = { pushEnterTransition() },
            exitTransition = { pushExitTransition() },
            popEnterTransition = { pushPopEnterTransition() },
            popExitTransition = { pushPopExitTransition() }
        ) { entry ->
            val encodedTitle = entry.arguments?.getString("title").orEmpty()
            val encodedUrl = entry.arguments?.getString("url").orEmpty()
            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                BrowseListScreen(
                    title = Uri.decode(encodedTitle),
                    browseUrl = Uri.decode(encodedUrl),
                    container = container,
                    onBack = onBack,
                    onFilmClick = onOpenDetail
                )
            }
        }
        composable(
            route = NavRoutes.SETTINGS,
            enterTransition = { pushEnterTransition() },
            exitTransition = { pushExitTransition() },
            popEnterTransition = { pushPopEnterTransition() },
            popExitTransition = { pushPopExitTransition() }
        ) {
            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                SettingsScreen(
                    container = container,
                    onBack = onBack
                )
            }
        }
    }
}
