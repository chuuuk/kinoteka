package com.kinoteka.tv

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Buffers the latest 40 timestamped diagnostic events (`[HH:mm:ss] [LEVEL] message`)
 * and mirrors them to Firestore at `tv_devices/{tvDeviceId}/logs/latest` so the paired
 * mobile app can inspect and copy live Android TV diagnostics.
 */
object TvRemoteLogger {
    private const val TAG = "KinotekaTv"
    private const val MAX_ENTRIES = 40
    private const val COLLECTION_TV_DEVICES = "tv_devices"
    private const val SUBCOLLECTION_LOGS = "logs"
    private const val DOC_LATEST_LOGS = "latest"

    private val lock = Any()
    private val buffer = ArrayDeque<String>(MAX_ENTRIES + 1)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var firestore: FirebaseFirestore? = null

    @Volatile
    private var tvDeviceId: String = ""

    @Volatile
    private var lastRemoteClearedAtMs: Long = 0L

    private var flushJob: Job? = null
    private var clearListener: ListenerRegistration? = null

    fun attachFirestore(db: FirebaseFirestore, deviceId: String) {
        val cleanId = deviceId.trim()
        if (cleanId.isBlank()) return
        synchronized(lock) {
            firestore = db
            tvDeviceId = cleanId
            clearListener?.remove()
            clearListener = db.collection(COLLECTION_TV_DEVICES)
                .document(cleanId)
                .collection(SUBCOLLECTION_LOGS)
                .document(DOC_LATEST_LOGS)
                .addSnapshotListener { snapshot, _ ->
                    if (snapshot == null || !snapshot.exists()) return@addSnapshotListener
                    val clearedAt = snapshot.getLong("clearedAtMs") ?: return@addSnapshotListener
                    val entries = snapshot.get("entries") as? List<*>
                    if (clearedAt > lastRemoteClearedAtMs && entries.isNullOrEmpty()) {
                        synchronized(lock) {
                            lastRemoteClearedAtMs = clearedAt
                            buffer.clear()
                        }
                    }
                }
        }
        scheduleFlush(immediate = true)
    }

    fun detach() {
        synchronized(lock) {
            runCatching { clearListener?.remove() }
            clearListener = null
            flushJob?.cancel()
            flushJob = null
        }
    }

    fun info(message: String) = append("INFO", message, immediate = false)

    fun warn(message: String) = append("WARN", message, immediate = true)

    fun error(message: String, throwable: Throwable? = null) {
        val suffix = throwable?.let {
            " | ${it::class.java.simpleName}: ${it.message ?: "без опису"}"
        }.orEmpty()
        append("ERROR", "$message$suffix", immediate = true)
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(true)
    }

    fun systemStatusSummary(context: Context): String {
        val overlay = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        val battery = isIgnoringBatteryOptimizations(context)
        val autoSearch = CloudStreamAutoSearchService.isEnabled(context)
        return "canDrawOverlays=$overlay, ignoringBattery=$battery, autoSearch=$autoSearch, sdk=${Build.VERSION.SDK_INT}, v=${BuildConfig.APP_VERSION_NAME}"
    }

    private fun append(level: String, message: String, immediate: Boolean) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val line = "[$time] [$level] $message"
        when (level) {
            "ERROR" -> Log.e(TAG, line)
            "WARN" -> Log.w(TAG, line)
            else -> Log.i(TAG, line)
        }
        synchronized(lock) {
            while (buffer.size >= MAX_ENTRIES) {
                buffer.removeFirst()
            }
            buffer.addLast(line)
        }
        scheduleFlush(immediate = immediate)
    }

    private fun scheduleFlush(immediate: Boolean) {
        val db = firestore ?: return
        val deviceId = tvDeviceId
        if (deviceId.isBlank()) return

        synchronized(lock) {
            flushJob?.cancel()
            flushJob = scope.launch {
                if (!immediate) {
                    delay(350)
                }
                val snapshot = synchronized(lock) { buffer.toList() }
                val payload = mapOf(
                    "entries" to snapshot,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "updatedAtMs" to System.currentTimeMillis(),
                    "appVersion" to BuildConfig.APP_VERSION_NAME,
                    "androidSdk" to Build.VERSION.SDK_INT
                )
                runCatching {
                    db.collection(COLLECTION_TV_DEVICES)
                        .document(deviceId)
                        .collection(SUBCOLLECTION_LOGS)
                        .document(DOC_LATEST_LOGS)
                        .set(payload, SetOptions.merge())
                }
            }
        }
    }
}
