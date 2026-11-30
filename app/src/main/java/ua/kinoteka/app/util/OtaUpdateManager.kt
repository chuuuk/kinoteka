package ua.kinoteka.app.util

import android.content.Context
import android.content.Intent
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

object OtaUpdateManager {
    const val VERSION_JSON_URL = "https://kinoteka-5e471.web.app/version.json"

    suspend fun checkForUpdate(baseClient: OkHttpClient): Result<OtaReleaseInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val client = baseClient.newBuilder()
                    .connectTimeout(8, TimeUnit.SECONDS)
                    .readTimeout(8, TimeUnit.SECONDS)
                    .callTimeout(10, TimeUnit.SECONDS)
                    .build()

                val request = Request.Builder()
                    .url(VERSION_JSON_URL)
                    .header("Cache-Control", "no-cache")
                    .header("Accept", "application/json")
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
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

                    require(remoteCode > 0 && remoteName.isNotBlank() && apkUrl.startsWith("https://")) {
                        "Некоректний формат version.json"
                    }

                    AppLogger.info(
                        LogSource.APP,
                        "OTA-перевірка: локальна v${BuildConfig.APP_VERSION_NAME} (${BuildConfig.VERSION_CODE}), сервер v$remoteName ($remoteCode)"
                    )

                    if (remoteCode > BuildConfig.VERSION_CODE) {
                        OtaReleaseInfo(
                            versionCode = remoteCode,
                            versionName = remoteName,
                            apkUrl = apkUrl,
                            changelog = changelog
                        )
                    } else {
                        null
                    }
                }
            }.onFailure { err ->
                AppLogger.warn(LogSource.APP, "OTA-перевірка не вдалася: ${err.message}")
            }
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

    fun launchPackageInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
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
    }.onFailure { err ->
        AppLogger.error(LogSource.APP, "Не вдалося запустити інсталятор APK", err)
    }
}
