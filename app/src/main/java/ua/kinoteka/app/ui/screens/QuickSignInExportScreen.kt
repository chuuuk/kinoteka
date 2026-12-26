package ua.kinoteka.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kinoteka.app.ui.components.KinotekaSnackbarHost
import ua.kinoteka.app.ui.util.rememberImeDismissal
import ua.kinoteka.app.ui.viewmodel.MainViewModel
import ua.kinoteka.app.util.UniversalConfigParser
import java.security.SecureRandom

private enum class QuickExportTargetMode {
    ADMIN_SELF,
    EXISTING_USER,
    NEW_USER,
    BASE_FIREBASE_ONLY
}

/**
 * Full-screen destination for «Експорт файлу швидкого входу» with TopAppBar, scrollable content,
 * and a pinned bottom action bar respecting both navigation bar insets and IME (keyboard) padding.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun QuickSignInExportScreen(
    viewModel: MainViewModel,
    preselectedUserUid: String? = null,
    onBack: () -> Unit
) {
    val auth by viewModel.authState.collectAsState()
    val savedPrefs by viewModel.savedPreferences.collectAsState()
    val managedUsers by viewModel.adminManagedUsers.collectAsState()
    val activeFirebaseConfig = remember(savedPrefs.customFirebaseConfig, auth.projectId) {
        viewModel.getActiveFirebaseConfig()
    }

    val currentAdminEmail = auth.email.orEmpty()
    val currentAdminDisplayName = savedPrefs.displayName

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val dismissIme = rememberImeDismissal()
    val onBackWrapped: () -> Unit = {
        dismissIme.dismiss()
        onBack()
    }

    val existingPeerUsers = remember(managedUsers, currentAdminEmail) {
        val adminLower = currentAdminEmail.trim().lowercase()
        managedUsers.filter { it.email.trim().lowercase() != adminLower }
    }

    var targetMode by remember(preselectedUserUid) {
        mutableStateOf(
            if (!preselectedUserUid.isNullOrBlank() && existingPeerUsers.any { it.uid == preselectedUserUid }) {
                QuickExportTargetMode.EXISTING_USER
            } else {
                QuickExportTargetMode.ADMIN_SELF
            }
        )
    }
    var selectedExistingUid by remember(preselectedUserUid) {
        mutableStateOf(
            preselectedUserUid?.takeIf { uid -> existingPeerUsers.any { it.uid == uid } }
                ?: existingPeerUsers.firstOrNull()?.uid
        )
    }
    var newEmail by remember { mutableStateOf("") }
    var newDisplayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var pendingFileName by remember { mutableStateOf("kinoteka-quick-signin.json") }

    BackHandler(enabled = isWorking) {
        // Prevent accidental back while provisioning/writing file
    }

    LaunchedEffect(existingPeerUsers, preselectedUserUid) {
        if (!preselectedUserUid.isNullOrBlank() && existingPeerUsers.any { it.uid == preselectedUserUid }) {
            selectedExistingUid = preselectedUserUid
            targetMode = QuickExportTargetMode.EXISTING_USER
        } else if (selectedExistingUid == null || existingPeerUsers.none { it.uid == selectedExistingUid }) {
            selectedExistingUid = existingPeerUsers.firstOrNull()?.uid
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val jsonToSave = pendingExportJson ?: return@rememberLauncherForActivityResult
        if (uri == null) {
            statusBanner = "Збереження скасовано — можна зберегти або скопіювати JSON ще раз."
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            isWorking = true
            val res = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonToSave.toByteArray(Charsets.UTF_8))
                    } ?: error("Не вдалося відкрити файл для запису")
                }
            }
            isWorking = false
            res.fold(
                onSuccess = {
                    pendingExportJson = null
                    Toast.makeText(context, "Файл швидкого входу збережено", Toast.LENGTH_SHORT).show()
                    onBackWrapped()
                },
                onFailure = { err ->
                    errorMessage = err.message ?: "Помилка запису файлу"
                }
            )
        }
    }

    val selectedExistingUser = existingPeerUsers.firstOrNull { it.uid == selectedExistingUid }
    val resolvedEmail = when (targetMode) {
        QuickExportTargetMode.ADMIN_SELF -> currentAdminEmail.trim()
        QuickExportTargetMode.EXISTING_USER -> selectedExistingUser?.email?.trim().orEmpty()
        QuickExportTargetMode.NEW_USER -> newEmail.trim()
        QuickExportTargetMode.BASE_FIREBASE_ONLY -> ""
    }
    val resolvedDisplayName = when (targetMode) {
        QuickExportTargetMode.ADMIN_SELF -> currentAdminDisplayName.trim()
        QuickExportTargetMode.EXISTING_USER -> selectedExistingUser?.displayName?.trim().orEmpty()
        QuickExportTargetMode.NEW_USER -> newDisplayName.trim()
        QuickExportTargetMode.BASE_FIREBASE_ONLY -> ""
    }

    fun buildSuggestedFileName(email: String, name: String): String {
        if (targetMode == QuickExportTargetMode.BASE_FIREBASE_ONLY) {
            return "kinoteka-firebase-setup.json"
        }
        val rawSlug = name.ifBlank { email.substringBefore("@") }
            .lowercase()
            .replace(Regex("[^a-z0-9._-]+"), "-")
            .trim('-')
            .ifBlank { "user" }
        return "kinoteka-access-$rawSlug.json"
    }

    fun generateSecurePassword(length: Int = 10): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789"
        val rnd = SecureRandom()
        return buildString(length) {
            repeat(length) { append(chars[rnd.nextInt(chars.length)]) }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { KinotekaSnackbarHost(snackbarHostState) },
        topBar = {
            val headerSurfaceColor = MaterialTheme.colorScheme.surfaceContainer
            Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    title = {
                        Text(
                            text = "Експорт швидкого входу",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { if (!isWorking) onBackWrapped() },
                            enabled = !isWorking
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = headerSurfaceColor,
                        scrolledContainerColor = headerSurfaceColor
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { if (!isWorking) onBackWrapped() },
                            enabled = !isWorking,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text(
                                text = "Скасувати",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = {
                                if (isWorking) return@Button
                                if (activeFirebaseConfig == null || !activeFirebaseConfig.isValid()) {
                                    errorMessage = "Активна конфігурація Firebase недоступна"
                                    return@Button
                                }
                                if (targetMode != QuickExportTargetMode.BASE_FIREBASE_ONLY) {
                                    if (resolvedEmail.isBlank() || !resolvedEmail.contains("@")) {
                                        errorMessage = "Введіть коректний email"
                                        return@Button
                                    }
                                    if (password.length < 6) {
                                        errorMessage = "Пароль має містити щонайменше 6 символів"
                                        return@Button
                                    }
                                }

                                scope.launch {
                                    isWorking = true
                                    errorMessage = null
                                    statusBanner = null

                                    if (targetMode == QuickExportTargetMode.NEW_USER) {
                                        val provisionRes = viewModel.adminProvisionNewUser(
                                            resolvedEmail,
                                            password,
                                            resolvedDisplayName
                                        )
                                        if (provisionRes.isFailure) {
                                            isWorking = false
                                            errorMessage = provisionRes.exceptionOrNull()?.message
                                                ?: "Не вдалося створити користувача в Firebase"
                                            return@launch
                                        }
                                        statusBanner = "Користувача створено в Firebase. Оберіть місце збереження файлу."
                                    }

                                    val bundleJson = UniversalConfigParser.buildQuickSignInBundleJson(
                                        firebaseConfig = activeFirebaseConfig,
                                        email = resolvedEmail,
                                        password = if (targetMode == QuickExportTargetMode.BASE_FIREBASE_ONLY) "" else password,
                                        displayName = resolvedDisplayName
                                    )
                                    pendingExportJson = bundleJson
                                    pendingFileName = buildSuggestedFileName(resolvedEmail, resolvedDisplayName)
                                    isWorking = false
                                    createDocumentLauncher.launch(pendingFileName)
                                }
                            },
                            enabled = !isWorking && activeFirebaseConfig != null,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .height(46.dp)
                        ) {
                            if (isWorking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (targetMode == QuickExportTargetMode.NEW_USER) "Створення..." else "Підготовка...",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.FileDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (targetMode == QuickExportTargetMode.NEW_USER) {
                                        "Створити .json"
                                    } else {
                                        "Експорт .json"
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    start = innerPadding.calculateStartPadding(LocalLayoutDirection.current),
                    end = innerPadding.calculateEndPadding(LocalLayoutDirection.current)
                ),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 84.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Легкий .json для миттєвого входу: конфігурація Firebase + облікові дані (секретні API-ключі не включаються й синхронізуються з хмари після входу).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Active Firebase status banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (activeFirebaseConfig != null && activeFirebaseConfig.isValid()) {
                            "Активний проєкт Firebase: ${activeFirebaseConfig.projectId}"
                        } else {
                            "Увага: конфігурацію Firebase не знайдено"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                text = "Для кого створити файл?",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickExportTargetCard(
                    icon = Icons.Rounded.AdminPanelSettings,
                    title = "Адмін-акаунт (поточний)",
                    subtitle = currentAdminEmail.ifBlank { "Поточний акаунт" },
                    selected = targetMode == QuickExportTargetMode.ADMIN_SELF,
                    onClick = {
                        targetMode = QuickExportTargetMode.ADMIN_SELF
                        errorMessage = null
                        statusBanner = null
                        pendingExportJson = null
                    }
                )
                QuickExportTargetCard(
                    icon = Icons.Rounded.Person,
                    title = "Існуючий користувач",
                    subtitle = if (existingPeerUsers.isNotEmpty()) {
                        "Обрати зі списку (${existingPeerUsers.size})"
                    } else {
                        "Немає інших користувачів"
                    },
                    selected = targetMode == QuickExportTargetMode.EXISTING_USER,
                    enabled = existingPeerUsers.isNotEmpty(),
                    onClick = {
                        targetMode = QuickExportTargetMode.EXISTING_USER
                        errorMessage = null
                        statusBanner = null
                        pendingExportJson = null
                    }
                )
                QuickExportTargetCard(
                    icon = Icons.Rounded.PersonAdd,
                    title = "Новий користувач",
                    subtitle = "Створити в Firebase Auth та експортувати .json",
                    selected = targetMode == QuickExportTargetMode.NEW_USER,
                    onClick = {
                        targetMode = QuickExportTargetMode.NEW_USER
                        errorMessage = null
                        statusBanner = null
                        pendingExportJson = null
                    }
                )
                QuickExportTargetCard(
                    icon = Icons.Rounded.CloudDone,
                    title = "Лише базовий Firebase",
                    subtitle = "Без email і пароля (для чистого першого налаштування)",
                    selected = targetMode == QuickExportTargetMode.BASE_FIREBASE_ONLY,
                    onClick = {
                        targetMode = QuickExportTargetMode.BASE_FIREBASE_ONLY
                        errorMessage = null
                        statusBanner = null
                        pendingExportJson = null
                    }
                )
            }

            if (targetMode != QuickExportTargetMode.BASE_FIREBASE_ONLY) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }

            when (targetMode) {
                QuickExportTargetMode.ADMIN_SELF -> {
                    Text(
                        text = "Email: $currentAdminEmail",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                QuickExportTargetMode.EXISTING_USER -> {
                    Text(
                        text = "Оберіть користувача",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        existingPeerUsers.forEach { user ->
                            val isChosen = user.uid == selectedExistingUid
                            val shape = RoundedCornerShape(10.dp)
                            Surface(
                                shape = shape,
                                color = if (isChosen) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isChosen) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shape)
                                    .clickable(enabled = !isWorking) {
                                        selectedExistingUid = user.uid
                                        errorMessage = null
                                        pendingExportJson = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isChosen) Icons.Rounded.RadioButtonChecked
                                        else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isChosen) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = user.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (user.isPending) "Очікує входу" else "Активний",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (user.isPending) MaterialTheme.colorScheme.tertiary
                                        else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                QuickExportTargetMode.NEW_USER -> {
                    val emailBiv = remember { BringIntoViewRequester() }
                    val nameBiv = remember { BringIntoViewRequester() }
                    OutlinedTextField(
                        value = newEmail,
                        onValueChange = {
                            newEmail = it
                            errorMessage = null
                        },
                        label = { Text("Email нового користувача") },
                        placeholder = { Text("friend@example.com") },
                        singleLine = true,
                        enabled = !isWorking,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(emailBiv)
                            .onFocusChanged { if (it.isFocused) scope.launch { emailBiv.bringIntoView() } }
                    )
                    OutlinedTextField(
                        value = newDisplayName,
                        onValueChange = { newDisplayName = it },
                        label = { Text("Ім'я користувача (необов'язково)") },
                        singleLine = true,
                        enabled = !isWorking,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(nameBiv)
                            .onFocusChanged { if (it.isFocused) scope.launch { nameBiv.bringIntoView() } }
                    )
                }

                QuickExportTargetMode.BASE_FIREBASE_ONLY -> Unit
            }

            if (targetMode != QuickExportTargetMode.BASE_FIREBASE_ONLY) {
                val passwordBiv = remember { BringIntoViewRequester() }
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = {
                        Text(
                            if (targetMode == QuickExportTargetMode.NEW_USER) {
                                "Пароль для нового акаунту (мін. 6 символів)"
                            } else {
                                "Пароль акаунту (для автовходу)"
                            }
                        )
                    },
                    singleLine = true,
                    enabled = !isWorking,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff
                                else Icons.Rounded.Visibility,
                                contentDescription = if (passwordVisible) "Сховати пароль" else "Показати пароль"
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(passwordBiv)
                        .onFocusChanged { if (it.isFocused) scope.launch { passwordBiv.bringIntoView() } }
                )

                if (targetMode == QuickExportTargetMode.NEW_USER) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                password = generateSecurePassword()
                                passwordVisible = true
                                errorMessage = null
                            },
                            enabled = !isWorking
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Згенерувати пароль")
                        }
                    }
                }
            }

            AnimatedVisibility(visible = statusBanner != null) {
                Text(
                    text = statusBanner.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = errorMessage != null) {
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (pendingExportJson != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(pendingExportJson.orEmpty()))
                            scope.launch {
                                snackbarHostState.showSnackbar("JSON швидкого входу скопійовано")
                            }
                        },
                        enabled = !isWorking,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Скопіювати", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = { createDocumentLauncher.launch(pendingFileName) },
                        enabled = !isWorking,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Зберегти .json", maxLines = 1, softWrap = false)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
        }
    }
}

@Composable
private fun QuickExportTargetCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    selected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
