package com.kinoteka.tv

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast

data class TvLaunchCommand(
    val commandId: String,
    val title: String,
    val originalTitle: String,
    val year: Int?,
    val mediaType: String,
    val directUrl: String?,
    val providerName: String?,
    val timestampMs: Long
)

data class CloudStreamLaunchOutcome(
    val launched: Boolean,
    val message: String
)

object CloudStreamLauncher {
    const val CLOUDSTREAM_PACKAGE = "com.lagradost.cloudstream3"

    fun launch(context: Context, command: TvLaunchCommand): CloudStreamLaunchOutcome {
        val displayTitle = command.title.trim().ifBlank { command.originalTitle.trim() }
        val providerLabel = command.providerName?.trim()?.takeIf { it.isNotBlank() }
        val directUrl = command.directUrl?.trim().orEmpty()

        TvRemoteLogger.info(
            "Отримано запуск: provider=${providerLabel ?: "—"}, title=«$displayTitle», url=${directUrl.ifBlank { "—" }} (${TvRemoteLogger.systemStatusSummary(context)})"
        )

        // 1. Always copy title to Android ClipboardManager as a fallback backup
        if (displayTitle.isNotBlank()) {
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Кінотека TV", displayTitle))
            }.onFailure { err ->
                TvRemoteLogger.warn("Не вдалося скопіювати назву в буфер: ${err.message}")
            }
        }

        // 2. Route directUrl straight into CloudStream (CakesTwix/cloudstream-extensions-uk plugins)
        if (directUrl.isNotBlank()) {
            val directIntent = Intent(Intent.ACTION_VIEW, Uri.parse(directUrl)).apply {
                setPackage(CLOUDSTREAM_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val matchCount = queryCloudStreamMatches(context, directIntent)
            TvRemoteLogger.info("queryIntentActivities($CLOUDSTREAM_PACKAGE) для ${providerLabel ?: "URL"} -> $matchCount збігів")

            if (matchCount > 0) {
                try {
                    context.startActivity(directIntent)
                    val successMsg = if (providerLabel != null) {
                        "Відкрито у CloudStream ($providerLabel): $displayTitle"
                    } else {
                        "Відкрито у CloudStream: $displayTitle"
                    }
                    TvRemoteLogger.info("Прямий запуск CloudStream успішний: $successMsg")
                    return CloudStreamLaunchOutcome(
                        launched = true,
                        message = successMsg
                    )
                } catch (e: ActivityNotFoundException) {
                    TvRemoteLogger.error("ActivityNotFoundException при прямому запуску $directUrl", e)
                } catch (e: Exception) {
                    TvRemoteLogger.error("Помилка прямого запуску CloudStream для $directUrl", e)
                }
            } else {
                TvRemoteLogger.warn("CloudStream не має ACTION_VIEW фільтра для $directUrl — запуск fallback")
            }
        }

        // 3. Fallback: launch CloudStream main activity + Toast with copied title
        val launchIntent = context.packageManager.getLaunchIntentForPackage(CLOUDSTREAM_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(launchIntent)
                val toastText = "Відкрито CloudStream • Назву скопійовано: $displayTitle"
                Toast.makeText(context, toastText, Toast.LENGTH_LONG).show()
                TvRemoteLogger.info("Fallback-запуск CloudStream виконано: $toastText")
                CloudStreamLaunchOutcome(launched = true, message = toastText)
            } catch (e: Exception) {
                TvRemoteLogger.error("Помилка fallback-запуску CloudStream", e)
                val msg = "Не вдалося відкрити CloudStream. Надайте дозвіл «Поверх інших вікон»."
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                CloudStreamLaunchOutcome(launched = false, message = msg)
            }
        }

        val notInstalled = "CloudStream не встановлено на цьому TV"
        TvRemoteLogger.warn(notInstalled)
        Toast.makeText(context, notInstalled, Toast.LENGTH_LONG).show()
        return CloudStreamLaunchOutcome(launched = false, message = notInstalled)
    }

    @Suppress("DEPRECATION")
    private fun queryCloudStreamMatches(context: Context, intent: Intent): Int {
        return runCatching {
            val pm = context.packageManager
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved.size
        }.getOrElse { err ->
            TvRemoteLogger.error("queryIntentActivities помилка", err)
            0
        }
    }
}
