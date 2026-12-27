@file:OptIn(ExperimentalFoundationApi::class)

package ua.kinoteka.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kinoteka.app.data.model.FirebaseCustomConfig
import ua.kinoteka.app.util.QuickSignInApplyOutcome
import ua.kinoteka.app.util.UniversalConfigImport
import ua.kinoteka.app.util.UniversalConfigParser

@Composable
fun LoginDialog(
    dismissible: Boolean,
    firebaseProjectId: String?,
    onDismiss: () -> Unit,
    onSignIn: suspend (email: String, password: String) -> Result<Unit>,
    onOpenUniversalConfig: () -> Unit,
    onOpenCustomFirebase: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = { if (dismissible && !isLoading) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(16.dp),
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
                Text(
                    text = "Вхід у Кінотеку",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (!firebaseProjectId.isNullOrBlank()) {
                    Text(
                        text = "Проєкт Firebase: $firebaseProjectId",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Text(
                        text = "Імпортуйте файл конфігурації та увійдіть у свій акаунт для синхронізації бібліотеки.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val emailBiv = remember { BringIntoViewRequester() }
                val passwordBiv = remember { BringIntoViewRequester() }

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        errorMessage = null
                    },
                    label = { Text("Email") },
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(emailBiv)
                        .onFocusChanged { if (it.isFocused) scope.launch { emailBiv.bringIntoView() } }
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = { Text("Пароль") },
                    singleLine = true,
                    enabled = !isLoading,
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

                AnimatedVisibility(visible = errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        if (email.isBlank() || password.isBlank()) {
                            errorMessage = "Введіть email та пароль"
                            return@Button
                        }
                        scope.launch {
                            isLoading = true
                            errorMessage = null
                            val result = onSignIn(email, password)
                            isLoading = false
                            result.fold(
                                onSuccess = { onDismiss() },
                                onFailure = { err ->
                                    errorMessage = err.message ?: "Помилка входу"
                                }
                            )
                        }
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("Увійти")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                OutlinedButton(
                    onClick = onOpenUniversalConfig,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileOpen,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Імпортувати конфіг (.txt / .json)")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(
                        onClick = onOpenCustomFirebase,
                        enabled = !isLoading
                    ) {
                        Text(
                            text = "Підключити свій Firebase",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UniversalConfigDialog(
    onDismiss: () -> Unit,
    onApplyConfig: suspend (UniversalConfigImport) -> Result<UniversalConfigImport>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rawText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isApplying by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Не вдалося відкрити файл")
            }.fold(
                onSuccess = { content ->
                    rawText = content
                    errorText = null
                },
                onFailure = { err ->
                    errorText = err.message ?: "Помилка читання файлу"
                }
            )
        }
    }

    Dialog(
        onDismissRequest = { if (!isApplying) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(16.dp),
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
                Text(
                    text = "Імпортувати конфіг (.txt / .json)",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Підключає хмарну базу Firebase та облікові дані з файлу (.json / .txt) або тексту. ШІ-налаштування, списки перегляду й профіль синхронізуються автоматично з Firestore (окремий імпорт/експорт ШІ-ключів доступний у розділі «ШІ та маршрутизація»).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("text/plain", "application/json", "*/*")) },
                    enabled = !isApplying,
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
                    Text("Обрати файл (.txt / .json)")
                }

                val rawTextBiv = remember { BringIntoViewRequester() }

                OutlinedTextField(
                    value = rawText,
                    onValueChange = {
                        rawText = it
                        errorText = null
                    },
                    label = { Text("Вміст конфігу") },
                    placeholder = { Text("FIREBASE=...\nEMAIL=...\nPASSWORD=...") },
                    minLines = 4,
                    maxLines = 8,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(rawTextBiv)
                        .onFocusChanged { if (it.isFocused) scope.launch { rawTextBiv.bringIntoView() } }
                )

                AnimatedVisibility(visible = errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, enabled = !isApplying) {
                        Text("Скасувати")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val parsed = UniversalConfigParser.parse(rawText)
                            parsed.fold(
                                onSuccess = { cfg ->
                                    scope.launch {
                                        isApplying = true
                                        val res = onApplyConfig(cfg)
                                        isApplying = false
                                        res.fold(
                                            onSuccess = { onDismiss() },
                                            onFailure = { e -> errorText = e.message ?: "Помилка імпорту" }
                                        )
                                    }
                                },
                                onFailure = { e ->
                                    errorText = e.message ?: "Невірний формат конфігурації"
                                }
                            )
                        },
                        enabled = !isApplying && rawText.isNotBlank(),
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
fun CustomFirebaseDialog(
    onDismiss: () -> Unit,
    onSaveConfig: suspend (FirebaseCustomConfig) -> Result<Unit>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Не вдалося відкрити файл")
            }.fold(
                onSuccess = { content ->
                    val parsed = FirebaseCustomConfig.parseGoogleServicesJson(content)
                    parsed.fold(
                        onSuccess = { cfg ->
                            inputText = cfg.toBase64()
                            errorText = null
                        },
                        onFailure = { err ->
                            errorText = err.message ?: "Некоректний google-services.json"
                        }
                    )
                },
                onFailure = { err ->
                    errorText = err.message ?: "Помилка читання файлу"
                }
            )
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Підключити свій Firebase",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Імпортуйте файл google-services.json або вставте Base64-рядок конфігурації (project_id, api_key, mobilesdk_app_id).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Імпортувати google-services.json")
                }

                val inputTextBiv = remember { BringIntoViewRequester() }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = {
                        inputText = it
                        errorText = null
                    },
                    label = { Text("Base64 конфіг або JSON") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(inputTextBiv)
                        .onFocusChanged { if (it.isFocused) scope.launch { inputTextBiv.bringIntoView() } }
                )

                AnimatedVisibility(visible = errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, enabled = !isSaving) {
                        Text("Скасувати")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val parsed = FirebaseCustomConfig.fromBase64OrJson(inputText)
                            parsed.fold(
                                onSuccess = { cfg ->
                                    scope.launch {
                                        isSaving = true
                                        val res = onSaveConfig(cfg)
                                        isSaving = false
                                        res.fold(
                                            onSuccess = { onDismiss() },
                                            onFailure = { e -> errorText = e.message ?: "Помилка підключення" }
                                        )
                                    }
                                },
                                onFailure = { e ->
                                    errorText = e.message ?: "Невірний формат конфігурації"
                                }
                            )
                        },
                        enabled = !isSaving && inputText.isNotBlank(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Підключити")
                    }
                }
            }
        }
    }
}

@Composable
fun QuickSignInDialog(
    onDismiss: () -> Unit,
    onApplyQuickSignIn: suspend (UniversalConfigImport) -> Result<QuickSignInApplyOutcome>,
    onSuccessOutcome: (QuickSignInApplyOutcome) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rawText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isApplying by remember { mutableStateOf(false) }

    fun parseAndApply(content: String) {
        val parsed = UniversalConfigParser.parse(content)
        parsed.fold(
            onSuccess = { cfg ->
                scope.launch {
                    isApplying = true
                    errorText = null
                    val res = onApplyQuickSignIn(cfg)
                    isApplying = false
                    res.fold(
                        onSuccess = { outcome ->
                            onSuccessOutcome(outcome)
                            onDismiss()
                        },
                        onFailure = { e ->
                            errorText = e.message ?: "Помилка застосування конфігурації"
                        }
                    )
                }
            },
            onFailure = { e ->
                errorText = e.message ?: "Невірний формат файлу або ключа"
            }
        )
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isApplying = true
            errorText = null
            val readRes = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Не вдалося відкрити файл")
                }
            }
            isApplying = false
            readRes.fold(
                onSuccess = { content ->
                    rawText = content
                    parseAndApply(content)
                },
                onFailure = { err ->
                    errorText = err.message ?: "Помилка читання файлу"
                }
            )
        }
    }

    Dialog(
        onDismissRequest = { if (!isApplying) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isApplying,
            dismissOnClickOutside = !isApplying,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Швидкий вхід",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "Оберіть файл доступу (.json / .txt) або вставте ключ швидкого входу. Імпорт підключає хмарну базу та виконує вхід в акаунт — усі ШІ-налаштування, списки перегляду й дані профілю синхронізуються автоматично з хмари.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Prominent primary-accent CTA for picking .json / .txt file
                Button(
                    onClick = {
                        errorText = null
                        filePicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    enabled = !isApplying,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    if (isApplying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Підключення...",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Обрати файл швидкого входу",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Compact, low-profile paste field below primary button
                val quickSignInBiv = remember { BringIntoViewRequester() }

                OutlinedTextField(
                    value = rawText,
                    onValueChange = {
                        rawText = it
                        errorText = null
                    },
                    enabled = !isApplying,
                    label = {
                        Text(
                            text = "Або вставте текст ключа / конфігу",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    singleLine = false,
                    minLines = 1,
                    maxLines = 2,
                    textStyle = MaterialTheme.typography.bodySmall,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(quickSignInBiv)
                        .onFocusChanged { if (it.isFocused) scope.launch { quickSignInBiv.bringIntoView() } }
                )

                AnimatedVisibility(visible = errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isApplying
                    ) {
                        Text("Скасувати")
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { parseAndApply(rawText) },
                        enabled = !isApplying && rawText.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text("Застосувати")
                    }
                }
            }
        }
    }
}
