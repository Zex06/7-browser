package com.zex.sevenbrowser.data

import android.graphics.Bitmap

enum class ThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class DownloadMode(val label: String, val summary: String) {
    ASK("Ask each time", "Offer ZTDM when installed, or download inside 7 Browser"),
    PREFER_ZTDM("Send to ZTDM", "Open downloads directly in ZTDM when installed"),
    INTERNAL_ONLY("7 Browser only", "Always use the built-in Android download manager")
}

enum class SearchEngine(
    val id: String,
    val label: String,
    val searchUrlPrefix: String
) {
    GOOGLE("google", "Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q="),
    BING("bing", "Bing", "https://www.bing.com/search?q="),
    BRAVE("brave", "Brave Search", "https://search.brave.com/search?q=");

    companion object {
        fun fromId(id: String?): SearchEngine =
            entries.firstOrNull { it.id == id } ?: GOOGLE
    }
}

enum class PermissionDecision {
    ALLOW,
    BLOCK
}

data class BrowserSettings(
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val homepageUrl: String = UrlUtils.HOME_URL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val textZoomPercent: Int = 100,
    val javaScriptEnabled: Boolean = true,
    val cookiesEnabled: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val desktopModeDefault: Boolean = false,
    val downloadMode: DownloadMode = DownloadMode.ASK,
    val restoreTabsOnLaunch: Boolean = true,
    val safeBrowsingEnabled: Boolean = true,
    val clearHistoryOnExit: Boolean = false
)

data class BrowserTab(
    val id: String,
    val url: String = UrlUtils.HOME_URL,
    val title: String = "New tab",
    val isIncognito: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val desktopMode: Boolean = false,
    val isSecure: Boolean = false,
    val errorMessage: String? = null,
    val thumbnail: Bitmap? = null,
    val lastActiveAt: Long = System.currentTimeMillis()
)

data class BookmarkItem(
    val id: Long = 0,
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class HistoryItem(
    val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

data class ShortcutItem(
    val id: Long = 0,
    val title: String,
    val url: String,
    val sortOrder: Int = 0
)

data class SitePermissionItem(
    val id: Long = 0,
    val origin: String,
    val permissionType: String,
    val decision: PermissionDecision,
    val updatedAt: Long = System.currentTimeMillis()
)

data class DownloadRequest(
    val url: String,
    val suggestedFilename: String,
    val mimeType: String,
    val contentLength: Long,
    val userAgent: String,
    val referer: String?
)

data class PendingSitePermission(
    val origin: String,
    val permissionLabel: String,
    val permissionKey: String,
    val onDecision: (Boolean) -> Unit
)
