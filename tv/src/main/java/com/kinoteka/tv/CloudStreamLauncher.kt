package com.kinoteka.tv

import android.app.SearchManager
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
        val searchQuery = displayTitle.ifBlank { command.originalTitle.trim() }

        // 1. Always copy title to Android ClipboardManager as a backup
        if (searchQuery.isNotBlank()) {
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Кінотека TV", searchQuery))
            }
        }

        // 2. If directUrl is present, try opening it directly inside CloudStream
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
                // Fall through to search intent
            } catch (_: Exception) {
                // Fall through to search intent
            }
        }

        // 3. Try launching CloudStream search intent
        if (searchQuery.isNotBlank()) {
            try {
                val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
                    setPackage(CLOUDSTREAM_PACKAGE)
                    putExtra(SearchManager.QUERY, searchQuery)
                    putExtra("query", searchQuery)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(searchIntent)
                return CloudStreamLaunchOutcome(
                    launched = true,
                    message = "Пошук у CloudStream: $displayTitle"
                )
            } catch (_: ActivityNotFoundException) {
                // Fall through to app launch fallback
            } catch (_: Exception) {
                // Fall through to app launch fallback
            }
        }

        // 4. Fallback: launch CloudStream main activity + Toast with copied title
        val launchIntent = context.packageManager.getLaunchIntentForPackage(CLOUDSTREAM_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(launchIntent)
                val toastText = "Скопійовано: $displayTitle — вставте в пошук CloudStream"
                Toast.makeText(context, toastText, Toast.LENGTH_LONG).show()
                CloudStreamLaunchOutcome(launched = true, message = toastText)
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
