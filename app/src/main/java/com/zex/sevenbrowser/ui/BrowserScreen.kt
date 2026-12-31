package com.zex.sevenbrowser.ui

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.zex.sevenbrowser.data.BrowserSettings
import com.zex.sevenbrowser.data.BrowserTab
import com.zex.sevenbrowser.data.DownloadRequest
import com.zex.sevenbrowser.data.UrlUtils
import com.zex.sevenbrowser.ui.components.BrowserIcons

@Composable
fun BrowserScreen(
    uiState: BrowserUiState,
    settings: BrowserSettings,
    snackbarHostState: SnackbarHostState,
    viewModel: BrowserViewModel
) {
    val activeTab = uiState.activeTab

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        when (uiState.overlay) {
            BrowserOverlay.TABS -> {
                TabSwitcherScreen(
                    tabs = uiState.tabs,
                    activeTabId = uiState.activeTabId,
                    initialIncognitoGroup = activeTab?.isIncognito == true,
                    onSelectTab = viewModel::selectTab,
                    onCloseTab = viewModel::closeTab,
                    onNewTab = { incog -> viewModel.createTab(incognito = incog, select = true) },
                    onCloseAll = viewModel::closeAllTabs,
                    onDismiss = { viewModel.setOverlay(BrowserOverlay.NONE) }
                )
            }
            BrowserOverlay.BOOKMARKS -> {
                BookmarksScreen(
                    bookmarks = uiState.bookmarks,
                    onOpenUrl = { url ->
                        viewModel.navigateActiveTo(url)
                        viewModel.setOverlay(BrowserOverlay.NONE)
                    },
                    onSaveBookmark = viewModel::addOrEditBookmark,
                    onDeleteBookmark = viewModel::deleteBookmark,
                    onBack = { viewModel.setOverlay(BrowserOverlay.NONE) }
                )
            }
            BrowserOverlay.HISTORY -> {
                HistoryScreen(
                    history = uiState.history,
                    onOpenUrl = { url ->
                        viewModel.navigateActiveTo(url)
                        viewModel.setOverlay(BrowserOverlay.NONE)
                    },
                    onDeleteItem = viewModel::deleteHistoryItem,
                    onClearAll = viewModel::clearHistory,
                    onBack = { viewModel.setOverlay(BrowserOverlay.NONE) }
                )
            }
            BrowserOverlay.SETTINGS -> {
                SettingsScreen(
                    settings = settings,
                    ztdmInstalled = uiState.ztdmInstalled,
                    sitePermissions = uiState.sitePermissions,
                    onUpdateSettings = viewModel::updateSettings,
                    onClearHistory = viewModel::clearHistory,
                    onClearCookies = viewModel::clearCookiesAndSiteData,
                    onClearCache = viewModel::clearCache,
                    onDeletePermission = viewModel::deleteSitePermission,
                    onClearPermissions = viewModel::clearAllSitePermissions,
                    onBack = { viewModel.setOverlay(BrowserOverlay.NONE) }
                )
            }
            BrowserOverlay.NONE -> {
                if (activeTab != null) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isCompactWidth = maxWidth < 600.dp
                        MainBrowserContent(
                            tab = activeTab,
                            tabCount = if (activeTab.isIncognito) uiState.incognitoTabCount else uiState.normalTabCount,
                            uiState = uiState,
                            settings = settings,
                            isCompactWidth = isCompactWidth,
                            viewModel = viewModel
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 64.dp, start = 16.dp, end = 16.dp)
        )
    }

    // Download handler chooser offering ZTDM when installed or built-in fallback.
    uiState.pendingDownload?.let { request ->
        DownloadChooserDialog(
            request = request,
            ztdmInstalled = uiState.ztdmInstalled,
            onSendToZtdm = { viewModel.sendDownloadToZtdm(request) },
            onDownloadInternal = { viewModel.downloadInternally(request) },
            onDismiss = viewModel::dismissDownloadPrompt
        )
    }

    uiState.pendingPermission?.let { pending ->
        AlertDialog(
            onDismissRequest = { pending.onDecision(false) },
            title = { Text("Site permission request") },
            text = {
                Text("${pending.origin} wants to use your ${pending.permissionLabel.lowercase()}.")
            },
            confirmButton = {
                TextButton(onClick = { pending.onDecision(true) }) {
                    Text("Allow")
                }
            },
            dismissButton = {
                TextButton(onClick = { pending.onDecision(false) }) {
                    Text("Block")
                }
            }
        )
    }

    uiState.pendingSslWarning?.let { ssl ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissSslWarning(false) },
            title = { Text("Connection is not private") },
            text = {
                Text(
                    "The security certificate for ${ssl.origin} could not be verified. Returning to safety is recommended."
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissSslWarning(false) }) {
                    Text("Back to safety")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissSslWarning(true) }) {
                    Text("Continue anyway", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    if (uiState.siteInfoVisible && activeTab != null) {
        SiteInfoDialog(
            tab = activeTab,
            onDismiss = { viewModel.toggleSiteInfo(false) },
            onOpenPermissions = {
                viewModel.toggleSiteInfo(false)
                viewModel.setOverlay(BrowserOverlay.SETTINGS)
            }
        )
    }
}

@Composable
private fun MainBrowserContent(
    tab: BrowserTab,
    tabCount: Int,
    uiState: BrowserUiState,
    settings: BrowserSettings,
    isCompactWidth: Boolean,
    viewModel: BrowserViewModel
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top address bar (with inline nav controls on wide screens).
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isCompactWidth && !uiState.addressBarEditing) {
                        IconButton(
                            onClick = { viewModel.goBack() },
                            enabled = !UrlUtils.isHome(tab.url)
                        ) {
                            Icon(
                                imageVector = BrowserIcons.ArrowBack,
                                contentDescription = "Back",
                                tint = if (!UrlUtils.isHome(tab.url)) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                }
                            )
                        }
                        IconButton(
                            onClick = { viewModel.goForward() },
                            enabled = tab.canGoForward
                        ) {
                            Icon(
                                imageVector = BrowserIcons.ArrowForward,
                                contentDescription = "Forward",
                                tint = if (tab.canGoForward) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                }
                            )
                        }
                    }

                    if (!uiState.addressBarEditing) {
                        IconButton(onClick = viewModel::goHome) {
                            Icon(
                                imageVector = BrowserIcons.Home,
                                contentDescription = "Home",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    OmniboxBar(
                        tab = tab,
                        isEditing = uiState.addressBarEditing,
                        inputText = uiState.addressInput,
                        onStartEdit = viewModel::startAddressEditing,
                        onInputChange = viewModel::updateAddressInput,
                        onSubmit = viewModel::submitAddress,
                        onCancelEdit = viewModel::cancelAddressEditing,
                        onReloadOrStop = viewModel::reloadOrStop,
                        onSiteInfoClick = { viewModel.toggleSiteInfo(true) },
                        modifier = Modifier.weight(1f)
                    )

                    if (!uiState.addressBarEditing) {
                        if (!isCompactWidth) {
                            IconButton(
                                onClick = { viewModel.createTab(incognito = tab.isIncognito, select = true) }
                            ) {
                                Icon(
                                    imageVector = BrowserIcons.Plus,
                                    contentDescription = "New tab",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        TabCounterButton(
                            count = tabCount,
                            isIncognito = tab.isIncognito,
                            onClick = viewModel::openTabSwitcher
                        )

                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = BrowserIcons.MoreVert,
                                    contentDescription = "More options",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            BrowserOverflowMenu(
                                expanded = menuExpanded,
                                tab = tab,
                                isBookmarked = uiState.currentPageBookmarked,
                                onDismiss = { menuExpanded = false },
                                onNewTab = { viewModel.createTab(incognito = false, select = true) },
                                onNewIncognitoTab = { viewModel.createTab(incognito = true, select = true) },
                                onToggleBookmark = viewModel::toggleBookmarkCurrentPage,
                                onOpenBookmarks = { viewModel.setOverlay(BrowserOverlay.BOOKMARKS) },
                                onOpenHistory = { viewModel.setOverlay(BrowserOverlay.HISTORY) },
                                onToggleDesktop = viewModel::toggleDesktopMode,
                                onFindInPage = viewModel::openFindInPage,
                                onShare = viewModel::shareCurrentPage,
                                onReload = viewModel::reloadOrStop,
                                onOpenSettings = { viewModel.setOverlay(BrowserOverlay.SETTINGS) }
                            )
                        }
                    } else {
                        TextButton(onClick = viewModel::cancelAddressEditing) {
                            Text("Cancel")
                        }
                    }
                }

                if (tab.isLoading && !UrlUtils.isHome(tab.url)) {
                    LinearProgressIndicator(
                        progress = { (tab.progress / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                } else {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }

        // Find-in-page bar when active.
        if (uiState.findInPageVisible) {
            FindInPageBar(
                query = uiState.findQuery,
                activeOrdinal = uiState.findActiveOrdinal,
                totalMatches = uiState.findTotalMatches,
                onQueryChange = viewModel::updateFindQuery,
                onPrev = { viewModel.findNext(false) },
                onNext = { viewModel.findNext(true) },
                onClose = viewModel::closeFindInPage
            )
        }

        // Main viewport.
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                UrlUtils.isHome(tab.url) -> {
                    HomeView(
                        isIncognito = tab.isIncognito,
                        searchEngine = settings.searchEngine,
                        shortcuts = uiState.shortcuts,
                        recentSites = uiState.recentSites,
                        bookmarks = uiState.bookmarks,
                        onSearchSubmit = viewModel::submitAddress,
                        onOpenUrl = viewModel::navigateActiveTo,
                        onAddShortcut = viewModel::addShortcut,
                        onDeleteShortcut = viewModel::deleteShortcut,
                        onOpenBookmarks = { viewModel.setOverlay(BrowserOverlay.BOOKMARKS) }
                    )
                }
                tab.errorMessage != null -> {
                    PageErrorView(
                        url = tab.url,
                        reason = tab.errorMessage,
                        onRetry = viewModel::reloadOrStop,
                        onGoHome = viewModel::goHome
                    )
                }
                else -> {
                    key(tab.id) {
                        val webView = remember(tab.id) { viewModel.getOrCreateActiveWebView(tab) }
                        LaunchedEffect(tab.url) {
                            if (webView.url != tab.url && UrlUtils.isSafeWebUrl(tab.url)) {
                                webView.loadUrl(tab.url)
                            }
                        }
                        AndroidView(
                            factory = {
                                (webView.parent as? ViewGroup)?.removeView(webView)
                                webView
                            },
                            update = { view ->
                                if (view.url.isNullOrBlank() && UrlUtils.isSafeWebUrl(tab.url)) {
                                    view.loadUrl(tab.url)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Compact phone bottom navigation bar for comfortable one-handed use.
        if (isCompactWidth && !uiState.addressBarEditing) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.goBack() },
                            enabled = !UrlUtils.isHome(tab.url)
                        ) {
                            Icon(
                                imageVector = BrowserIcons.ArrowBack,
                                contentDescription = "Back",
                                tint = if (!UrlUtils.isHome(tab.url)) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                }
                            )
                        }
                        IconButton(
                            onClick = { viewModel.goForward() },
                            enabled = tab.canGoForward
                        ) {
                            Icon(
                                imageVector = BrowserIcons.ArrowForward,
                                contentDescription = "Forward",
                                tint = if (tab.canGoForward) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                }
                            )
                        }
                        IconButton(
                            onClick = { viewModel.createTab(incognito = tab.isIncognito, select = true) }
                        ) {
                            Icon(
                                imageVector = BrowserIcons.Plus,
                                contentDescription = "New tab",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { viewModel.setOverlay(BrowserOverlay.BOOKMARKS) }
                        ) {
                            Icon(
                                imageVector = if (uiState.currentPageBookmarked) {
                                    BrowserIcons.BookmarkFilled
                                } else {
                                    BrowserIcons.BookmarkOutline
                                },
                                contentDescription = "Bookmarks",
                                tint = if (uiState.currentPageBookmarked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        IconButton(
                            onClick = viewModel::shareCurrentPage,
                            enabled = !UrlUtils.isHome(tab.url)
                        ) {
                            Icon(
                                imageVector = BrowserIcons.Share,
                                contentDescription = "Share page",
                                tint = if (!UrlUtils.isHome(tab.url)) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OmniboxBar(
    tab: BrowserTab,
    isEditing: Boolean,
    inputText: String,
    onStartEdit: () -> Unit,
    onInputChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onCancelEdit: () -> Unit,
    onReloadOrStop: () -> Unit,
    onSiteInfoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isEditing) {
        if (isEditing) focusRequester.requestFocus()
    }

    val barShape = RoundedCornerShape(22.dp)
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(barShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = if (isEditing) 1.5.dp else 1.dp,
                color = if (isEditing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = barShape
            )
            .padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!isEditing) {
            if (UrlUtils.isHome(tab.url)) {
                Icon(
                    imageVector = if (tab.isIncognito) BrowserIcons.Incognito else BrowserIcons.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp).size(16.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onSiteInfoClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (tab.isSecure) BrowserIcons.Lock else BrowserIcons.Warning,
                        contentDescription = if (tab.isSecure) "Secure connection details" else "Connection warning",
                        tint = if (tab.isSecure) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onStartEdit)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = if (UrlUtils.isHome(tab.url)) {
                        "Search or type URL"
                    } else {
                        UrlUtils.displayHost(tab.url)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (UrlUtils.isHome(tab.url)) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!UrlUtils.isHome(tab.url)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onReloadOrStop),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (tab.isLoading) BrowserIcons.Close else BrowserIcons.Reload,
                        contentDescription = if (tab.isLoading) "Stop loading" else "Reload page",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Spacer(Modifier.width(6.dp))
            BasicTextField(
                value = inputText,
                onValueChange = onInputChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Go,
                    keyboardType = KeyboardType.Uri
                ),
                keyboardActions = KeyboardActions(
                    onGo = {
                        if (inputText.isNotBlank()) onSubmit(inputText) else onCancelEdit()
                    }
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = "Search or type web address",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        inner()
                    }
                }
            )
            if (inputText.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onInputChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = BrowserIcons.Close,
                        contentDescription = "Clear address bar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TabCounterButton(
    count: Int,
    isIncognito: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .border(
                    width = 1.8.dp,
                    color = if (isIncognito) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    shape = RoundedCornerShape(6.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (count > 99) "99" else count.toString(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isIncognito) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
private fun BrowserOverflowMenu(
    expanded: Boolean,
    tab: BrowserTab,
    isBookmarked: Boolean,
    onDismiss: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onToggleDesktop: () -> Unit,
    onFindInPage: () -> Unit,
    onShare: () -> Unit,
    onReload: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val onHome = UrlUtils.isHome(tab.url)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        DropdownMenuItem(
            text = { Text("New tab") },
            leadingIcon = { Icon(BrowserIcons.Plus, null, Modifier.size(18.dp)) },
            onClick = { onDismiss(); onNewTab() }
        )
        DropdownMenuItem(
            text = { Text("New incognito tab") },
            leadingIcon = { Icon(BrowserIcons.Incognito, null, Modifier.size(18.dp)) },
            onClick = { onDismiss(); onNewIncognitoTab() }
        )
        HorizontalDivider()
        if (!onHome) {
            DropdownMenuItem(
                text = { Text(if (isBookmarked) "Remove bookmark" else "Bookmark page") },
                leadingIcon = {
                    Icon(
                        if (isBookmarked) BrowserIcons.BookmarkFilled else BrowserIcons.BookmarkOutline,
                        null,
                        Modifier.size(18.dp)
                    )
                },
                onClick = { onDismiss(); onToggleBookmark() }
            )
            DropdownMenuItem(
                text = { Text("Reload") },
                leadingIcon = { Icon(BrowserIcons.Reload, null, Modifier.size(18.dp)) },
                onClick = { onDismiss(); onReload() }
            )
            DropdownMenuItem(
                text = { Text(if (tab.desktopMode) "Mobile site" else "Desktop site") },
                leadingIcon = { Icon(BrowserIcons.Desktop, null, Modifier.size(18.dp)) },
                onClick = { onDismiss(); onToggleDesktop() }
            )
            DropdownMenuItem(
                text = { Text("Find in page") },
                leadingIcon = { Icon(BrowserIcons.Search, null, Modifier.size(18.dp)) },
                onClick = { onDismiss(); onFindInPage() }
            )
            DropdownMenuItem(
                text = { Text("Share") },
                leadingIcon = { Icon(BrowserIcons.Share, null, Modifier.size(18.dp)) },
                onClick = { onDismiss(); onShare() }
            )
            HorizontalDivider()
        }
        DropdownMenuItem(
            text = { Text("Bookmarks") },
            leadingIcon = { Icon(BrowserIcons.BookmarkOutline, null, Modifier.size(18.dp)) },
            onClick = { onDismiss(); onOpenBookmarks() }
        )
        DropdownMenuItem(
            text = { Text("History") },
            leadingIcon = { Icon(BrowserIcons.History, null, Modifier.size(18.dp)) },
            onClick = { onDismiss(); onOpenHistory() }
        )
        DropdownMenuItem(
            text = { Text("Settings") },
            leadingIcon = { Icon(BrowserIcons.Settings, null, Modifier.size(18.dp)) },
            onClick = { onDismiss(); onOpenSettings() }
        )
    }
}

@Composable
private fun FindInPageBar(
    query: String,
    activeOrdinal: Int,
    totalMatches: Int,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) {
                            Text(
                                text = "Find in page",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        inner()
                    }
                }
            )
            if (query.isNotEmpty()) {
                Text(
                    text = if (totalMatches == 0) "0/0" else "${activeOrdinal + 1}/$totalMatches",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
            IconButton(onClick = onPrev, enabled = totalMatches > 0) {
                Icon(BrowserIcons.ChevronUp, "Previous match", Modifier.size(18.dp))
            }
            IconButton(onClick = onNext, enabled = totalMatches > 0) {
                Icon(BrowserIcons.ChevronDown, "Next match", Modifier.size(18.dp))
            }
            IconButton(onClick = onClose) {
                Icon(BrowserIcons.Close, "Close find in page", Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun PageErrorView(
    url: String,
    reason: String,
    onRetry: () -> Unit,
    onGoHome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = BrowserIcons.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "This page could not load",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = UrlUtils.displayHost(url),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onGoHome) {
                    Text("Start page")
                }
                Button(onClick = onRetry) {
                    Text("Reload")
                }
            }
        }
    }
}

@Composable
private fun DownloadChooserDialog(
    request: DownloadRequest,
    ztdmInstalled: Boolean,
    onSendToZtdm: () -> Unit,
    onDownloadInternal: () -> Unit,
    onDismiss: () -> Unit
) {
    val sizeLabel = if (request.contentLength > 0) {
        val mb = request.contentLength / (1024.0 * 1024.0)
        if (mb >= 1.0) String.format("%.1f MB", mb) else "${request.contentLength / 1024} KB"
    } else {
        "Unknown size"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Download file") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = request.suggestedFilename,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${UrlUtils.displayHost(request.url)} · $sizeLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!ztdmInstalled) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "ZTDM is not installed. 7 Browser will use the built-in Android download manager.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (ztdmInstalled) {
                TextButton(onClick = onSendToZtdm) {
                    Text("Download with ZTDM")
                }
            } else {
                TextButton(onClick = onDownloadInternal) {
                    Text("Download")
                }
            }
        },
        dismissButton = {
            Row {
                if (ztdmInstalled) {
                    TextButton(onClick = onDownloadInternal) {
                        Text("Built-in")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
private fun SiteInfoDialog(
    tab: BrowserTab,
    onDismiss: () -> Unit,
    onOpenPermissions: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (tab.isSecure) "Connection is secure" else "Connection is not secure")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = UrlUtils.originFor(tab.url),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (tab.isSecure) {
                        "Information sent to and from this site is encrypted over HTTPS."
                    } else {
                        "This page uses unencrypted HTTP. Avoid entering passwords or payment details."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenPermissions) {
                Text("Site settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
