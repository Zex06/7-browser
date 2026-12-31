package com.zex.sevenbrowser.data

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object UrlUtils {
    const val HOME_URL = "seven://home"

    private val allowedWebSchemes = setOf("http", "https")
    private val blockedSchemes = setOf("file", "javascript", "data", "content", "vbscript")
    private val domainPattern = Regex(
        pattern = "^(([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}|localhost|(\\d{1,3}\\.){3}\\d{1,3})(:\\d{1,5})?(/.*)?$"
    )

    fun isHome(url: String?): Boolean =
        url.isNullOrBlank() || url == HOME_URL || url == "about:blank"

    fun resolveInput(rawInput: String, searchEngine: SearchEngine): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return HOME_URL
        if (trimmed == HOME_URL) return HOME_URL

        val lower = trimmed.lowercase(Locale.US)
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return trimmed
        }

        // Reject scriptable or local-file schemes entered in the omnibox.
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx > 0) {
            val scheme = lower.substring(0, colonIdx)
            if (scheme in blockedSchemes) {
                return searchEngine.searchUrlPrefix + encodeQuery(trimmed)
            }
        }

        val hasWhitespace = trimmed.any { it.isWhitespace() }
        if (!hasWhitespace && domainPattern.matches(trimmed)) {
            val scheme = if (lower.startsWith("localhost") || lower.startsWith("127.") || lower.startsWith("10.")) {
                "http://"
            } else {
                "https://"
            }
            return "$scheme$trimmed"
        }

        return searchEngine.searchUrlPrefix + encodeQuery(trimmed)
    }

    fun isSafeWebUrl(url: String): Boolean {
        return try {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
            scheme in allowedWebSchemes && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun isExternalAllowedScheme(url: String): Boolean {
        val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase(Locale.US)
        return scheme in setOf("mailto", "tel", "sms", "geo", "market")
    }

    fun isBlockedScheme(url: String): Boolean {
        val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase(Locale.US)
        return scheme in blockedSchemes
    }

    fun displayHost(url: String): String {
        if (isHome(url)) return "7 Browser"
        return try {
            val host = URI(url).host ?: return url
            host.removePrefix("www.")
        } catch (_: Exception) {
            url
        }
    }

    fun originFor(url: String): String {
        return try {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return url
            val host = uri.host?.lowercase(Locale.US) ?: return url
            val port = if (uri.port != -1 && uri.port != 80 && uri.port != 443) ":${uri.port}" else ""
            "$scheme://$host$port"
        } catch (_: Exception) {
            url
        }
    }

    fun badgeLetter(title: String, url: String): String {
        val source = displayHost(url).ifBlank { title }.trim()
        val first = source.firstOrNull { it.isLetterOrDigit() } ?: '7'
        return first.uppercaseChar().toString()
    }

    fun extractFirstHttpUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val match = Regex("https?://[^\\s<>\"']+").find(text) ?: return null
        val candidate = match.value.trimEnd('.', ',', ';', ')')
        return candidate.takeIf { isSafeWebUrl(it) }
    }

    fun encodeQuery(query: String): String =
        URLEncoder.encode(query, StandardCharsets.UTF_8.name())
}
