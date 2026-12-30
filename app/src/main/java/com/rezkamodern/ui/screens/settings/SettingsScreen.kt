package com.rezkamodern.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rezkamodern.BuildConfig
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.data.prefs.UserSettings
import com.rezkamodern.di.AppContainer
import com.rezkamodern.domain.model.AccentColorPreset
import com.rezkamodern.domain.model.AppUpdateInfo
import com.rezkamodern.domain.model.CatalogLayoutMode
import com.rezkamodern.domain.model.ThemeMode
import com.rezkamodern.ui.components.StaggeredEntrance
import com.rezkamodern.ui.components.bounceClick
import com.rezkamodern.ui.components.liquidGlassPulse
import com.rezkamodern.ui.navigation.LocalAdaptiveSpec
import com.rezkamodern.ui.navigation.LocalNavDockBottomPadding
import com.rezkamodern.ui.navigation.RezkaUiPalette
import com.rezkamodern.ui.navigation.singleViewModelFactory
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val adaptive = LocalAdaptiveSpec.current
    val horizontalPadding = adaptive.horizontalPadding
    val navDockBottom = LocalNavDockBottomPadding.current

    val viewModel: SettingsViewModel = viewModel(
        factory = singleViewModelFactory {
            SettingsViewModel(
                appSettings = container.appSettings,
                repository = container.repository,
                appUpdater = container.appUpdater
            )
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var newMirrorInput by rememberSaveable { mutableStateOf("") }
    var userAgentInput by remember(state.settings.userAgent) { mutableStateOf(state.settings.userAgent) }
    var showLoginDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(viewModel, context) {
        viewModel.installEvents.collect { installIntent ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !context.packageManager.canRequestPackageInstalls()
                ) {
                    val settingsIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val opened = runCatching { context.startActivity(settingsIntent) }.isSuccess
                    launch {
                        snackbarHostState.showSnackbar(
                            if (opened) {
                                "Разрешите установку из неизвестных источников и нажмите «Установить обновление»"
                            } else {
                                "Разрешите установку из неизвестных источников в настройках устройства"
                            }
                        )
                    }
                    return@collect
                }
                context.startActivity(installIntent)
            } catch (_: Exception) {
                launch {
                    snackbarHostState.showSnackbar(
                        "Не удалось запустить установщик. Проверьте разрешение на установку из неизвестных источников."
                    )
                }
            }
        }
    }

    val qualityOptions = remember { listOf("Авто", "360p", "480p", "720p", "1080p", "1080p Ultra") }
    val seekStepOptions = remember { listOf(5, 10, 15, 30) }
    val subtitleSizeOptions = remember {
        listOf(
            0.8f to "80%",
            1.0f to "100%",
            1.2f to "120%",
            1.4f to "140%"
        )
    }
    val subtitleBgOpacityOptions = remember {
        listOf(
            0.0f to "Нет",
            0.5f to "50%",
            0.7f to "70%",
            0.95f to "95%"
        )
    }
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val isLightTheme = RezkaUiPalette.IsLight
    val accentPresets = remember(supportsDynamicColor) {
        AccentColorPreset.entries.filter {
            supportsDynamicColor || it != AccentColorPreset.DYNAMIC
        }
    }
    val onAccentColor = RezkaUiPalette.OnAccent
    val accentColor = RezkaUiPalette.Accent
    val selectedThemeMode = ThemeMode.fromKey(state.settings.themeMode)
    val selectedCatalogLayout = CatalogLayoutMode.fromKey(state.settings.catalogLayout)

    val accountSection: @Composable () -> Unit = {
        AccountSettingsCard(
            isLoggedIn = state.settings.isLoggedIn,
            username = state.settings.username,
            onAccentColor = onAccentColor,
            onLoginClick = {
                viewModel.clearLoginError()
                showLoginDialog = true
            },
            onLogoutClick = viewModel::logout
        )
    }

    val appearanceSection: @Composable () -> Unit = {
        AppearanceSettingsCard(
            selectedThemeMode = selectedThemeMode,
            activeAccentKey = state.settings.accentColorKey,
            selectedCatalogLayout = selectedCatalogLayout,
            gyroEffectsEnabled = state.settings.gyroEffectsEnabled,
            reducedMotion = state.settings.reducedMotion,
            accentPresets = accentPresets,
            supportsDynamicColor = supportsDynamicColor,
            isLightTheme = isLightTheme,
            accentColor = accentColor,
            onAccentColor = onAccentColor,
            onSelectThemeMode = viewModel::setThemeMode,
            onSelectAccentKey = viewModel::setAccentColorKey,
            onSelectCatalogLayout = viewModel::setCatalogLayout,
            onToggleGyroEffects = viewModel::setGyroEffectsEnabled,
            onToggleReducedMotion = viewModel::setReducedMotion
        )
    }

    val mirrorsSection: @Composable () -> Unit = {
        MirrorsSettingsCard(
            state = state,
            newMirrorInput = newMirrorInput,
            onNewMirrorInputChange = { newMirrorInput = it },
            onAccentColor = onAccentColor,
            onPingAll = viewModel::pingAllMirrors,
            onAutoSelect = viewModel::autoSelectBestMirror,
            onSelectMirror = viewModel::selectMirror,
            onPingMirror = viewModel::pingMirror,
            onRemoveMirror = viewModel::removeMirror,
            onAddMirror = {
                if (newMirrorInput.isNotBlank()) {
                    viewModel.addMirror(newMirrorInput)
                    newMirrorInput = ""
                }
            }
        )
    }

    val playerSubtitlesSection: @Composable () -> Unit = {
        PlayerSubtitlesSettingsCard(
            settings = state.settings,
            qualityOptions = qualityOptions,
            seekStepOptions = seekStepOptions,
            subtitleSizeOptions = subtitleSizeOptions,
            subtitleBgOpacityOptions = subtitleBgOpacityOptions,
            onAccentColor = onAccentColor,
            onSelectQuality = viewModel::setPreferredQuality,
            onSelectSeekStep = viewModel::setSeekStepSeconds,
            onSelectSubtitleScale = viewModel::setSubtitleTextScale,
            onSelectSubtitleBgOpacity = viewModel::setSubtitleBgOpacity,
            onToggleAutoPlayNext = viewModel::setAutoPlayNext,
            onToggleExternalPlayer = viewModel::setUseExternalPlayer
        )
    }

    val downloadsCacheSection: @Composable () -> Unit = {
        DownloadsCacheSettingsCard(
            settings = state.settings,
            userAgentInput = userAgentInput,
            onUserAgentInputChange = { userAgentInput = it },
            onAccentColor = onAccentColor,
            onSelectDownloadThreads = viewModel::setDownloadThreads,
            onToggleWifiOnly = viewModel::setWifiOnlyDownloads,
            onToggleExternalDownloader = viewModel::setUseExternalDownloader,
            onResetUserAgent = {
                userAgentInput = AppSettings.DEFAULT_USER_AGENT
                viewModel.saveUserAgent(AppSettings.DEFAULT_USER_AGENT)
            },
            onSaveUserAgent = { viewModel.saveUserAgent(userAgentInput) },
            onClearCache = viewModel::clearCache
        )
    }

    val updatesSection: @Composable () -> Unit = {
        UpdatesSettingsCard(
            state = state,
            onAccentColor = onAccentColor,
            onCheckForUpdates = viewModel::checkForUpdates,
            onDownloadAndInstall = { viewModel.downloadAndInstallUpdate(context) },
            onOpenGitHub = { url ->
                val opened = runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }.isSuccess
                if (!opened) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Не удалось открыть ссылку на GitHub")
                    }
                }
            }
        )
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = (horizontalPadding - 4.dp).coerceAtLeast(8.dp), vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        tint = RezkaUiPalette.TextPrimary
                    )
                }
                Text(
                    text = "Настройки",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = RezkaUiPalette.TextPrimary
                )
            }

            HorizontalDivider(color = RezkaUiPalette.Border)

            if (adaptive.isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = 16.dp,
                            bottom = 32.dp + navDockBottom
                        )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            StaggeredEntrance(index = 0) { accountSection() }
                            StaggeredEntrance(index = 1) { appearanceSection() }
                            StaggeredEntrance(index = 2) { updatesSection() }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            StaggeredEntrance(index = 1) { mirrorsSection() }
                            StaggeredEntrance(index = 2) { playerSubtitlesSection() }
                            StaggeredEntrance(index = 3) { downloadsCacheSection() }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = 16.dp,
                        bottom = 32.dp + navDockBottom
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "section_account") {
                        StaggeredEntrance(index = 0) { accountSection() }
                    }
                    item(key = "section_theme") {
                        StaggeredEntrance(index = 1) { appearanceSection() }
                    }
                    item(key = "section_mirrors") {
                        StaggeredEntrance(index = 2) { mirrorsSection() }
                    }
                    item(key = "section_player_subtitles") {
                        StaggeredEntrance(index = 3) { playerSubtitlesSection() }
                    }
                    item(key = "section_downloads_cache") {
                        StaggeredEntrance(index = 4) { downloadsCacheSection() }
                    }
                    item(key = "section_updates") {
                        StaggeredEntrance(index = 5) { updatesSection() }
                    }
                }
            }
        }
    }

    if (showLoginDialog) {
        LoginDialog(
            isLoading = state.isLoggingIn,
            errorMessage = state.loginError,
            onDismiss = { showLoginDialog = false },
            onSubmit = { login, password ->
                viewModel.login(login, password) {
                    showLoginDialog = false
                }
            }
        )
    }
}

@Composable
private fun AccountSettingsCard(
    isLoggedIn: Boolean,
    username: String,
    onAccentColor: Color,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit
) {
    SettingsCard(title = "Аккаунт") {
        if (isLoggedIn) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = RezkaUiPalette.Accent,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = username.ifBlank { "Пользователь" },
                            color = RezkaUiPalette.TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Закладки и «Смотрю позже» синхронизируются",
                            fontSize = 11.sp,
                            color = RezkaUiPalette.TextSecondary
                        )
                    }
                }
                TextButton(onClick = onLogoutClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = RezkaUiPalette.Accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Выйти", color = RezkaUiPalette.Accent)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Гостевой режим",
                        color = RezkaUiPalette.TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Войдите для доступа к закладкам",
                        fontSize = 12.sp,
                        color = RezkaUiPalette.TextSecondary
                    )
                }
                Button(
                    onClick = onLoginClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RezkaUiPalette.Accent,
                        contentColor = onAccentColor
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Login,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Войти")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSettingsCard(
    selectedThemeMode: ThemeMode,
    activeAccentKey: String,
    selectedCatalogLayout: CatalogLayoutMode,
    gyroEffectsEnabled: Boolean,
    reducedMotion: Boolean,
    accentPresets: List<AccentColorPreset>,
    supportsDynamicColor: Boolean,
    isLightTheme: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentKey: (String) -> Unit,
    onSelectCatalogLayout: (CatalogLayoutMode) -> Unit,
    onToggleGyroEffects: (Boolean) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit
) {
    val context = LocalContext.current

    SettingsCard(title = "Оформление") {
        Text(
            text = "Тема интерфейса",
            style = MaterialTheme.typography.bodyMedium,
            color = RezkaUiPalette.TextPrimary,
            fontWeight = FontWeight.Medium
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val modeRows = remember { ThemeMode.entries.chunked(2) }
            modeRows.forEach { rowModes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowModes.forEach { mode ->
                        ThemeModePreviewCard(
                            mode = mode,
                            selected = selectedThemeMode == mode,
                            accentColor = accentColor,
                            onClick = { onSelectThemeMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowModes.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.6f))

        Text(
            text = "Акцентный цвет",
            style = MaterialTheme.typography.bodyMedium,
            color = RezkaUiPalette.TextPrimary,
            fontWeight = FontWeight.Medium
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val activeKey = if (!supportsDynamicColor &&
                activeAccentKey.equals(AccentColorPreset.DYNAMIC.key, ignoreCase = true)
            ) {
                AccentColorPreset.REZKA.key
            } else {
                activeAccentKey
            }

            accentPresets.forEach { preset ->
                val isSelected = activeKey.equals(preset.key, ignoreCase = true)
                val swatchColor = remember(preset, isLightTheme, context) {
                    when {
                        preset == AccentColorPreset.DYNAMIC &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                            runCatching {
                                if (isLightTheme) {
                                    dynamicLightColorScheme(context).primary
                                } else {
                                    dynamicDarkColorScheme(context).primary
                                }
                            }.getOrElse { Color(preset.colorHex) }
                        }
                        isLightTheme && preset == AccentColorPreset.REZKA -> Color(0xFF0082B3)
                        isLightTheme && preset == AccentColorPreset.GOLD -> Color(0xFFC27803)
                        else -> Color(preset.colorHex)
                    }
                }
                AccentColorSwatch(
                    preset = preset,
                    swatchColor = swatchColor,
                    isSelected = isSelected,
                    onClick = { onSelectAccentKey(preset.key) }
                )
            }
        }

        HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.6f))

        Text(
            text = "Вид каталога на Главной",
            style = MaterialTheme.typography.bodyMedium,
            color = RezkaUiPalette.TextPrimary,
            fontWeight = FontWeight.Medium
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CatalogLayoutMode.entries.forEach { layoutMode ->
                val selected = selectedCatalogLayout == layoutMode
                val layoutIcon = when (layoutMode) {
                    CatalogLayoutMode.GRID_3 -> Icons.Rounded.ViewModule
                    CatalogLayoutMode.GRID_2 -> Icons.Rounded.GridView
                    CatalogLayoutMode.LIST -> Icons.AutoMirrored.Rounded.ViewList
                }
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCatalogLayout(layoutMode) },
                    leadingIcon = {
                        Icon(
                            imageVector = layoutIcon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = layoutMode.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = RezkaUiPalette.Background,
                        labelColor = RezkaUiPalette.TextSecondary,
                        iconColor = RezkaUiPalette.TextSecondary,
                        selectedContainerColor = accentColor,
                        selectedLabelColor = onAccentColor,
                        selectedLeadingIconColor = onAccentColor
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) accentColor else RezkaUiPalette.Border
                    )
                )
            }
        }

        HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.6f))

        SettingsSwitchRow(
            title = "3D-гироскоп и блик постеров",
            subtitle = if (reducedMotion) {
                "Отключено, пока активен режим уменьшения анимаций"
            } else {
                "Реакция постеров на наклон устройства"
            },
            checked = gyroEffectsEnabled,
            enabled = !reducedMotion,
            onCheckedChange = onToggleGyroEffects
        )

        SettingsSwitchRow(
            title = "Уменьшить анимации",
            subtitle = "Отключает 3D-эффекты, дрейф фона и каскадные переходы",
            checked = reducedMotion,
            onCheckedChange = onToggleReducedMotion
        )
    }
}

@Composable
private fun AccentColorSwatch(
    preset: AccentColorPreset,
    swatchColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val textPrimary = RezkaUiPalette.TextPrimary
    val textSecondary = RezkaUiPalette.TextSecondary
    val borderDefault = RezkaUiPalette.Border
    val checkTint = remember(swatchColor) {
        if (swatchColor.luminance() > 0.45f) Color(0xFF0B1220) else Color.White
    }
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) textPrimary else borderDefault,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "swatch_border_color"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "swatch_border_width"
    )
    val ringPadding by animateDpAsState(
        targetValue = if (isSelected) 3.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "swatch_ring_padding"
    )
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "swatch_selected_scale"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) textPrimary else textSecondary,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "swatch_label_color"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .bounceClick(scaleDown = 0.90f, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .border(
                    width = borderWidth.coerceAtLeast(0.dp),
                    color = borderColor,
                    shape = CircleShape
                )
                .padding(ringPadding.coerceAtLeast(0.dp))
                .clip(CircleShape)
                .background(swatchColor),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = isSelected,
                enter = scaleIn(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                ) + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Выбран",
                    tint = checkTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = preset.label,
            fontSize = 11.sp,
            color = labelColor,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun MirrorsSettingsCard(
    state: SettingsUiState,
    newMirrorInput: String,
    onNewMirrorInputChange: (String) -> Unit,
    onAccentColor: Color,
    onPingAll: () -> Unit,
    onAutoSelect: () -> Unit,
    onSelectMirror: (String) -> Unit,
    onPingMirror: (String) -> Unit,
    onRemoveMirror: (String) -> Unit,
    onAddMirror: () -> Unit
) {
    SettingsCard(
        title = "Зеркала",
        headerAction = {
            TextButton(onClick = onPingAll) {
                Icon(
                    imageVector = Icons.Rounded.NetworkCheck,
                    contentDescription = null,
                    tint = RezkaUiPalette.Accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Проверить все", color = RezkaUiPalette.Accent, fontSize = 12.sp)
            }
        }
    ) {
        Text(
            text = "Смена зеркала применяется мгновенно без перезапуска приложения.",
            fontSize = 11.sp,
            color = RezkaUiPalette.TextSecondary
        )

        OutlinedButton(
            onClick = onAutoSelect,
            enabled = !state.isAutoSelectingMirror,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, RezkaUiPalette.Accent.copy(alpha = 0.6f))
        ) {
            if (state.isAutoSelectingMirror) {
                CircularProgressIndicator(
                    color = RezkaUiPalette.Accent,
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Подбор зеркала...", color = RezkaUiPalette.Accent, fontSize = 13.sp)
            } else {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = RezkaUiPalette.Accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Автоподбор", color = RezkaUiPalette.Accent, fontSize = 13.sp)
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        state.settings.customMirrors.distinct().forEach { mirror ->
            key(mirror) {
                val isSelected = mirror == state.settings.mirrorUrl
                val isPinging = mirror in state.pingingMirrors
                val pingResult = state.pingResults[mirror]
                val isCustom = mirror !in AppSettings.DEFAULT_MIRRORS

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) RezkaUiPalette.Elevated else Color.Transparent
                        )
                        .liquidGlassPulse(
                            selected = isSelected,
                            accentColor = RezkaUiPalette.Accent,
                            cornerRadius = 10.dp
                        )
                        .clickable { onSelectMirror(mirror) }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = { onSelectMirror(mirror) },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = RezkaUiPalette.Accent,
                            unselectedColor = RezkaUiPalette.TextSecondary
                        )
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mirror,
                            color = RezkaUiPalette.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (pingResult != null) {
                            Text(
                                text = if (pingResult.reachable) {
                                    "Доступно • ${pingResult.latencyMs} мс"
                                } else {
                                    "Недоступно"
                                },
                                fontSize = 11.sp,
                                color = if (pingResult.reachable) {
                                    RezkaUiPalette.Success
                                } else {
                                    RezkaUiPalette.Error
                                }
                            )
                        }
                    }

                    if (isPinging) {
                        CircularProgressIndicator(
                            color = RezkaUiPalette.Accent,
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        TextButton(onClick = { onPingMirror(mirror) }) {
                            Text(
                                text = "Проверить",
                                color = RezkaUiPalette.Accent,
                                fontSize = 11.sp
                            )
                        }
                    }

                    if (isCustom && state.settings.customMirrors.size > 1) {
                        IconButton(
                            onClick = { onRemoveMirror(mirror) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить зеркало",
                                tint = RezkaUiPalette.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newMirrorInput,
                onValueChange = onNewMirrorInputChange,
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text("https://example.mirror/", fontSize = 13.sp, color = RezkaUiPalette.TextSecondary)
                },
                label = { Text("Добавить зеркало", fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = RezkaUiPalette.Background,
                    unfocusedContainerColor = RezkaUiPalette.Background,
                    focusedBorderColor = RezkaUiPalette.Accent,
                    unfocusedBorderColor = RezkaUiPalette.Border,
                    focusedTextColor = RezkaUiPalette.TextPrimary,
                    unfocusedTextColor = RezkaUiPalette.TextPrimary,
                    focusedLabelColor = RezkaUiPalette.Accent,
                    unfocusedLabelColor = RezkaUiPalette.TextSecondary,
                    cursorColor = RezkaUiPalette.Accent
                )
            )
            Button(
                onClick = onAddMirror,
                enabled = newMirrorInput.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RezkaUiPalette.Accent,
                    contentColor = onAccentColor
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Добавить",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerSubtitlesSettingsCard(
    settings: UserSettings,
    qualityOptions: List<String>,
    seekStepOptions: List<Int>,
    subtitleSizeOptions: List<Pair<Float, String>>,
    subtitleBgOpacityOptions: List<Pair<Float, String>>,
    onAccentColor: Color,
    onSelectQuality: (String) -> Unit,
    onSelectSeekStep: (Int) -> Unit,
    onSelectSubtitleScale: (Float) -> Unit,
    onSelectSubtitleBgOpacity: (Float) -> Unit,
    onToggleAutoPlayNext: (Boolean) -> Unit,
    onToggleExternalPlayer: (Boolean) -> Unit
) {
    SettingsCard(title = "Плеер и субтитры") {
        Text(
            text = "Предпочитаемое качество",
            style = MaterialTheme.typography.bodyMedium,
            color = RezkaUiPalette.TextPrimary,
            fontWeight = FontWeight.Medium
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            qualityOptions.forEach { quality ->
                val selected = settings.preferredQuality == quality
                FilterChip(
                    selected = selected,
                    onClick = { onSelectQuality(quality) },
                    label = { Text(quality, style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = RezkaUiPalette.Background,
                        labelColor = RezkaUiPalette.TextSecondary,
                        selectedContainerColor = RezkaUiPalette.Accent,
                        selectedLabelColor = onAccentColor
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selected) RezkaUiPalette.Accent else RezkaUiPalette.Border
                    )
                )
            }
        }

        HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.6f))

        Text(
            text = "Шаг перемотки двойным тапом",
            style = MaterialTheme.typography.bodyMedium,
            color = RezkaUiPalette.TextPrimary,
            fontWeight = FontWeight.Medium
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            seekStepOptions.forEach { seconds ->
                val selected = settings.seekStepSeconds == seconds
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSeekStep(seconds) },
                    label = { Text("$seconds с", style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = RezkaUiPalette.Background,
                        labelColor = RezkaUiPalette.TextSecondary,
                        selectedContainerColor = RezkaUiPalette.Accent,
                        selectedLabelColor = onAccentColor
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selected) RezkaUiPalette.Accent else RezkaUiPalette.Border
                    )
                )
            }
        }

        HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.6f))

        Text(
            text = "Размер субтитров",
            style = MaterialTheme.typography.bodyMedium,
            color = RezkaUiPalette.TextPrimary,
            fontWeight = FontWeight.Medium
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            subtitleSizeOptions.forEach { (scale, label) ->
                val selected = abs(settings.subtitleTextScale - scale) < 0.01f
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSubtitleScale(scale) },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = RezkaUiPalette.Background,
                        labelColor = RezkaUiPalette.TextSecondary,
                        selectedContainerColor = RezkaUiPalette.Accent,
                        selectedLabelColor = onAccentColor
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selected) RezkaUiPalette.Accent else RezkaUiPalette.Border
                    )
                )
            }
        }

        Text(
            text = "Фон субтитров",
            style = MaterialTheme.typography.bodyMedium,
            color = RezkaUiPalette.TextPrimary,
            fontWeight = FontWeight.Medium
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            subtitleBgOpacityOptions.forEach { (opacity, label) ->
                val selected = abs(settings.subtitleBgOpacity - opacity) < 0.03f
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSubtitleBgOpacity(opacity) },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = RezkaUiPalette.Background,
                        labelColor = RezkaUiPalette.TextSecondary,
                        selectedContainerColor = RezkaUiPalette.Accent,
                        selectedLabelColor = onAccentColor
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selected) RezkaUiPalette.Accent else RezkaUiPalette.Border
                    )
                )
            }
        }

        HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.6f))

        SettingsSwitchRow(
            title = "Автопереход к следующей серии",
            subtitle = "Запускает следующую серию через 5 секунд после конца",
            checked = settings.autoPlayNextEpisode,
            onCheckedChange = onToggleAutoPlayNext
        )
        SettingsSwitchRow(
            title = "Использовать внешний плеер",
            subtitle = "Открывать видео в MX Player / VLC по умолчанию",
            checked = settings.useExternalPlayer,
            onCheckedChange = onToggleExternalPlayer
        )
    }
}

@Composable
private fun DownloadsCacheSettingsCard(
    settings: UserSettings,
    userAgentInput: String,
    onUserAgentInputChange: (String) -> Unit,
    onAccentColor: Color,
    onSelectDownloadThreads: (Int) -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onToggleExternalDownloader: (Boolean) -> Unit,
    onResetUserAgent: () -> Unit,
    onSaveUserAgent: () -> Unit,
    onClearCache: () -> Unit
) {
    SettingsCard(title = "Загрузки и кэш") {
        Text(
            text = "Потоки загрузки: ${settings.downloadThreads}",
            style = MaterialTheme.typography.bodyMedium,
            color = RezkaUiPalette.TextPrimary,
            fontWeight = FontWeight.Medium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..4).forEach { count ->
                val selected = settings.downloadThreads == count
                FilterChip(
                    selected = selected,
                    onClick = { onSelectDownloadThreads(count) },
                    label = { Text("$count", style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = RezkaUiPalette.Background,
                        labelColor = RezkaUiPalette.TextSecondary,
                        selectedContainerColor = RezkaUiPalette.Accent,
                        selectedLabelColor = onAccentColor
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selected) RezkaUiPalette.Accent else RezkaUiPalette.Border
                    )
                )
            }
        }

        SettingsSwitchRow(
            title = "Скачивать только по Wi-Fi",
            subtitle = "Очередь ждёт подключения без тарификации",
            checked = settings.wifiOnlyDownloads,
            onCheckedChange = onToggleWifiOnly
        )
        SettingsSwitchRow(
            title = "Использовать внешний загрузчик",
            subtitle = "Передавать ссылку в 1DM / ADM вместо встроенного",
            checked = settings.useExternalDownloader,
            onCheckedChange = onToggleExternalDownloader
        )

        HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.6f))

        OutlinedTextField(
            value = userAgentInput,
            onValueChange = onUserAgentInputChange,
            label = { Text("User-Agent") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(10.dp),
            textStyle = MaterialTheme.typography.bodySmall,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = RezkaUiPalette.Background,
                unfocusedContainerColor = RezkaUiPalette.Background,
                focusedBorderColor = RezkaUiPalette.Accent,
                unfocusedBorderColor = RezkaUiPalette.Border,
                focusedTextColor = RezkaUiPalette.TextPrimary,
                unfocusedTextColor = RezkaUiPalette.TextPrimary,
                focusedLabelColor = RezkaUiPalette.Accent,
                unfocusedLabelColor = RezkaUiPalette.TextSecondary,
                cursorColor = RezkaUiPalette.Accent
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onResetUserAgent) {
                Text("По умолчанию", color = RezkaUiPalette.TextSecondary, fontSize = 12.sp)
            }
            Button(
                onClick = onSaveUserAgent,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RezkaUiPalette.Accent,
                    contentColor = onAccentColor
                )
            ) {
                Text("Сохранить", fontSize = 12.sp)
            }
        }

        HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.6f))

        OutlinedButton(
            onClick = onClearCache,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, RezkaUiPalette.Border)
        ) {
            Icon(
                imageVector = Icons.Rounded.CleaningServices,
                contentDescription = null,
                tint = RezkaUiPalette.TextPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Очистить кэш страниц и HTTP", color = RezkaUiPalette.TextPrimary)
        }
    }
}

@Composable
private fun UpdatesSettingsCard(
    state: SettingsUiState,
    onAccentColor: Color,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onOpenGitHub: (String) -> Unit
) {
    SettingsCard(title = "Обновления") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RezkaFlow v${BuildConfig.VERSION_NAME}",
                    color = RezkaUiPalette.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "Проверка релизов на GitHub",
                    fontSize = 11.sp,
                    color = RezkaUiPalette.TextSecondary
                )
            }
        }

        OutlinedButton(
            onClick = onCheckForUpdates,
            enabled = !state.isCheckingUpdate && !state.isDownloadingUpdate,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, RezkaUiPalette.Border)
        ) {
            if (state.isCheckingUpdate) {
                CircularProgressIndicator(
                    color = RezkaUiPalette.Accent,
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Проверка...", color = RezkaUiPalette.TextPrimary)
            } else {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = RezkaUiPalette.TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Проверить обновления", color = RezkaUiPalette.TextPrimary)
            }
        }

        if (!state.updateError.isNullOrBlank()) {
            Text(
                text = state.updateError.orEmpty(),
                color = RezkaUiPalette.Error,
                fontSize = 12.sp
            )
        }

        val info = state.updateInfo
        if (state.updateCheckedOnce && info != null && !info.isNewer && state.updateError == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = RezkaUiPalette.Success,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "У вас установлена актуальная версия",
                    color = RezkaUiPalette.Success,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (info != null && info.isNewer) {
            UpdateAvailableCard(
                info = info,
                isDownloading = state.isDownloadingUpdate,
                downloadProgress = state.updateDownloadProgress,
                isDownloaded = state.downloadedUpdateFile?.exists() == true,
                onAccentColor = onAccentColor,
                onDownloadAndInstall = onDownloadAndInstall,
                onOpenGitHub = { onOpenGitHub(info.htmlUrl) }
            )
        }
    }
}

@Composable
private fun UpdateAvailableCard(
    info: AppUpdateInfo,
    isDownloading: Boolean,
    downloadProgress: Int,
    isDownloaded: Boolean,
    onAccentColor: Color,
    onDownloadAndInstall: () -> Unit,
    onOpenGitHub: () -> Unit
) {
    val versionBadge = info.tagName.ifBlank { "v${info.latestVersion}" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RezkaUiPalette.Background)
            .border(1.dp, RezkaUiPalette.Accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = RezkaUiPalette.Accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Доступно обновление",
                    color = RezkaUiPalette.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(RezkaUiPalette.Accent)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = versionBadge,
                    color = onAccentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (info.apkSizeBytes > 0L) {
            Text(
                text = "Размер APK: ${formatApkSize(info.apkSizeBytes)}",
                color = RezkaUiPalette.TextSecondary,
                fontSize = 11.sp
            )
        }

        if (info.releaseNotes.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 160.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(RezkaUiPalette.Elevated)
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = info.releaseNotes.trim(),
                    color = RezkaUiPalette.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }

        if (isDownloading) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Загрузка обновления...",
                        color = RezkaUiPalette.TextSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "$downloadProgress%",
                        color = RezkaUiPalette.Accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (downloadProgress > 0) {
                    LinearProgressIndicator(
                        progress = { (downloadProgress / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = RezkaUiPalette.Accent,
                        trackColor = RezkaUiPalette.Elevated
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = RezkaUiPalette.Accent,
                        trackColor = RezkaUiPalette.Elevated
                    )
                }
            }
        }

        if (!info.apkDownloadUrl.isNullOrBlank()) {
            Button(
                onClick = onDownloadAndInstall,
                enabled = !isDownloading,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RezkaUiPalette.Accent,
                    contentColor = onAccentColor
                )
            ) {
                Icon(
                    imageVector = if (isDownloaded) Icons.Rounded.SystemUpdate else Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        isDownloading -> "Загрузка $downloadProgress%"
                        isDownloaded -> "Установить обновление"
                        else -> "Скачать и установить"
                    },
                    fontSize = 13.sp
                )
            }
        }

        if (info.htmlUrl.isNotBlank()) {
            OutlinedButton(
                onClick = onOpenGitHub,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, RezkaUiPalette.Border)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = RezkaUiPalette.TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Открыть на GitHub", color = RezkaUiPalette.TextPrimary, fontSize = 13.sp)
            }
        }
    }
}

private fun formatApkSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f МБ", mb)
}

@Composable
private fun SettingsCard(
    title: String,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = RezkaUiPalette.TextPrimary
            )
            headerAction?.invoke()
        }
        content()
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val contentAlpha = if (enabled) 1f else 0.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = RezkaUiPalette.TextPrimary.copy(alpha = contentAlpha),
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = RezkaUiPalette.TextSecondary.copy(alpha = contentAlpha)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = RezkaUiPalette.OnAccent,
                checkedTrackColor = RezkaUiPalette.Accent,
                uncheckedThumbColor = RezkaUiPalette.TextSecondary,
                uncheckedTrackColor = RezkaUiPalette.Elevated,
                uncheckedBorderColor = RezkaUiPalette.Border,
                disabledCheckedThumbColor = RezkaUiPalette.OnAccent.copy(alpha = 0.55f),
                disabledCheckedTrackColor = RezkaUiPalette.Accent.copy(alpha = 0.35f),
                disabledUncheckedThumbColor = RezkaUiPalette.TextSecondary.copy(alpha = 0.45f),
                disabledUncheckedTrackColor = RezkaUiPalette.Elevated.copy(alpha = 0.55f),
                disabledUncheckedBorderColor = RezkaUiPalette.Border.copy(alpha = 0.45f)
            )
        )
    }
}

@Composable
private fun ThemeModePreviewCard(
    mode: ThemeMode,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(12.dp)
    val isLight = RezkaUiPalette.IsLight
    val defaultBorder = RezkaUiPalette.Border
    val defaultContainer = RezkaUiPalette.Background
    val textPrimary = RezkaUiPalette.TextPrimary
    val textSecondary = RezkaUiPalette.TextSecondary
    val onAccent = RezkaUiPalette.OnAccent

    val targetContainer = if (selected) {
        accentColor.copy(alpha = if (isLight) 0.08f else 0.14f)
    } else {
        defaultContainer
    }
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor else defaultBorder,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "theme_card_border_color"
    )
    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "theme_card_container_color"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "theme_card_border_width"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "theme_card_selected_scale"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) textPrimary else textSecondary,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "theme_card_label_color"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(cardShape)
            .background(containerColor)
            .border(
                width = borderWidth.coerceAtLeast(0.dp),
                color = borderColor,
                shape = cardShape
            )
            .liquidGlassPulse(
                selected = selected,
                accentColor = accentColor,
                cornerRadius = 12.dp
            )
            .bounceClick(scaleDown = 0.96f, onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ThemeMockupWindow(
            mode = mode,
            accentColor = accentColor,
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = mode.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = selected,
                enter = scaleIn(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                ) + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Выбрано",
                        tint = onAccent,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeMockupWindow(
    mode: ThemeMode,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val windowShape = RoundedCornerShape(8.dp)

    if (mode == ThemeMode.SYSTEM) {
        Row(
            modifier = modifier
                .clip(windowShape)
                .border(0.75.dp, RezkaUiPalette.Border, windowShape)
        ) {
            ThemeMockupHalf(
                background = Color(0xFF0D1117),
                card = Color(0xFF161B24),
                line = Color(0xFF2A3342),
                accent = accentColor,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            )
            ThemeMockupHalf(
                background = Color(0xFFF4F6FA),
                card = Color(0xFFFFFFFF),
                line = Color(0xFFDCE3EE),
                accent = accentColor,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            )
        }
    } else {
        val (bg, surface, line, dock) = when (mode) {
            ThemeMode.LIGHT -> listOf(
                Color(0xFFF4F6FA),
                Color(0xFFFFFFFF),
                Color(0xFFDCE3EE),
                Color(0xFFE7EDF5)
            )
            ThemeMode.AMOLED -> listOf(
                Color(0xFF000000),
                Color(0xFF0B0E14),
                Color(0xFF202736),
                Color(0xFF121620)
            )
            else -> listOf(
                Color(0xFF0D1117),
                Color(0xFF161B24),
                Color(0xFF2A3342),
                Color(0xFF1F2633)
            )
        }

        Column(
            modifier = modifier
                .clip(windowShape)
                .background(bg)
                .border(0.75.dp, line, windowShape)
                .padding(6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Mini top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(accentColor)
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(line)
                )
            }

            // Mini poster cards row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                repeat(3) { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(4.dp))
                            .background(surface)
                            .border(0.5.dp, line, RoundedCornerShape(4.dp))
                    ) {
                        if (idx == 0) {
                            Box(
                                modifier = Modifier
                                    .padding(3.dp)
                                    .width(10.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accentColor)
                            )
                        }
                    }
                }
            }

            // Mini floating dock pill
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(6.dp)
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(3.dp))
                    .background(dock)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.28f)
                        .fillMaxSize()
                        .padding(1.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor)
                )
            }
        }
    }
}

@Composable
private fun ThemeMockupHalf(
    background: Color,
    card: Color,
    line: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(background)
            .padding(5.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .width(16.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(card)
                .border(0.5.dp, line, RoundedCornerShape(4.dp))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(line)
        )
    }
}
