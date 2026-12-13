package ua.kinoteka.app.util

import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import ua.kinoteka.app.data.model.WatchTargetMode

sealed class ResolvedWatchTarget {
    data class Local(val installedPackage: String) : ResolvedWatchTarget()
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
        "com.lagradost.cloudstream3.beta",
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
            WatchTargetMode.ALWAYS_LOCAL -> if (localPkg != null) ResolvedWatchTarget.Local(localPkg) else ResolvedWatchTarget.None
        }
    }

    /**
     * Copies the title to Android ClipboardManager and attempts direct search/title handoff
     * into the installed CloudStream package (ACTION_SEARCH -> ACTION_SEND text/plain -> launcher
     * fallback), logging exact intent resolution and execution paths in English diagnostics.
     */
    fun launchLocal(
        context: Context,
        titleUk: String,
        originalTitle: String? = null,
        providerName: String? = null
    ): Result<String> {
        val query = titleUk.trim().ifBlank { originalTitle?.trim().orEmpty() }
        val clipboardCopied = if (query.isNotBlank()) {
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Кінотека", query))
                true
            }.getOrDefault(false)
        } else {
            false
        }

        val pkg = findInstalledPackage(context)
        if (pkg == null) {
            AppLogger.warn(
                LogSource.APP,
                "CloudStream local launch aborted: no known package installed (clipboardCopied=$clipboardCopied)"
            )
            return Result.failure(
                IllegalStateException(
                    if (query.isNotBlank()) {
                        "CloudStream не встановлено на цьому пристрої (назву «$query» скопійовано)"
                    } else {
                        "CloudStream не встановлено на цьому пристрої"
                    }
                )
            )
        }

        val pm = context.packageManager
        val sourceTag = providerName?.takeIf { it.isNotBlank() }?.let { " source=$it" }.orEmpty()
        AppLogger.info(
            LogSource.APP,
            "CloudStream local launch start: pkg=$pkg$sourceTag queryLen=${query.length} clipboardCopied=$clipboardCopied"
        )

        // Attempt 1: ACTION_SEARCH with SearchManager.QUERY
        if (query.isNotBlank()) {
            val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
                setPackage(pkg)
                putExtra(SearchManager.QUERY, query)
                putExtra("query", query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val searchResolved = runCatching { pm.resolveActivity(searchIntent, 0) }.getOrNull()
            if (searchResolved != null) {
                val started = runCatching {
                    context.startActivity(searchIntent)
                    true
                }.onFailure { err ->
                    AppLogger.warn(
                        LogSource.APP,
                        "CloudStream ACTION_SEARCH failed for component=${searchResolved.activityInfo?.name}: ${err.message}"
                    )
                }.getOrDefault(false)
                if (started) {
                    AppLogger.info(
                        LogSource.APP,
                        "CloudStream local launch succeeded via ACTION_SEARCH component=${searchResolved.activityInfo?.name}"
                    )
                    return Result.success("Відкрито в CloudStream • Назву скопійовано")
                }
            } else {
                AppLogger.info(LogSource.APP, "CloudStream ACTION_SEARCH resolved=null for pkg=$pkg; trying ACTION_SEND")
            }

            // Attempt 2: ACTION_SEND text/plain title handoff
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage(pkg)
                putExtra(Intent.EXTRA_TEXT, query)
                putExtra(Intent.EXTRA_SUBJECT, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val sendResolved = runCatching { pm.resolveActivity(sendIntent, 0) }.getOrNull()
            if (sendResolved != null) {
                val started = runCatching {
                    context.startActivity(sendIntent)
                    true
                }.onFailure { err ->
                    AppLogger.warn(
                        LogSource.APP,
                        "CloudStream ACTION_SEND failed for component=${sendResolved.activityInfo?.name}: ${err.message}"
                    )
                }.getOrDefault(false)
                if (started) {
                    AppLogger.info(
                        LogSource.APP,
                        "CloudStream local launch succeeded via ACTION_SEND text/plain component=${sendResolved.activityInfo?.name}"
                    )
                    return Result.success("Відкрито в CloudStream • Назву скопійовано")
                }
            } else {
                AppLogger.info(LogSource.APP, "CloudStream ACTION_SEND text/plain resolved=null for pkg=$pkg; falling back to launcher")
            }
        }

        // Attempt 3: Package launcher fallback (title already copied to clipboard)
        return runCatching {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                ?: error("Не вдалося запустити CloudStream ($pkg)")
            val component = launchIntent.component?.flattenToShortString() ?: pkg
            context.startActivity(launchIntent)
            AppLogger.info(
                LogSource.APP,
                "CloudStream local launch succeeded via launcher fallback component=$component"
            )
            if (query.isNotBlank()) {
                "Відкрито CloudStream • Назву «$query» скопійовано у буфер"
            } else {
                "Відкрито CloudStream"
            }
        }.onFailure { err ->
            AppLogger.error(LogSource.APP, "CloudStream local launch failed for pkg=$pkg: ${err.message}")
        }
    }
}
