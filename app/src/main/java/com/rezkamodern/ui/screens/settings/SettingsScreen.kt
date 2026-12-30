package com.rezkamodern.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.di.AppContainer
import com.rezkamodern.ui.navigation.RezkaUiPalette
import com.rezkamodern.ui.navigation.singleViewModelFactory

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val viewModel: SettingsViewModel = viewModel(
        factory = singleViewModelFactory {
            SettingsViewModel(
                appSettings = container.appSettings,
                repository = container.repository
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

    val qualityOptions = listOf("Авто", "360p", "480p", "720p", "1080p", "1080p Ultra")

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
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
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

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ACCOUNT SECTION
                item(key = "section_account") {
                    SettingsCard(title = "Аккаунт") {
                        if (state.settings.isLoggedIn) {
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
                                            text = state.settings.username.ifBlank { "Пользователь" },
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
                                TextButton(onClick = viewModel::logout) {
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
                                    onClick = {
                                        viewModel.clearLoginError()
                                        showLoginDialog = true
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = RezkaUiPalette.Accent,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Login,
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

                // MIRRORS SECTION
                item(key = "section_mirrors") {
                    SettingsCard(
                        title = "Зеркала",
                        headerAction = {
                            TextButton(onClick = viewModel::pingAllMirrors) {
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

                        Spacer(modifier = Modifier.height(6.dp))

                        state.settings.customMirrors.forEach { mirror ->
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
                                    .clickable { viewModel.selectMirror(mirror) }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { viewModel.selectMirror(mirror) },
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
                                                Color(0xFFFF6B6B)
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
                                    TextButton(onClick = { viewModel.pingMirror(mirror) }) {
                                        Text(
                                            text = "Проверить",
                                            color = RezkaUiPalette.Accent,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                if (isCustom && state.settings.customMirrors.size > 1) {
                                    IconButton(
                                        onClick = { viewModel.removeMirror(mirror) },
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

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newMirrorInput,
                                onValueChange = { newMirrorInput = it },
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
                                    unfocusedTextColor = RezkaUiPalette.TextPrimary
                                )
                            )
                            Button(
                                onClick = {
                                    if (newMirrorInput.isNotBlank()) {
                                        viewModel.addMirror(newMirrorInput)
                                        newMirrorInput = ""
                                    }
                                },
                                enabled = newMirrorInput.isNotBlank(),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RezkaUiPalette.Accent,
                                    contentColor = Color.White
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

                // PLAYBACK & DOWNLOADS SECTION
                item(key = "section_playback_downloads") {
                    SettingsCard(title = "Воспроизведение и загрузки") {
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
                                val selected = state.settings.preferredQuality == quality
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.setPreferredQuality(quality) },
                                    label = { Text(quality, style = MaterialTheme.typography.labelMedium) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = RezkaUiPalette.Background,
                                        labelColor = RezkaUiPalette.TextSecondary,
                                        selectedContainerColor = RezkaUiPalette.Accent,
                                        selectedLabelColor = Color.White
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
                            text = "Потоки загрузки: ${state.settings.downloadThreads}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RezkaUiPalette.TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..4).forEach { count ->
                                val selected = state.settings.downloadThreads == count
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.setDownloadThreads(count) },
                                    label = { Text("$count", style = MaterialTheme.typography.labelMedium) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = RezkaUiPalette.Background,
                                        labelColor = RezkaUiPalette.TextSecondary,
                                        selectedContainerColor = RezkaUiPalette.Accent,
                                        selectedLabelColor = Color.White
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
                            title = "Скачивать только по Wi-Fi",
                            subtitle = "Очередь ждёт подключения без тарификации",
                            checked = state.settings.wifiOnlyDownloads,
                            onCheckedChange = viewModel::setWifiOnlyDownloads
                        )
                        SettingsSwitchRow(
                            title = "Автопереход к следующей серии",
                            subtitle = "Запускает следующую серию через 5 секунд после конца",
                            checked = state.settings.autoPlayNextEpisode,
                            onCheckedChange = viewModel::setAutoPlayNext
                        )
                        SettingsSwitchRow(
                            title = "Использовать внешний плеер",
                            subtitle = "Открывать видео в MX Player / VLC по умолчанию",
                            checked = state.settings.useExternalPlayer,
                            onCheckedChange = viewModel::setUseExternalPlayer
                        )
                        SettingsSwitchRow(
                            title = "Использовать внешний загрузчик",
                            subtitle = "Передавать ссылку в 1DM / ADM вместо встроенного",
                            checked = state.settings.useExternalDownloader,
                            onCheckedChange = viewModel::setUseExternalDownloader
                        )
                    }
                }

                // ADVANCED / NETWORK SECTION
                item(key = "section_advanced") {
                    SettingsCard(title = "Сеть и кэш") {
                        OutlinedTextField(
                            value = userAgentInput,
                            onValueChange = { userAgentInput = it },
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
                                unfocusedTextColor = RezkaUiPalette.TextPrimary
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    userAgentInput = AppSettings.DEFAULT_USER_AGENT
                                    viewModel.saveUserAgent(AppSettings.DEFAULT_USER_AGENT)
                                }
                            ) {
                                Text("По умолчанию", color = RezkaUiPalette.TextSecondary, fontSize = 12.sp)
                            }
                            Button(
                                onClick = { viewModel.saveUserAgent(userAgentInput) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RezkaUiPalette.Accent,
                                    contentColor = Color.White
                                )
                            ) {
                                Text("Сохранить", fontSize = 12.sp)
                            }
                        }

                        HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.6f))

                        OutlinedButton(
                            onClick = viewModel::clearCache,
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

                item(key = "bottom_space") {
                    Spacer(modifier = Modifier.height(16.dp))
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
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = RezkaUiPalette.TextPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = RezkaUiPalette.TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = RezkaUiPalette.Accent,
                uncheckedThumbColor = RezkaUiPalette.TextSecondary,
                uncheckedTrackColor = RezkaUiPalette.Elevated,
                uncheckedBorderColor = RezkaUiPalette.Border
            )
        )
    }
}
