package ua.kinoteka.app.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kinoteka.app.data.model.WatchTargetMode
import java.io.OutputStream
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class LocalAdbTestStatus {
    DISABLED,
    REACHABLE,
    AUTH_REQUIRED,
    CONNECTION_REFUSED,
    ERROR
}

data class LocalAdbTestResult(
    val status: LocalAdbTestStatus,
    val diagnosticCode: String,
    val messageUk: String,
    val isOk: Boolean
)

sealed class ResolvedWatchTarget {
    data class Local(val installedPackage: String) : ResolvedWatchTarget()
    data object Tv : ResolvedWatchTarget()
    data object None : ResolvedWatchTarget()
}

/**
 * Handles local CloudStream detection, PackageManager diagnostic inspection, clean MainActivity
 * launch (avoiding ACTION_SEND which triggers DownloadedPlayerActivity), clipboard title handoff,
 * and optional opt-in local ADB (127.0.0.1:<port>) search injection.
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
     * triggers local ADB (127.0.0.1:<port>) search injection when enabled in Settings.
     */
    fun launchLocal(
        context: Context,
        titleUk: String,
        originalTitle: String? = null,
        providerName: String? = null,
        localAdbEnabled: Boolean = false,
        localAdbPort: Int = 5555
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
                scheduleLocalAdbSearchInjection(port = localAdbPort, query = query)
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
     * Tests TCP/ADB handshake connectivity against the configured local `127.0.0.1:<port>`
     * endpoint for Engineering Menu diagnostics, logging detailed English status codes
     * (`disabled`, `reachable`, `auth_required` / `0x48545541`, `connection_refused`, or error).
     */
    suspend fun testLocalAdbConnection(
        enabled: Boolean,
        port: Int
    ): LocalAdbTestResult = withContext(Dispatchers.IO) {
        if (!enabled) {
            AppLogger.info(LogSource.APP, "Local ADB test: disabled (configured target 127.0.0.1:$port)")
            return@withContext LocalAdbTestResult(
                status = LocalAdbTestStatus.DISABLED,
                diagnosticCode = "disabled",
                messageUk = "Локальний ADB вимкнено в Налаштуваннях (127.0.0.1:$port)",
                isOk = false
            )
        }
        if (port !in 1..65535) {
            AppLogger.warn(LogSource.APP, "Local ADB test: invalid_port (port=$port)")
            return@withContext LocalAdbTestResult(
                status = LocalAdbTestStatus.ERROR,
                diagnosticCode = "invalid_port",
                messageUk = "Некоректний порт ADB: $port",
                isOk = false
            )
        }

        val startMs = SystemClock.elapsedRealtime()
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress("127.0.0.1", port), 1000)
                socket.soTimeout = 1500
                val out = socket.getOutputStream()
                val inp = socket.getInputStream()

                sendAdbPacket(
                    out = out,
                    cmd = 0x4E584E43,
                    arg0 = 0x01000000,
                    arg1 = 4096,
                    payload = "host::kinoteka\u0000".toByteArray()
                )
                val header = ByteArray(24)
                val read = inp.read(header)
                val elapsedMs = SystemClock.elapsedRealtime() - startMs

                if (read < 24) {
                    AppLogger.warn(
                        LogSource.APP,
                        "Local ADB test: incomplete_handshake on 127.0.0.1:$port (read=$read bytes, ${elapsedMs}ms)"
                    )
                    return@withContext LocalAdbTestResult(
                        status = LocalAdbTestStatus.ERROR,
                        diagnosticCode = "incomplete_handshake",
                        messageUk = "З'єднання з 127.0.0.1:$port закрилось до відповіді ADB ($elapsedMs мс)",
                        isOk = false
                    )
                }

                val respCmd = ByteBuffer.wrap(header, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int
                val hexCmd = "0x${respCmd.toUInt().toString(16).uppercase().padStart(8, '0')}"
                when (respCmd) {
                    0x4E584E43 -> { // CNXN
                        AppLogger.info(
                            LogSource.APP,
                            "Local ADB test: reachable on 127.0.0.1:$port (respCmd=$hexCmd CNXN, ${elapsedMs}ms)"
                        )
                        LocalAdbTestResult(
                            status = LocalAdbTestStatus.REACHABLE,
                            diagnosticCode = "reachable",
                            messageUk = "Доступно: 127.0.0.1:$port підключено без авторизації ($elapsedMs мс)",
                            isOk = true
                        )
                    }
                    0x48545541 -> { // AUTH
                        AppLogger.warn(
                            LogSource.APP,
                            "Local ADB test: auth_required on 127.0.0.1:$port (respCmd=$hexCmd AUTH, ${elapsedMs}ms)"
                        )
                        LocalAdbTestResult(
                            status = LocalAdbTestStatus.AUTH_REQUIRED,
                            diagnosticCode = "auth_required ($hexCmd)",
                            messageUk = "Порт 127.0.0.1:$port відкритий, але потрібна авторизація ADB ($hexCmd · $elapsedMs мс)",
                            isOk = false
                        )
                    }
                    else -> {
                        AppLogger.warn(
                            LogSource.APP,
                            "Local ADB test: unexpected_response on 127.0.0.1:$port (respCmd=$hexCmd, ${elapsedMs}ms)"
                        )
                        LocalAdbTestResult(
                            status = LocalAdbTestStatus.ERROR,
                            diagnosticCode = "unexpected_response ($hexCmd)",
                            messageUk = "Неочікувана відповідь на 127.0.0.1:$port ($hexCmd · $elapsedMs мс)",
                            isOk = false
                        )
                    }
                }
            }
        } catch (e: ConnectException) {
            val elapsedMs = SystemClock.elapsedRealtime() - startMs
            AppLogger.warn(
                LogSource.APP,
                "Local ADB test: connection_refused on 127.0.0.1:$port (${elapsedMs}ms, ${e.message})"
            )
            LocalAdbTestResult(
                status = LocalAdbTestStatus.CONNECTION_REFUSED,
                diagnosticCode = "connection_refused",
                messageUk = "З'єднання відхилено на 127.0.0.1:$port (перевірте порт або локальний ADB)",
                isOk = false
            )
        } catch (e: SocketTimeoutException) {
            val elapsedMs = SystemClock.elapsedRealtime() - startMs
            AppLogger.warn(
                LogSource.APP,
                "Local ADB test: timeout on 127.0.0.1:$port (${elapsedMs}ms)"
            )
            LocalAdbTestResult(
                status = LocalAdbTestStatus.ERROR,
                diagnosticCode = "timeout",
                messageUk = "Час очікування відповіді на 127.0.0.1:$port вичерпано ($elapsedMs мс)",
                isOk = false
            )
        } catch (e: Throwable) {
            val elapsedMs = SystemClock.elapsedRealtime() - startMs
            AppLogger.error(
                LogSource.APP,
                "Local ADB test: error on 127.0.0.1:$port (${elapsedMs}ms, ${e::class.java.simpleName}: ${e.message})"
            )
            LocalAdbTestResult(
                status = LocalAdbTestStatus.ERROR,
                diagnosticCode = e::class.java.simpleName,
                messageUk = "Помилка підключення до 127.0.0.1:$port: ${e.message ?: e::class.java.simpleName}",
                isOk = false
            )
        }
    }

    /**
     * Optional opt-in local ADB (127.0.0.1:<port>) search query injection after MainActivity launches.
     * Runs asynchronously with short timeouts and logs exact outcome in English diagnostics without
     * surfacing errors when the local ADB daemon is unavailable or requires pairing.
     */
    private fun scheduleLocalAdbSearchInjection(port: Int, query: String) {
        adbScope.launch {
            runCatching {
                // Wait briefly for CloudStream MainActivity to finish foregrounding
                delay(1400L)
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 600)
                    socket.soTimeout = 1200
                    val out = socket.getOutputStream()
                    val inp = socket.getInputStream()

                    // ADB CNXN handshake (host::kinoteka)
                    sendAdbPacket(out, cmd = 0x4E584E43, arg0 = 0x01000000, arg1 = 4096, payload = "host::kinoteka\u0000".toByteArray())
                    val header = ByteArray(24)
                    val read = inp.read(header)
                    if (read < 24) {
                        AppLogger.info(LogSource.APP, "Local ADB 127.0.0.1:$port closed before CNXN reply (read=$read)")
                        return@runCatching
                    }
                    val respCmd = ByteBuffer.wrap(header, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int
                    if (respCmd != 0x4E584E43) {
                        AppLogger.info(
                            LogSource.APP,
                            "Local ADB 127.0.0.1:$port requires authentication/pairing (respCmd=0x${respCmd.toUInt().toString(16)}); clipboard fallback active"
                        )
                        return@runCatching
                    }

                    // Send search keyevent + input text via ADB shell channel
                    val escaped = query.replace("'", "'\\''").replace(" ", "%s")
                    val shellCmd = "shell:input keyevent KEYCODE_SEARCH && sleep 0.5 && input text '$escaped' && input keyevent KEYCODE_ENTER\u0000"
                    sendAdbPacket(out, cmd = 0x4E45504F, arg0 = 1, arg1 = 0, payload = shellCmd.toByteArray())
                    AppLogger.info(LogSource.APP, "Local ADB 127.0.0.1:$port search injection dispatched (queryLen=${query.length})")
                }
            }.onFailure { err ->
                AppLogger.info(
                    LogSource.APP,
                    "Local ADB 127.0.0.1:$port not reachable (${err::class.java.simpleName}: ${err.message}); MainActivity + clipboard completed cleanly"
                )
            }
        }
    }

    private fun sendAdbPacket(out: OutputStream, cmd: Int, arg0: Int, arg1: Int, payload: ByteArray) {
        var checksum = 0
        for (b in payload) checksum += (b.toInt() and 0xFF)
        val buf = ByteBuffer.allocate(24 + payload.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(cmd)
        buf.putInt(arg0)
        buf.putInt(arg1)
        buf.putInt(payload.size)
        buf.putInt(checksum)
        buf.putInt(cmd xor -1)
        buf.put(payload)
        out.write(buf.array())
        out.flush()
    }

    @Suppress("DEPRECATION")
    private fun getPackageInfoCompat(pm: PackageManager, pkg: String, flags: Int) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            pm.getPackageInfo(pkg, flags)
        }
}
