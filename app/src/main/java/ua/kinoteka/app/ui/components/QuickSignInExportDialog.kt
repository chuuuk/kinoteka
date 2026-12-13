package ua.kinoteka.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kinoteka.app.data.model.AppUser
import ua.kinoteka.app.data.model.FirebaseCustomConfig
import ua.kinoteka.app.util.UniversalConfigParser
import java.security.SecureRandom

private enum class QuickExportTargetMode {
    ADMIN_SELF,
    EXISTING_USER,
    NEW_USER,
    BASE_FIREBASE_ONLY
}

/**
 * Lightweight Quick Sign-In Bundle exporter:
 * Writes ONLY Firebase config + credentials (or clean base Firebase config for first-time setup).
 * Secret service/AI API keys are NEVER embedded here — they are centrally managed by Admin in Firebase.
 */
@Composable
fun QuickSignInExportDialog(
    currentAdminEmail: String,
    currentAdminDisplayName: String,
    managedUsers: List<AppUser>,
    activeFirebaseConfig: FirebaseCustomConfig?,
    preselectedUser: AppUser? = null,
    onDismiss: () -> Unit,
    onProvisionNewUser: suspend (email: String, password: String, displayName: String) -> Result<AppUser>,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val existingPeerUsers = remember(managedUsers, currentAdminEmail) {
        val adminLower = currentAdminEmail.trim().lowercase()
        managedUsers.filter { it.email.trim().lowercase() != adminLower }
    }

    var targetMode by remember(preselectedUser?.uid) {
        mutableStateOf(
            if (preselectedUser != null && existingPeerUsers.any { it.uid == preselectedUser.uid }) {
                QuickExportTargetMode.EXISTING_USER
            } else {
                QuickExportTargetMode.ADMIN_SELF
            }
        )
    }
    var selectedExistingUid by remember(preselectedUser?.uid) {
        mutableStateOf(preselectedUser?.uid ?: existingPeerUsers.firstOrNull()?.uid)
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

    LaunchedEffect(existingPeerUsers) {
        if (selectedExistingUid == null || existingPeerUsers.none { it.uid == selectedExistingUid }) {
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
                    onNotify("Файл швидкого входу збережено")
                    onDismiss()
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

    Dialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isWorking,
            dismissOnClickOutside = !isWorking,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Експорт файлу швидкого входу",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Легкий .json: Firebase + дані входу (без секретних API-ключів)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Active config note
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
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
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (activeFirebaseConfig != null && activeFirebaseConfig.isValid()) {
                                "Firebase (${activeFirebaseConfig.projectId}). API-ключі й ШІ синхронізуються автоматично з хмари після входу."
                            } else {
                                "Увага: конфігурацію Firebase не знайдено"
                            },
                            style = MaterialTheme.typography.bodySmall,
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
                    ExportTargetOptionCard(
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
                    ExportTargetOptionCard(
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
                    ExportTargetOptionCard(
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
                    ExportTargetOptionCard(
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

                // Mode-specific fields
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
                                        MaterialTheme.colorScheme.surfaceContainer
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
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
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
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newDisplayName,
                            onValueChange = { newDisplayName = it },
                            label = { Text("Ім'я користувача (необов'язково)") },
                            singleLine = true,
                            enabled = !isWorking,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    QuickExportTargetMode.BASE_FIREBASE_ONLY -> Unit
                }

                // Password field (hidden for base-Firebase-only mode)
                if (targetMode != QuickExportTargetMode.BASE_FIREBASE_ONLY) {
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
                        modifier = Modifier.fillMaxWidth()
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
                                onNotify("JSON швидкого входу скопійовано")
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
                            Text("Скопіювати")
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
                            Text("Зберегти .json")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isWorking
                    ) {
                        Text(
                            text = "Скасувати",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(Modifier.width(8.dp))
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
                                    val provisionRes = onProvisionNewUser(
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
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 14.dp,
                            vertical = 10.dp
                        )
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
}

@Composable
private fun ExportTargetOptionCard(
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
            MaterialTheme.colorScheme.surfaceContainer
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
