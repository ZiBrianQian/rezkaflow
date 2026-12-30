package com.rezkamodern.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rezkamodern.domain.model.AccentColorPreset
import com.rezkamodern.domain.model.CatalogLayoutMode
import com.rezkamodern.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rezkaflow_settings")

data class UserSettings(
    val mirrorUrl: String = "https://hdrezka.ag/",
    val customMirrors: List<String> = AppSettings.DEFAULT_MIRRORS,
    val preferredQuality: String = "Авто",
    val autoPlayNextEpisode: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val downloadThreads: Int = 3,
    val useExternalPlayer: Boolean = false,
    val useExternalDownloader: Boolean = false,
    val userAgent: String = AppSettings.DEFAULT_USER_AGENT,
    val cookiesHeader: String = "",
    val username: String = "",
    val userId: String = "",
    val isLoggedIn: Boolean = false,
    val amoledBlack: Boolean = false,
    val themeMode: String = ThemeMode.DARK.key,
    val catalogLayout: String = CatalogLayoutMode.GRID_3.key,
    val accentColorKey: String = AccentColorPreset.REZKA.key,
    val seekStepSeconds: Int = 10,
    val subtitleTextScale: Float = 1.0f,
    val subtitleBgOpacity: Float = 0.68f,
    val gyroEffectsEnabled: Boolean = true,
    val reducedMotion: Boolean = false
)

class AppSettings(context: Context) {

    private val dataStore = (context.applicationContext ?: context).dataStore

    @Volatile
    var cachedSettings: UserSettings = UserSettings()
        private set

    val settingsFlow: Flow<UserSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val rawMirrors = prefs[KEY_CUSTOM_MIRRORS]
            val parsedMirrors = rawMirrors
                ?.split("\n")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.map { normalizeMirrorUrl(it) }
                ?.distinct()
                ?.takeIf { it.isNotEmpty() }
                ?: DEFAULT_MIRRORS

            val savedMirror = prefs[KEY_MIRROR_URL]
                ?.takeIf { it.isNotBlank() }
                ?.let { normalizeMirrorUrl(it) }
                ?: parsedMirrors.first()

            val legacyAmoled = prefs[KEY_AMOLED_BLACK] ?: false
            val resolvedThemeMode = prefs[KEY_THEME_MODE]
                ?.takeIf { it.isNotBlank() }
                ?.let { ThemeMode.fromKey(it).key }
                ?: if (legacyAmoled) ThemeMode.AMOLED.key else ThemeMode.DARK.key
            val resolvedCatalogLayout = prefs[KEY_CATALOG_LAYOUT]
                ?.takeIf { it.isNotBlank() }
                ?.let { CatalogLayoutMode.fromKey(it).key }
                ?: CatalogLayoutMode.GRID_3.key

            UserSettings(
                mirrorUrl = savedMirror,
                customMirrors = parsedMirrors,
                preferredQuality = prefs[KEY_PREFERRED_QUALITY]?.takeIf { it.isNotBlank() } ?: "Авто",
                autoPlayNextEpisode = prefs[KEY_AUTO_PLAY_NEXT] ?: true,
                wifiOnlyDownloads = prefs[KEY_WIFI_ONLY_DOWNLOADS] ?: false,
                downloadThreads = (prefs[KEY_DOWNLOAD_THREADS] ?: 3).coerceIn(1, 4),
                useExternalPlayer = prefs[KEY_USE_EXTERNAL_PLAYER] ?: false,
                useExternalDownloader = prefs[KEY_USE_EXTERNAL_DOWNLOADER] ?: false,
                userAgent = prefs[KEY_USER_AGENT]?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_AGENT,
                cookiesHeader = prefs[KEY_COOKIES_HEADER] ?: "",
                username = prefs[KEY_USERNAME] ?: "",
                userId = prefs[KEY_USER_ID] ?: "",
                isLoggedIn = prefs[KEY_IS_LOGGED_IN] ?: false,
                amoledBlack = resolvedThemeMode == ThemeMode.AMOLED.key,
                themeMode = resolvedThemeMode,
                catalogLayout = resolvedCatalogLayout,
                accentColorKey = prefs[KEY_ACCENT_COLOR_KEY]?.takeIf { it.isNotBlank() }
                    ?: AccentColorPreset.REZKA.key,
                seekStepSeconds = (prefs[KEY_SEEK_STEP_SECONDS] ?: 10).coerceIn(5, 30),
                subtitleTextScale = (prefs[KEY_SUBTITLE_TEXT_SCALE] ?: 1.0f).coerceIn(0.7f, 1.6f),
                subtitleBgOpacity = (prefs[KEY_SUBTITLE_BG_OPACITY] ?: 0.68f).coerceIn(0f, 1f),
                gyroEffectsEnabled = prefs[KEY_GYRO_EFFECTS] ?: true,
                reducedMotion = prefs[KEY_REDUCED_MOTION] ?: false
            )
        }
        .onEach { cachedSettings = it }

    suspend fun getCurrent(): UserSettings = settingsFlow.first()

    suspend fun setMirrorUrl(url: String) {
        val normalized = normalizeMirrorUrl(url)
        if (normalized.isEmpty()) return
        dataStore.edit { prefs ->
            prefs[KEY_MIRROR_URL] = normalized
        }
    }

    suspend fun addCustomMirror(url: String) {
        val normalized = normalizeMirrorUrl(url)
        if (normalized.isEmpty()) return
        dataStore.edit { prefs ->
            val current = parseMirrors(prefs[KEY_CUSTOM_MIRRORS])
            if (current.none { it.equals(normalized, ignoreCase = true) }) {
                prefs[KEY_CUSTOM_MIRRORS] = (current + normalized).joinToString("\n")
            }
        }
    }

    suspend fun removeCustomMirror(url: String) {
        val normalized = normalizeMirrorUrl(url)
        if (normalized.isEmpty()) return
        dataStore.edit { prefs ->
            val current = parseMirrors(prefs[KEY_CUSTOM_MIRRORS])
            val updated = current.filterNot { it.equals(normalized, ignoreCase = true) }
                .ifEmpty { DEFAULT_MIRRORS }
            prefs[KEY_CUSTOM_MIRRORS] = updated.joinToString("\n")
            val active = prefs[KEY_MIRROR_URL]?.let { normalizeMirrorUrl(it) }
            if (active != null && active.equals(normalized, ignoreCase = true)) {
                prefs[KEY_MIRROR_URL] = updated.first()
            }
        }
    }

    suspend fun setPreferredQuality(quality: String) {
        dataStore.edit { prefs ->
            prefs[KEY_PREFERRED_QUALITY] = quality.trim().ifEmpty { "Авто" }
        }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_PLAY_NEXT] = enabled
        }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_WIFI_ONLY_DOWNLOADS] = enabled
        }
    }

    suspend fun setDownloadThreads(threads: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_DOWNLOAD_THREADS] = threads.coerceIn(1, 4)
        }
    }

    suspend fun setUseExternalPlayer(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_USE_EXTERNAL_PLAYER] = enabled
        }
    }

    suspend fun setUseExternalDownloader(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_USE_EXTERNAL_DOWNLOADER] = enabled
        }
    }

    suspend fun setUserAgent(ua: String) {
        val clean = ua.trim().ifEmpty { DEFAULT_USER_AGENT }
        dataStore.edit { prefs ->
            prefs[KEY_USER_AGENT] = clean
        }
    }

    suspend fun setAmoledBlack(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_AMOLED_BLACK] = enabled
            prefs[KEY_THEME_MODE] = if (enabled) ThemeMode.AMOLED.key else ThemeMode.DARK.key
        }
    }

    suspend fun setThemeMode(mode: String) {
        val resolved = ThemeMode.fromKey(mode).key
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = resolved
            prefs[KEY_AMOLED_BLACK] = resolved == ThemeMode.AMOLED.key
        }
    }

    suspend fun setCatalogLayout(layout: String) {
        val resolved = CatalogLayoutMode.fromKey(layout).key
        dataStore.edit { prefs ->
            prefs[KEY_CATALOG_LAYOUT] = resolved
        }
    }

    suspend fun setAccentColorKey(key: String) {
        dataStore.edit { prefs ->
            prefs[KEY_ACCENT_COLOR_KEY] = key.trim().ifEmpty { AccentColorPreset.REZKA.key }
        }
    }

    suspend fun setSeekStepSeconds(seconds: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_SEEK_STEP_SECONDS] = seconds.coerceIn(5, 30)
        }
    }

    suspend fun setSubtitleTextScale(scale: Float) {
        dataStore.edit { prefs ->
            prefs[KEY_SUBTITLE_TEXT_SCALE] = scale.coerceIn(0.7f, 1.6f)
        }
    }

    suspend fun setSubtitleBgOpacity(opacity: Float) {
        dataStore.edit { prefs ->
            prefs[KEY_SUBTITLE_BG_OPACITY] = opacity.coerceIn(0f, 1f)
        }
    }

    suspend fun setGyroEffectsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_GYRO_EFFECTS] = enabled
        }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_REDUCED_MOTION] = enabled
        }
    }

    suspend fun saveAuth(username: String, userId: String, cookiesHeader: String) {
        dataStore.edit { prefs ->
            prefs[KEY_USERNAME] = username.trim()
            prefs[KEY_USER_ID] = userId.trim()
            prefs[KEY_COOKIES_HEADER] = cookiesHeader.trim()
            prefs[KEY_IS_LOGGED_IN] = username.isNotBlank() || cookiesHeader.isNotBlank()
        }
    }

    suspend fun clearAuth() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_USERNAME)
            prefs.remove(KEY_USER_ID)
            prefs.remove(KEY_COOKIES_HEADER)
            prefs[KEY_IS_LOGGED_IN] = false
        }
    }

    private fun parseMirrors(raw: String?): List<String> {
        return raw
            ?.split("\n")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.map { normalizeMirrorUrl(it) }
            ?.distinct()
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_MIRRORS
    }

    companion object {
        val DEFAULT_MIRRORS: List<String> = listOf(
            "https://hdrezka.ag/",
            "https://rezka.ag/",
            "https://hdrzk.org/"
        )

        const val DEFAULT_USER_AGENT: String =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private val KEY_MIRROR_URL = stringPreferencesKey("mirror_url")
        private val KEY_CUSTOM_MIRRORS = stringPreferencesKey("custom_mirrors")
        private val KEY_PREFERRED_QUALITY = stringPreferencesKey("preferred_quality")
        private val KEY_AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next_episode")
        private val KEY_WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        private val KEY_DOWNLOAD_THREADS = intPreferencesKey("download_threads")
        private val KEY_USE_EXTERNAL_PLAYER = booleanPreferencesKey("use_external_player")
        private val KEY_USE_EXTERNAL_DOWNLOADER = booleanPreferencesKey("use_external_downloader")
        private val KEY_USER_AGENT = stringPreferencesKey("user_agent")
        private val KEY_COOKIES_HEADER = stringPreferencesKey("cookies_header")
        private val KEY_USERNAME = stringPreferencesKey("username")
        private val KEY_USER_ID = stringPreferencesKey("user_id")
        private val KEY_IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        private val KEY_AMOLED_BLACK = booleanPreferencesKey("amoled_black")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_CATALOG_LAYOUT = stringPreferencesKey("catalog_layout")
        private val KEY_ACCENT_COLOR_KEY = stringPreferencesKey("accent_color_key")
        private val KEY_SEEK_STEP_SECONDS = intPreferencesKey("seek_step_seconds")
        private val KEY_SUBTITLE_TEXT_SCALE = floatPreferencesKey("subtitle_text_scale")
        private val KEY_SUBTITLE_BG_OPACITY = floatPreferencesKey("subtitle_bg_opacity")
        private val KEY_GYRO_EFFECTS = booleanPreferencesKey("gyro_effects_enabled")
        private val KEY_REDUCED_MOTION = booleanPreferencesKey("reduced_motion")

        fun normalizeMirrorUrl(raw: String): String {
            var trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            if (!trimmed.startsWith("http://", ignoreCase = true) &&
                !trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed = "https://$trimmed"
            }
            if (!trimmed.endsWith("/")) {
                trimmed = "$trimmed/"
            }
            return trimmed
        }
    }
}
