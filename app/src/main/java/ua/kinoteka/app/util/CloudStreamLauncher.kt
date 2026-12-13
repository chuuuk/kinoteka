package ua.kinoteka.app.util

import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import ua.kinoteka.app.data.model.WatchTargetMode

sealed class ResolvedWatchTarget {
    data class Local(val installedPackage: String?) : ResolvedWatchTarget()
    data object Tv : ResolvedWatchTarget()
    data object None : ResolvedWatchTarget()
}

/**
 * Handles local CloudStream detection and routing between on-device CloudStream playback
 * (tablets / phones with CloudStream installed) and remote Android TV CloudStream bridge.
 */
object CloudStreamLauncher {

    val KNOWN_PACKAGES: List<String> = listOf(
        "com.lagradost.cloudstream3",
        "com.lagradost.cloudstream3.prerelease",
        "com.lagradost.cloudstream3.debug"
    )

    fun findInstalledPackage(context: Context): String? {
        val pm = context.packageManager
        for (pkg in KNOWN_PACKAGES) {
            val installed = runCatching {
                pm.getLaunchIntentForPackage(pkg) != null || pm.getPackageInfo(pkg, 0) != null
            }.getOrDefault(false)
            if (installed) return pkg
        }
        return null
    }

    fun resolveTarget(
        context: Context,
        mode: WatchTargetMode,
        isTvPaired: Boolean
    ): ResolvedWatchTarget {
        val localPkg = findInstalledPackage(context)
        return when (mode) {
            WatchTargetMode.AUTO -> when {
                localPkg != null -> ResolvedWatchTarget.Local(localPkg)
                isTvPaired -> ResolvedWatchTarget.Tv
                else -> ResolvedWatchTarget.None
            }
            WatchTargetMode.ALWAYS_TV -> if (isTvPaired) ResolvedWatchTarget.Tv else ResolvedWatchTarget.None
            WatchTargetMode.ALWAYS_LOCAL -> ResolvedWatchTarget.Local(localPkg)
        }
    }

    /**
     * Copies the title to Android ClipboardManager and launches local CloudStream via
     * ACTION_SEARCH with safe fallback to the app's launcher intent.
     */
    fun launchLocal(
        context: Context,
        titleUk: String,
        originalTitle: String? = null
    ): Result<String> {
        val query = titleUk.trim().ifBlank { originalTitle?.trim().orEmpty() }
        if (query.isNotBlank()) {
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Кінотека", query))
            }
        }

        val pkg = findInstalledPackage(context)
            ?: return Result.failure(
                IllegalStateException(
                    if (query.isNotBlank()) {
                        "CloudStream не встановлено на цьому пристрої (назву «$query» скопійовано)"
                    } else {
                        "CloudStream не встановлено на цьому пристрої"
                    }
                )
            )

        // Attempt 1: Search intent directed at the installed CloudStream package
        val searchLaunched = if (query.isNotBlank()) {
            runCatching {
                val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
                    setPackage(pkg)
                    putExtra(SearchManager.QUERY, query)
                    putExtra("query", query)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(searchIntent)
                AppLogger.info(LogSource.APP, "Local CloudStream launched via ACTION_SEARCH pkg=$pkg")
                true
            }.getOrDefault(false)
        } else {
            false
        }

        if (searchLaunched) {
            return Result.success("Відкрито CloudStream (цей пристрій) • Назву скопійовано")
        }

        // Attempt 2: Direct package launch fallback (title already copied to clipboard)
        return runCatching {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                ?: error("Не вдалося запустити CloudStream ($pkg)")
            context.startActivity(launchIntent)
            AppLogger.info(LogSource.APP, "Local CloudStream launched via launcher fallback pkg=$pkg")
            if (query.isNotBlank()) {
                "Відкрито CloudStream • Назву «$query» скопійовано у буфер"
            } else {
                "Відкрито CloudStream (цей пристрій)"
            }
        }
    }
}
