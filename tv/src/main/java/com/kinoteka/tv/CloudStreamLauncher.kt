package com.kinoteka.tv

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
        val directUrl = command.directUrl?.trim().orEmpty()

        TvRemoteLogger.info(
            "Отримано запуск: provider=${providerLabel ?: "—"}, title=«$displayTitle», url=${directUrl.ifBlank { "—" }} (${TvRemoteLogger.systemStatusSummary(context)})"
        )

        // 1. Always copy title to Android ClipboardManager as a backup
        if (displayTitle.isNotBlank()) {
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Кінотека TV", displayTitle))
            }.onFailure { err ->
                TvRemoteLogger.warn("Не вдалося скопіювати назву в буфер: ${err.message}")
            }
        }

        // 2. Direct delivery chain without pre-filtering via queryIntentActivities
        // (CakesTwix/cloudstream-extensions-uk plugins are dynamically loaded .cs3 modules)
        if (directUrl.isNotBlank()) {
            val uri = runCatching { Uri.parse(directUrl) }.getOrNull()

            // Attempt 1: Intent.ACTION_VIEW directly into CloudStream
            if (uri != null) {
                try {
                    val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                        setPackage(CLOUDSTREAM_PACKAGE)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(viewIntent)
                    val successMsg = if (providerLabel != null) {
                        "Відкрито у CloudStream ($providerLabel): $displayTitle"
                    } else {
                        "Відкрито у CloudStream: $displayTitle"
                    }
                    TvRemoteLogger.info("Доставка [ACTION_VIEW] успішна (${providerLabel ?: "URL"}): $directUrl")
                    return CloudStreamLaunchOutcome(
                        launched = true,
                        message = successMsg,
                        method = "ACTION_VIEW"
                    )
                } catch (e: ActivityNotFoundException) {
                    TvRemoteLogger.warn("Спроба [ACTION_VIEW] не підійшла (ActivityNotFoundException): ${e.message ?: "немає обробника"} — перехід до ACTION_SEND")
                } catch (e: Exception) {
                    TvRemoteLogger.error("Помилка спроби [ACTION_VIEW] для $directUrl — перехід до ACTION_SEND", e)
                }
            }

            // Attempt 2: Intent.ACTION_SEND text/plain (CloudStream's built-in link-sharing receiver)
            try {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, directUrl)
                    setPackage(CLOUDSTREAM_PACKAGE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(sendIntent)
                val successMsg = if (providerLabel != null) {
                    "Передано у CloudStream ($providerLabel): $displayTitle"
                } else {
                    "Передано у CloudStream: $displayTitle"
                }
                TvRemoteLogger.info("Доставка [ACTION_SEND] успішна (${providerLabel ?: "URL"}): $directUrl")
                return CloudStreamLaunchOutcome(
                    launched = true,
                    message = successMsg,
                    method = "ACTION_SEND"
                )
            } catch (e: ActivityNotFoundException) {
                TvRemoteLogger.warn("Спроба [ACTION_SEND] не підійшла (ActivityNotFoundException): ${e.message ?: "немає обробника"} — перехід до FALLBACK")
            } catch (e: Exception) {
                TvRemoteLogger.error("Помилка спроби [ACTION_SEND] для $directUrl — перехід до FALLBACK", e)
            }
        }

        // 3. Attempt 3 (Home-screen fallback): launch CloudStream main activity + Toast with copied title
        val launchIntent = context.packageManager.getLaunchIntentForPackage(CLOUDSTREAM_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(launchIntent)
                val toastText = "Відкрито CloudStream • Назву скопійовано: $displayTitle"
                Toast.makeText(context, toastText, Toast.LENGTH_LONG).show()
                TvRemoteLogger.info("Доставка [FALLBACK] виконана: $toastText")
                CloudStreamLaunchOutcome(
                    launched = true,
                    message = toastText,
                    method = "FALLBACK"
                )
            } catch (e: Exception) {
                TvRemoteLogger.error("Помилка [FALLBACK] запуску CloudStream", e)
                val msg = "Не вдалося відкрити CloudStream. Надайте дозвіл «Поверх інших вікон»."
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                CloudStreamLaunchOutcome(
                    launched = false,
                    message = msg,
                    method = "ERROR"
                )
            }
        }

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
