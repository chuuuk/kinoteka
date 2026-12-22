package ua.kinoteka.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kinoteka.app.data.model.AiProviderSettings
import ua.kinoteka.app.data.model.AiProviderTestState
import ua.kinoteka.app.data.model.AiProviderType
import ua.kinoteka.app.data.model.AiRoutingConfig
import ua.kinoteka.app.util.AiKeyValidator
import ua.kinoteka.app.util.SecureKeyStore

private val SuccessCheckColor = Color(0xFF1B8A5A)

/**
 * Unified collapsible AI spoiler inside Admin Settings -> «Джерела».
 * Supports Gemini (primary cascade) + backup providers (Groq, OpenRouter, Mistral, OpenAI,
 * Anthropic, Custom OpenAI-compatible with baseUrl), JSON import/export, key protection,
 * and automatic connection test on save/connect.
 */
@Composable
fun UnifiedAiSettingsSpoiler(
    aiConfig: AiRoutingConfig,
    showGeminiTabButton: Boolean,
    onToggleGeminiTabButton: (Boolean) -> Unit,
    onSaveAiConfig: (AiRoutingConfig, Boolean) -> Unit,
    onTestProvider: suspend (AiProviderSettings) -> Result<String>,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var expanded by remember { mutableStateOf(false) }
    var expandedProvider by remember { mutableStateOf<AiProviderType?>(AiProviderType.GEMINI) }
    val testStates = remember { mutableStateMapOf<AiProviderType, AiProviderTestState>() }

    val configuredBackups = AiProviderType.entries
        .filter { it != AiProviderType.GEMINI && aiConfig.provider(it).isActiveForRouting }
    val geminiConfigured = aiConfig.geminiSettings.apiKey.isNotBlank()
    val subtitleText = buildString {
        if (geminiConfigured) append("Gemini") else append("Gemini не задано")
        if (configuredBackups.isNotEmpty()) {
            append(" → Резерв: ")
            append(configuredBackups.joinToString(", ") { it.id.replaceFirstChar(Char::uppercaseChar) })
        }
    }

    val exportAiJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = runCatching {
                val json = aiConfig.toJson(encryptKeys = false)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Не вдалося зберегти файл")
                }
            }
            res.fold(
                onSuccess = { onNotify("ШІ-конфігурацію експортовано (.json)") },
                onFailure = { onNotify(it.message ?: "Помилка експорту ШІ-конфігу") }
            )
        }
    }

    val importAiJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = runCatching {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Не вдалося прочитати файл")
                }
                val parsed = AiRoutingConfig.fromJson(raw, decryptKeys = false)
                val validCount = AiProviderType.entries.count { type ->
                    val k = parsed.provider(type).apiKey
                    k.isNotBlank() && AiKeyValidator.validateProviderKey(type, k).isValid
                }
                require(validCount > 0) {
                    "У файлі не знайдено валідних ключів ШІ-провайдерів. Існуючі ключі збережено без змін."
                }
                val merged = aiConfig.mergePreservingExistingKeys(parsed)
                onSaveAiConfig(merged, false)
                validCount
            }
            res.fold(
                onSuccess = { count ->
                    onNotify("Імпортовано валідних ШІ-ключів: $count (синхронізовано у Firebase)")
                },
                onFailure = { err ->
                    onNotify(err.message ?: "Некоректний JSON-конфіг ШІ")
                }
            )
        }
    }

    val cardShape = RoundedCornerShape(14.dp)
    Surface(
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ШІ та маршрутизація провайдерів",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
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
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                    Text(
                        text = "Порядок виконання: спочатку каскад моделей Gemini (основна → резервні), далі налаштовані резервні провайдери (Groq / OpenRouter / Mistral / OpenAI / Anthropic / Власний). Зміни автоматично синхронізуються для всіх користувачів через Firebase.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // JSON import / export row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { importAiJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Імпорт JSON", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { exportAiJsonLauncher.launch("kinoteka-ai-config.json") },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Експорт JSON", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }

                    // All 7 providers
                    AiProviderType.entries.forEach { type ->
                        val settings = aiConfig.provider(type)
                        val isProviderExpanded = expandedProvider == type
                        val testState = testStates[type] ?: AiProviderTestState.Idle

                        AiProviderEditorRow(
                            settings = settings,
                            expanded = isProviderExpanded,
                            testState = testState,
                            onToggleExpand = {
                                expandedProvider = if (isProviderExpanded) null else type
                            },
                            onToggleEnabled = { nowEnabled ->
                                val next = aiConfig.copy(
                                    providers = aiConfig.providers + (type to settings.copy(enabled = nowEnabled))
                                )
                                onSaveAiConfig(next, false)
                            },
                            onConnectAndTest = { draftKey, draftModel, draftBaseUrl, onSavedSuccess ->
                                val trimmedKey = draftKey.trim()
                                val keyToUse = trimmedKey.ifBlank { settings.apiKey.trim() }
                                if (keyToUse.isBlank()) {
                                    // Never show a validation error when key input is empty
                                    return@AiProviderEditorRow
                                }
                                val keyCheck = AiKeyValidator.validateProviderKey(type, keyToUse)
                                if (!keyCheck.isValid) {
                                    keyCheck.errorMessage?.let { errMsg ->
                                        testStates[type] = AiProviderTestState.Failure(errMsg)
                                    }
                                    return@AiProviderEditorRow
                                }
                                val cleanModel = AiRoutingConfig.sanitizeModelSlug(type, draftModel)
                                if (cleanModel.isBlank()) {
                                    testStates[type] = AiProviderTestState.Failure("Вкажіть назву моделі у полі «Основна модель»")
                                    return@AiProviderEditorRow
                                }
                                if (type == AiProviderType.CUSTOM) {
                                    val urlCheck = AiKeyValidator.validateBaseUrl(draftBaseUrl)
                                    if (!urlCheck.isValid) {
                                        testStates[type] = AiProviderTestState.Failure(
                                            urlCheck.errorMessage ?: "Некоректний Base URL"
                                        )
                                        return@AiProviderEditorRow
                                    }
                                }

                                val candidateProvider = settings.copy(
                                    enabled = true,
                                    apiKey = keyCheck.cleanValue,
                                    model = cleanModel,
                                    baseUrl = draftBaseUrl.trim().trimEnd('/').ifBlank { type.defaultBaseUrl }
                                )

                                // Live HTTP verification FIRST; save key + exact model slug to app_config/shared_keys upon success
                                scope.launch {
                                    testStates[type] = AiProviderTestState.Testing
                                    val res = onTestProvider(candidateProvider)
                                    res.fold(
                                        onSuccess = { details ->
                                            val updatedConfig = aiConfig.withUpdatedProvider(candidateProvider)
                                            onSaveAiConfig(updatedConfig, false)
                                            onSavedSuccess(cleanModel)
                                            testStates[type] = AiProviderTestState.Success(details)
                                        },
                                        onFailure = { err ->
                                            testStates[type] = AiProviderTestState.Failure(
                                                err.message ?: "Не вдалося підключитися до ${type.labelUk}"
                                            )
                                        }
                                    )
                                }
                            },
                            onClearKey = {
                                val cleared = aiConfig.clearProviderKey(type)
                                testStates[type] = AiProviderTestState.Idle
                                onSaveAiConfig(cleared, true)
                                onNotify("Ключ ${type.labelUk} очищено")
                            }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                    // Gemini quick button toggle inside the unified AI spoiler
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Кнопка ШІ у вкладках",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Показувати кнопку ✨ поруч із «+» у верхній панелі",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = showGeminiTabButton,
                            onCheckedChange = onToggleGeminiTabButton
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiProviderEditorRow(
    settings: AiProviderSettings,
    expanded: Boolean,
    testState: AiProviderTestState,
    onToggleExpand: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onConnectAndTest: (draftKey: String, draftModel: String, draftBaseUrl: String, onSavedSuccess: (String) -> Unit) -> Unit,
    onClearKey: () -> Unit
) {
    val type = settings.type
    var keyDraft by remember(settings.type, settings.apiKey) { mutableStateOf("") }
    var modelDraft by remember(settings.type, settings.model) { mutableStateOf(settings.effectiveModel) }
    var baseUrlDraft by remember(settings.type, settings.baseUrl) { mutableStateOf(settings.effectiveBaseUrl) }
    var showKey by remember { mutableStateOf(false) }

    val hasSavedKey = settings.apiKey.isNotBlank()
    val maskedSaved = remember(settings.apiKey) { SecureKeyStore.maskKey(settings.apiKey) }
    val trimmedKeyDraft = keyDraft.trim()
    val hasValidKeyReady = (trimmedKeyDraft.isNotBlank() && !trimmedKeyDraft.any { it.isWhitespace() || it.isISOControl() }) ||
        (trimmedKeyDraft.isEmpty() && hasSavedKey)
    val hasPrimaryModel = modelDraft.trim().isNotBlank()
    val hasCustomUrlReady = type != AiProviderType.CUSTOM || baseUrlDraft.trim().isNotBlank()
    val canConnectOrVerify = testState !is AiProviderTestState.Testing &&
        hasValidKeyReady &&
        hasPrimaryModel &&
        hasCustomUrlReady
    val shape = RoundedCornerShape(12.dp)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            when {
                testState is AiProviderTestState.Success -> SuccessCheckColor.copy(alpha = 0.55f)
                testState is AiProviderTestState.Failure -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                settings.isActiveForRouting -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = type.labelUk,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (testState is AiProviderTestState.Success) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Підключено",
                                tint = SuccessCheckColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = if (hasSavedKey) {
                            "Збережено: $maskedSaved · ${settings.effectiveModel}"
                        } else {
                            "Ключ не задано"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasSavedKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (hasSavedKey) {
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = onToggleEnabled
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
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
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (type.guideInstructionsUk.isNotBlank()) {
                        Text(
                            text = type.guideInstructionsUk,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (type == AiProviderType.CUSTOM) {
                        OutlinedTextField(
                            value = baseUrlDraft,
                            onValueChange = { baseUrlDraft = it },
                            label = { Text("Base URL (OpenAI-сумісний)") },
                            placeholder = { Text("https://api.example.com/v1") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = {
                            Text(
                                if (hasSavedKey) "Новий API-ключ (порожнє = зберегти поточний)"
                                else "API-ключ"
                            )
                        },
                        placeholder = {
                            Text(if (hasSavedKey) maskedSaved else "Вставте ключ...")
                        },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = modelDraft,
                        onValueChange = { modelDraft = it },
                        label = { Text("Основна модель") },
                        placeholder = { Text(type.defaultModel.ifBlank { "gpt-4o-mini" }) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                onConnectAndTest(keyDraft, modelDraft, baseUrlDraft) { sanitizedModel ->
                                    keyDraft = ""
                                    modelDraft = sanitizedModel
                                }
                            },
                            enabled = canConnectOrVerify,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            if (testState is AiProviderTestState.Testing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Перевірка...", style = MaterialTheme.typography.labelMedium)
                            } else {
                                Text(
                                    text = if (hasSavedKey && keyDraft.isBlank()) "Перевірити та зберегти" else "Підключити та перевірити",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Visible
                                )
                            }
                        }

                        if (hasSavedKey) {
                            TextButton(
                                onClick = onClearKey,
                                enabled = testState !is AiProviderTestState.Testing
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Видалити ключ",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Status feedback: clean green checkmark on success, soft red localized reason on failure
                    when (testState) {
                        is AiProviderTestState.Success -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SuccessCheckColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, SuccessCheckColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = SuccessCheckColor,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "Підключено • ${testState.details}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SuccessCheckColor,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        is AiProviderTestState.Failure -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = testState.reasonUk,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        else -> Unit
                    }
                }
            }
        }
    }
}
