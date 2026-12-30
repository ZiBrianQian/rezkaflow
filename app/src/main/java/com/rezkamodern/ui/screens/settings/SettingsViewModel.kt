package com.rezkamodern.ui.screens.settings

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezkamodern.BuildConfig
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.data.prefs.UserSettings
import com.rezkamodern.data.repository.RezkaRepository
import com.rezkamodern.data.update.AppUpdater
import com.rezkamodern.domain.model.AppUpdateInfo
import com.rezkamodern.domain.model.CatalogLayoutMode
import com.rezkamodern.domain.model.MirrorPingResult
import com.rezkamodern.domain.model.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val pingResults: Map<String, MirrorPingResult> = emptyMap(),
    val pingingMirrors: Set<String> = emptySet(),
    val isAutoSelectingMirror: Boolean = false,
    val isLoggingIn: Boolean = false,
    val loginError: String? = null,
    val isCheckingUpdate: Boolean = false,
    val updateInfo: AppUpdateInfo? = null,
    val updateCheckedOnce: Boolean = false,
    val updateError: String? = null,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Int = 0,
    val downloadedUpdateFile: File? = null
)

class SettingsViewModel(
    private val appSettings: AppSettings,
    private val repository: RezkaRepository,
    private val appUpdater: AppUpdater
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState(settings = appSettings.cachedSettings))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _installEvents = MutableSharedFlow<Intent>(extraBufferCapacity = 4)
    val installEvents: SharedFlow<Intent> = _installEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            appSettings.settingsFlow.collect { current ->
                _uiState.update { it.copy(settings = current) }
            }
        }
    }

    fun selectMirror(url: String) {
        viewModelScope.launch {
            appSettings.setMirrorUrl(url)
            repository.clearCache()
            _messages.emit("Активное зеркало изменено: $url")
        }
    }

    fun addMirror(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            appSettings.addCustomMirror(trimmed)
            val normalized = normalizeUrl(trimmed)
            _messages.emit("Зеркало добавлено")
            pingMirror(normalized)
        }
    }

    fun removeMirror(url: String) {
        viewModelScope.launch {
            appSettings.removeCustomMirror(url)
            _uiState.update { it.copy(pingResults = it.pingResults - url) }
            _messages.emit("Зеркало удалено")
        }
    }

    fun pingMirror(url: String) {
        if (url in _uiState.value.pingingMirrors) return
        viewModelScope.launch {
            _uiState.update { it.copy(pingingMirrors = it.pingingMirrors + url) }
            val result = repository.pingMirror(url)
            _uiState.update {
                it.copy(
                    pingingMirrors = it.pingingMirrors - url,
                    pingResults = it.pingResults + (url to result)
                )
            }
        }
    }

    fun pingAllMirrors() {
        _uiState.value.settings.customMirrors.forEach { url ->
            pingMirror(url)
        }
    }

    fun autoSelectBestMirror() {
        if (_uiState.value.isAutoSelectingMirror) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAutoSelectingMirror = true) }
            try {
                val best = repository.findBestWorkingMirror()
                if (best != null && best.reachable) {
                    appSettings.setMirrorUrl(best.url)
                    repository.clearCache()
                    _uiState.update {
                        it.copy(pingResults = it.pingResults + (best.url to best))
                    }
                    _messages.emit("Выбрано лучшее зеркало: ${best.url} (${best.latencyMs} мс)")
                } else {
                    _messages.emit("Рабочее зеркало не найдено")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.emit("Рабочее зеркало не найдено")
            } finally {
                _uiState.update { it.copy(isAutoSelectingMirror = false) }
            }
        }
    }

    fun setAmoledBlack(enabled: Boolean) {
        viewModelScope.launch { appSettings.setAmoledBlack(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { appSettings.setThemeMode(mode.key) }
    }

    fun setCatalogLayout(layout: CatalogLayoutMode) {
        viewModelScope.launch { appSettings.setCatalogLayout(layout.key) }
    }

    fun setAccentColorKey(key: String) {
        viewModelScope.launch { appSettings.setAccentColorKey(key) }
    }

    fun setGyroEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch { appSettings.setGyroEffectsEnabled(enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { appSettings.setReducedMotion(enabled) }
    }

    fun setSeekStepSeconds(seconds: Int) {
        viewModelScope.launch { appSettings.setSeekStepSeconds(seconds) }
    }

    fun setSubtitleTextScale(scale: Float) {
        viewModelScope.launch { appSettings.setSubtitleTextScale(scale) }
    }

    fun setSubtitleBgOpacity(opacity: Float) {
        viewModelScope.launch { appSettings.setSubtitleBgOpacity(opacity) }
    }

    fun setPreferredQuality(quality: String) {
        viewModelScope.launch { appSettings.setPreferredQuality(quality) }
    }

    fun setDownloadThreads(threads: Int) {
        viewModelScope.launch { appSettings.setDownloadThreads(threads) }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch { appSettings.setWifiOnlyDownloads(enabled) }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { appSettings.setAutoPlayNext(enabled) }
    }

    fun setUseExternalPlayer(enabled: Boolean) {
        viewModelScope.launch { appSettings.setUseExternalPlayer(enabled) }
    }

    fun setUseExternalDownloader(enabled: Boolean) {
        viewModelScope.launch { appSettings.setUseExternalDownloader(enabled) }
    }

    fun saveUserAgent(userAgent: String) {
        val cleaned = userAgent.trim().ifBlank { AppSettings.DEFAULT_USER_AGENT }
        viewModelScope.launch {
            appSettings.setUserAgent(cleaned)
            _messages.emit("User-Agent сохранён")
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            repository.clearCache()
            runCatching { repository.httpClient.cache?.evictAll() }
            _messages.emit("Кэш страниц и HTTP очищен")
        }
    }

    fun checkForUpdates() {
        if (_uiState.value.isCheckingUpdate || _uiState.value.isDownloadingUpdate) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true, updateError = null) }
            val result = appUpdater.checkLatestRelease(BuildConfig.VERSION_NAME)
            result.fold(
                onSuccess = { info ->
                    _uiState.update {
                        val keepFile = it.updateInfo?.tagName == info.tagName &&
                            it.downloadedUpdateFile?.exists() == true
                        it.copy(
                            isCheckingUpdate = false,
                            updateInfo = info,
                            updateCheckedOnce = true,
                            updateError = null,
                            downloadedUpdateFile = if (keepFile) it.downloadedUpdateFile else null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateCheckedOnce = true,
                            updateError = err.message ?: "Не удалось проверить обновления"
                        )
                    }
                }
            )
        }
    }

    fun downloadAndInstallUpdate(context: Context) {
        val currentState = _uiState.value
        if (currentState.isDownloadingUpdate) return
        val info = currentState.updateInfo ?: return
        val appContext = context.applicationContext ?: context

        val existingFile = currentState.downloadedUpdateFile
        if (existingFile != null && existingFile.exists() && existingFile.length() > 0L) {
            viewModelScope.launch { emitInstallIntent(appContext, existingFile) }
            return
        }

        val downloadUrl = info.apkDownloadUrl?.takeIf { it.isNotBlank() }
        if (downloadUrl == null) {
            viewModelScope.launch {
                _messages.emit("APK-файл не найден в релизе")
            }
            return
        }

        val versionSlug = info.latestVersion
            .ifBlank { info.tagName.removePrefix("v").removePrefix("V") }
            .ifBlank { "latest" }
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val fileName = "RezkaFlow-$versionSlug.apk"

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDownloadingUpdate = true,
                    updateDownloadProgress = 0,
                    updateError = null
                )
            }
            val result = appUpdater.downloadApk(
                context = appContext,
                url = downloadUrl,
                fileName = fileName,
                onProgress = { progress ->
                    _uiState.update { it.copy(updateDownloadProgress = progress) }
                }
            )
            result.fold(
                onSuccess = { apkFile ->
                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            updateDownloadProgress = 100,
                            downloadedUpdateFile = apkFile,
                            updateError = null
                        )
                    }
                    emitInstallIntent(appContext, apkFile)
                },
                onFailure = { err ->
                    val message = err.message ?: "Не удалось скачать обновление"
                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            updateDownloadProgress = 0,
                            updateError = message
                        )
                    }
                    _messages.emit(message)
                }
            )
        }
    }

    private suspend fun emitInstallIntent(context: Context, apkFile: File) {
        runCatching { appUpdater.buildInstallIntent(context, apkFile) }
            .onSuccess { _installEvents.emit(it) }
            .onFailure { err ->
                val message = err.message ?: "Не удалось открыть установщик"
                _uiState.update { it.copy(updateError = message) }
                _messages.emit(message)
            }
    }

    fun login(username: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, loginError = null) }
            val res = repository.login(username.trim(), password)
            res.fold(
                onSuccess = { session ->
                    _uiState.update { it.copy(isLoggingIn = false, loginError = null) }
                    _messages.emit("Вход выполнен: ${session.username.ifBlank { username.trim() }}")
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            loginError = err.message ?: "Неверный логин или пароль"
                        )
                    }
                }
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            _messages.emit("Вы вышли из аккаунта")
        }
    }

    fun clearLoginError() {
        _uiState.update { it.copy(loginError = null) }
    }

    private fun normalizeUrl(raw: String): String {
        var s = raw.trim()
        if (!s.startsWith("http://") && !s.startsWith("https://")) {
            s = "https://$s"
        }
        if (!s.endsWith("/")) {
            s = "$s/"
        }
        return s
    }
}
