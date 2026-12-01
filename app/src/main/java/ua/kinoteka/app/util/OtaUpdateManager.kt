package ua.kinoteka.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import ua.kinoteka.app.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class OtaReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val changelog: String
)

enum class InstallLaunchOutcome {
    LAUNCHED,
    PERMISSION_SETTINGS_OPENED
}

object OtaUpdateManager {
    const val GITHUB_RELEASES_API_URL =
        "https://api.github.com/repos/chuuuk/kinoteka/releases/latest"
    const val VERSION_JSON_URL = "https://kinoteka-5e471.web.app/version.json"

    /**
     * Compares two semantic version strings (e.g. "v1.1.6" vs "1.1.5").
     * Returns true strictly when [remoteVersion] is newer than [currentVersion].
     */
    fun isNewerSemVer(remoteVersion: String, currentVersion: String): Boolean {
        val remoteParts = parseSemVer(remoteVersion)
        val currentParts = parseSemVer(currentVersion)
        if (remoteParts.isEmpty() || currentParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseSemVer(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
            .trim()
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split(".").mapNotNull { it.toIntOrNull() }
    }

    /**
     * Checks Firebase Hosting `version.json` with cache-busting (`?t=...`, `Cache-Control: no-cache, no-store`,
     * `Pragma: no-cache`) as the primary manifest, falling back to GitHub Releases API (`chuuuk/kinoteka`)
     * if Hosting is unreachable. Compares both `versionCode` and semantic `versionName`.
     */
    suspend fun checkForUpdate(baseClient: OkHttpClient): Result<OtaReleaseInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val client = baseClient.newBuilder()
                    .connectTimeout(8, TimeUnit.SECONDS)
                    .readTimeout(8, TimeUnit.SECONDS)
                    .callTimeout(12, TimeUnit.SECONDS)
                    .build()

                var primaryError: Throwable? = null
                val primaryRelease = runCatching {
                    fetchFromVersionJson(client)
                }.onFailure { err ->
                    primaryError = err
                    AppLogger.warn(LogSource.APP, "OTA primary (version.json) не вдався: ${err.message}")
                }.getOrNull()

                val candidate = primaryRelease
                    ?: fetchLatestFromGitHub(client, GITHUB_RELEASES_API_URL)
                    ?: throw IllegalStateException(
                        primaryError?.message ?: "Не вдалося отримати інформацію про оновлення"
                    )

                val currentName = BuildConfig.VERSION_NAME
                val isNewer = (candidate.versionCode > 0 && candidate.versionCode > BuildConfig.VERSION_CODE) ||
                    isNewerSemVer(candidate.versionName, currentName)

                AppLogger.info(
                    LogSource.APP,
                    "OTA-перевірка: локальна v$currentName (code=${BuildConfig.VERSION_CODE}), " +
                        "віддалена v${candidate.versionName} (code=${candidate.versionCode}), isNewer=$isNewer"
                )

                if (isNewer) candidate else null
            }.onFailure { err ->
                AppLogger.warn(LogSource.APP, "OTA-перевірка не вдалася: ${err.message}")
            }
        }

    private fun fetchLatestFromGitHub(client: OkHttpClient, apiUrl: String): OtaReleaseInfo? = runCatching {
        AppLogger.info(LogSource.APP, "OTA fallback запит: $apiUrl")
        val request = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Kinoteka-Android/${BuildConfig.VERSION_NAME}")
            .header("Cache-Control", "no-cache, no-store")
            .header("Pragma", "no-cache")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                AppLogger.warn(LogSource.APP, "OTA GitHub fallback HTTP ${response.code}")
                return null
            }
            val body = response.body?.string().orEmpty().trim()
            if (body.isBlank()) return null

            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "").trim()
            val cleanVersion = tagName.removePrefix("v").removePrefix("V").trim()
            if (cleanVersion.isBlank()) return null

            val assets = json.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val url = asset.optString("browser_download_url", "").trim()
                if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                    apkUrl = url
                    break
                }
            }
            if (apkUrl.isNullOrBlank()) return null

            val changelog = json.optString("body", "").trim()
            OtaReleaseInfo(
                versionCode = 0,
                versionName = cleanVersion,
                apkUrl = apkUrl,
                changelog = changelog
            )
        }
    }.getOrNull()

    private fun fetchFromVersionJson(client: OkHttpClient): OtaReleaseInfo {
        val bustedUrl = "$VERSION_JSON_URL?t=${System.currentTimeMillis()}"
        AppLogger.info(LogSource.APP, "OTA запит: $bustedUrl")
        val request = Request.Builder()
            .url(bustedUrl)
            .header("Cache-Control", "no-cache, no-store")
            .header("Pragma", "no-cache")
            .header("Accept", "application/json")
            .get()
            .build()

        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("Сервер оновлень повернув HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty().trim()
            require(body.isNotBlank()) { "Порожня відповідь від сервера оновлень" }

            val json = JSONObject(body)
            val remoteCode = json.optInt("versionCode", 0)
            val remoteName = json.optString("versionName", "").trim()
            val apkUrl = json.optString("apkUrl", "").trim()
            val changelog = json.optString("changelog", "").trim()

            require(remoteName.isNotBlank() && apkUrl.startsWith("https://")) {
                "Некоректний формат version.json"
            }

            OtaReleaseInfo(
                versionCode = remoteCode,
                versionName = remoteName,
                apkUrl = apkUrl,
                changelog = changelog
            )
        }
    }

    fun getCachedApkIfValid(context: Context, release: OtaReleaseInfo): File? {
        val targetFile = File(File(context.cacheDir, "updates"), "kinoteka-${release.versionName}.apk")
        return targetFile.takeIf { it.exists() && it.isFile && it.length() > 100_000L }
    }

    suspend fun downloadApk(
        context: Context,
        baseClient: OkHttpClient,
        release: OtaReleaseInfo,
        onProgress: (percent: Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply {
                if (!exists()) mkdirs()
            }
            // Clean previous cached APKs
            updatesDir.listFiles()?.forEach { old ->
                if (old.isFile && old.name.endsWith(".apk")) {
                    runCatching { old.delete() }
                }
            }

            val targetFile = File(updatesDir, "kinoteka-${release.versionName}.apk")
            val dlClient = baseClient.newBuilder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .callTimeout(180, TimeUnit.SECONDS)
                .build()

            val request = Request.Builder()
                .url(release.apkUrl)
                .get()
                .build()

            AppLogger.info(LogSource.APP, "Завантаження OTA APK: ${release.apkUrl}")
            dlClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Не вдалося завантажити APK (HTTP ${response.code})")
                }
                val body = response.body ?: error("Порожнє тіло відповіді APK")
                val totalBytes = body.contentLength()
                var downloaded = 0L
                var lastReportedPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastReportedPct) {
                                    lastReportedPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        output.flush()
                    }
                }
                onProgress(100)
                AppLogger.info(LogSource.APP, "OTA APK завантажено: ${targetFile.name} (${targetFile.length()} байт)")
                targetFile
            }
        }.onFailure { err ->
            AppLogger.error(LogSource.APP, "Помилка завантаження OTA APK", err)
        }
    }

    /**
     * Launches the Android system package installer via [FileProvider].
     * On Android 8.0+ (API 26+), checks [android.content.pm.PackageManager.canRequestPackageInstalls]
     * first and gracefully opens the app's "Install unknown apps" settings screen if permission
     * has not yet been granted.
     */
    fun launchPackageInstaller(context: Context, apkFile: File): Result<InstallLaunchOutcome> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            AppLogger.info(LogSource.APP, "Запит дозволу REQUEST_INSTALL_PACKAGES для ${context.packageName}")
            return@runCatching InstallLaunchOutcome.PERMISSION_SETTINGS_OPENED
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        InstallLaunchOutcome.LAUNCHED
    }.onFailure { err ->
        AppLogger.error(LogSource.APP, "Не вдалося запустити інсталятор APK", err)
    }
}
