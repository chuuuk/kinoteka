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

        // 1. Always copy title to Android ClipboardManager as a backup
        if (displayTitle.isNotBlank()) {
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Кінотека TV", displayTitle))
            }
        }

        // 2. When directUrl is present, launch CloudStream directly via ACTION_VIEW so it opens the movie page
        val directUrl = command.directUrl?.trim().orEmpty()
        if (directUrl.isNotBlank()) {
            try {
                val directIntent = Intent(Intent.ACTION_VIEW, Uri.parse(directUrl)).apply {
                    setPackage(CLOUDSTREAM_PACKAGE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(directIntent)
                return CloudStreamLaunchOutcome(
                    launched = true,
                    message = "Відкрито у CloudStream: $displayTitle"
                )
            } catch (_: ActivityNotFoundException) {
                // Fall through to app launch fallback
            } catch (_: Exception) {
                // Fall through to app launch fallback
            }
        }

        // 3. Fallback when directUrl is empty or could not be opened: copy title + clear Toast + open CloudStream
        val launchIntent = context.packageManager.getLaunchIntentForPackage(CLOUDSTREAM_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(launchIntent)
                val toastText = "Пряме посилання не знайдено — назву скопійовано в буфер"
                Toast.makeText(context, toastText, Toast.LENGTH_LONG).show()
                CloudStreamLaunchOutcome(launched = true, message = "$toastText ($displayTitle)")
            } catch (_: Exception) {
                val msg = "Не вдалося відкрити CloudStream. Надайте дозвіл «Поверх інших вікон»."
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                CloudStreamLaunchOutcome(launched = false, message = msg)
            }
        }

        val notInstalled = "CloudStream не встановлено на цьому TV"
        Toast.makeText(context, notInstalled, Toast.LENGTH_LONG).show()
        return CloudStreamLaunchOutcome(launched = false, message = notInstalled)
    }
}
