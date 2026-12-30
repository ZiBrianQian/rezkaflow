package com.rezkamodern.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.data.prefs.UserSettings
import com.rezkamodern.data.repository.RezkaRepository
import com.rezkamodern.domain.model.MirrorPingResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val pingResults: Map<String, MirrorPingResult> = emptyMap(),
    val pingingMirrors: Set<String> = emptySet(),
    val isLoggingIn: Boolean = false,
    val loginError: String? = null
)

class SettingsViewModel(
    private val appSettings: AppSettings,
    private val repository: RezkaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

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
