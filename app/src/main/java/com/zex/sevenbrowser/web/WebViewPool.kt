package com.zex.sevenbrowser.web

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.net.http.SslError
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.zex.sevenbrowser.data.BrowserSettings
import com.zex.sevenbrowser.data.DownloadRequest
import com.zex.sevenbrowser.data.UrlUtils

class WebViewPool(
    private val context: Context,
    private val maxLiveViews: Int = 6,
    private val callbacks: Callbacks
) {
    interface Callbacks {
        fun onPageStarted(tabId: String, url: String)
        fun onPageFinished(tabId: String, url: String, title: String, canBack: Boolean, canForward: Boolean)
        fun onProgressChanged(tabId: String, progress: Int)
        fun onTitleChanged(tabId: String, title: String)
        fun onPageError(tabId: String, url: String, message: String)
        fun onDownloadRequested(tabId: String, request: DownloadRequest)
        fun onExternalSchemeRequested(url: String): Boolean
        fun onOpenPopupTab(url: String, incognito: Boolean)
        fun onShowFileChooser(callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams): Boolean
        fun onPermissionRequest(tabId: String, origin: String, request: PermissionRequest)
        fun onGeolocationRequest(tabId: String, origin: String, callback: GeolocationPermissions.Callback)
        fun onFindMatchesChanged(tabId: String, activeOrdinal: Int, totalMatches: Int)
        fun onSslWarning(tabId: String, origin: String, handler: SslErrorHandler)
    }

    private data class Entry(
        val webView: WebView,
        val isIncognito: Boolean,
        var lastUsed: Long = System.currentTimeMillis()
    )

    private val entries = LinkedHashMap<String, Entry>(maxLiveViews, 0.75f, true)
    private var defaultMobileUserAgent: String? = null

    fun getOrCreate(
        tabId: String,
        isIncognito: Boolean,
        desktopMode: Boolean,
        settings: BrowserSettings
    ): WebView {
        val existing = entries[tabId]
        if (existing != null) {
            existing.lastUsed = System.currentTimeMillis()
            applySettings(existing.webView, isIncognito, desktopMode, settings)
            return existing.webView
        }

        evictIfNeeded(protectTabId = tabId)

        val webView = createConfiguredWebView(tabId, isIncognito, desktopMode, settings)
        entries[tabId] = Entry(webView, isIncognito)
        return webView
    }

    fun getExisting(tabId: String): WebView? = entries[tabId]?.webView

    fun applySettingsToAll(
        settings: BrowserSettings,
        desktopFlags: Map<String, Boolean>,
        darkModeActive: Boolean
    ) {
        entries.forEach { (tabId, entry) ->
            applySettings(entry.webView, entry.isIncognito, desktopFlags[tabId] == true, settings)
            applyForceDark(entry.webView, darkModeActive)
        }
    }

    fun applyForceDark(webView: WebView, darkModeActive: Boolean) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, darkModeActive)
        }
    }

    fun captureThumbnail(tabId: String): Bitmap? {
        val wv = entries[tabId]?.webView ?: return null
        if (wv.width <= 0 || wv.height <= 0) return null
        return runCatching {
            val scale = 280f / wv.width.coerceAtLeast(1)
            val targetW = 280
            val targetH = (wv.height * scale).toInt().coerceIn(160, 420)
            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565)
            val canvas = Canvas(bitmap)
            canvas.scale(targetW.toFloat() / wv.width, targetH.toFloat() / wv.height)
            wv.draw(canvas)
            bitmap
        }.getOrNull()
    }

    fun remove(tabId: String) {
        val removed = entries.remove(tabId) ?: return
        destroyWebView(removed.webView)
    }

    fun clearAll() {
        entries.values.forEach { destroyWebView(it.webView) }
        entries.clear()
    }

    private fun evictIfNeeded(protectTabId: String) {
        while (entries.size >= maxLiveViews) {
            val candidateKey = entries.entries.firstOrNull { it.key != protectTabId }?.key ?: break
            val removed = entries.remove(candidateKey)
            if (removed != null) {
                destroyWebView(removed.webView)
            }
        }
    }

    private fun destroyWebView(webView: WebView) {
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.loadUrl("about:blank")
        webView.clearHistory()
        webView.removeAllViews()
        webView.destroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(
        tabId: String,
        isIncognito: Boolean,
        desktopMode: Boolean,
        settings: BrowserSettings
    ): WebView {
        val webView = WebView(context)
        if (defaultMobileUserAgent == null) {
            defaultMobileUserAgent = webView.settings.userAgentString
        }
        webView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        applySettings(webView, isIncognito, desktopMode, settings)

        webView.setFindListener { activeOrdinal, numberOfMatches, _ ->
            callbacks.onFindMatchesChanged(tabId, activeOrdinal, numberOfMatches)
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
            if (UrlUtils.isSafeWebUrl(url)) {
                val guessed = URLUtil.guessFileName(url, contentDisposition, mimetype)
                callbacks.onDownloadRequested(
                    tabId,
                    DownloadRequest(
                        url = url,
                        suggestedFilename = guessed,
                        mimeType = mimetype ?: "application/octet-stream",
                        contentLength = contentLength,
                        userAgent = userAgent ?: "",
                        referer = webView.url?.takeIf { UrlUtils.isSafeWebUrl(it) }
                    )
                )
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                val rawUrl = uri.toString()
                if (UrlUtils.isBlockedScheme(rawUrl)) return true
                if (UrlUtils.isSafeWebUrl(rawUrl)) return false
                if (UrlUtils.isExternalAllowedScheme(rawUrl)) {
                    return callbacks.onExternalSchemeRequested(rawUrl)
                }
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (!url.isNullOrBlank()) {
                    callbacks.onPageStarted(tabId, url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (view != null && !url.isNullOrBlank()) {
                    callbacks.onPageFinished(
                        tabId = tabId,
                        url = url,
                        title = view.title?.takeIf { it.isNotBlank() } ?: UrlUtils.displayHost(url),
                        canBack = view.canGoBack(),
                        canForward = view.canGoForward()
                    )
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    val url = request.url?.toString().orEmpty()
                    val reason = error?.description?.toString()?.takeIf { it.isNotBlank() }
                        ?: "Unable to load this page."
                    callbacks.onPageError(tabId, url, reason)
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                if (handler == null) return
                val origin = error?.url?.let { UrlUtils.originFor(it) } ?: "this site"
                callbacks.onSslWarning(tabId, origin, handler)
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                callbacks.onProgressChanged(tabId, newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    callbacks.onTitleChanged(tabId, title)
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null || fileChooserParams == null) return false
                return callbacks.onShowFileChooser(filePathCallback, fileChooserParams)
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                val origin = request.origin?.toString()?.let { UrlUtils.originFor(it) } ?: return
                callbacks.onPermissionRequest(tabId, origin, request)
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                if (origin.isNullOrBlank() || callback == null) return
                callbacks.onGeolocationRequest(tabId, UrlUtils.originFor(origin), callback)
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                if (!isUserGesture) return false
                val hit = view?.hitTestResult
                val targetUrl = hit?.extra
                if (!targetUrl.isNullOrBlank() && UrlUtils.isSafeWebUrl(targetUrl)) {
                    callbacks.onOpenPopupTab(targetUrl, isIncognito)
                    return true
                }
                return false
            }
        }

        return webView
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applySettings(
        webView: WebView,
        isIncognito: Boolean,
        desktopMode: Boolean,
        settings: BrowserSettings
    ) {
        webView.settings.apply {
            javaScriptEnabled = settings.javaScriptEnabled
            domStorageEnabled = !isIncognito
            allowFileAccess = false
            allowContentAccess = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(true)
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            loadWithOverviewMode = true
            useWideViewPort = true
            textZoom = settings.textZoomPercent.coerceIn(75, 175)
            cacheMode = if (isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            safeBrowsingEnabled = settings.safeBrowsingEnabled
            userAgentString = if (desktopMode) {
                DESKTOP_USER_AGENT
            } else {
                defaultMobileUserAgent ?: userAgentString
            }
        }
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(if (isIncognito) false else settings.cookiesEnabled)
        cookieManager.setAcceptThirdPartyCookies(
            webView,
            !isIncognito && settings.cookiesEnabled && !settings.blockThirdPartyCookies
        )
    }

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"
    }
}
