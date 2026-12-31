package com.zex.sevenbrowser.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zex.sevenbrowser.SevenBrowserApp
import com.zex.sevenbrowser.data.BookmarkItem
import com.zex.sevenbrowser.data.BrowserSettings
import com.zex.sevenbrowser.data.BrowserTab
import com.zex.sevenbrowser.data.DownloadMode
import com.zex.sevenbrowser.data.DownloadRequest
import com.zex.sevenbrowser.data.HistoryItem
import com.zex.sevenbrowser.data.PendingSitePermission
import com.zex.sevenbrowser.data.PermissionDecision
import com.zex.sevenbrowser.data.ShortcutItem
import com.zex.sevenbrowser.data.SitePermissionItem
import com.zex.sevenbrowser.data.UrlUtils
import com.zex.sevenbrowser.download.FallbackDownloader
import com.zex.sevenbrowser.download.ZtdmBridge
import com.zex.sevenbrowser.web.WebViewPool
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class BrowserOverlay {
    NONE,
    TABS,
    BOOKMARKS,
    HISTORY,
    SETTINGS
}

data class PendingSslWarning(
    val origin: String,
    val handler: SslErrorHandler
)

data class BrowserUiState(
    val tabs: List<BrowserTab> = emptyList(),
    val activeTabId: String = "",
    val overlay: BrowserOverlay = BrowserOverlay.NONE,
    val addressBarEditing: Boolean = false,
    val addressInput: String = "",
    val findInPageVisible: Boolean = false,
    val findQuery: String = "",
    val findActiveOrdinal: Int = 0,
    val findTotalMatches: Int = 0,
    val bookmarks: List<BookmarkItem> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val recentSites: List<HistoryItem> = emptyList(),
    val shortcuts: List<ShortcutItem> = emptyList(),
    val sitePermissions: List<SitePermissionItem> = emptyList(),
    val currentPageBookmarked: Boolean = false,
    val ztdmInstalled: Boolean = false,
    val pendingDownload: DownloadRequest? = null,
    val pendingPermission: PendingSitePermission? = null,
    val pendingSslWarning: PendingSslWarning? = null,
    val siteInfoVisible: Boolean = false,
    val isDarkModeActive: Boolean = false
) {
    val activeTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()

    val normalTabCount: Int get() = tabs.count { !it.isIncognito }
    val incognitoTabCount: Int get() = tabs.count { it.isIncognito }
}

sealed interface BrowserEvent {
    data class Message(val text: String) : BrowserEvent
    data class SharePage(val title: String, val url: String) : BrowserEvent
    data class OpenExternal(val intent: Intent) : BrowserEvent
    data class LaunchFileChooser(
        val callback: ValueCallback<Array<Uri>>,
        val params: WebChromeClient.FileChooserParams
    ) : BrowserEvent
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SevenBrowserApp
    private val db = app.database
    val settingsStore = app.settingsStore

    val settings: StateFlow<BrowserSettings> = settingsStore.settings

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<BrowserEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<BrowserEvent> = _events.asSharedFlow()

    val webViewPool: WebViewPool = WebViewPool(
        context = application.applicationContext,
        maxLiveViews = 6,
        callbacks = object : WebViewPool.Callbacks {
            override fun onPageStarted(tabId: String, url: String) {
                updateTab(tabId) {
                    it.copy(
                        url = url,
                        isLoading = true,
                        progress = 8,
                        errorMessage = null,
                        isSecure = url.startsWith("https://"),
                        lastActiveAt = System.currentTimeMillis()
                    )
                }
                refreshBookmarkFlag()
            }

            override fun onPageFinished(
                tabId: String,
                url: String,
                title: String,
                canBack: Boolean,
                canForward: Boolean
            ) {
                val tab = _uiState.value.tabs.firstOrNull { it.id == tabId }
                updateTab(tabId) {
                    it.copy(
                        url = url,
                        title = title,
                        isLoading = false,
                        progress = 100,
                        canGoBack = canBack,
                        canGoForward = canForward,
                        isSecure = url.startsWith("https://")
                    )
                }
                if (tab != null && !tab.isIncognito && !UrlUtils.isHome(url)) {
                    viewModelScope.launch {
                        db.recordVisit(title, url)
                        reloadLibraryData()
                    }
                }
                persistSession()
                refreshBookmarkFlag()
            }

            override fun onProgressChanged(tabId: String, progress: Int) {
                updateTab(tabId) {
                    it.copy(
                        progress = progress,
                        isLoading = progress in 1..99
                    )
                }
            }

            override fun onTitleChanged(tabId: String, title: String) {
                updateTab(tabId) { it.copy(title = title) }
            }

            override fun onPageError(tabId: String, url: String, message: String) {
                updateTab(tabId) {
                    it.copy(
                        url = url.ifBlank { it.url },
                        isLoading = false,
                        progress = 0,
                        errorMessage = message
                    )
                }
            }

            override fun onDownloadRequested(tabId: String, request: DownloadRequest) {
                handleDownloadRequest(request)
            }

            override fun onExternalSchemeRequested(url: String): Boolean {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                _events.tryEmit(BrowserEvent.OpenExternal(intent))
                return true
            }

            override fun onOpenPopupTab(url: String, incognito: Boolean) {
                createTab(url = url, incognito = incognito, select = true)
            }

            override fun onShowFileChooser(
                callback: ValueCallback<Array<Uri>>,
                params: WebChromeClient.FileChooserParams
            ): Boolean {
                _events.tryEmit(BrowserEvent.LaunchFileChooser(callback, params))
                return true
            }

            override fun onPermissionRequest(
                tabId: String,
                origin: String,
                request: PermissionRequest
            ) {
                val hasCamera = request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
                val hasAudio = request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
                val label = when {
                    hasCamera && hasAudio -> "Camera and microphone"
                    hasCamera -> "Camera"
                    hasAudio -> "Microphone"
                    else -> {
                        request.deny()
                        return
                    }
                }
                val key = when {
                    hasCamera && hasAudio -> "camera_mic"
                    hasCamera -> "camera"
                    else -> "microphone"
                }
                viewModelScope.launch {
                    val saved = db.getPermissionDecision(origin, key)
                    if (saved == PermissionDecision.ALLOW) {
                        request.grant(request.resources)
                    } else if (saved == PermissionDecision.BLOCK) {
                        request.deny()
                    } else {
                        _uiState.update {
                            it.copy(
                                pendingPermission = PendingSitePermission(
                                    origin = origin,
                                    permissionLabel = label,
                                    permissionKey = key,
                                    onDecision = { allowed ->
                                        if (allowed) request.grant(request.resources) else request.deny()
                                        viewModelScope.launch {
                                            db.setSitePermission(
                                                origin,
                                                key,
                                                if (allowed) PermissionDecision.ALLOW else PermissionDecision.BLOCK
                                            )
                                            reloadSitePermissions()
                                        }
                                        _uiState.update { s -> s.copy(pendingPermission = null) }
                                    }
                                )
                            )
                        }
                    }
                }
            }

            override fun onGeolocationRequest(
                tabId: String,
                origin: String,
                callback: GeolocationPermissions.Callback
            ) {
                viewModelScope.launch {
                    val saved = db.getPermissionDecision(origin, "location")
                    if (saved == PermissionDecision.ALLOW) {
                        callback.invoke(origin, true, false)
                    } else if (saved == PermissionDecision.BLOCK) {
                        callback.invoke(origin, false, false)
                    } else {
                        _uiState.update {
                            it.copy(
                                pendingPermission = PendingSitePermission(
                                    origin = origin,
                                    permissionLabel = "Location",
                                    permissionKey = "location",
                                    onDecision = { allowed ->
                                        callback.invoke(origin, allowed, false)
                                        viewModelScope.launch {
                                            db.setSitePermission(
                                                origin,
                                                "location",
                                                if (allowed) PermissionDecision.ALLOW else PermissionDecision.BLOCK
                                            )
                                            reloadSitePermissions()
                                        }
                                        _uiState.update { s -> s.copy(pendingPermission = null) }
                                    }
                                )
                            )
                        }
                    }
                }
            }

            override fun onFindMatchesChanged(tabId: String, activeOrdinal: Int, totalMatches: Int) {
                if (_uiState.value.activeTabId == tabId) {
                    _uiState.update {
                        it.copy(findActiveOrdinal = activeOrdinal, findTotalMatches = totalMatches)
                    }
                }
            }

            override fun onSslWarning(tabId: String, origin: String, handler: SslErrorHandler) {
                _uiState.update {
                    it.copy(pendingSslWarning = PendingSslWarning(origin, handler))
                }
            }
        }
    )

    init {
        refreshZtdmAvailability()
        viewModelScope.launch {
            reloadLibraryData()
            reloadSitePermissions()
            val shouldRestore = settings.value.restoreTabsOnLaunch
            if (shouldRestore) {
                val (saved, selectedId) = db.loadSavedTabs()
                if (saved.isNotEmpty()) {
                    val active = selectedId?.takeIf { id -> saved.any { it.id == id } } ?: saved.last().id
                    _uiState.update { it.copy(tabs = saved, activeTabId = active) }
                    refreshBookmarkFlag()
                    return@launch
                }
            }
            val initialUrl = settings.value.homepageUrl.ifBlank { UrlUtils.HOME_URL }
            createTab(url = initialUrl, incognito = false, select = true)
        }
    }

    fun refreshZtdmAvailability() {
        val installed = ZtdmBridge.isZtdmInstalled(app)
        _uiState.update { it.copy(ztdmInstalled = installed) }
    }

    fun syncDarkMode(isDark: Boolean) {
        if (_uiState.value.isDarkModeActive == isDark) return
        _uiState.update { it.copy(isDarkModeActive = isDark) }
        val desktopMap = _uiState.value.tabs.associate { it.id to it.desktopMode }
        webViewPool.applySettingsToAll(settings.value, desktopMap, isDark)
    }

    fun getOrCreateActiveWebView(tab: BrowserTab): WebView {
        val wv = webViewPool.getOrCreate(
            tabId = tab.id,
            isIncognito = tab.isIncognito,
            desktopMode = tab.desktopMode,
            settings = settings.value
        )
        webViewPool.applyForceDark(wv, _uiState.value.isDarkModeActive || tab.isIncognito)
        return wv
    }

    fun handleIncomingUrl(rawUrl: String) {
        val safeUrl = UrlUtils.extractFirstHttpUrl(rawUrl) ?: return
        createTab(url = safeUrl, incognito = false, select = true)
        _uiState.update { it.copy(overlay = BrowserOverlay.NONE) }
    }

    fun createTab(
        url: String = settings.value.homepageUrl.ifBlank { UrlUtils.HOME_URL },
        incognito: Boolean = false,
        select: Boolean = true
    ) {
        val normalizedUrl = if (UrlUtils.isHome(url)) UrlUtils.HOME_URL else url
        val tab = BrowserTab(
            id = UUID.randomUUID().toString(),
            url = normalizedUrl,
            title = if (UrlUtils.isHome(normalizedUrl)) {
                if (incognito) "Incognito tab" else "New tab"
            } else {
                UrlUtils.displayHost(normalizedUrl)
            },
            isIncognito = incognito,
            desktopMode = settings.value.desktopModeDefault,
            isSecure = normalizedUrl.startsWith("https://")
        )
        _uiState.update { state ->
            val updated = state.tabs + tab
            state.copy(
                tabs = updated,
                activeTabId = if (select) tab.id else state.activeTabId,
                overlay = if (select) BrowserOverlay.NONE else state.overlay,
                addressBarEditing = false,
                findInPageVisible = false
            )
        }
        persistSession()
        refreshBookmarkFlag()
    }

    fun selectTab(tabId: String) {
        val current = _uiState.value.activeTab
        if (current != null && !UrlUtils.isHome(current.url)) {
            captureTabThumbnail(current.id)
        }
        _uiState.update {
            it.copy(
                activeTabId = tabId,
                overlay = BrowserOverlay.NONE,
                addressBarEditing = false,
                findInPageVisible = false
            )
        }
        persistSession()
        refreshBookmarkFlag()
    }

    fun closeTab(tabId: String) {
        val state = _uiState.value
        val target = state.tabs.firstOrNull { it.id == tabId } ?: return
        webViewPool.remove(tabId)
        val remaining = state.tabs.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            _uiState.update { it.copy(tabs = emptyList(), activeTabId = "") }
            createTab(url = settings.value.homepageUrl, incognito = false, select = true)
            return
        }
        val nextActive = if (state.activeTabId == tabId) {
            val sameGroup = remaining.lastOrNull { it.isIncognito == target.isIncognito }
            (sameGroup ?: remaining.last()).id
        } else {
            state.activeTabId
        }
        _uiState.update { it.copy(tabs = remaining, activeTabId = nextActive) }
        persistSession()
        refreshBookmarkFlag()
    }

    fun closeAllTabs(incognitoOnly: Boolean) {
        val state = _uiState.value
        val toClose = if (incognitoOnly) state.tabs.filter { it.isIncognito } else state.tabs
        toClose.forEach { webViewPool.remove(it.id) }
        val remaining = state.tabs.filterNot { tab -> toClose.any { it.id == tab.id } }
        if (remaining.isEmpty()) {
            _uiState.update { it.copy(tabs = emptyList(), activeTabId = "") }
            createTab(url = settings.value.homepageUrl, incognito = false, select = true)
        } else {
            val nextActive = if (remaining.any { it.id == state.activeTabId }) {
                state.activeTabId
            } else {
                remaining.last().id
            }
            _uiState.update { it.copy(tabs = remaining, activeTabId = nextActive) }
            persistSession()
        }
        refreshBookmarkFlag()
    }

    fun openTabSwitcher() {
        val active = _uiState.value.activeTab
        if (active != null && !UrlUtils.isHome(active.url)) {
            captureTabThumbnail(active.id)
        }
        _uiState.update { it.copy(overlay = BrowserOverlay.TABS, addressBarEditing = false) }
    }

    fun setOverlay(overlay: BrowserOverlay) {
        if (overlay == BrowserOverlay.BOOKMARKS || overlay == BrowserOverlay.HISTORY) {
            viewModelScope.launch { reloadLibraryData() }
        }
        if (overlay == BrowserOverlay.SETTINGS) {
            refreshZtdmAvailability()
            viewModelScope.launch { reloadSitePermissions() }
        }
        _uiState.update { it.copy(overlay = overlay, addressBarEditing = false) }
    }

    fun startAddressEditing() {
        val currentUrl = _uiState.value.activeTab?.url.orEmpty()
        _uiState.update {
            it.copy(
                addressBarEditing = true,
                addressInput = if (UrlUtils.isHome(currentUrl)) "" else currentUrl
            )
        }
    }

    fun updateAddressInput(value: String) {
        _uiState.update { it.copy(addressInput = value) }
    }

    fun cancelAddressEditing() {
        _uiState.update { it.copy(addressBarEditing = false) }
    }

    fun submitAddress(rawInput: String) {
        val target = UrlUtils.resolveInput(rawInput, settings.value.searchEngine)
        navigateActiveTo(target)
        _uiState.update { it.copy(addressBarEditing = false, overlay = BrowserOverlay.NONE) }
    }

    fun navigateActiveTo(url: String) {
        val tab = _uiState.value.activeTab ?: return
        val normalized = if (UrlUtils.isHome(url)) UrlUtils.HOME_URL else url
        updateTab(tab.id) {
            it.copy(
                url = normalized,
                title = if (UrlUtils.isHome(normalized)) {
                    if (it.isIncognito) "Incognito tab" else "New tab"
                } else {
                    UrlUtils.displayHost(normalized)
                },
                errorMessage = null,
                isSecure = normalized.startsWith("https://"),
                lastActiveAt = System.currentTimeMillis()
            )
        }
        if (!UrlUtils.isHome(normalized)) {
            val wv = webViewPool.getExisting(tab.id)
            if (wv != null && wv.url != normalized) {
                wv.loadUrl(normalized)
            }
        } else {
            webViewPool.getExisting(tab.id)?.stopLoading()
            webViewPool.getExisting(tab.id)?.loadUrl("about:blank")
        }
        persistSession()
        refreshBookmarkFlag()
    }

    fun goHome() {
        navigateActiveTo(settings.value.homepageUrl.ifBlank { UrlUtils.HOME_URL })
    }

    fun goBack(): Boolean {
        val state = _uiState.value
        if (state.overlay != BrowserOverlay.NONE) {
            _uiState.update { it.copy(overlay = BrowserOverlay.NONE) }
            return true
        }
        if (state.findInPageVisible) {
            closeFindInPage()
            return true
        }
        if (state.addressBarEditing) {
            cancelAddressEditing()
            return true
        }
        val tab = state.activeTab ?: return false
        val wv = webViewPool.getExisting(tab.id)
        if (!UrlUtils.isHome(tab.url) && wv != null && wv.canGoBack()) {
            wv.goBack()
            return true
        }
        if (!UrlUtils.isHome(tab.url)) {
            navigateActiveTo(UrlUtils.HOME_URL)
            return true
        }
        return false
    }

    fun goForward() {
        val tab = _uiState.value.activeTab ?: return
        webViewPool.getExisting(tab.id)?.takeIf { it.canGoForward() }?.goForward()
    }

    fun reloadOrStop() {
        val tab = _uiState.value.activeTab ?: return
        if (UrlUtils.isHome(tab.url)) return
        val wv = webViewPool.getExisting(tab.id) ?: return
        if (tab.isLoading) {
            wv.stopLoading()
            updateTab(tab.id) { it.copy(isLoading = false, progress = 0) }
        } else {
            updateTab(tab.id) { it.copy(errorMessage = null) }
            wv.reload()
        }
    }

    fun toggleDesktopMode() {
        val tab = _uiState.value.activeTab ?: return
        val next = !tab.desktopMode
        updateTab(tab.id) { it.copy(desktopMode = next) }
        val wv = webViewPool.getExisting(tab.id)
        if (wv != null && !UrlUtils.isHome(tab.url)) {
            webViewPool.getOrCreate(tab.id, tab.isIncognito, next, settings.value)
            wv.reload()
        }
        _events.tryEmit(
            BrowserEvent.Message(if (next) "Desktop site enabled" else "Mobile site enabled")
        )
    }

    fun toggleBookmarkCurrentPage() {
        val tab = _uiState.value.activeTab ?: return
        if (UrlUtils.isHome(tab.url)) return
        viewModelScope.launch {
            if (db.isBookmarked(tab.url)) {
                db.deleteBookmarkByUrl(tab.url)
                _events.tryEmit(BrowserEvent.Message("Removed bookmark"))
            } else {
                db.upsertBookmark(tab.title, tab.url)
                _events.tryEmit(BrowserEvent.Message("Bookmark saved"))
            }
            reloadLibraryData()
            refreshBookmarkFlag()
        }
    }

    fun addOrEditBookmark(id: Long?, title: String, rawUrl: String) {
        val resolved = UrlUtils.resolveInput(rawUrl, settings.value.searchEngine)
        if (!UrlUtils.isSafeWebUrl(resolved)) {
            _events.tryEmit(BrowserEvent.Message("Enter a valid HTTP or HTTPS URL"))
            return
        }
        viewModelScope.launch {
            if (id == null) {
                db.upsertBookmark(title, resolved)
            } else {
                db.updateBookmark(id, title, resolved)
            }
            reloadLibraryData()
            refreshBookmarkFlag()
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            db.deleteBookmark(id)
            reloadLibraryData()
            refreshBookmarkFlag()
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            db.deleteHistoryItem(id)
            reloadLibraryData()
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            db.clearHistory()
            reloadLibraryData()
            _events.tryEmit(BrowserEvent.Message("Browsing history cleared"))
        }
    }

    fun clearCookiesAndSiteData() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        _events.tryEmit(BrowserEvent.Message("Cookies and site storage cleared"))
    }

    fun clearCache() {
        val tab = _uiState.value.activeTab
        if (tab != null) {
            webViewPool.getExisting(tab.id)?.clearCache(true)
        }
        _events.tryEmit(BrowserEvent.Message("WebView cache cleared"))
    }

    fun addShortcut(title: String, rawUrl: String) {
        val resolved = UrlUtils.resolveInput(rawUrl, settings.value.searchEngine)
        if (!UrlUtils.isSafeWebUrl(resolved)) {
            _events.tryEmit(BrowserEvent.Message("Enter a valid website address"))
            return
        }
        viewModelScope.launch {
            db.addShortcut(title, resolved)
            reloadLibraryData()
        }
    }

    fun deleteShortcut(id: Long) {
        viewModelScope.launch {
            db.deleteShortcut(id)
            reloadLibraryData()
        }
    }

    fun deleteSitePermission(id: Long) {
        viewModelScope.launch {
            db.deleteSitePermission(id)
            reloadSitePermissions()
        }
    }

    fun clearAllSitePermissions() {
        viewModelScope.launch {
            db.clearSitePermissions()
            reloadSitePermissions()
            _events.tryEmit(BrowserEvent.Message("Site permissions reset"))
        }
    }

    fun shareCurrentPage() {
        val tab = _uiState.value.activeTab ?: return
        if (UrlUtils.isHome(tab.url)) return
        _events.tryEmit(BrowserEvent.SharePage(tab.title, tab.url))
    }

    fun openFindInPage() {
        _uiState.update {
            it.copy(findInPageVisible = true, findQuery = "", findActiveOrdinal = 0, findTotalMatches = 0)
        }
    }

    fun updateFindQuery(query: String) {
        _uiState.update { it.copy(findQuery = query) }
        val tab = _uiState.value.activeTab ?: return
        val wv = webViewPool.getExisting(tab.id) ?: return
        if (query.isBlank()) {
            wv.clearMatches()
            _uiState.update { it.copy(findActiveOrdinal = 0, findTotalMatches = 0) }
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(forward: Boolean) {
        val tab = _uiState.value.activeTab ?: return
        webViewPool.getExisting(tab.id)?.findNext(forward)
    }

    fun closeFindInPage() {
        val tab = _uiState.value.activeTab
        if (tab != null) {
            webViewPool.getExisting(tab.id)?.clearMatches()
        }
        _uiState.update {
            it.copy(findInPageVisible = false, findQuery = "", findActiveOrdinal = 0, findTotalMatches = 0)
        }
    }

    fun toggleSiteInfo(visible: Boolean) {
        _uiState.update { it.copy(siteInfoVisible = visible) }
    }

    fun dismissSslWarning(proceed: Boolean) {
        val pending = _uiState.value.pendingSslWarning ?: return
        if (proceed) pending.handler.proceed() else pending.handler.cancel()
        _uiState.update { it.copy(pendingSslWarning = null) }
    }

    fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        settingsStore.update(transform)
        val desktopMap = _uiState.value.tabs.associate { it.id to it.desktopMode }
        webViewPool.applySettingsToAll(settings.value, desktopMap, _uiState.value.isDarkModeActive)
    }

    fun handleDownloadRequest(request: DownloadRequest) {
        refreshZtdmAvailability()
        val ztdmReady = _uiState.value.ztdmInstalled
        when (settings.value.downloadMode) {
            DownloadMode.PREFER_ZTDM -> {
                if (ztdmReady) {
                    sendDownloadToZtdm(request)
                } else {
                    downloadInternally(request)
                }
            }
            DownloadMode.INTERNAL_ONLY -> downloadInternally(request)
            DownloadMode.ASK -> {
                _uiState.update { it.copy(pendingDownload = request) }
            }
        }
    }

    fun dismissDownloadPrompt() {
        _uiState.update { it.copy(pendingDownload = null) }
    }

    fun sendDownloadToZtdm(request: DownloadRequest) {
        _uiState.update { it.copy(pendingDownload = null) }
        val result = ZtdmBridge.sendToZtdm(app, request)
        result.onSuccess {
            _events.tryEmit(BrowserEvent.Message("Sent ${request.suggestedFilename} to ZTDM"))
        }.onFailure { err ->
            _events.tryEmit(BrowserEvent.Message(err.message ?: "Could not open ZTDM; using built-in downloader"))
            downloadInternally(request)
        }
    }

    fun downloadInternally(request: DownloadRequest) {
        _uiState.update { it.copy(pendingDownload = null) }
        val result = FallbackDownloader.enqueue(app, request)
        result.onSuccess {
            _events.tryEmit(BrowserEvent.Message("Downloading ${request.suggestedFilename}"))
        }.onFailure { err ->
            _events.tryEmit(BrowserEvent.Message(err.message ?: "Download failed to start"))
        }
    }

    private fun captureTabThumbnail(tabId: String) {
        val bitmap = webViewPool.captureThumbnail(tabId) ?: return
        updateTab(tabId) { it.copy(thumbnail = bitmap) }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _uiState.update { state ->
            state.copy(tabs = state.tabs.map { if (it.id == tabId) transform(it) else it })
        }
    }

    private fun refreshBookmarkFlag() {
        val url = _uiState.value.activeTab?.url.orEmpty()
        if (UrlUtils.isHome(url)) {
            _uiState.update { it.copy(currentPageBookmarked = false) }
            return
        }
        viewModelScope.launch {
            val marked = db.isBookmarked(url)
            _uiState.update { it.copy(currentPageBookmarked = marked) }
        }
    }

    private suspend fun reloadLibraryData() {
        val bookmarks = db.getBookmarks()
        val history = db.getHistory()
        val recent = db.getRecentDistinctSites(6)
        val shortcuts = db.getShortcuts()
        _uiState.update {
            it.copy(
                bookmarks = bookmarks,
                history = history,
                recentSites = recent,
                shortcuts = shortcuts
            )
        }
    }

    private suspend fun reloadSitePermissions() {
        val perms = db.getSitePermissions()
        _uiState.update { it.copy(sitePermissions = perms) }
    }

    private fun persistSession() {
        val state = _uiState.value
        if (!settings.value.restoreTabsOnLaunch) return
        viewModelScope.launch {
            db.saveTabs(state.tabs, state.activeTabId)
        }
    }

    fun onAppStopping() {
        if (settings.value.clearHistoryOnExit) {
            viewModelScope.launch {
                db.clearHistory()
            }
        }
        persistSession()
    }

    override fun onCleared() {
        super.onCleared()
        webViewPool.clearAll()
    }
}
