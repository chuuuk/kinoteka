package ua.kinoteka.app.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.model.WatchTargetMode

sealed class ResolvedWatchTarget {
    data class Local(val installedPackage: String) : ResolvedWatchTarget()
    data object Tv : ResolvedWatchTarget()
    data object None : ResolvedWatchTarget()
}

/**
 * Handles local CloudStream detection, PackageManager diagnostic inspection, clean MainActivity
 * launch (avoiding ACTION_SEND which triggers DownloadedPlayerActivity), clipboard title handoff,
 * and optional opt-in local ADB (`127.0.0.1:<port>`) RSA-authenticated search injection.
 */
object CloudStreamLauncher {

    private val adbScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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
                pm.getLaunchIntentForPackage(pkg) != null || getPackageInfoCompat(pm, pkg, 0) != null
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
     * Lightweight PackageManager inspection for engineering diagnostics: logs exported activities
     * and the resolved launcher component for the installed CloudStream package without invoking
     * any player activity.
     */
    fun logPackageDiagnostics(context: Context, pkg: String) {
        runCatching {
            val pm = context.packageManager
            val pkgInfo = getPackageInfoCompat(pm, pkg, PackageManager.GET_ACTIVITIES)
            val exportedActivities = pkgInfo?.activities
                ?.filter { it.exported }
                ?.map { it.name.substringAfterLast('.') }
                ?.distinct()
                ?.take(8)
                .orEmpty()
            val launchComponent = pm.getLaunchIntentForPackage(pkg)?.component?.flattenToShortString() ?: "null"
            AppLogger.info(
                LogSource.APP,
                "CloudStream PackageManager diagnostics: pkg=$pkg launcher=$launchComponent exportedActivities=[${exportedActivities.joinToString(", ")}]"
            )
        }.onFailure { err ->
            AppLogger.warn(
                LogSource.APP,
                "CloudStream PackageManager diagnostics failed for pkg=$pkg: ${err.message}"
            )
        }
    }

    /**
     * Copies the title to Android ClipboardManager, launches CloudStream's MainActivity cleanly
     * via PackageManager.getLaunchIntentForPackage (never using ACTION_SEND), and optionally
     * triggers RSA-authenticated local ADB (`127.0.0.1:<port>`) search injection when enabled.
     */
    fun launchLocal(
        context: Context,
        titleUk: String,
        originalTitle: String? = null,
        providerName: String? = null,
        localAdbEnabled: Boolean = false,
        localAdbPort: Int = 5555
    ): Result<String> {
        val appContext = context.applicationContext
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

        val sourceTag = providerName?.takeIf { it.isNotBlank() }?.let { " source=$it" }.orEmpty()
        logPackageDiagnostics(context, pkg)

        val pm = context.packageManager
        return runCatching {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                ?: error("Не вдалося запустити CloudStream ($pkg)")
            val component = launchIntent.component?.flattenToShortString() ?: pkg
            context.startActivity(launchIntent)
            AppLogger.info(
                LogSource.APP,
                "CloudStream local launch path: MainActivity+clipboard pkg=$pkg component=$component$sourceTag queryLen=${query.length} clipboardCopied=$clipboardCopied localAdb=$localAdbEnabled:$localAdbPort"
            )

            if (localAdbEnabled && localAdbPort in 1..65535 && query.isNotBlank()) {
                scheduleLocalAdbSearchInjection(
                    context = appContext,
                    port = localAdbPort,
                    query = query
                )
            }

            if (query.isNotBlank()) {
                "Відкрито CloudStream • Назву «$query» скопійовано у буфер"
            } else {
                "Відкрито CloudStream"
            }
        }.onFailure { err ->
            AppLogger.error(LogSource.APP, "CloudStream local MainActivity launch failed for pkg=$pkg: ${err.message}")
        }
    }

    /**
     * Tests local ADB connectivity and RSA `AUTH` (`0x48545541`) handshake on `127.0.0.1:<port>`
     * for the Engineering Menu **"Тест ADB"** diagnostic action.
     */
    suspend fun testLocalAdbConnection(
        context: Context,
        enabled: Boolean,
        port: Int
    ): LocalAdbTestResult = LocalAdbClient.testConnection(
        context = context.applicationContext,
        enabled = enabled,
        port = port
    )

    private fun scheduleLocalAdbSearchInjection(
        context: Context,
        port: Int,
        query: String
    ) {
        adbScope.launch {
            // Wait briefly for CloudStream MainActivity to finish foregrounding
            delay(1400L)
            LocalAdbClient.dispatchSearchInjection(
                context = context,
                port = port,
                query = query
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun getPackageInfoCompat(pm: PackageManager, pkg: String, flags: Int) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            pm.getPackageInfo(pkg, flags)
        }
}
