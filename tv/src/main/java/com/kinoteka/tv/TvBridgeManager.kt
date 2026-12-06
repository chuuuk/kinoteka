package com.kinoteka.tv

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.math.abs
import kotlin.random.Random

data class TvBridgeUiState(
    val pairingCode: String = "",
    val deviceId: String = "",
    val isConnected: Boolean = false,
    val isPaired: Boolean = false,
    val isRegenerating: Boolean = false,
    val statusText: String = "Очікування підключення...",
    val lastLaunchedTitle: String? = null,
    val lastOutcomeText: String? = null,
    val errorText: String? = null
)

class TvBridgeManager private constructor(private val appContext: Context) {

    companion object {
        private const val PREFS_NAME = "kinoteka_tv_prefs"
        private const val KEY_DEVICE_ID = "tv_device_id"
        private const val KEY_PAIRING_CODE = "tv_pairing_code"
        private const val KEY_LAST_HANDLED_CMD = "tv_last_handled_cmd_id"
        private const val COLLECTION_TV_PAIRINGS = "tv_pairings"
        private const val COLLECTION_TV_DEVICES = "tv_devices"
        private const val SUBCOLLECTION_COMMANDS = "commands"
        private const val DOC_LATEST_COMMAND = "latest"
        private const val MAX_COMMAND_AGE_MS = 120_000L
        private const val TV_APP_NAME = "kinoteka_tv_bridge"

        @Volatile
        private var instance: TvBridgeManager? = null

        fun getInstance(context: Context): TvBridgeManager {
            return instance ?: synchronized(this) {
                instance ?: TvBridgeManager(context.applicationContext).also { instance = it }
            }
        }
    }

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var isStarted: Boolean = false
    private var firestore: FirebaseFirestore? = null
    private var commandListener: ListenerRegistration? = null
    private var deviceListener: ListenerRegistration? = null

    private val tvDeviceId: String = prefs.getString(KEY_DEVICE_ID, null)
        ?.takeIf { it.isNotBlank() }
        ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_DEVICE_ID, it).apply()
        }

    private var currentCode: String = prefs.getString(KEY_PAIRING_CODE, null)
        ?.takeIf { it.length == 4 && it.all(Char::isDigit) }
        ?: generateRandomCode().also {
            prefs.edit().putString(KEY_PAIRING_CODE, it).apply()
        }

    private val _state = MutableStateFlow(
        TvBridgeUiState(
            pairingCode = currentCode,
            deviceId = tvDeviceId,
            statusText = "Очікування підключення..."
        )
    )
    val state: StateFlow<TvBridgeUiState> = _state.asStateFlow()

    fun start() {
        synchronized(this) {
            if (isStarted && commandListener != null && deviceListener != null) {
                return
            }
            isStarted = true
        }
        scope.launch {
            try {
                val app = initFirebaseApp()
                if (app == null) {
                    isStarted = false
                    _state.update {
                        it.copy(
                            errorText = "Конфігурацію Firebase не знайдено. Перезберіть APK з google-services.json."
                        )
                    }
                    return@launch
                }

                // Attempt anonymous sign-in silently; continue gracefully if Anonymous Auth is disabled
                runCatching {
                    val auth = FirebaseAuth.getInstance(app)
                    if (auth.currentUser == null) {
                        auth.signInAnonymously().await()
                    }
                }

                val db = FirebaseFirestore.getInstance(app)
                firestore = db
                TvRemoteLogger.attachFirestore(db, tvDeviceId)
                TvRemoteLogger.info("TvBridgeManager підключено до Firestore (deviceId=$tvDeviceId, code=$currentCode)")

                registerPairingCode(db, currentCode)
                attachDeviceListener(db)
                attachCommandListener(db)

                _state.update {
                    it.copy(
                        isConnected = true,
                        errorText = null
                    )
                }
            } catch (e: Exception) {
                isStarted = false
                TvRemoteLogger.error("Помилка ініціалізації TvBridgeManager", e)
                _state.update {
                    it.copy(
                        isConnected = false,
                        errorText = "Не вдалося підключитися до Firebase: ${e.message ?: "перевірте інтернет"}"
                    )
                }
            }
        }
    }

    fun regenerateCode() {
        val db = firestore
        val oldCode = currentCode
        val newCode = generateRandomCode()
        currentCode = newCode
        prefs.edit().putString(KEY_PAIRING_CODE, newCode).apply()
        _state.update {
            it.copy(
                pairingCode = newCode,
                isRegenerating = true,
                errorText = null
            )
        }
        if (db == null) {
            _state.update { it.copy(isRegenerating = false) }
            start()
            return
        }
        scope.launch {
            runCatching {
                if (oldCode.isNotBlank() && oldCode != newCode) {
                    db.collection(COLLECTION_TV_PAIRINGS).document(oldCode).delete().await()
                }
                registerPairingCode(db, newCode)
            }.onFailure { err ->
                _state.update {
                    it.copy(errorText = "Не вдалося оновити код: ${err.message ?: "помилка мережі"}")
                }
            }
            _state.update { it.copy(isRegenerating = false) }
        }
    }

    fun stop() {
        isStarted = false
        runCatching { commandListener?.remove() }
        runCatching { deviceListener?.remove() }
        commandListener = null
        deviceListener = null
        TvRemoteLogger.detach()
    }

    private fun initFirebaseApp(): FirebaseApp? {
        val existing = FirebaseApp.getApps(appContext).firstOrNull { it.name == TV_APP_NAME }
        if (existing != null) return existing

        val projectId = BuildConfig.FIREBASE_PROJECT_ID.trim()
        val apiKey = BuildConfig.FIREBASE_API_KEY.trim()
        val appId = BuildConfig.FIREBASE_APP_ID.trim()
        val storageBucket = BuildConfig.FIREBASE_STORAGE_BUCKET.trim()

        if (projectId.isBlank() || apiKey.isBlank() || appId.isBlank()) {
            return runCatching { FirebaseApp.initializeApp(appContext) }.getOrNull()
        }

        val optionsBuilder = FirebaseOptions.Builder()
            .setProjectId(projectId)
            .setApiKey(apiKey)
            .setApplicationId(appId)
        if (storageBucket.isNotBlank()) {
            optionsBuilder.setStorageBucket(storageBucket)
        }
        return FirebaseApp.initializeApp(appContext, optionsBuilder.build(), TV_APP_NAME)
    }

    private suspend fun registerPairingCode(db: FirebaseFirestore, code: String) {
        val pairingPayload = mapOf(
            "deviceId" to tvDeviceId,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection(COLLECTION_TV_PAIRINGS)
            .document(code)
            .set(pairingPayload, SetOptions.merge())
            .await()

        val devicePayload = mapOf(
            "deviceId" to tvDeviceId,
            "pairingCode" to code,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection(COLLECTION_TV_DEVICES)
            .document(tvDeviceId)
            .set(devicePayload, SetOptions.merge())
            .await()
    }

    private fun attachDeviceListener(db: FirebaseFirestore) {
        deviceListener?.remove()
        deviceListener = db.collection(COLLECTION_TV_DEVICES)
            .document(tvDeviceId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null || !snapshot.exists()) return@addSnapshotListener
                val paired = snapshot.getBoolean("paired") == true || snapshot.get("pairedAt") != null
                _state.update { current ->
                    current.copy(
                        isPaired = paired,
                        statusText = if (paired) {
                            "Підключено • Готово до запуску"
                        } else {
                            "Очікування підключення..."
                        }
                    )
                }
            }
    }

    private fun attachCommandListener(db: FirebaseFirestore) {
        commandListener?.remove()
        commandListener = db.collection(COLLECTION_TV_DEVICES)
            .document(tvDeviceId)
            .collection(SUBCOLLECTION_COMMANDS)
            .document(DOC_LATEST_COMMAND)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    TvRemoteLogger.error("Помилка слухача команд Firestore", error)
                    _state.update {
                        it.copy(errorText = "Помилка слухача команд: ${error.message}")
                    }
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) return@addSnapshotListener

                val commandId = snapshot.getString("commandId")?.trim().orEmpty()
                if (commandId.isBlank()) return@addSnapshotListener

                val lastHandled = prefs.getString(KEY_LAST_HANDLED_CMD, null)
                if (commandId == lastHandled) return@addSnapshotListener

                val serverTs = snapshot.getTimestamp("timestamp")
                val clientTsMs = snapshot.getLong("clientTimestampMs")
                val effectiveTsMs = when {
                    serverTs != null -> serverTs.toDate().time
                    clientTsMs != null && clientTsMs > 0L -> clientTsMs
                    else -> System.currentTimeMillis()
                }
                val ageMs = abs(System.currentTimeMillis() - effectiveTsMs)
                if (ageMs > MAX_COMMAND_AGE_MS) {
                    // Ignore stale command left over from previous session
                    TvRemoteLogger.info("Пропущено застарілу команду $commandId (вік ${ageMs / 1000} с)")
                    prefs.edit().putString(KEY_LAST_HANDLED_CMD, commandId).apply()
                    return@addSnapshotListener
                }

                val title = snapshot.getString("title")?.trim().orEmpty()
                val originalTitle = snapshot.getString("originalTitle")?.trim().orEmpty()
                if (title.isBlank() && originalTitle.isBlank()) return@addSnapshotListener

                val year = snapshot.getLong("year")?.toInt()
                val mediaType = snapshot.getString("mediaType")?.trim().orEmpty().ifBlank { "movie" }
                val directUrl = snapshot.getString("directUrl")?.trim()?.takeIf { it.isNotBlank() }
                val providerName = snapshot.getString("providerName")?.trim()?.takeIf { it.isNotBlank() }

                prefs.edit().putString(KEY_LAST_HANDLED_CMD, commandId).apply()

                val command = TvLaunchCommand(
                    commandId = commandId,
                    title = title,
                    originalTitle = originalTitle,
                    year = year,
                    mediaType = mediaType,
                    directUrl = directUrl,
                    providerName = providerName,
                    timestampMs = effectiveTsMs
                )

                mainHandler.post {
                    val outcome = CloudStreamLauncher.launch(appContext, command)
                    _state.update { current ->
                        current.copy(
                            isPaired = true,
                            statusText = "Підключено • Готово до запуску",
                            lastLaunchedTitle = command.title.ifBlank { command.originalTitle },
                            lastOutcomeText = outcome.message,
                            errorText = null
                        )
                    }
                }
            }
    }

    private fun generateRandomCode(): String = Random.nextInt(1000, 10_000).toString()
}
