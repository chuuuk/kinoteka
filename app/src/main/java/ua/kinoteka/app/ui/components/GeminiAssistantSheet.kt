package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.BuiltInTabs
import ua.kinoteka.app.data.model.GeminiRecommendationItem
import ua.kinoteka.app.data.model.ResolvedExternalRecommendation
import ua.kinoteka.app.ui.theme.ImdbGold
import ua.kinoteka.app.ui.viewmodel.GeminiAssistantUiState
import ua.kinoteka.app.ui.viewmodel.GeminiRecommendationsUiState
import ua.kinoteka.app.util.Formatters
import ua.kinoteka.app.util.RecommendationChipProvider

enum class GeminiAssistantMode {
    FILL_LIST,
    AUTO_SORT
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeminiAssistantBottomSheet(
    activeTabId: String,
    customListNames: List<String>,
    personalFilms: List<FilmEntity>,
    state: GeminiAssistantUiState,
    initialMode: GeminiAssistantMode? = null,
    onDismiss: () -> Unit,
    onRunFillList: (prompt: String, targetFolder: String?) -> Unit,
    onRunAutoSort: () -> Unit,
    onClearAutoSortSuggestions: () -> Unit,
    onApplyAutoSort: (Map<String, List<String>>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isActiveCustom = !BuiltInTabs.isBuiltIn(activeTabId)

    var mode by remember(activeTabId, initialMode) {
        mutableStateOf(
            initialMode ?: if (isActiveCustom) GeminiAssistantMode.FILL_LIST else GeminiAssistantMode.AUTO_SORT
        )
    }
    var promptText by remember { mutableStateOf("") }
    var selectedTargetFolder by remember(activeTabId) {
        mutableStateOf(if (isActiveCustom) activeTabId else null)
    }

    ModalBottomSheet(
        onDismissRequest = { if (!state.isLoading) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        SyncDialogWindowSystemBars()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "ШІ-помічник",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Two-mode segmented switcher
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ModeSegmentChip(
                        label = "Наповнити список",
                        selected = mode == GeminiAssistantMode.FILL_LIST,
                        enabled = !state.isLoading,
                        onClick = { mode = GeminiAssistantMode.FILL_LIST },
                        modifier = Modifier.weight(1f)
                    )
                    ModeSegmentChip(
                        label = "Автосортування",
                        selected = mode == GeminiAssistantMode.AUTO_SORT,
                        enabled = !state.isLoading,
                        onClick = { mode = GeminiAssistantMode.AUTO_SORT },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (mode == GeminiAssistantMode.FILL_LIST) {
                // Target folder selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Куди додати",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TargetFolderPill(
                            label = "Подивитись",
                            selected = selectedTargetFolder == null,
                            enabled = !state.isLoading,
                            onClick = { selectedTargetFolder = null }
                        )
                        customListNames.forEach { folder ->
                            TargetFolderPill(
                                label = folder,
                                selected = selectedTargetFolder == folder,
                                enabled = !state.isLoading,
                                onClick = { selectedTargetFolder = folder }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    enabled = !state.isLoading,
                    label = { Text("Що додати до списку?") },
                    placeholder = {
                        Text(
                            text = "Наприклад: Додай Сам удома, Грінча, першого Гаррі Поттера і ще 2–3 різдвяні комедії від себе",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { onRunFillList(promptText, selectedTargetFolder) },
                    enabled = !state.isLoading && promptText.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Обробка...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Знайти та додати")
                    }
                }
            } else {
                // Mode 2: Auto-sort across custom/shared tabs
                Text(
                    text = "ШІ проаналізує твою бібліотеку (${personalFilms.size} стрічок) і запропонує, які фільми та серіали підходять до твоїх списків. Перед збереженням ти зможеш перевірити й зняти галочки з зайвих пропозицій.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (customListNames.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "У тебе ще немає власних або спільних списків. Натисніть «+» у вкладках, щоб створити хоча б один список.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Доступні списки (${customListNames.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            customListNames.forEach { name ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onRunAutoSort,
                    enabled = !state.isLoading && customListNames.isNotEmpty() && personalFilms.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Аналіз бібліотеки...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Запропонувати сортування")
                    }
                }
            }

            // Live progress indicator
            AnimatedVisibility(
                visible = state.isLoading && state.progressText.isNotBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (state.progressTotal > 0) {
                                "${state.progressCurrent}/${state.progressTotal} · ${state.progressText}"
                            } else {
                                state.progressText
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.progressTotal > 0) {
                            LinearProgressIndicator(
                                progress = { (state.progressCurrent.toFloat() / state.progressTotal.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // Error display
            AnimatedVisibility(visible = state.error != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Mode 1 Summary Card
            state.fillSummary?.let { summary ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Готово: додано ${summary.addedTitles.size}" +
                                    if (summary.updatedExistingTitles.isNotEmpty()) ", оновлено ${summary.updatedExistingTitles.size}" else "",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (summary.addedTitles.isNotEmpty()) {
                            Text(
                                text = "Додані: ${summary.addedTitles.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (summary.updatedExistingTitles.isNotEmpty()) {
                            Text(
                                text = "Вже були в бібліотеці: ${summary.updatedExistingTitles.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (summary.notFoundTitles.isNotEmpty()) {
                            Text(
                                text = "Не знайдено в IMDb: ${summary.notFoundTitles.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    // Mode 2 Confirmation Dialog with Checkboxes for each (film -> tab) assignment
    state.autoSortSuggestions?.let { suggestions ->
        val filmsById = remember(personalFilms) { personalFilms.associateBy { it.id } }
        val flatPairs = remember(suggestions) {
            buildList {
                suggestions.forEach { (filmId, tabs) ->
                    val film = filmsById[filmId] ?: return@forEach
                    tabs.forEach { tabName ->
                        add(Triple(film.id, film, tabName))
                    }
                }
            }
        }
        val checkedMap = remember(suggestions) {
            mutableStateMapOf<String, Boolean>().apply {
                flatPairs.forEach { (filmId, _, tabName) ->
                    put("$filmId|$tabName", true)
                }
            }
        }
        val selectedCount = checkedMap.values.count { it }

        Dialog(onDismissRequest = onClearAutoSortSuggestions) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Підтвердження сортування",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Перевірте пропозиції та зніміть галочки з зайвих призначень:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        flatPairs.forEach { (filmId, film, tabName) ->
                            val key = "$filmId|$tabName"
                            val isChecked = checkedMap[key] ?: true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { checkedMap[key] = !isChecked }
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checkedMap[key] = it }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = film.titleUk + (film.year?.let { " ($it)" } ?: ""),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "→ $tabName",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onClearAutoSortSuggestions) {
                            Text("Скасувати")
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            enabled = selectedCount > 0,
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                val confirmed = linkedMapOf<String, MutableList<String>>()
                                flatPairs.forEach { (filmId, _, tabName) ->
                                    if (checkedMap["$filmId|$tabName"] == true) {
                                        confirmed.getOrPut(filmId) { mutableListOf() }.add(tabName)
                                    }
                                }
                                onApplyAutoSort(confirmed)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Зберегти ($selectedCount)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSegmentChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(9.dp)
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "geminiModeBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "geminiModeFg"
    )
    Surface(
        shape = shape,
        color = bg,
        modifier = modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TargetFolderPill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

/**
 * Unified Flat Material 3 Gemini AI Recommendations ModalBottomSheet (zero mode toggle, zero google_search):
 * - Zero-token dynamic 4-layer contextual quick chips + instant shuffle («Інші ідеї»)
 * - Free-text prompt input with clear & send buttons
 * - Two-tier results:
 *   1. Top group «У вашій бібліотеці» — solid 16.dp cards (surfaceContainerLow, 1.dp outlineVariant)
 *      with poster, circular flame + eye actions, rating, genres, reason, and episode pill
 *   2. Bottom group «З бази IMDb» — lighter 16.dp cards (surfaceContainerLowest, dashed 1.dp outlineVariant)
 *      with poster, Line 1 `[IMDb] Category • Year`, Line 2 `⭐ rating`, flame + '+' buttons, and reason
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeminiRecommendationsBottomSheet(
    personalFilms: List<FilmEntity>,
    state: GeminiRecommendationsUiState,
    customListNames: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onQueryChange: (String) -> Unit = {},
    onChipSelect: (String?) -> Unit = {},
    onRunQuery: (prompt: String) -> Unit,
    onSaveScrollSnapshot: (index: Int, offset: Int, reopenOnReturn: Boolean, wasExpanded: Boolean) -> Unit = { _, _, _, _ -> },
    onOpenLibraryFilm: (FilmEntity) -> Unit,
    onToggleLibraryFavorite: (FilmEntity) -> Unit,
    onToggleLibraryWatched: (FilmEntity) -> Unit,
    onOpenExternalFilm: (tmdbId: Int, mediaType: String) -> Unit,
    onAddExternalRecommendation: (ResolvedExternalRecommendation, isFavorite: Boolean) -> Unit,
    onBatchAddToCollections: (List<String>) -> Unit = {},
    autoRunQuery: String? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val sheetScope = rememberCoroutineScope()
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = state.scrollFirstVisibleItemIndex,
        initialFirstVisibleItemScrollOffset = state.scrollFirstVisibleItemScrollOffset
    )
    val promptText = autoRunQuery?.takeIf { it.isNotBlank() && state.query.isBlank() } ?: state.query
    var chips by remember { mutableStateOf(RecommendationChipProvider.generateChips()) }
    val filmsById = remember(personalFilms) { personalFilms.associateBy { it.id } }
    var showBatchMenu by remember { mutableStateOf(false) }

    LaunchedEffect(state.wasExpanded) {
        if (state.wasExpanded && sheetState.currentValue != SheetValue.Expanded) {
            runCatching { sheetState.expand() }
        }
    }

    val libraryMatches = remember(state.fromLibrary, filmsById) {
        state.fromLibrary.mapNotNull { rec ->
            val film = rec.libraryId?.let { filmsById[it] } ?: return@mapNotNull null
            rec to film
        }
    }
    val hasResults = libraryMatches.isNotEmpty() || state.fromImdb.isNotEmpty()

    // Restore exact scroll position (no smooth scroll or top jump) when reopening after movie details.
    LaunchedEffect(hasResults, state.scrollFirstVisibleItemIndex, state.scrollFirstVisibleItemScrollOffset) {
        if (hasResults && (state.scrollFirstVisibleItemIndex > 0 || state.scrollFirstVisibleItemScrollOffset > 0)) {
            if (listState.firstVisibleItemIndex != state.scrollFirstVisibleItemIndex ||
                listState.firstVisibleItemScrollOffset != state.scrollFirstVisibleItemScrollOffset
            ) {
                listState.scrollToItem(
                    index = state.scrollFirstVisibleItemIndex,
                    scrollOffset = state.scrollFirstVisibleItemScrollOffset
                )
            }
        }
    }

    fun submitQuery(raw: String) {
        val clean = raw.trim()
        if (clean.isBlank() || state.isLoading) return
        onQueryChange(clean)
        onRunQuery(clean)
    }

    fun captureAndNavigate(action: () -> Unit) {
        val isExpandedNow = sheetState.currentValue == SheetValue.Expanded ||
            sheetState.targetValue == SheetValue.Expanded
        onSaveScrollSnapshot(
            listState.firstVisibleItemIndex,
            listState.firstVisibleItemScrollOffset,
            true,
            isExpandedNow
        )
        sheetScope.launch {
            runCatching { sheetState.hide() }
            action()
        }
    }

    LaunchedEffect(autoRunQuery) {
        val cleanAuto = autoRunQuery?.trim().orEmpty()
        if (cleanAuto.isNotBlank()) {
            onQueryChange(cleanAuto)
            if (!state.isLoading && state.query != cleanAuto) {
                onRunQuery(cleanAuto)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!state.isLoading) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            SyncDialogWindowSystemBars()
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    bottom = if (hasResults && !state.isLoading) 104.dp else 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "rec_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Рекомендації",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                item(key = "rec_chips") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Швидкі ідеї",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val shuffleShape = RoundedCornerShape(10.dp)
                            Surface(
                                shape = shuffleShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .clip(shuffleShape)
                                    .clickable(enabled = !state.isLoading) {
                                        chips = RecommendationChipProvider.generateChips(previousChips = chips)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Оновити ідеї",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Інші ідеї",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            chips.forEach { chip ->
                                val isSelected = state.selectedChip == chip
                                val chipShape = RoundedCornerShape(12.dp)
                                Surface(
                                    shape = chipShape,
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .clip(chipShape)
                                        .clickable(enabled = !state.isLoading) {
                                            onChipSelect(chip)
                                            submitQuery(chip)
                                        }
                                ) {
                                    Text(
                                        text = chip,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "rec_input") {
                    OutlinedTextField(
                        value = promptText,
                        onValueChange = {
                            onQueryChange(it)
                            if (state.selectedChip != null && state.selectedChip != it) {
                                onChipSelect(null)
                            }
                        },
                        enabled = !state.isLoading,
                        placeholder = {
                            Text(
                                text = "Що хочете подивитись зараз?...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        minLines = 1,
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitQuery(promptText) }),
                        trailingIcon = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                if (promptText.isNotEmpty() && !state.isLoading) {
                                    IconButton(
                                        onClick = {
                                            onQueryChange("")
                                            onChipSelect(null)
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Очистити",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { submitQuery(promptText) },
                                    enabled = !state.isLoading && promptText.isNotBlank(),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    if (state.isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Надіслати",
                                            tint = if (promptText.isNotBlank()) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (state.isLoading) {
                    item(key = "rec_loading") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Підбираю найкраще з вашої бібліотеки та IMDb...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }

                if (state.error != null) {
                    item(key = "rec_error") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.error.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (libraryMatches.isNotEmpty()) {
                    item(key = "rec_lib_header") {
                        Text(
                            text = "У вашій бібліотеці (${libraryMatches.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    items(
                        items = libraryMatches,
                        key = { (rec, film) -> "rec_lib_${film.id}_${rec.reason.hashCode()}" }
                    ) { (rec, film) ->
                        LibraryRecommendationSolidCard(
                            film = film,
                            reason = rec.reason,
                            episodes = rec.episodes,
                            onClick = { captureAndNavigate { onOpenLibraryFilm(film) } },
                            onToggleFavorite = { onToggleLibraryFavorite(film) },
                            onToggleWatched = { onToggleLibraryWatched(film) }
                        )
                    }
                }

                if (state.fromImdb.isNotEmpty()) {
                    item(key = "rec_imdb_header") {
                        Text(
                            text = "З бази IMDb (${state.fromImdb.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = if (libraryMatches.isNotEmpty()) 4.dp else 0.dp)
                        )
                    }
                    items(
                        items = state.fromImdb,
                        key = { ext -> "rec_imdb_${ext.tmdb.compositeId}" }
                    ) { ext ->
                        val addedId = state.addedFilmIdsByKey[ext.tmdb.compositeId]
                        val savedFilm = addedId?.let { filmsById[it] } ?: filmsById[ext.tmdb.compositeId]
                        if (savedFilm != null) {
                            LibraryRecommendationSolidCard(
                                film = savedFilm,
                                reason = ext.item.reason,
                                episodes = ext.item.episodes,
                                onClick = { captureAndNavigate { onOpenLibraryFilm(savedFilm) } },
                                onToggleFavorite = { onToggleLibraryFavorite(savedFilm) },
                                onToggleWatched = { onToggleLibraryWatched(savedFilm) }
                            )
                        } else {
                            val isAdding = state.addingKeys.contains(ext.tmdb.compositeId)
                            ExternalRecommendationDashedCard(
                                resolved = ext,
                                isAdding = isAdding,
                                onClick = { captureAndNavigate { onOpenExternalFilm(ext.tmdb.tmdbId, ext.tmdb.mediaType) } },
                                onQuickAdd = { onAddExternalRecommendation(ext, false) },
                                onAddAsFavorite = { onAddExternalRecommendation(ext, true) }
                            )
                        }
                    }
                }
            }

            if (hasResults && !state.isLoading) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedVisibility(visible = showBatchMenu) {
                        BatchCollectionsMenu(
                            listNames = customListNames,
                            query = promptText,
                            onBatchAdd = { selected ->
                                showBatchMenu = false
                                onBatchAddToCollections(selected)
                            }
                        )
                    }
                    Button(
                        onClick = { showBatchMenu = !showBatchMenu },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Додати до підбірки",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryRecommendationSolidCard(
    film: FilmEntity,
    reason: String,
    episodes: String? = null,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatched: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(16.dp)
    Surface(
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PosterImage(
                    posterUrl = film.posterUrl,
                    title = film.titleUk,
                    cornerRadius = 10.dp,
                    modifier = Modifier.width(56.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = film.year?.let { "${film.titleUk} ($it)" } ?: film.titleUk,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Formatters.formatImdbRating(film.displayRating)?.let { r ->
                            ImdbRatingInline(ratingText = r, labelSuffix = "")
                        }
                        val tabLabel = film.customLists.firstOrNull()
                            ?: when {
                                !film.isWatched -> BuiltInTabs.labelFor(BuiltInTabs.WATCHLIST_ID)
                                film.isRewatch -> BuiltInTabs.labelFor(BuiltInTabs.REWATCH_ID)
                                else -> BuiltInTabs.labelFor(BuiltInTabs.WATCHED_ID)
                            }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = tabLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (film.genres.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            film.genres.take(3).forEach { g ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp
                                ) {
                                    Text(
                                        text = g,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FavoriteFlameButton(
                        isFavorite = film.isFavorite,
                        onToggle = onToggleFavorite
                    )
                    EyeToggleButton(
                        isWatched = film.isWatched,
                        onToggle = onToggleWatched
                    )
                }
            }

            if (reason.isNotBlank()) {
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!episodes.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tv,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = episodes,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExternalRecommendationDashedCard(
    resolved: ResolvedExternalRecommendation,
    isAdding: Boolean,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    onAddAsFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tmdb = resolved.tmdb
    val item = resolved.item
    val cardShape = RoundedCornerShape(16.dp)
    val dashColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)

    Surface(
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val strokeWidth = 1.dp.toPx()
                val radiusPx = 16.dp.toPx()
                drawRoundRect(
                    color = dashColor,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(
                        width = strokeWidth,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )
            }
            .clip(cardShape)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PosterImage(
                    posterUrl = tmdb.posterUrl,
                    title = tmdb.title,
                    cornerRadius = 10.dp,
                    modifier = Modifier.width(54.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tmdb.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tmdb.originalTitle.isNotBlank() &&
                        !tmdb.originalTitle.equals(tmdb.title, ignoreCase = true)
                    ) {
                        Text(
                            text = tmdb.originalTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    // Line 1: [IMDb] Category • Year
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ImdbGold.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, ImdbGold.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "IMDb",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        Text(
                            text = if (tmdb.year != null) "${tmdb.category.labelUk} • ${tmdb.year}" else tmdb.category.labelUk,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Line 2: ⭐ rating
                    Formatters.formatImdbRating(tmdb.voteAverage)?.let { r ->
                        Spacer(Modifier.height(3.dp))
                        ImdbRatingInline(ratingText = r, labelSuffix = "")
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FavoriteFlameButton(
                        isFavorite = false,
                        onToggle = { if (!isAdding) onAddAsFavorite() }
                    )
                    val addShape = RoundedCornerShape(10.dp)
                    Surface(
                        shape = addShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(addShape)
                            .clickable(enabled = !isAdding, onClick = onQuickAdd)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isAdding) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Додати в бібліотеку",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (item.reason.isNotBlank()) {
                Text(
                    text = item.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!item.episodes.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tv,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = item.episodes,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchCollectionsMenu(
    listNames: List<String>,
    query: String,
    onBatchAdd: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedLists = remember { mutableStateOf(emptySet<String>()) }
    var newListName by remember { mutableStateOf(query.trim().takeIf { it.isNotEmpty() } ?: "") }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Додати до списків",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "+ Новий список",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = newListName,
                    onValueChange = { newListName = it },
                    placeholder = { Text("Назва списку") },
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }

            if (listNames.isEmpty()) {
                Text(
                    text = "Немає доступних списків",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                listNames.forEach { name ->
                    val isSelected = name in selectedLists.value
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedLists.value = if (isSelected) {
                                    selectedLists.value - name
                                } else {
                                    selectedLists.value + name
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { checked ->
                                selectedLists.value = if (checked) {
                                    selectedLists.value + name
                                } else {
                                    selectedLists.value - name
                                }
                            }
                        )
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            val extra = newListName.takeIf { it.isNotBlank() }?.let { listOf(it) } ?: emptyList()
            val allSelected = (selectedLists.value + extra).toList()
            Button(
                onClick = { onBatchAdd(allSelected.filter { it.isNotBlank() }) },
                enabled = allSelected.filter { it.isNotBlank() }.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Додати")
            }
        }
    }
}
