package com.kinoteka.tv

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
    val message: String,
    val method: String = "NONE"
)

object CloudStreamLauncher {
    const val CLOUDSTREAM_PACKAGE = "com.lagradost.cloudstream3"

    fun launch(context: Context, command: TvLaunchCommand): CloudStreamLaunchOutcome {
        val displayTitle = command.title.trim().ifBlank { command.originalTitle.trim() }
        val providerLabel = command.providerName?.trim()?.takeIf { it.isNotBlank() }
        val autoSearchEnabled = CloudStreamAutoSearchService.isEnabled(context)

        TvRemoteLogger.info(
            "Отримано команду TV: title=«$displayTitle», provider=${providerLabel ?: "—"}, autoSearch=$autoSearchEnabled (${TvRemoteLogger.systemStatusSummary(context)})"
        )

        // 1. Copy title to Android ClipboardManager (used as backup and ACTION_PASTE fallback)
        if (displayTitle.isNotBlank()) {
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Кінотека TV", displayTitle))
            }.onFailure { err ->
                TvRemoteLogger.warn("Не вдалося скопіювати назву в буфер: ${err.message}")
            }
        }

        // 2. Queue pendingSearchQuery (valid 20s) for CloudStreamAutoSearchService
        // Never send HTML webpage URLs via ACTION_SEND because CloudStream opens ExoPlayer directly (Error 3003).
        if (displayTitle.isNotBlank()) {
            CloudStreamAutoSearchService.setPendingSearch(displayTitle)
        }

        // 3. Launch CloudStream cleanly via package launch intent
        val launchIntent = context.packageManager.getLaunchIntentForPackage(CLOUDSTREAM_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(launchIntent)
                if (autoSearchEnabled) {
                    val msg = "Автопошук у CloudStream: $displayTitle"
                    TvRemoteLogger.info("Доставка [AUTO_SEARCH]: відкрито CloudStream, очікування автопошуку «$displayTitle»")
                    CloudStreamLaunchOutcome(
                        launched = true,
                        message = msg,
                        method = "AUTO_SEARCH"
                    )
                } else {
                    val toastText = "Відкрито CloudStream • Назву «$displayTitle» скопійовано у буфер"
                    Toast.makeText(context, toastText, Toast.LENGTH_LONG).show()
                    TvRemoteLogger.info("Доставка [CLIPBOARD_FALLBACK]: автопошук вимкнено — $toastText")
                    CloudStreamLaunchOutcome(
                        launched = true,
                        message = toastText,
                        method = "CLIPBOARD_FALLBACK"
                    )
                }
            } catch (e: Exception) {
                CloudStreamAutoSearchService.clearPendingSearch()
                TvRemoteLogger.error("Помилка запуску CloudStream", e)
                val msg = "Не вдалося відкрити CloudStream. Надайте дозвіл «Поверх інших вікон»."
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                CloudStreamLaunchOutcome(
                    launched = false,
                    message = msg,
                    method = "ERROR"
                )
            }
        }

        CloudStreamAutoSearchService.clearPendingSearch()
        val notInstalled = "CloudStream не встановлено на цьому TV"
        TvRemoteLogger.warn("Доставка неможлива: $notInstalled")
        Toast.makeText(context, notInstalled, Toast.LENGTH_LONG).show()
        return CloudStreamLaunchOutcome(
            launched = false,
            message = notInstalled,
            method = "NOT_INSTALLED"
        )
    }
}
