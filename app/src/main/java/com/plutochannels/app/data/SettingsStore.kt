package com.plutochannels.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class SettingsStore(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val cacheFile: File
        get() = File(context.filesDir, "pluto_cache.json")

    val playlistDir: File
        get() = File(context.filesDir, "playlists").apply { mkdirs() }

    private fun loadSettings(): AppSettings {
        val lang = runCatching {
            AppLanguage.valueOf(prefs.getString(KEY_LANGUAGE, AppLanguage.AR.name)!!)
        }.getOrDefault(AppLanguage.AR)

        val authMode = runCatching {
            AuthMode.valueOf(prefs.getString(KEY_AUTH_MODE, AuthMode.ANONYMOUS.name)!!)
        }.getOrDefault(AuthMode.ANONYMOUS)

        val streamMode = runCatching {
            StreamMode.valueOf(prefs.getString(KEY_STREAM_MODE, StreamMode.SMART_PROXY.name)!!)
        }.getOrDefault(StreamMode.SMART_PROXY)

        return AppSettings(
            language = lang,
            authMode = authMode,
            username = prefs.getString(KEY_USERNAME, "").orEmpty(),
            password = prefs.getString(KEY_PASSWORD, "").orEmpty(),
            startChannelOffset = prefs.getInt(KEY_START_OFFSET, 10000).coerceAtLeast(0),
            tunerCount = prefs.getInt(KEY_TUNER_COUNT, 12).coerceIn(1, 12),
            serverPort = prefs.getInt(KEY_PORT, 8080).coerceIn(1024, 65535),
            refreshIntervalHours = prefs.getInt(KEY_REFRESH_HOURS, 3).coerceIn(1, 24),
            streamMode = streamMode,
            autoStartServer = prefs.getBoolean(KEY_AUTO_START, true),
            useDemoFallback = prefs.getBoolean(KEY_DEMO_FALLBACK, true),
            favorites = prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet(),
            excludedCategories = prefs.getStringSet(KEY_EXCLUDED_CATS, emptySet())?.toSet()
                ?: emptySet()
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        prefs.edit()
            .putString(KEY_LANGUAGE, updated.language.name)
            .putString(KEY_AUTH_MODE, updated.authMode.name)
            .putString(KEY_USERNAME, updated.username)
            .putString(KEY_PASSWORD, updated.password)
            .putInt(KEY_START_OFFSET, updated.startChannelOffset.coerceAtLeast(0))
            .putInt(KEY_TUNER_COUNT, updated.tunerCount.coerceIn(1, 12))
            .putInt(KEY_PORT, updated.serverPort.coerceIn(1024, 65535))
            .putInt(KEY_REFRESH_HOURS, updated.refreshIntervalHours.coerceIn(1, 24))
            .putString(KEY_STREAM_MODE, updated.streamMode.name)
            .putBoolean(KEY_AUTO_START, updated.autoStartServer)
            .putBoolean(KEY_DEMO_FALLBACK, updated.useDemoFallback)
            .putStringSet(KEY_FAVORITES, updated.favorites)
            .putStringSet(KEY_EXCLUDED_CATS, updated.excludedCategories)
            .apply()
    }

    fun toggleFavorite(channelId: String) {
        update { current ->
            val next = current.favorites.toMutableSet()
            if (!next.add(channelId)) next.remove(channelId)
            current.copy(favorites = next)
        }
    }

    fun toggleCategoryExcluded(category: String) {
        update { current ->
            val next = current.excludedCategories.toMutableSet()
            if (!next.add(category)) next.remove(category)
            current.copy(excludedCategories = next)
        }
    }

    fun toggleLanguage() {
        update { current ->
            current.copy(
                language = if (current.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "pluto_channels_settings"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_AUTH_MODE = "auth_mode"
        private const val KEY_USERNAME = "username"
        private const val KEY_PASSWORD = "password"
        private const val KEY_START_OFFSET = "start_offset"
        private const val KEY_TUNER_COUNT = "tuner_count"
        private const val KEY_PORT = "server_port"
        private const val KEY_REFRESH_HOURS = "refresh_hours"
        private const val KEY_STREAM_MODE = "stream_mode"
        private const val KEY_AUTO_START = "auto_start"
        private const val KEY_DEMO_FALLBACK = "demo_fallback"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_EXCLUDED_CATS = "excluded_categories"
    }
}
