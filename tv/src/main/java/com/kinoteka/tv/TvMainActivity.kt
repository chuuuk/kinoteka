package com.kinoteka.tv

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch

class TvMainActivity : ComponentActivity() {

    private lateinit var bridgeManager: TvBridgeManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bridgeManager = TvBridgeManager.getInstance(applicationContext)
        TvRemoteLogger.info("TvMainActivity.onCreate (${TvRemoteLogger.systemStatusSummary(applicationContext)})")
        // Start persistent foreground listener service so commands work even after returning to TV launcher
        TvListenerService.start(this)

        setContent {
            val tvColors = darkColorScheme(
                primary = Color(0xFF38BDF8),
                onPrimary = Color(0xFF072336),
                primaryContainer = Color(0xFF133A56),
                onPrimaryContainer = Color(0xFFBAE6FD),
                background = Color(0xFF0F141B),
                onBackground = Color(0xFFF1F5F9),
                surface = Color(0xFF151C26),
                onSurface = Color(0xFFF1F5F9),
                surfaceContainerLow = Color(0xFF18202B),
                surfaceContainer = Color(0xFF1E293B),
                onSurfaceVariant = Color(0xFF94A3B8),
                outlineVariant = Color(0xFF2D3B4E),
                error = Color(0xFFF87171),
                errorContainer = Color(0xFF3B1519),
                onErrorContainer = Color(0xFFFECACA)
            )
            MaterialTheme(colorScheme = tvColors) {
                TvBridgeScreen(bridgeManager = bridgeManager)
            }
        }
    }
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
    return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(true)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvBridgeScreen(bridgeManager: TvBridgeManager) {
    val state by bridgeManager.state.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var canDrawOverlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var ignoringBattery by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    var autoSearchEnabled by remember { mutableStateOf(CloudStreamAutoSearchService.isEnabled(context)) }
    var refreshFocused by remember { mutableStateOf(false) }
    var overlayFocused by remember { mutableStateOf(false) }
    var batteryFocused by remember { mutableStateOf(false) }
    var autoSearchFocused by remember { mutableStateOf(false) }
    var updateFocused by remember { mutableStateOf(false) }

    // OTA Self-Update state
    var availableUpdate by remember { mutableStateOf<TvOtaRelease?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableIntStateOf(0) }
    var otaStatusMessage by remember { mutableStateOf<String?>(null) }

    // Silent OTA check on startup
    LaunchedEffect(Unit) {
        TvOtaUpdater.checkForUpdate().onSuccess { release ->
            availableUpdate = release
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canDrawOverlays = Settings.canDrawOverlays(context)
                ignoringBattery = isIgnoringBatteryOptimizations(context)
                autoSearchEnabled = CloudStreamAutoSearchService.isEnabled(context)
                TvRemoteLogger.info("TvMainActivity.ON_RESUME (canDrawOverlays=$canDrawOverlays, ignoringBattery=$ignoringBattery, autoSearch=$autoSearchEnabled)")
                TvListenerService.start(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 48.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.widthIn(min = 420.dp, max = 760.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 36.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.isPaired) Icons.Rounded.CastConnected else Icons.Rounded.Tv,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Кінотека TV",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Приймач CloudStream • Версія ${BuildConfig.APP_VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Live status pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (state.isPaired) {
                        Color(0xFF123524)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        if (state.isPaired) Color(0xFF4ADE80).copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(
                                    color = if (state.isPaired) Color(0xFF4ADE80)
                                    else MaterialTheme.colorScheme.primary,
                                    shape = CircleShape
                                )
                        )
                        Text(
                            text = state.statusText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (state.isPaired) Color(0xFF86EFAC)
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Large 4-digit pairing code display
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Введіть цей код у Налаштування → Джерела → Відкрити на TV на телефоні:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = state.pairingCode.toCharArray().joinToString("  "),
                            fontSize = 48.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 6.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 36.dp, vertical = 14.dp)
                        )
                    }
                }

                if (!state.lastOutcomeText.isNullOrBlank()) {
                    Text(
                        text = state.lastOutcomeText!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center
                    )
                }

                if (!otaStatusMessage.isNullOrBlank()) {
                    Text(
                        text = otaStatusMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }

                if (!state.errorText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = state.errorText!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                // D-pad navigable actions
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { bridgeManager.regenerateCode() },
                        enabled = !state.isRegenerating,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (refreshFocused) 2.5.dp else 1.dp,
                            color = if (refreshFocused) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .onFocusChanged { refreshFocused = it.isFocused }
                    ) {
                        if (state.isRegenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Оновити код",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // OTA Update action: «Оновити до vX.X.X» when available, else «Перевірити оновлення»
                    val pendingRelease = availableUpdate
                    if (pendingRelease != null) {
                        Button(
                            onClick = {
                                if (isDownloadingUpdate) return@Button
                                isDownloadingUpdate = true
                                downloadProgress = 0
                                otaStatusMessage = "Завантаження Кінотека TV v${pendingRelease.versionName}..."
                                scope.launch {
                                    val res = TvOtaUpdater.downloadTvApk(context, pendingRelease) { pct ->
                                        downloadProgress = pct
                                    }
                                    isDownloadingUpdate = false
                                    res.fold(
                                        onSuccess = { apkFile ->
                                            val launched = TvOtaUpdater.launchInstaller(context, apkFile)
                                            otaStatusMessage = if (launched) {
                                                "Запущено інсталятор v${pendingRelease.versionName}"
                                            } else {
                                                "Дозвольте встановлення з невідомих джерел і натисніть «Оновити» ще раз"
                                            }
                                        },
                                        onFailure = { err ->
                                            otaStatusMessage = "Помилка завантаження: ${err.message ?: "перевірте мережу"}"
                                        }
                                    )
                                }
                            },
                            enabled = !isDownloadingUpdate,
                            shape = RoundedCornerShape(12.dp),
                            border = if (updateFocused) BorderStroke(2.5.dp, Color.White) else null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .onFocusChanged { updateFocused = it.isFocused }
                        ) {
                            if (isDownloadingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Завантаження $downloadProgress%...",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Оновити до v${pendingRelease.versionName}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                if (isCheckingUpdate) return@OutlinedButton
                                isCheckingUpdate = true
                                otaStatusMessage = null
                                scope.launch {
                                    val res = TvOtaUpdater.checkForUpdate()
                                    isCheckingUpdate = false
                                    res.fold(
                                        onSuccess = { release ->
                                            availableUpdate = release
                                            otaStatusMessage = if (release != null) {
                                                "Доступна версія v${release.versionName}"
                                            } else {
                                                "Встановлено останню версію (${BuildConfig.APP_VERSION_NAME})"
                                            }
                                        },
                                        onFailure = { err ->
                                            otaStatusMessage = err.message ?: "Не вдалося перевірити оновлення"
                                        }
                                    )
                                }
                            },
                            enabled = !isCheckingUpdate,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (updateFocused) 2.5.dp else 1.dp,
                                color = if (updateFocused) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .onFocusChanged { updateFocused = it.isFocused }
                        ) {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Перевірити оновлення",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                        OutlinedButton(
                            onClick = {
                                val accIntent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(accIntent) }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (autoSearchFocused) 2.5.dp else 1.dp,
                                color = when {
                                    autoSearchFocused -> MaterialTheme.colorScheme.primary
                                    autoSearchEnabled -> Color(0xFF4ADE80).copy(alpha = 0.55f)
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .onFocusChanged { autoSearchFocused = it.isFocused }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ManageSearch,
                                contentDescription = null,
                                tint = if (autoSearchEnabled) Color(0xFF4ADE80) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Автопошук у CloudStream: ${if (autoSearchEnabled) "Увімкнено" else "Вимкнено"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (autoSearchEnabled) Color(0xFF86EFAC) else MaterialTheme.colorScheme.onSurface
                            )
                        }

                    if (!canDrawOverlays) {
                        Button(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(intent) }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = if (overlayFocused) {
                                BorderStroke(2.5.dp, Color.White)
                            } else null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .onFocusChanged { overlayFocused = it.isFocused }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Надати дозвіл поверх вікон",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    if (!ignoringBattery) {
                        Button(
                            onClick = {
                                val directIntent = Intent(
                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                val started = runCatching { context.startActivity(directIntent) }.isSuccess
                                if (!started) {
                                    val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(fallback) }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = if (batteryFocused) {
                                BorderStroke(2.5.dp, Color.White)
                            } else null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .onFocusChanged { batteryFocused = it.isFocused }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BatteryChargingFull,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Вимкнути оптимізацію батареї",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
