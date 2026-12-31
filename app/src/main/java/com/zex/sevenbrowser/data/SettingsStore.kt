package com.zex.sevenbrowser.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<BrowserSettings> = _settings.asStateFlow()

    private fun readSettings(): BrowserSettings {
        val theme = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM
        val downloadMode = prefs.getString(KEY_DOWNLOAD_MODE, DownloadMode.ASK.name)
            ?.let { runCatching { DownloadMode.valueOf(it) }.getOrNull() }
            ?: DownloadMode.ASK

        return BrowserSettings(
            searchEngine = SearchEngine.fromId(prefs.getString(KEY_SEARCH_ENGINE, SearchEngine.GOOGLE.id)),
            homepageUrl = prefs.getString(KEY_HOMEPAGE, UrlUtils.HOME_URL) ?: UrlUtils.HOME_URL,
            themeMode = theme,
            textZoomPercent = prefs.getInt(KEY_TEXT_ZOOM, 100).coerceIn(75, 175),
            javaScriptEnabled = prefs.getBoolean(KEY_JAVASCRIPT, true),
            cookiesEnabled = prefs.getBoolean(KEY_COOKIES, true),
            blockThirdPartyCookies = prefs.getBoolean(KEY_BLOCK_3P_COOKIES, true),
            desktopModeDefault = prefs.getBoolean(KEY_DESKTOP_DEFAULT, false),
            downloadMode = downloadMode,
            restoreTabsOnLaunch = prefs.getBoolean(KEY_RESTORE_TABS, true),
            safeBrowsingEnabled = prefs.getBoolean(KEY_SAFE_BROWSING, true),
            clearHistoryOnExit = prefs.getBoolean(KEY_CLEAR_ON_EXIT, false)
        )
    }

    fun update(transform: (BrowserSettings) -> BrowserSettings) {
        val updated = transform(_settings.value)
        prefs.edit()
            .putString(KEY_SEARCH_ENGINE, updated.searchEngine.id)
            .putString(KEY_HOMEPAGE, updated.homepageUrl)
            .putString(KEY_THEME, updated.themeMode.name)
            .putInt(KEY_TEXT_ZOOM, updated.textZoomPercent.coerceIn(75, 175))
            .putBoolean(KEY_JAVASCRIPT, updated.javaScriptEnabled)
            .putBoolean(KEY_COOKIES, updated.cookiesEnabled)
            .putBoolean(KEY_BLOCK_3P_COOKIES, updated.blockThirdPartyCookies)
            .putBoolean(KEY_DESKTOP_DEFAULT, updated.desktopModeDefault)
            .putString(KEY_DOWNLOAD_MODE, updated.downloadMode.name)
            .putBoolean(KEY_RESTORE_TABS, updated.restoreTabsOnLaunch)
            .putBoolean(KEY_SAFE_BROWSING, updated.safeBrowsingEnabled)
            .putBoolean(KEY_CLEAR_ON_EXIT, updated.clearHistoryOnExit)
            .apply()
        _settings.value = updated
    }

    companion object {
        private const val PREFS_NAME = "seven_browser_settings"
        private const val KEY_SEARCH_ENGINE = "search_engine"
        private const val KEY_HOMEPAGE = "homepage"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_TEXT_ZOOM = "text_zoom"
        private const val KEY_JAVASCRIPT = "javascript_enabled"
        private const val KEY_COOKIES = "cookies_enabled"
        private const val KEY_BLOCK_3P_COOKIES = "block_3p_cookies"
        private const val KEY_DESKTOP_DEFAULT = "desktop_default"
        private const val KEY_DOWNLOAD_MODE = "download_mode"
        private const val KEY_RESTORE_TABS = "restore_tabs"
        private const val KEY_SAFE_BROWSING = "safe_browsing"
        private const val KEY_CLEAR_ON_EXIT = "clear_on_exit"
    }
}
