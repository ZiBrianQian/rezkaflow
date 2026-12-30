package com.rezkamodern.ui.navigation

import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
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
import com.rezkamodern.domain.model.VideoStream
import com.rezkamodern.ui.screens.detail.FilmDetailScreen
import com.rezkamodern.ui.screens.downloads.DownloadsScreen
import com.rezkamodern.ui.screens.home.HomeScreen
import com.rezkamodern.ui.screens.library.LibraryScreen
import com.rezkamodern.ui.screens.search.SearchScreen
import com.rezkamodern.ui.screens.settings.SettingsScreen
import java.util.Locale

internal object NavRoutes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val DOWNLOADS = "downloads"
    const val SETTINGS = "settings"
    const val DETAIL_PATTERN = "detail?url={url}"

    fun detail(filmUrl: String): String = "detail?url=${Uri.encode(filmUrl)}"
}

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

internal object RezkaUiPalette {
    val Background = Color(0xFF0E1015)
    val Surface = Color(0xFF171A21)
    val Elevated = Color(0xFF202530)
    val Border = Color(0xFF2A303D)
    val Accent = Color(0xFFE53935)
    val TextPrimary = Color(0xFFF5F6FA)
    val TextSecondary = Color(0xFF9CA3B4)
    val Gold = Color(0xFFF5B400)
    val Success = Color(0xFF4CAF50)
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

@Composable
fun RezkaNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentRoute = currentDestination?.route

    val downloads by container.downloadFacade.downloadsFlow.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )
    val activeDownloadCount = downloads.count {
        it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING
    }

    val isTopLevelRoute = topLevelDestinations.any { it.route == currentRoute }
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val useNavRail = screenWidthDp >= 600

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openDetail: (String) -> Unit = { url ->
        if (url.isNotBlank()) {
            navController.navigate(NavRoutes.detail(url))
        }
    }

    val openSettings: () -> Unit = {
        navController.navigate(NavRoutes.SETTINGS) {
            launchSingleTop = true
        }
    }

    if (useNavRail) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(RezkaUiPalette.Background)
        ) {
            if (isTopLevelRoute) {
                RezkaNavigationRail(
                    destinations = topLevelDestinations,
                    currentDestinationRoute = currentDestination?.hierarchy?.mapNotNull { it.route }?.toSet()
                        ?: emptySet(),
                    activeDownloadCount = activeDownloadCount,
                    onNavigate = navigateTopLevel
                )
                VerticalDivider(color = RezkaUiPalette.Border, thickness = 1.dp)
            }
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                RezkaNavGraph(
                    navController = navController,
                    container = container,
                    bottomBarShown = false,
                    onOpenDetail = openDetail,
                    onOpenSettings = openSettings,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = RezkaUiPalette.Background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (isTopLevelRoute) {
                    RezkaBottomBar(
                        destinations = topLevelDestinations,
                        currentDestinationRoute = currentDestination?.hierarchy?.mapNotNull { it.route }?.toSet()
                            ?: emptySet(),
                        activeDownloadCount = activeDownloadCount,
                        onNavigate = navigateTopLevel
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                RezkaNavGraph(
                    navController = navController,
                    container = container,
                    bottomBarShown = isTopLevelRoute,
                    onOpenDetail = openDetail,
                    onOpenSettings = openSettings,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
private fun RezkaBottomBar(
    destinations: List<TopLevelDestination>,
    currentDestinationRoute: Set<String>,
    activeDownloadCount: Int,
    onNavigate: (String) -> Unit
) {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier.background(RezkaUiPalette.Surface)
    ) {
        HorizontalDivider(color = RezkaUiPalette.Border, thickness = 0.5.dp)
        NavigationBar(
            containerColor = RezkaUiPalette.Surface,
            tonalElevation = 0.dp
        ) {
            destinations.forEach { dest ->
                val selected = dest.route in currentDestinationRoute
                NavigationBarItem(
                    selected = selected,
                    onClick = { onNavigate(dest.route) },
                    icon = {
                        NavTabIcon(
                            dest = dest,
                            selected = selected,
                            activeDownloadCount = activeDownloadCount
                        )
                    },
                    label = {
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = RezkaUiPalette.TextPrimary,
                        selectedTextColor = RezkaUiPalette.TextPrimary,
                        indicatorColor = RezkaUiPalette.Accent.copy(alpha = 0.22f),
                        unselectedIconColor = RezkaUiPalette.TextSecondary,
                        unselectedTextColor = RezkaUiPalette.TextSecondary
                    )
                )
            }
        }
    }
}

@Composable
private fun RezkaNavigationRail(
    destinations: List<TopLevelDestination>,
    currentDestinationRoute: Set<String>,
    activeDownloadCount: Int,
    onNavigate: (String) -> Unit
) {
    NavigationRail(
        containerColor = RezkaUiPalette.Surface,
        modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "RF",
            color = RezkaUiPalette.Accent,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        destinations.forEach { dest ->
            val selected = dest.route in currentDestinationRoute
            NavigationRailItem(
                selected = selected,
                onClick = { onNavigate(dest.route) },
                icon = {
                    NavTabIcon(
                        dest = dest,
                        selected = selected,
                        activeDownloadCount = activeDownloadCount
                    )
                },
                label = {
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = RezkaUiPalette.TextPrimary,
                    selectedTextColor = RezkaUiPalette.TextPrimary,
                    indicatorColor = RezkaUiPalette.Accent.copy(alpha = 0.22f),
                    unselectedIconColor = RezkaUiPalette.TextSecondary,
                    unselectedTextColor = RezkaUiPalette.TextSecondary
                )
            )
        }
    }
}

@Composable
private fun NavTabIcon(
    dest: TopLevelDestination,
    selected: Boolean,
    activeDownloadCount: Int
) {
    val iconVector = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest.route == NavRoutes.DOWNLOADS && activeDownloadCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = RezkaUiPalette.Accent,
                    contentColor = Color.White
                ) {
                    Text(
                        text = if (activeDownloadCount > 99) "99+" else activeDownloadCount.toString(),
                        fontSize = 10.sp
                    )
                }
            }
        ) {
            Icon(imageVector = iconVector, contentDescription = dest.label)
        }
    } else {
        Icon(imageVector = iconVector, contentDescription = dest.label)
    }
}

@Composable
private fun RezkaNavGraph(
    navController: NavHostController,
    container: AppContainer,
    bottomBarShown: Boolean,
    onOpenDetail: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    NavHost(
        navController = navController,
        startDestination = NavRoutes.HOME,
        enterTransition = { fadeIn(animationSpec = tween(180)) },
        exitTransition = { fadeOut(animationSpec = tween(140)) },
        popEnterTransition = { EnterTransition.None + fadeIn(animationSpec = tween(160)) },
        popExitTransition = { ExitTransition.None + fadeOut(animationSpec = tween(140)) }
    ) {
        composable(NavRoutes.HOME) {
            HomeScreen(
                container = container,
                onFilmClick = onOpenDetail,
                onSettingsClick = onOpenSettings
            )
        }
        composable(NavRoutes.SEARCH) {
            SearchScreen(
                container = container,
                onFilmClick = onOpenDetail
            )
        }
        composable(NavRoutes.LIBRARY) {
            LibraryScreen(
                container = container,
                onFilmClick = onOpenDetail,
                onOpenSettings = onOpenSettings
            )
        }
        composable(NavRoutes.DOWNLOADS) {
            DownloadsScreen(
                container = container,
                onFilmClick = onOpenDetail
            )
        }
        composable(
            route = NavRoutes.DETAIL_PATTERN,
            arguments = listOf(
                navArgument("url") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { entry ->
            val encodedUrl = entry.arguments?.getString("url").orEmpty()
            val filmUrl = Uri.decode(encodedUrl)
            FilmDetailScreen(
                filmUrl = filmUrl,
                container = container,
                onBack = onBack,
                onFilmClick = onOpenDetail,
                onOpenSettings = onOpenSettings
            )
        }
        composable(NavRoutes.SETTINGS) {
            SettingsScreen(
                container = container,
                onBack = onBack
            )
        }
    }
}
