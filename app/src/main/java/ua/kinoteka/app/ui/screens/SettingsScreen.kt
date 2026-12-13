package ua.kinoteka.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import ua.kinoteka.app.BuildConfig
import ua.kinoteka.app.data.local.CustomListEntity
import ua.kinoteka.app.data.model.AppUser
import ua.kinoteka.app.data.model.ColorPalette
import ua.kinoteka.app.data.model.ListDensity
import ua.kinoteka.app.data.model.ThemeMode
import ua.kinoteka.app.data.remote.TvDiagnosticLogs
import ua.kinoteka.app.ui.components.AdminUserManagementSheet
import ua.kinoteka.app.ui.components.CustomFirebaseDialog
import ua.kinoteka.app.ui.components.KinotekaDynamicLogo
import ua.kinoteka.app.ui.components.KinotekaSnackbarHost
import ua.kinoteka.app.ui.components.TabDeleteConfirmDialog
import ua.kinoteka.app.ui.components.UnifiedAiSettingsSpoiler
import ua.kinoteka.app.ui.components.UniversalConfigDialog
import ua.kinoteka.app.ui.viewmodel.LibraryTab
import ua.kinoteka.app.ui.viewmodel.MainViewModel
import ua.kinoteka.app.util.BackupManager
import ua.kinoteka.app.util.Formatters
import ua.kinoteka.app.util.NotificationHelper
import ua.kinoteka.app.util.SecureKeyStore
import ua.kinoteka.app.worker.NotificationAlarmScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class ApiKeyGuideInfo(
    val title: String,
    val instructions: String,
    val url: String
)

private data class VisualThemeOption(
    val id: String,
    val title: String,
    val headerBg: Color,
    val bodyBg: Color,
    val cardBg: Color,
    val accent: Color,
    val isSplitSystem: Boolean = false,
    val isCustomColor: Boolean = false,
    val isSelected: (ThemeMode, ColorPalette) -> Boolean,
    val onSelect: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenBulkImport: () -> Unit,
    onOpenEngineering: () -> Unit,
    onOpenQuickSignInExport: (preselectedUid: String?) -> Unit = {}
) {
    val savedPrefs by viewModel.savedPreferences.collectAsState()
    val prefs by viewModel.preferences.collectAsState() // Live preview state
    val auth by viewModel.authState.collectAsState()
    val customLists by viewModel.orderedCustomLists.collectAsState()
    val allTabs by viewModel.orderedTabs.collectAsState()
    val otherUsers by viewModel.otherRegisteredUsers.collectAsState()
    val allUsers by viewModel.registeredUsers.collectAsState()
    val adminManagedUsers by viewModel.adminManagedUsers.collectAsState()
    val isCurrentUserAdmin by viewModel.isCurrentUserAdmin.collectAsState()
    val otaState by viewModel.otaState.collectAsState()
    var showAdminUsersSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Live system notification / alarm / battery optimization permission states
    var notificationsAllowed by remember {
        mutableStateOf(NotificationHelper.areNotificationsEffectivelyEnabled(context))
    }
    var exactAlarmsAllowed by remember {
        mutableStateOf(NotificationHelper.canScheduleExactAlarms(context))
    }
    var batteryUnrestricted by remember {
        mutableStateOf(NotificationHelper.isIgnoringBatteryOptimizations(context))
    }

    DisposableEffect(lifecycleOwner, auth.isSignedIn) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsAllowed = NotificationHelper.areNotificationsEffectivelyEnabled(context)
                val exactNow = NotificationHelper.canScheduleExactAlarms(context)
                exactAlarmsAllowed = exactNow
                batteryUnrestricted = NotificationHelper.isIgnoringBatteryOptimizations(context)
                if (exactNow && auth.isSignedIn) {
                    NotificationAlarmScheduler.scheduleNext(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Revert unconfirmed live preview if leaving Settings without saving
    DisposableEffect(Unit) {
        onDispose {
            viewModel.cancelSettingsPreview()
        }
    }

    val hasUnsavedChanges = viewModel.hasEditableDiff(savedPrefs, prefs)
    val showResetAppearanceButton = prefs.hasNonDefaultAppearanceSettings || savedPrefs.hasNonDefaultAppearanceSettings

    // Collapsible accordions
    var adminExpanded by remember { mutableStateOf(false) }
    var sourcesExpanded by remember { mutableStateOf(false) }
    var appearanceExpanded by remember { mutableStateOf(true) }
    var notificationsExpanded by remember { mutableStateOf(false) }
    var cardFeaturesExpanded by remember { mutableStateOf(false) }
    var dataExpanded by remember { mutableStateOf(false) }
    var aboutExpanded by remember { mutableStateOf(false) }

    var showAccountModal by remember { mutableStateOf(false) }

    var editingDndTimeTarget by remember { mutableStateOf<String?>(null) } // "start" or "end"
    var isBackupBusy by remember { mutableStateOf(false) }
    var autoBackupInfo by remember { mutableStateOf(viewModel.getAutoBackupInfo()) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBackupBusy = true
            val res = runCatching {
                val json = viewModel.exportBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Не вдалося відкрити файл для запису")
                }
                json.toByteArray(Charsets.UTF_8).size
            }
            isBackupBusy = false
            res.fold(
                onSuccess = { bytes ->
                    val kb = String.format(java.util.Locale.US, "%.1f", bytes / 1024.0)
                    snackbarHostState.showSnackbar("Бекап збережено ($kb КБ)")
                },
                onFailure = { err ->
                    snackbarHostState.showSnackbar(err.message ?: "Помилка експорту бекапу")
                }
            )
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBackupBusy = true
            val rawRes = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Не вдалося прочитати файл бекапу")
                }
            }
            rawRes.fold(
                onSuccess = { raw ->
                    viewModel.restoreBackupFromJson(raw) { restoreRes ->
                        isBackupBusy = false
                        autoBackupInfo = viewModel.getAutoBackupInfo()
                        scope.launch {
                            restoreRes.fold(
                                onSuccess = { summary ->
                                    snackbarHostState.showSnackbar(
                                        "Відновлено: ${summary.restoredMovies} фільмів, ${summary.restoredLists} списків"
                                    )
                                },
                                onFailure = { err ->
                                    snackbarHostState.showSnackbar(err.message ?: "Помилка відновлення бекапу")
                                }
                            )
                        }
                    }
                },
                onFailure = { err ->
                    isBackupBusy = false
                    snackbarHostState.showSnackbar(err.message ?: "Не вдалося прочитати файл")
                }
            )
        }
    }

    var showFirebaseDialog by remember { mutableStateOf(false) }
    var showUniversalConfigDialog by remember { mutableStateOf(false) }
    var showManageListsDialog by remember { mutableStateOf(false) }
    var showCustomColorDialog by remember { mutableStateOf(false) }
    var showClearLibraryDialog by remember { mutableStateOf(false) }
    var showResetAllSettingsDialog by remember { mutableStateOf(false) }
    var isClearingLibrary by remember { mutableStateOf(false) }
    var shareTargetList by remember { mutableStateOf<CustomListEntity?>(null) }
    var renameTargetList by remember { mutableStateOf<String?>(null) }
    var deleteTargetTab by remember { mutableStateOf<LibraryTab?>(null) }
    var helpTooltipInfo by remember { mutableStateOf<Pair<String, String>?>(null) }
    var apiKeyGuideInfo by remember { mutableStateOf<ApiKeyGuideInfo?>(null) }
    var showAppDescriptionSheet by remember { mutableStateOf(false) }

    // 3 rapid taps on «Кінотека» -> App Description Bottom Sheet; 5 rapid taps on «Версія ...» -> Engineering Menu
    var brandTapCount by remember { mutableIntStateOf(0) }
    var lastBrandTapTime by remember { mutableLongStateOf(0L) }
    var versionTapCount by remember { mutableIntStateOf(0) }
    var lastTapTime by remember { mutableLongStateOf(0L) }

    val visualThemes = remember(prefs.themeMode, prefs.colorPalette, prefs.customAccentColorArgb) {
        val darkAccent = when (prefs.colorPalette) {
            ColorPalette.CUSTOM -> Color(prefs.customAccentColorArgb)
            ColorPalette.EMERALD -> Color(0xFF8AD8BE)
            ColorPalette.LAVENDER -> Color(0xFFD4BCFF)
            ColorPalette.BURGUNDY -> Color(0xFFFFB1C2)
            ColorPalette.BLUE -> Color(0xFF8AB4F8)
            else -> Color(0xFF82C8FF)
        }
        val customAccent = Color(prefs.customAccentColorArgb)
        val customHeader = lerp(Color(0xFFEDF2F9), customAccent, 0.16f)
        val customBody = lerp(Color(0xFFFBFCFE), customAccent, 0.04f)
        // Exact symmetric 3x3 grid order:
        // Row 1: Блакитна, Синя, Лавандова
        // Row 2: Смарагдова, Бургунді, Темна
        // Row 3: AMOLED, Як у системи, Власний колір
        listOf(
            VisualThemeOption(
                id = "sky_blue",
                title = "Блакитна",
                headerBg = Color(0xFFE7F2FE),
                bodyBg = Color(0xFFF8FBFF),
                cardBg = Color(0xFFFFFFFF),
                accent = Color(0xFF1B64D8),
                isSelected = { mode, pal -> mode == ThemeMode.LIGHT && pal == ColorPalette.SKY_BLUE },
                onSelect = {
                    viewModel.updateSettingsPreview {
                        it.copy(themeMode = ThemeMode.LIGHT, colorPalette = ColorPalette.SKY_BLUE)
                    }
                }
            ),
            VisualThemeOption(
                id = "blue",
                title = "Синя",
                headerBg = Color(0xFFE5EBFA),
                bodyBg = Color(0xFFFAFBFD),
                cardBg = Color(0xFFFFFFFF),
                accent = Color(0xFF164396),
                isSelected = { mode, pal -> mode == ThemeMode.LIGHT && pal == ColorPalette.BLUE },
                onSelect = {
                    viewModel.updateSettingsPreview {
                        it.copy(themeMode = ThemeMode.LIGHT, colorPalette = ColorPalette.BLUE)
                    }
                }
            ),
            VisualThemeOption(
                id = "lavender",
                title = "Лавандова",
                headerBg = Color(0xFFEEE6FA),
                bodyBg = Color(0xFFFDFBFF),
                cardBg = Color(0xFFFFFFFF),
                accent = Color(0xFF6B5698),
                isSelected = { mode, pal -> mode == ThemeMode.LIGHT && pal == ColorPalette.LAVENDER },
                onSelect = {
                    viewModel.updateSettingsPreview {
                        it.copy(themeMode = ThemeMode.LIGHT, colorPalette = ColorPalette.LAVENDER)
                    }
                }
            ),
            VisualThemeOption(
                id = "emerald",
                title = "Смарагдова",
                headerBg = Color(0xFFE2F1EB),
                bodyBg = Color(0xFFF3F8F6),
                cardBg = Color(0xFFFFFFFF),
                accent = Color(0xFF1F6E58),
                isSelected = { mode, pal -> mode == ThemeMode.LIGHT && pal == ColorPalette.EMERALD },
                onSelect = {
                    viewModel.updateSettingsPreview {
                        it.copy(themeMode = ThemeMode.LIGHT, colorPalette = ColorPalette.EMERALD)
                    }
                }
            ),
            VisualThemeOption(
                id = "burgundy",
                title = "Бургунді",
                headerBg = Color(0xFFF7E6EC),
                bodyBg = Color(0xFFFFFBFC),
                cardBg = Color(0xFFFFFFFF),
                accent = Color(0xFF831D3B),
                isSelected = { mode, pal -> mode == ThemeMode.LIGHT && pal == ColorPalette.BURGUNDY },
                onSelect = {
                    viewModel.updateSettingsPreview {
                        it.copy(themeMode = ThemeMode.LIGHT, colorPalette = ColorPalette.BURGUNDY)
                    }
                }
            ),
            VisualThemeOption(
                id = "dark",
                title = "Темна",
                headerBg = Color(0xFF1B2430),
                bodyBg = Color(0xFF0F141B),
                cardBg = Color(0xFF161E28),
                accent = darkAccent,
                isSelected = { mode, _ -> mode == ThemeMode.DARK },
                onSelect = {
                    viewModel.updateSettingsPreview { it.copy(themeMode = ThemeMode.DARK) }
                }
            ),
            VisualThemeOption(
                id = "amoled",
                title = "AMOLED",
                headerBg = Color(0xFF12141B),
                bodyBg = Color(0xFF000000),
                cardBg = Color(0xFF0B0D12),
                accent = darkAccent,
                isSelected = { mode, _ -> mode == ThemeMode.AMOLED },
                onSelect = {
                    viewModel.updateSettingsPreview { it.copy(themeMode = ThemeMode.AMOLED) }
                }
            ),
            VisualThemeOption(
                id = "system",
                title = "Як у системи",
                headerBg = Color(0xFFE7F2FE),
                bodyBg = Color(0xFFF8FBFF),
                cardBg = Color(0xFFFFFFFF),
                accent = Color(0xFF4A6FA5),
                isSplitSystem = true,
                isSelected = { mode, pal -> mode == ThemeMode.SYSTEM && pal == ColorPalette.SYSTEM },
                onSelect = {
                    viewModel.updateSettingsPreview {
                        it.copy(themeMode = ThemeMode.SYSTEM, colorPalette = ColorPalette.SYSTEM)
                    }
                }
            ),
            VisualThemeOption(
                id = "custom",
                title = "Власний колір",
                headerBg = customHeader,
                bodyBg = customBody,
                cardBg = Color(0xFFFFFFFF),
                accent = customAccent,
                isCustomColor = true,
                isSelected = { _, pal -> pal == ColorPalette.CUSTOM },
                onSelect = { showCustomColorDialog = true }
            )
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { KinotekaSnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Налаштування") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            // Live Preview explicit Save / Cancel bar with smooth slide + fade
            AnimatedVisibility(
                visible = hasUnsavedChanges,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = tween(240, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(200, easing = FastOutSlowInEasing)),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(170, easing = FastOutSlowInEasing))
            ) {
                val saveInteraction = remember { MutableInteractionSource() }
                val savePressed by saveInteraction.collectIsPressedAsState()
                val saveScale by animateFloatAsState(
                    targetValue = if (savePressed) 0.96f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "settingsSaveScale"
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.cancelSettingsPreview() },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Скасувати")
                        }

                        Button(
                            onClick = {
                                viewModel.commitSettingsPreview {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Налаштування збережено")
                                    }
                                }
                            },
                            interactionSource = saveInteraction,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer {
                                    scaleX = saveScale
                                    scaleY = saveScale
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Зберегти")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Single-tap «Акаунт» card (visible only when signed in; no expand chevron)
            if (auth.isSignedIn) {
                val accountCardShape = RoundedCornerShape(16.dp)
                val displayNameLabel = savedPrefs.displayName.trim()
                val emailLabel = auth.email.orEmpty()
                val accountSubtitle = when {
                    displayNameLabel.isNotBlank() && emailLabel.isNotBlank() -> "$displayNameLabel · $emailLabel"
                    displayNameLabel.isNotBlank() -> displayNameLabel
                    emailLabel.isNotBlank() -> emailLabel
                    else -> "Авторизовано"
                }
                Surface(
                    shape = accountCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(accountCardShape)
                        .clickable { showAccountModal = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Акаунт",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = accountSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 1.5. Admin-only «Адміністрування» & «Джерела» (APIs, Unified AI & external services)
            if (auth.isSignedIn && isCurrentUserAdmin) {
                val activeCount = adminManagedUsers.count { !it.isPending }
                val pendingCount = adminManagedUsers.count { it.isPending }

                SettingsAccordionCard(
                    title = "Адміністрування",
                    subtitle = "Користувачів: ${adminManagedUsers.size} · Акаунти, видимість та швидкий вхід",
                    expanded = adminExpanded,
                    onToggle = { adminExpanded = !adminExpanded }
                ) {
                    val usersRowShape = RoundedCornerShape(12.dp)
                    Surface(
                        shape = usersRowShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(usersRowShape)
                            .clickable { showAdminUsersSheet = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Керування користувачами",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Активних: $activeCount · Очікують: $pendingCount · Паролі, видимість, видалення",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Prominent lightweight Quick Sign-In Bundle Export button (opens full-screen destination)
                    Button(
                        onClick = { onOpenQuickSignInExport(null) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Експортувати файл швидкого входу",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // 1.6. Admin-only «Джерела» spoiler — EXCLUSIVELY APIs, AI & external services
                val activeAiCount = savedPrefs.aiRoutingConfig.providers.values.count { it.isActiveForRouting }
                val sourcesSubtitle = buildString {
                    val serviceKeys = listOf(savedPrefs.tmdbApiKeyOverride, savedPrefs.omdbApiKeyOverride).count { it.isNotBlank() }
                    append("API-ключі ($serviceKeys/2)")
                    append(" · ШІ-провайдери: $activeAiCount")
                    auth.projectId?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                }
                SettingsAccordionCard(
                    title = "Джерела",
                    subtitle = sourcesSubtitle,
                    expanded = sourcesExpanded,
                    onToggle = { sourcesExpanded = !sourcesExpanded }
                ) {
                    Text(
                        text = "Єдине джерело правди для всіх користувачів: збережені ключі та маршрутизація ШІ автоматично синхронізуються через Firebase (запис доступний лише адміністратору).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val savedTmdbMask = remember(savedPrefs.tmdbApiKeyOverride) {
                        SecureKeyStore.maskKey(savedPrefs.tmdbApiKeyOverride)
                    }
                    val savedOmdbMask = remember(savedPrefs.omdbApiKeyOverride) {
                        SecureKeyStore.maskKey(savedPrefs.omdbApiKeyOverride)
                    }

                    ApiKeyOverrideField(
                        label = if (savedTmdbMask.isNotBlank()) "TMDB API Key ($savedTmdbMask)" else "TMDB API Key / Token",
                        value = prefs.tmdbApiKeyOverride,
                        onValueChange = { v -> viewModel.updateSettingsPreview { it.copy(tmdbApiKeyOverride = v) } },
                        onWhereToGetClick = {
                            apiKeyGuideInfo = ApiKeyGuideInfo(
                                title = "Де взяти TMDB API Key",
                                instructions = "Увійдіть на themoviedb.org і відкрийте Налаштування → API.\nСкопіюйте API Key (v3 auth) або API Read Access Token і вставте у поле.",
                                url = "https://www.themoviedb.org/settings/api"
                            )
                        },
                        onHelpClick = {
                            helpTooltipInfo = "TMDB API" to
                                "Використовується для пошуку фільмів, серіалів, постерів, описів українською, спецвипусків та трейлерів. Ключ шифрується локально та синхронізується через Firebase."
                        }
                    )

                    ApiKeyOverrideField(
                        label = if (savedOmdbMask.isNotBlank()) "OMDb API Key ($savedOmdbMask)" else "OMDb API Key",
                        value = prefs.omdbApiKeyOverride,
                        onValueChange = { v -> viewModel.updateSettingsPreview { it.copy(omdbApiKeyOverride = v) } },
                        onWhereToGetClick = {
                            apiKeyGuideInfo = ApiKeyGuideInfo(
                                title = "Де взяти OMDb API Key",
                                instructions = "Відкрийте omdbapi.com, оберіть безкоштовний тариф FREE та вкажіть свій email.\nПідтвердіть лист на пошті й скопіюйте надісланий ключ у це поле.",
                                url = "https://www.omdbapi.com/apikey.aspx"
                            )
                        },
                        onHelpClick = {
                            helpTooltipInfo = "OMDb API" to
                                "Використовується для одноразового отримання офіційного рейтингу IMDb під час додавання фільму."
                        }
                    )

                    // Single unified collapsible AI spoiler inside «Джерела»
                    UnifiedAiSettingsSpoiler(
                        aiConfig = savedPrefs.aiRoutingConfig,
                        showGeminiTabButton = savedPrefs.showGeminiTabButton,
                        onToggleGeminiTabButton = { viewModel.setShowGeminiTabButton(it) },
                        onSaveAiConfig = { nextCfg, allowClear ->
                            viewModel.saveAiRoutingConfig(nextCfg, allowClearKey = allowClear)
                        },
                        onTestProvider = { providerSettings ->
                            viewModel.testAiProvider(providerSettings)
                        },
                        onNotify = { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        modifier = Modifier.padding(vertical = 2.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showFirebaseDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Свій Firebase",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { showUniversalConfigDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Імпорт конфігу",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 2. Вигляд (Live preview changes before Save/Cancel)
            SettingsAccordionCard(
                title = "Вигляд",
                subtitle = "${prefs.colorPalette.labelUk} · ${prefs.themeMode.labelUk}",
                expanded = appearanceExpanded,
                onToggle = { appearanceExpanded = !appearanceExpanded }
            ) {
                Text(
                    text = "Тема та палітра",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visualThemes.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { option ->
                                VisualThemePreviewCard(
                                    option = option,
                                    selected = option.isSelected(prefs.themeMode, prefs.colorPalette),
                                    onClick = option.onSelect,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Колонки у режимі «Полиця»",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4).forEach { cols ->
                        SelectableFlatPill(
                            label = "$cols колонки",
                            selected = prefs.shelfColumns == cols,
                            onClick = {
                                viewModel.updateSettingsPreview { it.copy(shelfColumns = cols) }
                            }
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Щільність у режимі «Список»",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ListDensity.entries.forEach { density ->
                        SelectableFlatPill(
                            label = density.labelUk,
                            selected = prefs.listDensity == density,
                            onClick = {
                                viewModel.updateSettingsPreview { it.copy(listDensity = density) }
                            }
                        )
                    }
                }
            }

            if (auth.isSignedIn) {
                // 3. Сповіщення та «Не турбувати»
                val grantedPermCount = listOf(
                    notificationsAllowed,
                    exactAlarmsAllowed,
                    batteryUnrestricted
                ).count { it }
                val notifSubtitle = when {
                    !notificationsAllowed -> "Потрібен дозвіл сповіщень"
                    savedPrefs.dndEnabled -> "Не турбувати: ${savedPrefs.dndStartFormatted}–${savedPrefs.dndEndFormatted}"
                    grantedPermCount == 3 -> "Усі системні дозволи активні"
                    else -> "Дозволів: $grantedPermCount / 3"
                }
                SettingsAccordionCard(
                    title = "Сповіщення",
                    subtitle = notifSubtitle,
                    expanded = notificationsExpanded,
                    onToggle = { notificationsExpanded = !notificationsExpanded }
                ) {
                // 1. «Не турбувати» toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Не турбувати",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Без звуку та вібрації у цей час",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = savedPrefs.dndEnabled,
                        onCheckedChange = { viewModel.setDndEnabled(it) }
                    )
                }

                // Collapse ONLY the time-range picker when DND is OFF; keep «Тихі сповіщення» stably visible
                AnimatedVisibility(
                    visible = savedPrefs.dndEnabled,
                    enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) +
                        fadeIn(tween(200, easing = FastOutSlowInEasing)),
                    exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) +
                        fadeOut(tween(150, easing = FastOutSlowInEasing))
                ) {
                    // Side-by-side interactive time-picker pills (default 23:00 — 07:00)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DndTimePill(
                            label = "З",
                            timeText = savedPrefs.dndStartFormatted,
                            enabled = savedPrefs.dndEnabled,
                            onClick = { if (savedPrefs.dndEnabled) editingDndTimeTarget = "start" },
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "—",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        DndTimePill(
                            label = "До",
                            timeText = savedPrefs.dndEndFormatted,
                            enabled = savedPrefs.dndEnabled,
                            onClick = { if (savedPrefs.dndEnabled) editingDndTimeTarget = "end" },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 2. «Тихі сповіщення» toggle — stably visible, dimmed & disabled when DND is OFF
                val silentRowAlpha by animateFloatAsState(
                    targetValue = if (savedPrefs.dndEnabled) 1f else 0.45f,
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    label = "dndSilentAlpha"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(silentRowAlpha),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Тихі сповіщення",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Показувати у шторці без звуку та вібрації під час «Не турбувати»",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = savedPrefs.dndSilentNotifications,
                        enabled = savedPrefs.dndEnabled,
                        onCheckedChange = { viewModel.setDndSilentNotifications(it) }
                    )
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )

                // 2.5. «Нагадування про релізи» toggle (enabled by default)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Нагадування про релізи",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Світові та цифрові прем'єри для стрічок у «Подивитись»",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = savedPrefs.releaseNotificationsEnabled,
                        onCheckedChange = { viewModel.setReleaseNotificationsEnabled(it) }
                    )
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )

                // 3. Three Live System Permission Checkmarks
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SystemPermissionStatusRow(
                        label = "Сповіщення дозволені",
                        granted = notificationsAllowed,
                        onClick = { NotificationHelper.openNotificationSettings(context) }
                    )
                    SystemPermissionStatusRow(
                        label = "Точні будильники дозволені",
                        granted = exactAlarmsAllowed,
                        onClick = { NotificationHelper.openExactAlarmSettings(context) }
                    )
                    SystemPermissionStatusRow(
                        label = "Обмеження батареї вимкнено",
                        granted = batteryUnrestricted,
                        onClick = { NotificationHelper.openBatteryOptimizationSettings(context) }
                    )
                }
            }

            // 4. Функції карток (Де подивитись, Відкрити на TV, Спеціальні епізоди, Схожі)
            val activeCardFeaturesCount = listOf(
                savedPrefs.showWhereToWatchButton,
                savedPrefs.isTvSyncEnabled,
                savedPrefs.showSpecialEpisodes,
                savedPrefs.showSimilarFilms
            ).count { it }
            SettingsAccordionCard(
                title = "Функції карток",
                subtitle = "Увімкнено: $activeCardFeaturesCount з 4 · Де подивитись, TV, спецвипуски, схожі",
                expanded = cardFeaturesExpanded,
                onToggle = { cardFeaturesExpanded = !cardFeaturesExpanded }
            ) {
                // Persisted «Кнопка «Де подивитись»» toggle (OFF by default)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Кнопка «Де подивитись»",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Показувати пошук в онлайн-кінотеатрах на картках фільмів і серіалів",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = savedPrefs.showWhereToWatchButton,
                        onCheckedChange = { viewModel.setShowWhereToWatchButton(it) }
                    )
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )

                // Opt-in «Відкрити на TV (CloudStream)» toggle (OFF by default)
                var tvPairingCodeInput by remember { mutableStateOf("") }
                var isPairingTv by remember { mutableStateOf(false) }
                var tvPairingError by remember { mutableStateOf<String?>(null) }
                var showTvLogsSheet by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Відкрити на TV (CloudStream)",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Запуск джерел із «Де подивитись» прямо у CloudStream на Android TV",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = savedPrefs.isTvSyncEnabled,
                        onCheckedChange = { enabled ->
                            tvPairingError = null
                            viewModel.setTvSyncEnabled(enabled)
                        }
                    )
                }

                AnimatedVisibility(
                    visible = savedPrefs.isTvSyncEnabled,
                    enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(150))
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (savedPrefs.pairedTvDeviceId.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CastConnected,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Підключено до телевізора",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showTvLogsSheet = true },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Terminal,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Логи ТБ",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            tvPairingError = null
                                            showTvLogsSheet = false
                                            viewModel.unpairTvDevice()
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Телевізор відключено")
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "Відключити",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.error,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "Відкрийте застосунок «Кінотека TV» на телевізорі та введіть 4-значний код:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = tvPairingCodeInput,
                                        onValueChange = { raw ->
                                            tvPairingCodeInput = raw.filter(Char::isDigit).take(4)
                                            tvPairingError = null
                                        },
                                        enabled = !isPairingTv,
                                        label = { Text("Код із TV") },
                                        placeholder = { Text("1234") },
                                        singleLine = true,
                                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            if (isPairingTv || tvPairingCodeInput.length != 4) return@Button
                                            isPairingTv = true
                                            tvPairingError = null
                                            scope.launch {
                                                viewModel.pairTvByCode(tvPairingCodeInput).fold(
                                                    onSuccess = {
                                                        tvPairingCodeInput = ""
                                                        isPairingTv = false
                                                        snackbarHostState.showSnackbar("Телевізор успішно підключено")
                                                    },
                                                    onFailure = { err ->
                                                        tvPairingError = err.message ?: "Не вдалося підключитися"
                                                        isPairingTv = false
                                                    }
                                                )
                                            }
                                        },
                                        enabled = !isPairingTv && tvPairingCodeInput.length == 4,
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                                    ) {
                                        if (isPairingTv) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Tv,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Підключити")
                                        }
                                    }
                                }
                                if (!tvPairingError.isNullOrBlank()) {
                                    Text(
                                        text = tvPairingError!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                if (showTvLogsSheet && savedPrefs.pairedTvDeviceId.isNotBlank()) {
                    TvDiagnosticLogsBottomSheet(
                        tvDeviceId = savedPrefs.pairedTvDeviceId,
                        viewModel = viewModel,
                        onDismiss = { showTvLogsSheet = false }
                    )
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )

                // «Де подивитись» playback target routing (Auto / Always TV / Always This Device)
                val localCloudStreamPkg = remember(context) {
                    ua.kinoteka.app.util.CloudStreamLauncher.findInstalledPackage(context)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Ціль запуску «Де подивитись»",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (localCloudStreamPkg != null) {
                            "Локальний CloudStream знайдено на цьому пристрої"
                        } else {
                            "Локальний CloudStream на цьому пристрої не знайдено"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (localCloudStreamPkg != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ua.kinoteka.app.data.model.WatchTargetMode.entries.forEach { mode ->
                            val selected = savedPrefs.watchTargetMode == mode
                            val chipShape = RoundedCornerShape(10.dp)
                            Surface(
                                shape = chipShape,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(chipShape)
                                    .clickable { viewModel.setWatchTargetMode(mode) }
                            ) {
                                Text(
                                    text = mode.labelUk,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = savedPrefs.watchTargetMode.descriptionUk,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (localCloudStreamPkg != null || savedPrefs.watchTargetMode == ua.kinoteka.app.data.model.WatchTargetMode.ALWAYS_LOCAL) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Локальний ADB автопошук (127.0.0.1)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Необов'язково: автоматичне введення назви в локальний CloudStream через локальний ADB-порт",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = savedPrefs.localAdbEnabled,
                                onCheckedChange = { viewModel.setLocalAdbEnabled(it) }
                            )
                        }
                        AnimatedVisibility(visible = savedPrefs.localAdbEnabled) {
                            var portDraft by remember(savedPrefs.localAdbPort) {
                                mutableStateOf(savedPrefs.localAdbPort.toString())
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = portDraft,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(5)
                                        portDraft = digits
                                        digits.toIntOrNull()?.takeIf { it in 1..65535 }?.let { validPort ->
                                            viewModel.setLocalAdbPort(validPort)
                                        }
                                    },
                                    label = { Text("Порт 127.0.0.1") },
                                    prefix = { Text("127.0.0.1:") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )

                // «Спеціальні епізоди» toggle (TV Season 0 specials grouped by holiday/theme)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Спеціальні епізоди",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Святкові та додаткові спецвипуски (Season 0) на картках серіалів",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = savedPrefs.showSpecialEpisodes,
                        onCheckedChange = { viewModel.setShowSpecialEpisodes(it) }
                    )
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )

                // «Тематичні серії серіалів» toggle (OFF by default)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Тематичні серії серіалів",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Блок «Тематичні та святкові серії» зі звичайних сезонів на картках серіалів",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = savedPrefs.showThemedEpisodes,
                        onCheckedChange = { viewModel.setShowThemedEpisodes(it) }
                    )
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )

                // «Схожі» toggle (lazy TMDB + AI recommendations spoiler on movie & TV cards)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Схожі",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Підбірка схожих фільмів і серіалів із коротким поясненням на картках",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = savedPrefs.showSimilarFilms,
                        onCheckedChange = { viewModel.setShowSimilarFilms(it) }
                    )
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )

                // Customizable vertical order of the 3 TV series accordion blocks
                val blockOrder = savedPrefs.seriesBlockOrder
                val isDefaultOrder = blockOrder == ua.kinoteka.app.data.model.SeriesAccordionBlock.defaultOrder
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Порядок блоків на картці серіалу",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Налаштуйте розташування секцій за допомогою стрілок ↑ / ↓",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isDefaultOrder) {
                            TextButton(
                                onClick = { viewModel.resetSeriesBlockOrder() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Скинути", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    blockOrder.forEachIndexed { idx, block ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}.",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = block.labelUk,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val next = blockOrder.toMutableList()
                                            val moved = next.removeAt(idx)
                                            next.add(idx - 1, moved)
                                            viewModel.setSeriesBlockOrder(next)
                                        }
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Вгору",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (idx < blockOrder.lastIndex) {
                                            val next = blockOrder.toMutableList()
                                            val moved = next.removeAt(idx)
                                            next.add(idx + 1, moved)
                                            viewModel.setSeriesBlockOrder(next)
                                        }
                                    },
                                    enabled = idx < blockOrder.lastIndex,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Вниз",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Дані та бібліотека (масовий імпорт, вкладки/списки, бекапи, очищення)
            SettingsAccordionCard(
                title = "Дані та бібліотека",
                subtitle = "Вкладки (${allTabs.size}) · Імпорт, бекап та очищення",
                expanded = dataExpanded,
                onToggle = { dataExpanded = !dataExpanded }
            ) {
                OutlinedButton(
                    onClick = onOpenBulkImport,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Масовий імпорт")
                }

                OutlinedButton(
                    onClick = { showManageListsDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Керування вкладками та списками")
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )

                // Lightweight Local JSON Backup & Restore
                OutlinedButton(
                    onClick = { exportBackupLauncher.launch(BackupManager.defaultExportFilename()) },
                    enabled = !isBackupBusy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Експорт бекапу (.json)")
                }

                OutlinedButton(
                    onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    enabled = !isBackupBusy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBackupBusy) "Обробка..." else "Відновити з бекапу")
                }

                autoBackupInfo?.let { info ->
                    val kb = String.format(java.util.Locale.US, "%.1f", info.sizeBytes / 1024.0)
                    TextButton(
                        onClick = {
                            isBackupBusy = true
                            viewModel.restoreFromAutoBackup { res ->
                                isBackupBusy = false
                                scope.launch {
                                    res.fold(
                                        onSuccess = { summary ->
                                            snackbarHostState.showSnackbar(
                                                "Автобекап відновлено: ${summary.restoredMovies} фільмів, ${summary.restoredLists} списків"
                                            )
                                        },
                                        onFailure = { err ->
                                            snackbarHostState.showSnackbar(
                                                err.message ?: "Помилка відновлення автобекапу"
                                            )
                                        }
                                    )
                                }
                            }
                        },
                        enabled = !isBackupBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Відновити з автобекапу (${Formatters.formatDate(info.lastModified)} · $kb КБ)",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )

                OutlinedButton(
                    onClick = { showClearLibraryDialog = true },
                    enabled = !isClearingLibrary,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isClearingLibrary) "Очищення..." else "Очистити мою бібліотеку",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            } // end if (auth.isSignedIn)

            // Collapsible «Про застосунок» section with concise overview and centered author links
            SettingsAccordionCard(
                title = "Про застосунок",
                subtitle = "Кінотека • Версія ${BuildConfig.APP_VERSION_NAME}",
                expanded = aboutExpanded,
                onToggle = { aboutExpanded = !aboutExpanded }
            ) {
                Text(
                    text = "Кінотека — персональна бібліотека фільмів, серіалів та мультфільмів із хмарною синхронізацією Firebase, спільними добірками з друзями, стеками франшиз та нагадуваннями про прем'єри.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AuthorLinksRow()
            }

            // Unified global «↺ Скинути налаштування» button (with confirmation dialog; preserves Firestore library, custom lists & API keys)
            OutlinedButton(
                onClick = { showResetAllSettingsDialog = true },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Скинути налаштування")
            }

            // Manual OTA update check button right above the footer
            OutlinedButton(
                onClick = {
                    viewModel.checkForOtaUpdateManual { msg ->
                        scope.launch {
                            snackbarHostState.showSnackbar(msg)
                        }
                    }
                },
                enabled = !otaState.isChecking && !otaState.isDownloading,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                if (otaState.isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Перевірка оновлень...")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Перевірити оновлення")
                }
            }

            // Footer: «Кінотека • Версія 1.1.2»
            // 3 rapid taps on «Кінотека» -> Half-screen App Description sheet
            // 5 rapid taps on «Версія ...» -> Engineering Menu
            val footerStyle = MaterialTheme.typography.bodySmall.copy(
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            )
            val footerChipShape = RoundedCornerShape(6.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Кінотека",
                    style = footerStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(footerChipShape)
                        .clickable {
                            val now = System.currentTimeMillis()
                            if (now - lastBrandTapTime <= 1200L) {
                                brandTapCount++
                            } else {
                                brandTapCount = 1
                            }
                            lastBrandTapTime = now
                            if (brandTapCount >= 3) {
                                brandTapCount = 0
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                showAppDescriptionSheet = true
                            }
                        }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "•",
                    style = footerStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "Версія ${BuildConfig.APP_VERSION_NAME}",
                    style = footerStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(footerChipShape)
                        .clickable {
                            val now = System.currentTimeMillis()
                            if (now - lastTapTime <= 1200L) {
                                versionTapCount++
                            } else {
                                versionTapCount = 1
                            }
                            lastTapTime = now
                            if (versionTapCount >= 5) {
                                versionTapCount = 0
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenEngineering()
                            }
                        }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }
        }
        }
    }

    if (showAdminUsersSheet && isCurrentUserAdmin) {
        AdminUserManagementSheet(
            allUsers = allUsers,
            managedUsers = adminManagedUsers,
            onDismiss = { showAdminUsersSheet = false },
            onAddPendingUser = { email, displayName ->
                viewModel.adminAddPendingUser(email, displayName)
            },
            onProvisionNewUser = { email, password, displayName ->
                viewModel.adminProvisionNewUser(email, password, displayName)
            },
            onUpdateAllowedContacts = { targetUid, allowedContacts ->
                viewModel.adminUpdateAllowedContacts(targetUid, allowedContacts)
            },
            onUpdateUserCredentials = { targetUser, newName, newEmail, curPass, newPass ->
                viewModel.adminUpdateUserProfileAndCredentials(targetUser, newName, newEmail, curPass, newPass)
            },
            onSendPasswordReset = { email ->
                viewModel.adminSendPasswordReset(email)
            },
            onDeleteUser = { targetUser ->
                viewModel.adminDeleteUserPreservingHistory(targetUser)
            },
            onExportQuickSignInForUser = { user ->
                showAdminUsersSheet = false
                onOpenQuickSignInExport(user.uid)
            },
            onNotify = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        )
    }

    if (showCustomColorDialog) {
        CustomColorPickerDialog(
            initialColor = Color(prefs.customAccentColorArgb),
            onDismiss = { showCustomColorDialog = false },
            onSelectColor = { picked ->
                val argb = picked.toArgb().toLong() and 0xFFFFFFFFL
                viewModel.applyCustomAccentColorImmediately(argb)
                showCustomColorDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar("Власний колір застосовано")
                }
            }
        )
    }

    editingDndTimeTarget?.let { target ->
        val isStart = target == "start"
        val pickerState = rememberTimePickerState(
            initialHour = if (isStart) savedPrefs.dndStartHour else savedPrefs.dndEndHour,
            initialMinute = if (isStart) savedPrefs.dndStartMinute else savedPrefs.dndEndMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { editingDndTimeTarget = null },
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = {
                Text(if (isStart) "Початок «Не турбувати»" else "Завершення «Не турбувати»")
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isStart) {
                            viewModel.setDndStartTime(pickerState.hour, pickerState.minute)
                        } else {
                            viewModel.setDndEndTime(pickerState.hour, pickerState.minute)
                        }
                        if (!savedPrefs.dndEnabled) {
                            viewModel.setDndEnabled(true)
                        }
                        editingDndTimeTarget = null
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Готово")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingDndTimeTarget = null }) {
                    Text("Скасувати")
                }
            }
        )
    }

    if (showManageListsDialog) {
        val customMap = remember(customLists) { customLists.associateBy { it.name } }
        ManageListsSettingsDialog(
            tabs = allTabs,
            onDismiss = { showManageListsDialog = false },
            onCreateList = { name, onDone ->
                viewModel.createCustomList(name, isShared = false, onDone = onDone)
            },
            onSetMainTab = { tab ->
                viewModel.setMainTab(tab.id)
                scope.launch {
                    snackbarHostState.showSnackbar("Головна вкладка: «${tab.title}»")
                }
            },
            onOpenShareDialog = { tab ->
                customMap[tab.id]?.let { shareTargetList = it }
            },
            onMoveUp = { idx -> if (idx > 0) viewModel.moveTabAndCommit(idx, idx - 1) },
            onMoveDown = { idx -> if (idx < allTabs.lastIndex) viewModel.moveTabAndCommit(idx, idx + 1) },
            onRename = { tab -> renameTargetList = tab.id },
            onDelete = { tab -> deleteTargetTab = tab }
        )
    }

    shareTargetList?.let { target ->
        SharedListAccessDialog(
            listName = target.name,
            initialShared = target.isShared,
            initialSelectedUids = target.sharedWithUids,
            otherUsers = otherUsers,
            onDismiss = { shareTargetList = null },
            onSave = { isShared, selectedUids ->
                viewModel.updateCustomListSharing(target.name, isShared, selectedUids)
                shareTargetList = null
            }
        )
    }

    renameTargetList?.let { oldName ->
        RenameListDialog(
            oldName = oldName,
            onDismiss = { renameTargetList = null },
            onConfirm = { newName, onError ->
                viewModel.renameCustomList(oldName, newName) { res ->
                    res.fold(
                        onSuccess = { renameTargetList = null },
                        onFailure = { onError(it.message ?: "Помилка") }
                    )
                }
            }
        )
    }

    deleteTargetTab?.let { target ->
        val remaining = allTabs.filter { it.id != target.id }
        TabDeleteConfirmDialog(
            tab = target,
            remainingTabs = remaining,
            onDismiss = { deleteTargetTab = null },
            onConfirmDelete = { replacementMainId ->
                viewModel.deleteTab(target, replacementMainId)
                deleteTargetTab = null
                scope.launch {
                    snackbarHostState.showSnackbar("Вкладку «${target.title}» видалено")
                }
            }
        )
    }

    if (showResetAllSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showResetAllSettingsDialog = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Скинути налаштування?") },
            text = {
                Text(
                    "Усі локальні налаштування (тема, вигляд, перемикач «Де подивитись», порядок і головна вкладка, видалені системні вкладки та фільтри) буде повернуто до стандартних.\n\nФільми, власні списки в хмарі та API-ключі збережуться."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetAllSettingsDialog = false
                        viewModel.resetAllLocalSettingsToDefaults {
                            scope.launch {
                                snackbarHostState.showSnackbar("Усі налаштування скинуто до стандартних")
                            }
                        }
                    }
                ) {
                    Text("Скинути", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetAllSettingsDialog = false }) {
                    Text("Скасувати")
                }
            }
        )
    }

    if (showClearLibraryDialog) {
        AlertDialog(
            onDismissRequest = { if (!isClearingLibrary) showClearLibraryDialog = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Очистити мою бібліотеку?") },
            text = {
                Text("Видалити всі ваші особисті фільми та списки? Спільні списки залишаться без змін.")
            },
            confirmButton = {
                TextButton(
                    enabled = !isClearingLibrary,
                    onClick = {
                        isClearingLibrary = true
                        viewModel.clearPersonalLibrary { res ->
                            isClearingLibrary = false
                            showClearLibraryDialog = false
                            scope.launch {
                                res.fold(
                                    onSuccess = {
                                        snackbarHostState.showSnackbar("Особисту бібліотеку очищено")
                                    },
                                    onFailure = { err ->
                                        snackbarHostState.showSnackbar(
                                            err.message ?: "Помилка очищення бібліотеки"
                                        )
                                    }
                                )
                            }
                        }
                    }
                ) {
                    Text(
                        text = if (isClearingLibrary) "Очищення..." else "Очистити",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isClearingLibrary,
                    onClick = { showClearLibraryDialog = false }
                ) {
                    Text("Скасувати")
                }
            }
        )
    }

    if (showAccountModal && auth.isSignedIn) {
        AccountProfileDialog(
            email = auth.email.orEmpty(),
            initialDisplayName = savedPrefs.displayName,
            onDismiss = { showAccountModal = false },
            onSaveDisplayName = { newName ->
                viewModel.saveDisplayNameImmediate(newName) {
                    showAccountModal = false
                    scope.launch {
                        snackbarHostState.showSnackbar("Ім'я користувача збережено")
                    }
                }
            },
            onSignOut = {
                showAccountModal = false
                viewModel.signOut()
                Toast.makeText(context, "Ви вийшли з акаунту", Toast.LENGTH_SHORT).show()
                onBack()
            }
        )
    }

    if (showUniversalConfigDialog && isCurrentUserAdmin) {
        UniversalConfigDialog(
            onDismiss = { showUniversalConfigDialog = false },
            onApplyConfig = { cfg ->
                val res = viewModel.applyUniversalConfig(cfg)
                if (res.isSuccess) {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            "Імпортовано: ${cfg.summaryLabels().joinToString(", ")}"
                        )
                    }
                }
                res
            }
        )
    }

    if (showFirebaseDialog && isCurrentUserAdmin) {
        CustomFirebaseDialog(
            onDismiss = { showFirebaseDialog = false },
            onSaveConfig = { cfg ->
                val res = viewModel.configureCustomFirebase(cfg)
                if (res.isSuccess) {
                    scope.launch {
                        snackbarHostState.showSnackbar("Firebase підключено: ${cfg.projectId}")
                    }
                }
                res
            }
        )
    }

    helpTooltipInfo?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { helpTooltipInfo = null },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = { helpTooltipInfo = null }) {
                    Text("Зрозуміло")
                }
            }
        )
    }

    apiKeyGuideInfo?.let { guide ->
        AlertDialog(
            onDismissRequest = { apiKeyGuideInfo = null },
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = {
                Text(
                    text = guide.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = guide.instructions,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val url = guide.url
                        apiKeyGuideInfo = null
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Відкрити сайт")
                }
            },
            dismissButton = {
                TextButton(onClick = { apiKeyGuideInfo = null }) {
                    Text("Закрити")
                }
            }
        )
    }

    if (showAppDescriptionSheet) {
        AppDescriptionBottomSheet(
            onDismiss = { showAppDescriptionSheet = false }
        )
    }
}

@Composable
private fun AccountProfileDialog(
    email: String,
    initialDisplayName: String,
    onDismiss: () -> Unit,
    onSaveDisplayName: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var nameInput by remember(initialDisplayName) { mutableStateOf(initialDisplayName) }
    var isSaving by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = { if (!isSaving) onDismiss() }) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Акаунт",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (email.isNotBlank()) {
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Ім'я користувача (для підпису «Додав:»)") },
                    singleLine = true,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        isSaving = true
                        onSaveDisplayName(nameInput.trim())
                    },
                    enabled = !isSaving && nameInput.trim() != initialDisplayName.trim(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Зберегти")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onSignOut,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Вийти", color = MaterialTheme.colorScheme.error)
                    }

                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSaving
                    ) {
                        Text("Закрити")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppDescriptionBottomSheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        ua.kinoteka.app.ui.components.SyncDialogWindowSystemBars()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier.padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        KinotekaDynamicLogo(size = 34.dp)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Опис застосунку",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Кінотека • Версія ${BuildConfig.APP_VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Text(
                text = "Кінотека — персональна бібліотека фільмів, серіалів та мультфільмів із хмарною синхронізацією Firebase, спільними добірками з друзями, стеками франшиз та нагадуваннями про світові й цифрові прем'єри.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Шукайте стрічки в IMDb прямо з головного екрана, діліться скриншотами чи посиланнями для швидкого розпізнавання, а також користуйтеся ШІ-помічником для рекомендацій, наповнення та автосортування списків.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AuthorLinksRow()
        }
    }
}

private val LinkedInBadgeIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "LinkedInBadge",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd
        ) {
            // Outer rounded LinkedIn square
            moveTo(19f, 3f)
            curveTo(20.1f, 3f, 21f, 3.9f, 21f, 5f)
            verticalLineTo(19f)
            curveTo(21f, 20.1f, 20.1f, 21f, 19f, 21f)
            horizontalLineTo(5f)
            curveTo(3.9f, 21f, 3f, 20.1f, 3f, 19f)
            verticalLineTo(5f)
            curveTo(3f, 3.9f, 3.9f, 3f, 5f, 3f)
            close()
            // "i" dot cutout
            moveTo(7.75f, 6.9f)
            curveTo(7.0f, 6.9f, 6.45f, 7.45f, 6.45f, 8.15f)
            curveTo(6.45f, 8.85f, 7.0f, 9.4f, 7.75f, 9.4f)
            curveTo(8.5f, 9.4f, 9.05f, 8.85f, 9.05f, 8.15f)
            curveTo(9.05f, 7.45f, 8.5f, 6.9f, 7.75f, 6.9f)
            close()
            // "i" stem cutout
            moveTo(6.6f, 10.5f)
            horizontalLineTo(8.9f)
            verticalLineTo(17.5f)
            horizontalLineTo(6.6f)
            close()
            // "n" glyph cutout
            moveTo(10.7f, 10.5f)
            horizontalLineTo(12.9f)
            verticalLineTo(11.5f)
            curveTo(13.35f, 10.8f, 14.2f, 10.3f, 15.35f, 10.3f)
            curveTo(17.15f, 10.3f, 18.1f, 11.4f, 18.1f, 13.45f)
            verticalLineTo(17.5f)
            horizontalLineTo(15.8f)
            verticalLineTo(13.9f)
            curveTo(15.8f, 12.8f, 15.35f, 12.2f, 14.4f, 12.2f)
            curveTo(13.45f, 12.2f, 13.0f, 12.85f, 13.0f, 13.9f)
            verticalLineTo(17.5f)
            horizontalLineTo(10.7f)
            close()
        }
    }.build()
}

private val GitHubMarkIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "GitHubMark",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.58f, 2f, 12.26f)
            curveTo(2f, 16.79f, 4.87f, 20.63f, 8.84f, 21.99f)
            curveTo(9.34f, 22.08f, 9.52f, 21.77f, 9.52f, 21.5f)
            curveTo(9.52f, 21.26f, 9.51f, 20.61f, 9.51f, 19.76f)
            curveTo(6.73f, 20.37f, 6.14f, 18.39f, 6.14f, 18.39f)
            curveTo(5.68f, 17.21f, 5.03f, 16.9f, 5.03f, 16.9f)
            curveTo(4.12f, 16.27f, 5.1f, 16.28f, 5.1f, 16.28f)
            curveTo(6.1f, 16.35f, 6.63f, 17.34f, 6.63f, 17.34f)
            curveTo(7.52f, 18.91f, 8.97f, 18.46f, 9.54f, 18.2f)
            curveTo(9.63f, 17.54f, 9.89f, 17.09f, 10.17f, 16.84f)
            curveTo(7.95f, 16.58f, 5.62f, 15.7f, 5.62f, 11.78f)
            curveTo(5.62f, 10.66f, 6.01f, 9.75f, 6.65f, 9.03f)
            curveTo(6.55f, 8.77f, 6.2f, 7.72f, 6.75f, 6.31f)
            curveTo(6.75f, 6.31f, 7.59f, 6.03f, 9.5f, 7.36f)
            curveTo(10.3f, 7.13f, 11.15f, 7.02f, 12f, 7.02f)
            curveTo(12.85f, 7.02f, 13.7f, 7.13f, 14.5f, 7.36f)
            curveTo(16.41f, 6.03f, 17.25f, 6.31f, 17.25f, 6.31f)
            curveTo(17.8f, 7.72f, 17.45f, 8.77f, 17.35f, 9.03f)
            curveTo(17.99f, 9.75f, 18.38f, 10.66f, 18.38f, 11.78f)
            curveTo(18.38f, 15.71f, 16.04f, 16.58f, 13.82f, 16.83f)
            curveTo(14.18f, 17.15f, 14.5f, 17.78f, 14.5f, 18.75f)
            curveTo(14.5f, 20.13f, 14.49f, 21.24f, 14.49f, 21.5f)
            curveTo(14.49f, 21.77f, 14.67f, 22.09f, 15.18f, 21.99f)
            curveTo(19.14f, 20.63f, 22f, 16.79f, 22f, 12.26f)
            curveTo(22f, 6.58f, 17.52f, 2f, 12f, 2f)
            close()
        }
    }.build()
}

@Composable
private fun AuthorLinksRow(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val linkShape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .clip(linkShape)
                .clickable {
                    runCatching { uriHandler.openUri("https://www.linkedin.com/in/overchuk") }
                }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = LinkedInBadgeIcon,
                contentDescription = "LinkedIn",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "LinkedIn",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = "  •  ",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        )
        Row(
            modifier = Modifier
                .clip(linkShape)
                .clickable {
                    runCatching { uriHandler.openUri("https://github.com/chuuuk") }
                }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = GitHubMarkIcon,
                contentDescription = "GitHub",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "GitHub",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SettingsAccordionCard(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "settingsChevronRotation"
    )
    val cardShape = RoundedCornerShape(14.dp)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    content()
                }
            }
        }
    }
}

@Composable
private fun VisualThemePreviewCard(
    option: VisualThemeOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(option.bodyBg)
                    .border(0.75.dp, option.accent.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
            ) {
                if (option.isSplitSystem) {
                    // Clean vertical 50/50 Light | Dark split preview with crisp 1dp center divider
                    Row(modifier = Modifier.fillMaxSize()) {
                        // Left half: Light theme surface, header bar & content bars
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color(0xFFF8FBFF))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(17.dp)
                                    .background(Color(0xFFE7F2FE))
                                    .padding(horizontal = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color(0xFF1B64D8))
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 5.dp, top = 5.dp, bottom = 5.dp, end = 3.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp))
                                        .background(Color(0xFFFFFFFF))
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.82f)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp))
                                        .background(Color(0xFFFFFFFF))
                                )
                            }
                        }

                        // Crisp 1dp vertical split divider
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )

                        // Right half: Dark theme surface, header bar & content bars
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color(0xFF0F141B))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(17.dp)
                                    .background(Color(0xFF1B2430))
                                    .padding(horizontal = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF82C8FF))
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 3.dp, top = 5.dp, bottom = 5.dp, end = 5.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                                        .background(Color(0xFF1B2430))
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.7f)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                                        .background(Color(0xFF1B2430))
                                )
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(17.dp)
                                .background(option.headerBg)
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(option.accent)
                            )
                            if (option.isCustomColor) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .border(0.5.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawCircle(
                                            brush = Brush.sweepGradient(
                                                colors = listOf(
                                                    Color(0xFFFF3B30),
                                                    Color(0xFFFF9500),
                                                    Color(0xFFFFCC00),
                                                    Color(0xFF34C759),
                                                    Color(0xFF00C7BE),
                                                    Color(0xFF007AFF),
                                                    Color(0xFFAF52DE),
                                                    Color(0xFFFF2D55),
                                                    Color(0xFFFF3B30)
                                                )
                                            )
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(option.accent)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(option.cardBg)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.72f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(option.cardBg)
                            )
                        }
                    }
                }

                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .size(17.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Обрано",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }

            Text(
                text = option.title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CustomColorPickerDialog(
    initialColor: Color,
    onDismiss: () -> Unit,
    onSelectColor: (Color) -> Unit
) {
    val initialHsv = remember(initialColor) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(initialColor.toArgb(), hsv)
        hsv
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0.35f, 1f)) }
    val previewColor = Color(
        android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, 0.85f))
    )

    val presets = listOf(
        Color(0xFF1B64D8), Color(0xFF00897B), Color(0xFF2E7D32), Color(0xFFF57C00),
        Color(0xFFD81B60), Color(0xFF6A1B9A), Color(0xFF0288D1), Color(0xFFC62828)
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Власний колір",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(previewColor)
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    presets.forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                .clickable {
                                    val hsv = FloatArray(3)
                                    android.graphics.Color.colorToHSV(swatch.toArgb(), hsv)
                                    hue = hsv[0]
                                    saturation = hsv[1].coerceIn(0.35f, 1f)
                                }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Відтінок",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Red, Color.Yellow, Color.Green,
                                        Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                                    )
                                )
                            )
                    )
                    Slider(
                        value = hue,
                        onValueChange = { hue = it },
                        valueRange = 0f..360f
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Насиченість",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = saturation,
                        onValueChange = { saturation = it },
                        valueRange = 0.25f..1f
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Скасувати")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSelectColor(previewColor) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Застосувати")
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageListsSettingsDialog(
    tabs: List<LibraryTab>,
    onDismiss: () -> Unit,
    onCreateList: (String, (Result<Unit>) -> Unit) -> Unit,
    onSetMainTab: (LibraryTab) -> Unit,
    onOpenShareDialog: (LibraryTab) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRename: (LibraryTab) -> Unit,
    onDelete: (LibraryTab) -> Unit
) {
    var newListName by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Керування вкладками",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Змінюйте порядок усіх вкладок, обирайте головну вкладку (іконка будиночка) або видаляйте непотрібні. Повернути системні вкладки можна через «Скинути налаштування».",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newListName,
                        onValueChange = {
                            newListName = it
                            errorText = null
                        },
                        label = { Text("Новий список") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onCreateList(newListName) { res ->
                                res.fold(
                                    onSuccess = {
                                        newListName = ""
                                        errorText = null
                                    },
                                    onFailure = { err ->
                                        errorText = err.message
                                    }
                                )
                            }
                        },
                        enabled = newListName.isNotBlank(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Створити")
                    }
                }

                AnimatedVisibility(visible = errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tabs.forEachIndexed { idx, tab ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (tab.isMain) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (tab.isShared) {
                                        Icon(
                                            imageVector = Icons.Rounded.Group,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = tab.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (tab.isMain) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "Головна",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (tab.isBuiltIn) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                                        ) {
                                            Text(
                                                text = "Системна",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(
                                        onClick = { onSetMainTab(tab) },
                                        enabled = !tab.isMain,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Home,
                                            contentDescription = "Зробити головною",
                                            tint = if (tab.isMain) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveUp(idx) },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowUp,
                                            contentDescription = "Вгору",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveDown(idx) },
                                        enabled = idx < tabs.lastIndex,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "Вниз",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (!tab.isBuiltIn) {
                                        IconButton(
                                            onClick = { onOpenShareDialog(tab) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Group,
                                                contentDescription = "Спільний доступ",
                                                tint = if (tab.isShared) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRename(tab) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Перейменувати",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDelete(tab) },
                                        enabled = tabs.size > 1,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Видалити",
                                            tint = if (tabs.size > 1) MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Готово")
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableFlatPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun ApiKeyOverrideField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onWhereToGetClick: () -> Unit,
    onHelpClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AnimatedVisibility(
                visible = value.isBlank(),
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(150))
            ) {
                val hintShape = RoundedCornerShape(6.dp)
                Text(
                    text = "Де взяти ключ?",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(hintShape)
                        .clickable(onClick = onWhereToGetClick)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = "Вставте $label",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedVisibility(
                        visible = value.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        IconButton(onClick = { onValueChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Очистити ключ",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onHelpClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = "Довідка",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DndTimePill(
    label: String,
    timeText: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val contentAlpha = if (enabled) 1f else 0.58f
    Surface(
        shape = shape,
        color = if (enabled) MaterialTheme.colorScheme.surfaceContainerHigh
        else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = timeText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
            )
        }
    }
}

@Composable
private fun SystemPermissionStatusRow(
    label: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val statusColor = if (granted) {
        if (isDark) Color(0xFF66BB6A) else Color(0xFF2E7D32)
    } else {
        if (isDark) Color(0xFFFFB74D) else Color(0xFFD97706)
    }
    val rowShape = RoundedCornerShape(10.dp)
    Surface(
        shape = rowShape,
        color = if (granted) MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f)
        else statusColor.copy(alpha = 0.10f),
        border = BorderStroke(
            width = 1.dp,
            color = if (granted) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            else statusColor.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .clickable(enabled = !granted, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (!granted) {
                Text(
                    text = "Дозволити",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TvDiagnosticLogsBottomSheet(
    tvDeviceId: String,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val liveResult by remember(tvDeviceId) {
        viewModel.observeTvDiagnosticLogs(tvDeviceId)
    }.collectAsState(initial = null)

    var manualLogsOverride by remember(tvDeviceId) { mutableStateOf<TvDiagnosticLogs?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isClearing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val effectiveLogs = liveResult?.getOrNull() ?: manualLogsOverride ?: TvDiagnosticLogs()
    val effectiveError = errorMessage ?: liveResult?.exceptionOrNull()?.message

    val updatedLabel = remember(effectiveLogs.updatedAtMs) {
        effectiveLogs.updatedAtMs?.let { ts ->
            java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", java.util.Locale.getDefault())
                .format(java.util.Date(ts))
        }
    }
    val metaSubtitle = buildString {
        if (effectiveLogs.appVersion.isNotBlank()) {
            append("Кінотека TV v${effectiveLogs.appVersion}")
        } else {
            append("Кінотека TV")
        }
        effectiveLogs.androidSdk?.let { append(" • API $it") }
        updatedLabel?.let { append(" • $it") }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        ua.kinoteka.app.ui.components.SyncDialogWindowSystemBars()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Логи ТБ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = metaSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрити",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!effectiveError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = effectiveError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 360.dp)
            ) {
                if (effectiveLogs.entries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (liveResult == null) {
                                "Завантаження логів із телевізора..."
                            } else {
                                "Логів ТБ ще немає. Відкрийте «Кінотека TV» або надішліть фільм через «Де подивитись»."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        effectiveLogs.entries.asReversed().forEach { line ->
                            val lineColor = when {
                                line.contains("[ERROR]") -> MaterialTheme.colorScheme.error
                                line.contains("[WARN]") -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = lineColor
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (isRefreshing) return@OutlinedButton
                        isRefreshing = true
                        errorMessage = null
                        scope.launch {
                            viewModel.fetchTvDiagnosticLogsOnce(tvDeviceId).fold(
                                onSuccess = { fetched ->
                                    manualLogsOverride = fetched
                                    isRefreshing = false
                                    Toast.makeText(context, "Логи ТБ оновлено", Toast.LENGTH_SHORT).show()
                                },
                                onFailure = { err ->
                                    errorMessage = err.message ?: "Не вдалося оновити логи"
                                    isRefreshing = false
                                }
                            )
                        }
                    },
                    enabled = !isRefreshing && !isClearing,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Оновити",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (isClearing) return@OutlinedButton
                        isClearing = true
                        errorMessage = null
                        scope.launch {
                            viewModel.clearTvDiagnosticLogs(tvDeviceId).fold(
                                onSuccess = {
                                    manualLogsOverride = effectiveLogs.copy(entries = emptyList())
                                    isClearing = false
                                    Toast.makeText(context, "Логи ТБ очищено", Toast.LENGTH_SHORT).show()
                                },
                                onFailure = { err ->
                                    errorMessage = err.message ?: "Не вдалося очистити логи"
                                    isClearing = false
                                }
                            )
                        }
                    },
                    enabled = !isClearing && !isRefreshing,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isClearing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Очистити",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Button(
                onClick = {
                    val exportText = buildString {
                        appendLine("=== Кінотека TV Diagnostic Logs ===")
                        appendLine("Device ID: $tvDeviceId")
                        appendLine("Meta: $metaSubtitle")
                        appendLine()
                        if (effectiveLogs.entries.isEmpty()) {
                            appendLine("(порожньо)")
                        } else {
                            effectiveLogs.entries.forEach { appendLine(it) }
                        }
                    }.trimEnd()
                    clipboard.setText(AnnotatedString(exportText))
                    Toast.makeText(context, "Логи ТБ скопійовано", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Скопіювати логи",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
