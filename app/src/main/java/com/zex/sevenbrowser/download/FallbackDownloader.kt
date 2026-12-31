package com.zex.sevenbrowser.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.zex.sevenbrowser.data.DownloadRequest
import com.zex.sevenbrowser.data.UrlUtils

object FallbackDownloader {
    fun enqueue(context: Context, request: DownloadRequest): Result<Long> {
        if (!UrlUtils.isSafeWebUrl(request.url)) {
            return Result.failure(IllegalArgumentException("Unsupported download URL"))
        }
        return runCatching {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val safeName = sanitizeFilename(request.suggestedFilename)
            val dmRequest = DownloadManager.Request(Uri.parse(request.url)).apply {
                setTitle(safeName)
                setDescription("Downloading via 7 Browser")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
                if (request.mimeType.isNotBlank()) {
                    setMimeType(request.mimeType)
                }
                if (request.userAgent.isNotBlank()) {
                    addRequestHeader("User-Agent", request.userAgent)
                }
                if (!request.referer.isNullOrBlank()) {
                    addRequestHeader("Referer", request.referer)
                }
            }
            manager.enqueue(dmRequest)
        }
    }

    fun sanitizeFilename(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .trim('.')
        return cleaned.ifBlank { "download_${System.currentTimeMillis()}" }.take(120)
    }
}
