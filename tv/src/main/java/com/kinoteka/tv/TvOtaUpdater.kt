package com.kinoteka.tv

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class TvOtaRelease(
    val versionCode: Int,
    val versionName: String,
    val tvApkUrl: String,
    val changelog: String
)

object TvOtaUpdater {

    private const val VERSION_JSON_URL = "https://kinoteka-5e471.web.app/version.json"
    private const val MAX_REDIRECTS = 6

    suspend fun checkForUpdate(): Result<TvOtaRelease?> = withContext(Dispatchers.IO) {
        runCatching {
            val urlWithBust = "$VERSION_JSON_URL?t=${System.currentTimeMillis()}"
            val conn = openFollowingRedirects(urlWithBust)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("Помилка сервера оновлень (HTTP $code)")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(body)
                val remoteCode = json.optInt("versionCode", 0)
                val remoteName = json.optString("versionName", "").trim()
                val tvApkUrl = json.optString("tvApkUrl", "").trim()
                val changelog = json.optString("changelog", "").trim()

                if (remoteCode > BuildConfig.VERSION_CODE && remoteName.isNotBlank() && tvApkUrl.isNotBlank()) {
                    TvOtaRelease(
                        versionCode = remoteCode,
                        versionName = remoteName,
                        tvApkUrl = tvApkUrl,
                        changelog = changelog
                    )
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun downloadTvApk(
        context: Context,
        release: TvOtaRelease,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { runCatching { it.delete() } }
            val outFile = File(updatesDir, "kinoteka-tv-${release.versionName}.apk")

            val conn = openFollowingRedirects(release.tvApkUrl)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("Не вдалося завантажити APK (HTTP $code)")
                }
                val totalBytes = conn.contentLengthLong
                var downloaded = 0L
                var lastPct = -1
                conn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        output.flush()
                    }
                }
                if (outFile.length() <= 0L) {
                    throw IllegalStateException("Завантажений APK порожній")
                }
                onProgress(100)
                outFile
            } finally {
                conn.disconnect()
            }
        }
    }

    /**
     * Opens Android's package installer for [apkFile], or requests unknown-sources install permission first on Android 8+.
     * Returns true if the installer intent was launched, false if permission settings were opened instead.
     */
    fun launchInstaller(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(permIntent) }
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
        return true
    }

    private fun openFollowingRedirects(rawUrl: String): HttpURLConnection {
        var currentUrl = rawUrl
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 12_000
                readTimeout = 30_000
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Pragma", "no-cache")
                setRequestProperty("User-Agent", "Kinoteka-TV/${BuildConfig.APP_VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Порожній редирект (HTTP $code)")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Забагато перенаправлень під час завантаження")
    }
}
