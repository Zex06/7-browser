package com.zex.sevenbrowser

import com.zex.sevenbrowser.data.SearchEngine
import com.zex.sevenbrowser.data.UrlUtils
import com.zex.sevenbrowser.download.FallbackDownloader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun resolvesDirectDomainToHttps() {
        assertEquals("https://example.com", UrlUtils.resolveInput("example.com", SearchEngine.GOOGLE))
        assertEquals("https://github.com/zex06", UrlUtils.resolveInput("github.com/zex06", SearchEngine.BING))
    }

    @Test
    fun resolvesLocalhostToHttp() {
        assertEquals("http://localhost:8080/test", UrlUtils.resolveInput("localhost:8080/test", SearchEngine.GOOGLE))
    }

    @Test
    fun resolvesPlainTextToSearchQuery() {
        val result = UrlUtils.resolveInput("android kotlin compose", SearchEngine.DUCKDUCKGO)
        assertEquals("https://duckduckgo.com/?q=android+kotlin+compose", result)
    }

    @Test
    fun blocksDangerousSchemesFromOmnibox() {
        val jsResult = UrlUtils.resolveInput("javascript:alert(1)", SearchEngine.GOOGLE)
        assertTrue(jsResult.startsWith("https://www.google.com/search?q="))
        assertTrue(UrlUtils.isBlockedScheme("javascript:alert(1)"))
        assertTrue(UrlUtils.isBlockedScheme("file:///etc/passwd"))
        assertFalse(UrlUtils.isSafeWebUrl("file:///etc/passwd"))
        assertFalse(UrlUtils.isSafeWebUrl("data:text/html,hi"))
    }

    @Test
    fun allowsExternalAppSchemes() {
        assertTrue(UrlUtils.isExternalAllowedScheme("mailto:test@example.com"))
        assertTrue(UrlUtils.isExternalAllowedScheme("tel:+6281234567"))
        assertFalse(UrlUtils.isExternalAllowedScheme("javascript:void(0)"))
    }

    @Test
    fun extractsFirstHttpUrlFromSharedText() {
        val text = "Check this file https://example.com/archive.zip."
        assertEquals("https://example.com/archive.zip", UrlUtils.extractFirstHttpUrl(text))
        assertNull(UrlUtils.extractFirstHttpUrl("no links here"))
    }

    @Test
    fun sanitizesDownloadFilenames() {
        assertEquals("report_final.pdf", FallbackDownloader.sanitizeFilename("report/final.pdf"))
        assertTrue(FallbackDownloader.sanitizeFilename("...").startsWith("download_"))
    }

    @Test
    fun formatsDisplayHostAndOrigin() {
        assertEquals("github.com", UrlUtils.displayHost("https://www.github.com/Zex06"))
        assertEquals("https://example.com:8443", UrlUtils.originFor("https://example.com:8443/a/b"))
        assertEquals("7 Browser", UrlUtils.displayHost(UrlUtils.HOME_URL))
    }
}
