package com.zex.sevenbrowser.download

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.zex.sevenbrowser.data.DownloadRequest
import com.zex.sevenbrowser.data.UrlUtils

object ZtdmBridge {
    const val ACTION_ENQUEUE_DOWNLOAD = "com.zex.ztdm.action.ENQUEUE_DOWNLOAD"
    const val PACKAGE_RELEASE = "com.zex.ztdm"
    const val PACKAGE_DEBUG = "com.zex.ztdm.debug"

    const val EXTRA_URL = "com.zex.ztdm.extra.URL"
    const val EXTRA_FILENAME = "com.zex.ztdm.extra.FILENAME"
    const val EXTRA_MIME_TYPE = "com.zex.ztdm.extra.MIME_TYPE"
    const val EXTRA_CONTENT_LENGTH = "com.zex.ztdm.extra.CONTENT_LENGTH"
    const val EXTRA_REFERER = "com.zex.ztdm.extra.REFERER"
    const val EXTRA_USER_AGENT = "com.zex.ztdm.extra.USER_AGENT"
    const val EXTRA_SOURCE_APP = "com.zex.ztdm.extra.SOURCE_APP"

    fun resolveInstalledPackage(context: Context): String? {
        val pm = context.packageManager
        for (pkg in listOf(PACKAGE_RELEASE, PACKAGE_DEBUG)) {
            val probe = Intent(ACTION_ENQUEUE_DOWNLOAD).setPackage(pkg)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(probe, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(probe, 0)
            }
            if (resolved != null) return pkg
        }
        return null
    }

    fun isZtdmInstalled(context: Context): Boolean = resolveInstalledPackage(context) != null

    fun buildEnqueueIntent(request: DownloadRequest, targetPackage: String): Intent {
        return Intent(ACTION_ENQUEUE_DOWNLOAD).apply {
            setPackage(targetPackage)
            data = Uri.parse(request.url)
            putExtra(EXTRA_URL, request.url)
            putExtra(EXTRA_FILENAME, request.suggestedFilename)
            putExtra(EXTRA_MIME_TYPE, request.mimeType)
            putExtra(EXTRA_CONTENT_LENGTH, request.contentLength)
            if (!request.referer.isNullOrBlank()) {
                putExtra(EXTRA_REFERER, request.referer)
            }
            if (request.userAgent.isNotBlank()) {
                putExtra(EXTRA_USER_AGENT, request.userAgent)
            }
            putExtra(EXTRA_SOURCE_APP, "com.zex.sevenbrowser")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun sendToZtdm(context: Context, request: DownloadRequest): Result<String> {
        if (!UrlUtils.isSafeWebUrl(request.url)) {
            return Result.failure(IllegalArgumentException("Only HTTP and HTTPS downloads can be sent to ZTDM"))
        }
        val pkg = resolveInstalledPackage(context)
            ?: return Result.failure(IllegalStateException("ZTDM is not installed on this device"))
        return runCatching {
            val intent = buildEnqueueIntent(request, pkg)
            context.startActivity(intent)
            pkg
        }
    }
}
