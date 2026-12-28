package ua.kinoteka.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.model.BulkImportReasonCode
import ua.kinoteka.app.data.model.ImportHistoryEntry
import ua.kinoteka.app.ui.components.KinotekaSnackbarHost
import ua.kinoteka.app.ui.util.rememberImeDismissal
import ua.kinoteka.app.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkImportScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val dismissIme = rememberImeDismissal()
    val onBackWrapped: () -> Unit = {
        dismissIme.dismiss()
        onBack()
    }
    val state by viewModel.bulkImportState.collectAsState()
    val customLists by viewModel.orderedCustomLists.collectAsState()
    val importHistory by viewModel.importHistory.collectAsState()
    var rawJsonText by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var showCreateListDialog by remember { mutableStateOf(false) }
    var newListName by remember { mutableStateOf("") }
    var createListError by remember { mutableStateOf<String?>(null) }
    var fileLoadError by remember { mutableStateOf<String?>(null) }
    var isHistoryExpanded by remember { mutableStateOf(false) }
    var pendingDeleteHistory by remember { mutableStateOf<ImportHistoryEntry?>(null) }
    val historyDateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    DisposableEffect(Unit) {
        onDispose {
            if (!state.isRunning) {
                viewModel.resetBulkImportState()
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Не вдалося прочитати файл")
            }.fold(
                onSuccess = { text ->
                    rawJsonText = text
                    fileLoadError = null
                    viewModel.resetBulkImportState()
                },
                onFailure = { err ->
                    fileLoadError = err.message ?: "Помилка читання файлу"
                }
            )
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
                            text = "Масовий імпорт",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackWrapped, enabled = !state.isRunning) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = headerSurfaceColor,
                        scrolledContainerColor = headerSurfaceColor
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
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
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Format hint card
            val formatCardShape = RoundedCornerShape(12.dp)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(formatCardShape)
                    .clickable {
                        val promptText = "Я можу надіслати тобі фільми, серіали, мультфільми чи аніме в будь-якому форматі: текстовим списком, фото (скріншоти, полиці, списки) або відео. Розпізнай усе, прибери лише точні дублікати (однакові type + query + year + country + season + episode) та об'єднай у єдиний JSON-масив для імпорту в застосунок «Кінотека» (відповідь дай лише у fenced json-блоці).\n\nПравила для кожного елемента:\n- query: назва (для серіалу або епізоду — назва базового серіалу, без зайвих коментарів)\n- original_title: оригінальна назва (необов'язково, лише якщо відома точно)\n- year: рік виходу фільму або рік СТАРТУ серіалу (число, НЕ рік окремого епізоду)\n- type: \"movie\" або \"tv\"\n- country: ISO-код країни виробництва (обов'язково для адаптацій, ремейків і версій одного серіалу, наприклад \"US\", \"GB\", \"UA\")\n- season: номер сезону (число, необов'язково; для спецвипусків використовуй 0)\n- episode: номер серії (число, необов'язково; для конкретного епізоду або спецвипуску)\n- status: watchlist, watched або rewatch\n- lists: масив назв списків (необов'язково; можна залишити порожнім [] або не додавати)\n\nПриклад формату:\n[{\"query\": \"Inception\", \"original_title\": \"Inception\", \"year\": 2010, \"type\": \"movie\", \"country\": \"US\", \"status\": \"watchlist\", \"lists\": []}, {\"query\": \"The Office\", \"original_title\": \"The Office\", \"year\": 2001, \"type\": \"tv\", \"country\": \"GB\", \"season\": 1, \"status\": \"watched\", \"lists\": []}, {\"query\": \"How I Met Your Mother\", \"original_title\": \"How I Met Your Mother\", \"year\": 2005, \"type\": \"tv\", \"country\": \"US\", \"season\": 2, \"episode\": 11, \"status\": \"rewatch\", \"lists\": [\"Назва списку\"]}]\n\nПорожній приклад (якщо нічого не розпізнано):\n[]\n\nДалі я прикріплю фото/відео або вставлю свій список:"
                        runCatching {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Кінотека", promptText))
                        }
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar("Шаблон скопійовано — просто вставте в ШІ")
                        }
                    },
                shape = formatCardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Формат JSON-масиву",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "[{\"query\": \"Inception\", \"original_title\": \"Inception\", \"year\": 2010, \"type\": \"movie\", \"country\": \"US\", \"status\": \"watchlist\", \"lists\": [\"Назва списку\"]}]",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Підтримуються markdown-блоки (```json), поля query / original_title / year (рік старту серіалу) / type (movie|tv) / country / season / episode / status (watchlist|watched|rewatch) / lists (необов'язково).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Скопіювати шаблон",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = { filePicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                enabled = !state.isRunning,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Завантажити файл (.json / .txt)")
            }

            OutlinedTextField(
                value = rawJsonText,
                onValueChange = {
                    rawJsonText = it
                    fileLoadError = null
                },
                enabled = !state.isRunning,
                label = { Text("Вставте JSON зі списком") },
                minLines = 7,
                maxLines = 14,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // «Додати в підбірку» selector with create chip first
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Додати в підбірку",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BulkFolderChip(
                        label = "Створити підбірку",
                        selected = false,
                        enabled = !state.isRunning,
                        onClick = { showCreateListDialog = true }
                    )
                    BulkFolderChip(
                        label = "Без підбірки",
                        selected = selectedFolder == null,
                        enabled = !state.isRunning,
                        onClick = { selectedFolder = null }
                    )
                    customLists.forEach { list ->
                        BulkFolderChip(
                            label = list.name,
                            selected = selectedFolder == list.name,
                            enabled = !state.isRunning,
                            onClick = { selectedFolder = list.name }
                        )
                    }
                }
            }

            AnimatedVisibility(visible = fileLoadError != null || state.error != null) {
                Text(
                    text = fileLoadError ?: state.error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = { viewModel.startBulkImport(rawJsonText, extraTargetList = selectedFolder) },
                enabled = !state.isRunning && rawJsonText.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (state.isRunning) "Імпорт виконується..." else "Почати імпорт")
            }

            // Live Progress (drawStopIndicator = {} removes stray end dot)
            AnimatedVisibility(visible = state.isRunning && state.progress != null) {
                state.progress?.let { prog ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Обробка: ${prog.currentTitle}",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${prog.current} / ${prog.total}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = {
                                    if (prog.total > 0) prog.current.toFloat() / prog.total.toFloat() else 0f
                                },
                                drawStopIndicator = {},
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Додано: ${prog.importedCount} · Пропущено: ${prog.skippedCount} · Не знайдено: ${prog.notFoundCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Final Summary
            AnimatedVisibility(visible = !state.isRunning && state.summary != null) {
                state.summary?.let { summary ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Імпорт завершено",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Імпортовано: ${summary.importedCount} із ${summary.total}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (summary.skippedCount > 0) {
                                Text(
                                    text = "Вже в бібліотеці (пропущено): ${summary.skippedCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (summary.excludedCount > 0) {
                                Text(
                                    text = "Вилучено (спін-офи, коментарі, extras, документалі): ${summary.excludedCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (summary.duplicateItems.isNotEmpty()) {
                                Text(
                                    text = "Дублікати: ${summary.duplicateItems.size}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (summary.ambiguousItems.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Потрібна перевірка (${summary.ambiguousItems.size}):",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                summary.ambiguousItems.forEach { ambiguous ->
                                    Text(
                                        text = "• $ambiguous",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (summary.invalidItems.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Некоректні рядки (${summary.invalidItems.size}):",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                summary.invalidItems.forEach { invalid ->
                                    Text(
                                        text = "• $invalid",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (summary.failedItems.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Помилки запису (${summary.failedItems.size}):",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                summary.failedItems.forEach { failed ->
                                    Text(
                                        text = "• $failed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (summary.reasonCounts.values.any { it > 0 }) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Причини пропусків:",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                summary.reasonCounts.filterValues { it > 0 }.forEach { (code, count) ->
                                    val reason = BulkImportReasonCode.fromCode(code)
                                    Text(
                                        text = "• ${reason?.descriptionUk ?: code}: $count",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (summary.notFoundItems.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Не знайдено (${summary.notFoundItems.size}):",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                summary.notFoundItems.forEach { missed ->
                                    Text(
                                        text = "• $missed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(top = 4.dp)
            )

            // Collapsed-by-default «Історія імпорту» spoiler
            val historyCardShape = RoundedCornerShape(12.dp)
            val historyChevronRotation by animateFloatAsState(
                targetValue = if (isHistoryExpanded) 180f else 0f,
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                label = "historyChevronRotation"
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = historyCardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(historyCardShape)
                            .clickable { isHistoryExpanded = !isHistoryExpanded }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (importHistory.isEmpty()) "Історія імпорту"
                            else "Історія імпорту (${importHistory.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (isHistoryExpanded) "Згорнути" else "Розгорнути",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { rotationZ = historyChevronRotation }
                        )
                    }

                    AnimatedVisibility(visible = isHistoryExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (importHistory.isEmpty()) {
                                Text(
                                    text = "Ще немає завершених партій імпорту.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)
                                )
                            } else {
                                importHistory.forEach { entry ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = entry.sourceLabel,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = buildString {
                                                        append(historyDateFormat.format(Date(entry.timestamp)))
                                                        append(" · Елементів: ${entry.itemCount}")
                                                        if (entry.targetLists.isNotEmpty()) {
                                                            append(" · ${entry.targetLists.joinToString(", ")}")
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = { pendingDeleteHistory = entry },
                                                enabled = !state.isRunning
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Видалити партію",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    pendingDeleteHistory?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDeleteHistory = null },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Видалити партію імпорту?") },
            text = {
                Text(
                    "Будуть видалені лише елементи, створені цією партією і не змінені вручну (${entry.createdKeys.size}). " +
                        "Вже наявні в бібліотеці фільми буде лише відкріплено від списків партії."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteHistory = null
                        viewModel.deleteImportHistoryBatch(entry.id) { res ->
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val message = res.fold(
                                    onSuccess = { affected -> "Партію видалено (оновлено елементів: $affected)" },
                                    onFailure = { err -> err.message ?: "Не вдалося видалити партію" }
                                )
                                snackbarHostState.showSnackbar(message)
                            }
                        }
                    }
                ) {
                    Text("Видалити", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteHistory = null }) {
                    Text("Скасувати")
                }
            }
        )
    }

    if (showCreateListDialog) {
        AlertDialog(
            onDismissRequest = {
                showCreateListDialog = false
                newListName = ""
                createListError = null
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Створити підбірку") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newListName,
                        onValueChange = {
                            newListName = it
                            createListError = null
                        },
                        label = { Text("Назва підбірки") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    createListError?.let { err ->
                        Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newListName.trim()
                        if (trimmed.isEmpty()) {
                            createListError = "Введіть назву підбірки"
                            return@TextButton
                        }
                        viewModel.createCustomList(trimmed) { res ->
                            res.fold(
                                onSuccess = {
                                    selectedFolder = trimmed
                                    showCreateListDialog = false
                                    newListName = ""
                                    createListError = null
                                },
                                onFailure = { err ->
                                    createListError = err.message ?: "Помилка створення"
                                }
                            )
                        }
                    }
                ) {
                    Text("Створити")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreateListDialog = false
                        newListName = ""
                        createListError = null
                    }
                ) {
                    Text("Скасувати")
                }
            }
        )
    }
}

@Composable
private fun BulkFolderChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
