package ua.kinoteka.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.GeminiExtractionResult
import ua.kinoteka.app.data.model.TmdbSearchResult
import ua.kinoteka.app.data.repository.KinotekaRepository
import ua.kinoteka.app.ui.components.FavoriteFlameButton
import ua.kinoteka.app.ui.components.GenreTagChip
import ua.kinoteka.app.ui.components.ImdbRatingInline
import ua.kinoteka.app.ui.components.PosterImage
import ua.kinoteka.app.ui.theme.KinotekaTheme
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.Formatters
import ua.kinoteka.app.util.LogSource

private sealed class IncomingSharePayload {
    data class Image(
        val uri: Uri,
        val rawBytes: ByteArray?,
        val readFailureReason: String?
    ) : IncomingSharePayload()

    data class Text(
        val text: String
    ) : IncomingSharePayload()
}

class ShareReceiverActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val payload = extractSharePayload(intent)
        if (payload == null) {
            AppLogger.warn(
                LogSource.APP,
                "ShareReceiverActivity: не знайдено даних у intent (action=${intent?.action}, type=${intent?.type})"
            )
            Toast.makeText(this, "Не вдалося отримати дані для імпорту", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val repository = (application as KinotekaApp).repository

        setContent {
            val prefs by repository.preferences.collectAsState(
                initial = ua.kinoteka.app.data.preferences.UserPreferences()
            )
            KinotekaTheme(
                themeMode = prefs.themeMode,
                colorPalette = prefs.colorPalette,
                customAccentColorArgb = prefs.customAccentColorArgb,
                applySystemBars = false
            ) {
                ShareReceiverBottomSheet(
                    payload = payload,
                    repository = repository,
                    onFinished = { finish() }
                )
            }
        }
    }

    private fun extractSharePayload(intent: Intent?): IncomingSharePayload? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val mime = intent.type.orEmpty().lowercase()

        // 1. Check for shared image URI (EXTRA_STREAM -> clipData fallback) and read bytes ONCE immediately
        val imageUri = extractSharedImageUri(intent)
        if (mime.startsWith("image/") || (imageUri != null && !mime.startsWith("text/"))) {
            val uri = imageUri ?: return null
            val (rawBytes, readErr) = readUriBytesOnce(uri)
            if (rawBytes != null) {
                AppLogger.info(
                    LogSource.GEMINI,
                    "Прочитано shared URI (scheme=${uri.scheme}, ${rawBytes.size / 1024} КБ)"
                )
            } else {
                AppLogger.warn(
                    LogSource.GEMINI,
                    "Перше читання shared URI не повернуло байтів: $readErr"
                )
            }
            return IncomingSharePayload.Image(
                uri = uri,
                rawBytes = rawBytes,
                readFailureReason = readErr
            )
        }

        // 2. Check for shared plain text / URL (EXTRA_TEXT + optional browser EXTRA_SUBJECT -> clipData fallback)
        val rawText = intent.getStringExtra(Intent.EXTRA_TEXT)
            ?.takeIf { it.isNotBlank() }
            ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
                ?.takeIf { it.isNotBlank() }
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()?.takeIf { it.isNotBlank() }

        val sharedText = when {
            !rawText.isNullOrBlank() && !subject.isNullOrBlank() &&
                !rawText.contains(subject, ignoreCase = true) -> "$subject\n$rawText"
            !rawText.isNullOrBlank() -> rawText
            !subject.isNullOrBlank() -> subject
            else -> null
        }

        if (!sharedText.isNullOrBlank()) {
            return IncomingSharePayload.Text(sharedText.trim())
        }

        return null
    }

    @Suppress("DEPRECATION")
    private fun extractSharedImageUri(intent: Intent?): Uri? {
        if (intent == null) return null
        val fromExtra = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        if (fromExtra != null) return fromExtra
        return intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
    }

    /**
     * Reads a transient share URI strictly ONCE into a ByteArray, with openAssetFileDescriptor fallback.
     * Prevents ColorOS / Android single-use content:// pipe failures on second read.
     */
    private fun readUriBytesOnce(uri: Uri): Pair<ByteArray?, String?> {
        var streamError: String? = null
        val fromStream = try {
            contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (e: Exception) {
            streamError = "openInputStream: ${e::class.java.simpleName}: ${e.message}"
            null
        }
        if (fromStream != null && fromStream.isNotEmpty()) {
            return fromStream to null
        }

        var afdError: String? = null
        val fromAfd = try {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.createInputStream().use { it.readBytes() }
            }
        } catch (e: Exception) {
            afdError = "openAssetFileDescriptor: ${e::class.java.simpleName}: ${e.message}"
            null
        }
        if (fromAfd != null && fromAfd.isNotEmpty()) {
            return fromAfd to null
        }

        val reason = listOfNotNull(
            "scheme=${uri.scheme}",
            streamError,
            afdError,
            if (streamError == null && afdError == null) "порожній потік (0 байт)" else null
        ).joinToString("; ")
        return null to reason
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareReceiverBottomSheet(
    payload: IncomingSharePayload,
    repository: KinotekaRepository,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val customLists by repository.customLists.collectAsState(initial = emptyList())
    val allFilms by repository.allFilms.collectAsState(initial = emptyList())
    val sharedListFilmIds by repository.sharedListFilmIds.collectAsState(initial = emptySet())
    val peerFilmsSnapshot by repository.peerFilmsSnapshot.collectAsState(initial = emptyMap())
    val peerFilmIds = remember(peerFilmsSnapshot) {
        buildSet {
            peerFilmsSnapshot.values.forEach { records ->
                records.forEach { rec ->
                    if (rec.filmId.isNotBlank()) add(rec.filmId)
                    if (rec.tmdbId > 0) add(rec.tmdbId.toString())
                }
            }
        }
    }
    val existingById = remember(allFilms) {
        allFilms.filter { it.isPersonal }.associateBy { it.id }
    }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var extractedTitles by remember { mutableStateOf<List<GeminiExtractionResult>>(emptyList()) }
    var matches by remember { mutableStateOf<List<TmdbSearchResult>>(emptyList()) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var favoriteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedTargetTab by remember { mutableStateOf(ua.kinoteka.app.util.ShareTargetTab.WATCHLIST) }
    val selectedCustomList = remember(selectedTargetTab) {
        selectedTargetTab.takeIf {
            it != ua.kinoteka.app.util.ShareTargetTab.WATCHLIST &&
                it != ua.kinoteka.app.util.ShareTargetTab.WATCHED
        }
    }
    val resolutionsById = remember(matches, selectedTargetTab, existingById, sharedListFilmIds, peerFilmIds) {
        matches.associate { item ->
            item.compositeId to ua.kinoteka.app.util.SharedLibraryReuseHelper.evaluateShareItem(
                mediaType = item.mediaType,
                tmdbId = item.tmdbId,
                targetTab = selectedTargetTab,
                personalFilmsById = existingById,
                sharedFilmIds = sharedListFilmIds,
                peerFilmIds = peerFilmIds
            )
        }
    }
    var previewItem by remember { mutableStateOf<TmdbSearchResult?>(null) }
    val previewDetailsCache = remember { mutableStateMapOf<String, FilmEntity>() }

    var isSaving by remember { mutableStateOf(false) }
    var isCompleted by remember { mutableStateOf(false) }
    var savedCount by remember { mutableIntStateOf(0) }
    var savingProgressCurrent by remember { mutableIntStateOf(0) }
    var savingProgressTotal by remember { mutableIntStateOf(0) }

    fun friendlyShareError(raw: String?, isImage: Boolean): String {
        val msg = raw?.trim().orEmpty()
        if (msg.contains("HTTP 401", ignoreCase = true) || msg.contains("HTTP 403", ignoreCase = true) ||
            msg.contains("API-ключ", ignoreCase = true)
        ) {
            return msg
        }
        if (msg.contains("HTTP 429", ignoreCase = true) || msg.contains("ліміт", ignoreCase = true)) {
            return msg
        }
        if (msg.contains("HTTP 502", ignoreCase = true) || msg.contains("HTTP 503", ignoreCase = true) ||
            msg.contains("перевантаж", ignoreCase = true)
        ) {
            return msg
        }
        if (msg.contains("HTTP 400", ignoreCase = true) || msg.contains("HTTP 404", ignoreCase = true) ||
            msg.contains("модель", ignoreCase = true)
        ) {
            return msg
        }
        if (msg.contains("таймаут", ignoreCase = true) || msg.contains("timeout", ignoreCase = true) ||
            msg.contains("timed out", ignoreCase = true)
        ) {
            return "Час очікування відповіді ШІ вичерпано. Спробуйте ще раз або знайдіть назву вручну."
        }
        if (msg.contains("мереж", ignoreCase = true) || msg.contains("UnknownHost", ignoreCase = true) ||
            msg.contains("ConnectException", ignoreCase = true)
        ) {
            return "Немає підключення до мережі або сервіс ШІ недоступний."
        }
        val looksTechnical = msg.isBlank() ||
            msg.contains("JSON", ignoreCase = true) ||
            msg.contains("java.", ignoreCase = true) ||
            msg.contains("kotlin.", ignoreCase = true) ||
            msg.contains("Exception", ignoreCase = true) ||
            msg.contains("Expected ", ignoreCase = true) ||
            msg.contains("Unterminated", ignoreCase = true) ||
            msg.contains(" at character ", ignoreCase = true) ||
            msg.contains("org.json", ignoreCase = true)
        return if (looksTechnical) {
            if (isImage) {
                "Не вдалося розпізнати фільм або серіал на зображенні. Спробуйте інший скріншот або знайдіть назву вручну."
            } else {
                "Не вдалося розпізнати назви з тексту. Спробуйте інший фрагмент або знайдіть назву вручну."
            }
        } else {
            msg
        }
    }

    LaunchedEffect(payload) {
        isLoading = true
        errorMessage = null

        when (payload) {
            is IncomingSharePayload.Image -> {
                val res = repository.analyzeSharedScreenshot(
                    rawBytes = payload.rawBytes,
                    imageUri = payload.uri,
                    readFailureReason = payload.readFailureReason
                )
                isLoading = false
                res.fold(
                    onSuccess = { (ext, list) ->
                        extractedTitles = listOf(ext)
                        matches = list
                        if (list.isEmpty()) {
                            errorMessage = "Не знайдено збігів у IMDb для «${ext.title}». Спробуйте інший скріншот або знайдіть назву вручну."
                        } else {
                            // Pre-select the top selectable match for 1-tap add (including shared items not yet in target)
                            val bestNew = list.firstOrNull { item ->
                                ua.kinoteka.app.util.SharedLibraryReuseHelper.evaluateShareItem(
                                    mediaType = item.mediaType,
                                    tmdbId = item.tmdbId,
                                    targetTab = selectedTargetTab,
                                    personalFilmsById = existingById,
                                    sharedFilmIds = sharedListFilmIds,
                                    peerFilmIds = peerFilmIds
                                ).canSelect
                            }
                            selectedIds = if (bestNew != null) setOf(bestNew.compositeId) else emptySet()
                        }
                    },
                    onFailure = { err ->
                        errorMessage = friendlyShareError(err.message, isImage = true)
                    }
                )
            }

            is IncomingSharePayload.Text -> {
                val res = repository.analyzeSharedText(payload.text)
                isLoading = false
                res.fold(
                    onSuccess = { (extList, list) ->
                        extractedTitles = extList
                        matches = list
                        if (list.isEmpty()) {
                            errorMessage = if (extList.size == 1) {
                                "Не знайдено збігів у IMDb для «${extList.first().title}»"
                            } else {
                                "Не знайдено збігів у IMDb для розпізнаних назв"
                            }
                        } else if (extList.size == 1) {
                            val bestNew = list.firstOrNull { item ->
                                ua.kinoteka.app.util.SharedLibraryReuseHelper.evaluateShareItem(
                                    mediaType = item.mediaType,
                                    tmdbId = item.tmdbId,
                                    targetTab = selectedTargetTab,
                                    personalFilmsById = existingById,
                                    sharedFilmIds = sharedListFilmIds,
                                    peerFilmIds = peerFilmIds
                                ).canSelect
                            }
                            selectedIds = if (bestNew != null) setOf(bestNew.compositeId) else emptySet()
                        } else {
                            // Multi-movie list/post: pre-select all selectable movies
                            selectedIds = list
                                .filter { item ->
                                    ua.kinoteka.app.util.SharedLibraryReuseHelper.evaluateShareItem(
                                        mediaType = item.mediaType,
                                        tmdbId = item.tmdbId,
                                        targetTab = selectedTargetTab,
                                        personalFilmsById = existingById,
                                        sharedFilmIds = sharedListFilmIds,
                                        peerFilmIds = peerFilmIds
                                    ).canSelect
                                }
                                .map { it.compositeId }
                                .toSet()
                        }
                    },
                    onFailure = { err ->
                        errorMessage = friendlyShareError(err.message, isImage = false)
                    }
                )
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onFinished() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        ua.kinoteka.app.ui.components.SyncDialogWindowSystemBars()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Додати в Кінотеку",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            if (isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = if (payload is IncomingSharePayload.Image) {
                            "Розпізнаю скриншот і шукаю в IMDb..."
                        } else {
                            "Розпізнаю текст і шукаю в IMDb..."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (errorMessage != null) {
                val manualSearchQuery = extractedTitles.firstOrNull()?.let { ext ->
                    ext.originalTitle?.takeIf { it.isNotBlank() } ?: ext.title
                }?.trim()?.takeIf { it.isNotBlank() }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (manualSearchQuery != null) {
                            androidx.compose.material3.OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        isLoading = true
                                        errorMessage = null
                                        val res = repository.searchSharedWithoutYear(manualSearchQuery)
                                        isLoading = false
                                        res.fold(
                                            onSuccess = { list ->
                                                if (list.isEmpty()) {
                                                    errorMessage = "Не знайдено збігів без року для «$manualSearchQuery». Спробуйте знайти вручну."
                                                } else {
                                                    matches = list
                                                    val bestNew = list.firstOrNull { item ->
                                                        ua.kinoteka.app.util.SharedLibraryReuseHelper.evaluateShareItem(
                                                            mediaType = item.mediaType,
                                                            tmdbId = item.tmdbId,
                                                            targetTab = selectedTargetTab,
                                                            personalFilmsById = existingById,
                                                            sharedFilmIds = sharedListFilmIds,
                                                            peerFilmIds = peerFilmIds
                                                        ).canSelect
                                                    }
                                                    selectedIds = if (bestNew != null) setOf(bestNew.compositeId) else emptySet()
                                                }
                                            },
                                            onFailure = { err ->
                                                errorMessage = err.message ?: "Помилка пошуку без року"
                                            }
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Шукати без року / в IMDb",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Button(
                                onClick = {
                                    val openMainIntent = Intent(context, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                                        putExtra(MainActivity.EXTRA_PREFILL_SEARCH_QUERY, manualSearchQuery)
                                    }
                                    runCatching { context.startActivity(openMainIntent) }
                                    onFinished()
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Знайти вручну",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onFinished) {
                        Text("Закрити")
                    }
                }
            } else {
                // Summary of Gemini extraction
                if (extractedTitles.size == 1) {
                    val ext = extractedTitles.first()
                    Text(
                        text = "Знайдено: «${ext.title}»${ext.year?.let { " ($it)" }.orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (extractedTitles.size > 1) {
                    Text(
                        text = "Розпізнано назв: ${extractedTitles.size} · Збігів у IMDb: ${matches.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Highlight tabs/lists where the active/selected (or matched) item is already present
                val existingTabsHighlight = remember(matches, selectedIds, existingById) {
                    val focusItems = matches.filter { selectedIds.contains(it.compositeId) }
                        .ifEmpty { if (matches.size == 1) matches else emptyList() }
                    buildSet {
                        focusItems.forEach { item ->
                            addAll(
                                ua.kinoteka.app.util.SharedLibraryReuseHelper.existingTargetTabsForFilm(
                                    existingById[item.compositeId]
                                )
                            )
                        }
                    }
                }
                val existingTabsHighlightLower = remember(existingTabsHighlight) {
                    existingTabsHighlight.map { it.lowercase() }.toSet()
                }

                // Target folder selector: Подивитись, Переглянуті, or a custom/shared list
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TargetListChip(
                        label = "Подивитись",
                        selected = selectedTargetTab == ua.kinoteka.app.util.ShareTargetTab.WATCHLIST,
                        alreadyInList = ua.kinoteka.app.util.ShareTargetTab.WATCHLIST.lowercase() in existingTabsHighlightLower,
                        onClick = { if (!isSaving) selectedTargetTab = ua.kinoteka.app.util.ShareTargetTab.WATCHLIST }
                    )
                    TargetListChip(
                        label = "Переглянуті",
                        selected = selectedTargetTab == ua.kinoteka.app.util.ShareTargetTab.WATCHED,
                        alreadyInList = ua.kinoteka.app.util.ShareTargetTab.WATCHED.lowercase() in existingTabsHighlightLower,
                        onClick = { if (!isSaving) selectedTargetTab = ua.kinoteka.app.util.ShareTargetTab.WATCHED }
                    )
                    customLists.forEach { list ->
                        TargetListChip(
                            label = list.name,
                            selected = selectedTargetTab == list.name,
                            alreadyInList = list.name.trim().lowercase() in existingTabsHighlightLower,
                            onClick = { if (!isSaving) selectedTargetTab = list.name }
                        )
                    }
                }

                // Scrollable selectable checklist of resolved movies/series
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 390.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    matches.forEach { item ->
                        val resolution = resolutionsById[item.compositeId]
                        val isLocked = resolution?.canSelect == false
                        val isSharedItem = resolution?.isShared == true
                        val statusHint = resolution?.statusText
                        val isChecked = selectedIds.contains(item.compositeId)
                        val cardShape = RoundedCornerShape(12.dp)

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .clickable(enabled = !isSaving) {
                                    previewItem = item
                                },
                            shape = cardShape,
                            color = if (isChecked && !isLocked) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isChecked && !isLocked) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isLocked) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Вже в бібліотеці",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp)
                                            .size(20.dp)
                                    )
                                } else {
                                    Checkbox(
                                        checked = isChecked,
                                        enabled = !isSaving,
                                        onCheckedChange = { checked ->
                                            selectedIds = if (checked) {
                                                selectedIds + item.compositeId
                                            } else {
                                                selectedIds - item.compositeId
                                            }
                                        }
                                    )
                                }

                                PosterImage(
                                    posterUrl = item.posterUrl,
                                    title = item.title,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.width(50.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.category.labelUk,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        item.year?.let {
                                            Text(
                                                text = "· $it",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Formatters.formatImdbRating(item.voteAverage)?.let { r ->
                                            ImdbRatingInline(ratingText = r, labelSuffix = "")
                                        }
                                    }
                                    if (isSharedItem || !statusHint.isNullOrBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (isSharedItem) {
                                                ua.kinoteka.app.ui.components.SharedBadge()
                                            }
                                            if (!statusHint.isNullOrBlank()) {
                                                val displayHint = if (isSharedItem) {
                                                    statusHint.removePrefix("Спільне · ").trim()
                                                } else {
                                                    statusHint
                                                }
                                                if (displayHint.isNotBlank()) {
                                                    Text(
                                                        text = displayHint,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isLocked) {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        } else {
                                                            MaterialTheme.colorScheme.primary
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                val existingFilm = existingById[item.compositeId]
                                val isFav = existingFilm?.isFavorite ?: favoriteIds.contains(item.compositeId)
                                Spacer(Modifier.width(8.dp))
                                FavoriteFlameButton(
                                    isFavorite = isFav,
                                    onToggle = {
                                        if (isSaving) return@FavoriteFlameButton
                                        if (existingFilm != null) {
                                            scope.launch {
                                                repository.toggleFavorite(existingFilm)
                                            }
                                        } else {
                                            val nextFav = !favoriteIds.contains(item.compositeId)
                                            favoriteIds = if (nextFav) {
                                                favoriteIds + item.compositeId
                                            } else {
                                                favoriteIds - item.compositeId
                                            }
                                            if (nextFav && !selectedIds.contains(item.compositeId)) {
                                                selectedIds = selectedIds + item.compositeId
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Bottom pinned multi-add action row split into two vertical rows in a Column
                val itemsToSave = remember(matches, selectedIds, resolutionsById) {
                    matches.filter {
                        selectedIds.contains(it.compositeId) &&
                            resolutionsById[it.compositeId]?.canSelect == true
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = when {
                            isCompleted -> "Додано: $savedCount"
                            isSaving -> "Додаю $savingProgressCurrent / $savingProgressTotal..."
                            else -> "Обрано: ${itemsToSave.size}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                enabled = !isSaving && !isCompleted,
                                onClick = onFinished
                            ) {
                                Text(
                                    text = "Скасувати",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Button(
                                enabled = (itemsToSave.isNotEmpty() && !isSaving && !isCompleted) || isCompleted,
                                onClick = {
                                    scope.launch {
                                        isSaving = true
                                        isCompleted = false
                                        savingProgressTotal = itemsToSave.size
                                        savingProgressCurrent = 0
                                        val isWatchedTarget = selectedTargetTab == ua.kinoteka.app.util.ShareTargetTab.WATCHED
                                        val isWatchlistTarget = selectedTargetTab == ua.kinoteka.app.util.ShareTargetTab.WATCHLIST
                                        val targetLists = listOfNotNull(selectedCustomList)
                                        var addedCount = 0
                                        var lastTitle = ""
                                        var lastErr: String? = null

                                        itemsToSave.forEachIndexed { idx, item ->
                                            savingProgressCurrent = idx + 1
                                            val saveRes = repository.addFilmFromTmdb(
                                                tmdbId = item.tmdbId,
                                                mediaType = item.mediaType,
                                                isWatched = isWatchedTarget,
                                                isRewatch = false,
                                                isFavorite = favoriteIds.contains(item.compositeId),
                                                customLists = targetLists,
                                                inWatchlist = isWatchlistTarget
                                            )
                                            saveRes.fold(
                                                onSuccess = { added ->
                                                    addedCount++
                                                    lastTitle = added.titleUk
                                                },
                                                onFailure = { err ->
                                                    lastErr = err.message
                                                }
                                            )
                                        }

                                        isSaving = false
                                        if (addedCount > 0) {
                                            isCompleted = true
                                            savedCount = addedCount
                                            val toastText = if (addedCount == 1) {
                                                "Додано в Кінотеку: $lastTitle"
                                            } else {
                                                "Додано в Кінотеку: $addedCount"
                                            }
                                            Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
                                            kotlinx.coroutines.delay(600)
                                            onFinished()
                                        } else {
                                            errorMessage = lastErr ?: "Не вдалося зберегти вибрані елементи"
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Зберігаю...",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else if (isCompleted) {
                                    Text(
                                        text = "Збережено",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (itemsToSave.size > 1) "Додати (${itemsToSave.size})" else "Додати",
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
    }

    previewItem?.let { activePreview ->
        val previewResolution = resolutionsById[activePreview.compositeId]
        val alreadyLocked = previewResolution?.canSelect == false
        val existingFilm = existingById[activePreview.compositeId]
        val cachedDetails = existingFilm ?: previewDetailsCache[activePreview.compositeId]
        val isPreviewFavorite = existingFilm?.isFavorite ?: favoriteIds.contains(activePreview.compositeId)

        ShareSearchItemPreviewDialog(
            item = activePreview,
            cachedDetails = cachedDetails,
            alreadySaved = alreadyLocked,
            isFavorite = isPreviewFavorite,
            customListNames = customLists.map { it.name },
            initialSelectedList = selectedCustomList,
            onLoadDetails = {
                repository.getOrFetchFilmForView(
                    tmdbId = activePreview.tmdbId,
                    mediaType = activePreview.mediaType
                ).getOrNull()?.first?.also { loaded ->
                    previewDetailsCache[activePreview.compositeId] = loaded
                }
            },
            onToggleFavorite = {
                if (existingFilm != null) {
                    scope.launch { repository.toggleFavorite(existingFilm) }
                } else {
                    val nextFav = !favoriteIds.contains(activePreview.compositeId)
                    favoriteIds = if (nextFav) {
                        favoriteIds + activePreview.compositeId
                    } else {
                        favoriteIds - activePreview.compositeId
                    }
                }
            },
            onAddToList = { chosenList ->
                val isWatchedTarget = selectedTargetTab == ua.kinoteka.app.util.ShareTargetTab.WATCHED
                if (chosenList != null) {
                    selectedTargetTab = chosenList
                }
                val targetLists = listOfNotNull(chosenList)
                val saveRes = repository.addFilmFromTmdb(
                    tmdbId = activePreview.tmdbId,
                    mediaType = activePreview.mediaType,
                    isWatched = isWatchedTarget,
                    isRewatch = false,
                    isFavorite = favoriteIds.contains(activePreview.compositeId),
                    customLists = targetLists,
                    inWatchlist = !isWatchedTarget && targetLists.isEmpty()
                )
                saveRes.fold(
                    onSuccess = { added ->
                        selectedIds = selectedIds - activePreview.compositeId
                        previewDetailsCache[activePreview.compositeId] = added
                        Toast.makeText(
                            context,
                            "Додано в Кінотеку: ${added.titleUk}",
                            Toast.LENGTH_SHORT
                        ).show()
                        previewItem = null
                        Result.success(Unit)
                    },
                    onFailure = { err ->
                        Result.failure(err)
                    }
                )
            },
            onDismiss = { previewItem = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShareSearchItemPreviewDialog(
    item: TmdbSearchResult,
    cachedDetails: FilmEntity?,
    alreadySaved: Boolean,
    isFavorite: Boolean,
    customListNames: List<String>,
    initialSelectedList: String?,
    onLoadDetails: suspend () -> FilmEntity?,
    onToggleFavorite: () -> Unit,
    onAddToList: suspend (selectedList: String?) -> Result<Unit>,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var details by remember(item.compositeId, cachedDetails) { mutableStateOf(cachedDetails) }
    var isLoadingDetails by remember(item.compositeId) { mutableStateOf(cachedDetails == null) }
    var selectedList by remember(item.compositeId, initialSelectedList) { mutableStateOf(initialSelectedList) }
    var isAdding by remember(item.compositeId) { mutableStateOf(false) }
    var addError by remember(item.compositeId) { mutableStateOf<String?>(null) }

    LaunchedEffect(item.compositeId) {
        if (details == null) {
            isLoadingDetails = true
            val loaded = runCatching { onLoadDetails() }.getOrNull()
            if (loaded != null) {
                details = loaded
            }
            isLoadingDetails = false
        }
    }

    val displayTitle = details?.titleUk?.takeIf { it.isNotBlank() } ?: item.title
    val displayOrig = (details?.originalTitle ?: item.originalTitle)
        .trim()
        .takeIf { it.isNotBlank() && !it.equals(displayTitle, ignoreCase = true) }
    val displayYear = details?.year ?: item.year
    val displayRating = Formatters.formatImdbRating(details?.displayRating ?: item.voteAverage)
    val displayDuration = details?.let { d ->
        if (d.mediaType.equals("tv", ignoreCase = true)) {
            Formatters.formatSeasons(d.seasonsCount) ?: Formatters.formatRuntime(d.runtimeMinutes)
        } else {
            Formatters.formatRuntime(d.runtimeMinutes)
        }
    }
    val displayGenres = details?.genres.orEmpty()
    val displayPoster = details?.posterUrl ?: item.posterUrl
    val resolvedOverview = details?.overview?.takeIf { it.isNotBlank() }
        ?: details?.overviewEn?.takeIf { it.isNotBlank() }
        ?: item.overview.takeIf { it.isNotBlank() }

    Dialog(
        onDismissRequest = { if (!isAdding) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header: Poster + Metadata + Close / Favorite
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    PosterImage(
                        posterUrl = displayPoster,
                        title = displayTitle,
                        cornerRadius = 12.dp,
                        modifier = Modifier.width(92.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (displayOrig != null) {
                                    Text(
                                        text = displayOrig,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                            FavoriteFlameButton(
                                isFavorite = isFavorite,
                                onToggle = { if (!isAdding) onToggleFavorite() },
                                buttonSize = 34.dp
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (displayRating != null) {
                                ImdbRatingInline(ratingText = displayRating, labelSuffix = "IMDb")
                            }
                            val tail = listOfNotNull(
                                displayYear?.toString(),
                                item.category.labelUk,
                                displayDuration
                            ).joinToString(" · ")
                            if (displayRating != null && tail.isNotBlank()) {
                                Text(
                                    text = "·",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (tail.isNotBlank()) {
                                Text(
                                    text = tail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (displayGenres.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                displayGenres.take(4).forEach { genre ->
                                    GenreTagChip(
                                        genre = genre,
                                        enabled = false,
                                        onClick = {}
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Scrollable Full Synopsis / Description
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Опис",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isLoadingDetails && resolvedOverview.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Завантаження опису...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (!resolvedOverview.isNullOrBlank()) {
                        Text(
                            text = resolvedOverview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = "Опис відсутній",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Target List Selector Chips (when not already in library)
                if (!alreadySaved) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Додати до списку",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TargetListChip(
                                label = "Подивитись",
                                selected = selectedList == null,
                                onClick = { if (!isAdding) selectedList = null }
                            )
                            customListNames.forEach { listName ->
                                TargetListChip(
                                    label = listName,
                                    selected = selectedList == listName,
                                    onClick = { if (!isAdding) selectedList = listName }
                                )
                            }
                        }
                    }
                }

                if (!addError.isNullOrBlank()) {
                    Text(
                        text = addError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Bottom Actions: «Закрити» + «+ Додати»
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        enabled = !isAdding,
                        onClick = onDismiss
                    ) {
                        Text("Закрити")
                    }
                    Spacer(Modifier.width(8.dp))
                    if (alreadySaved) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "У бібліотеці",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else {
                        Button(
                            enabled = !isAdding,
                            onClick = {
                                if (isAdding) return@Button
                                isAdding = true
                                addError = null
                                scope.launch {
                                    val res = onAddToList(selectedList)
                                    isAdding = false
                                    res.onFailure { err ->
                                        addError = err.message ?: "Не вдалося додати стрічку"
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            if (isAdding) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Зберігаю...",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Додати",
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
}

@Composable
private fun TargetListChip(
    label: String,
    selected: Boolean,
    alreadyInList: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    val bgColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        alreadyInList -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        alreadyInList -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val borderWidth = if (selected) 1.5.dp else 1.dp
    val contentColor = when {
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        alreadyInList -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(borderWidth, borderColor),
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (alreadyInList) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Вже в цьому списку",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor
            )
        }
    }
}
