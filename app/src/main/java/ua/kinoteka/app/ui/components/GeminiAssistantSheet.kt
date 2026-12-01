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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.BuiltInTabs
import ua.kinoteka.app.data.model.GeminiRecommendationItem
import ua.kinoteka.app.data.model.RecommendationSourceMode
import ua.kinoteka.app.ui.viewmodel.GeminiAssistantUiState
import ua.kinoteka.app.ui.viewmodel.GeminiRecommendationsUiState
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
                    text = "Помічник Gemini",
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
                    text = "Gemini проаналізує вашу бібліотеку (${personalFilms.size} стрічок) і запропонує, які фільми та серіали підходять до ваших списків. Перед збереженням ви зможете перевірити й зняти галочки з зайвих пропозицій.",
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
                            text = "У вас ще немає власних або спільних списків. Натисніть «+» у вкладках, щоб створити хоча б один список.",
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
                        text = "Перевірте пропозиції Gemini та зніміть галочки з зайвих призначень:",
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
 * Flat Material 3 Gemini AI Recommendations ModalBottomSheet with:
 * - Zero-token dynamic 4-layer contextual quick chips + instant shuffle (🔄)
 * - Two source mode pills («Моя бібліотека» vs «Бібліотека + Інтернет» with Google Search grounding)
 * - Free-text prompt input with clear & send buttons
 * - Flat Material 3 result cards with cached posters, tab/flame badges, episode pills, and 1-tap '+' add
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeminiRecommendationsBottomSheet(
    personalFilms: List<FilmEntity>,
    state: GeminiRecommendationsUiState,
    onDismiss: () -> Unit,
    onSourceModeChange: (RecommendationSourceMode) -> Unit,
    onRunQuery: (prompt: String, sourceMode: RecommendationSourceMode) -> Unit,
    onOpenLibraryFilm: (FilmEntity) -> Unit,
    onAddExternalRecommendation: (GeminiRecommendationItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var promptText by remember { mutableStateOf(state.query) }
    var chips by remember { mutableStateOf(RecommendationChipProvider.generateChips()) }
    val filmsById = remember(personalFilms) { personalFilms.associateBy { it.id } }

    fun submitQuery(raw: String) {
        val clean = raw.trim()
        if (clean.isBlank() || state.isLoading) return
        promptText = clean
        onRunQuery(clean, state.sourceMode)
    }

    ModalBottomSheet(
        onDismissRequest = { if (!state.isLoading) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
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
                    text = "Рекомендації Gemini",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Two compact source mode pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecommendationSourcePill(
                    label = "Моя бібліотека",
                    icon = Icons.Rounded.VideoLibrary,
                    selected = state.sourceMode == RecommendationSourceMode.LIBRARY_ONLY,
                    enabled = !state.isLoading,
                    onClick = { onSourceModeChange(RecommendationSourceMode.LIBRARY_ONLY) },
                    modifier = Modifier.weight(1f)
                )
                RecommendationSourcePill(
                    label = "Бібліотека + Інтернет",
                    icon = Icons.Rounded.Public,
                    selected = state.sourceMode == RecommendationSourceMode.LIBRARY_AND_WEB,
                    enabled = !state.isLoading,
                    onClick = { onSourceModeChange(RecommendationSourceMode.LIBRARY_AND_WEB) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Dynamic context-aware quick chips + shuffle button (0 API tokens)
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
                        val chipShape = RoundedCornerShape(12.dp)
                        Surface(
                            shape = chipShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .clip(chipShape)
                                .clickable(enabled = !state.isLoading) {
                                    submitQuery(chip)
                                }
                        ) {
                            Text(
                                text = chip,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Free-text input with clear and send buttons
            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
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
                                onClick = { promptText = "" },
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

            // Loading state card
            AnimatedVisibility(visible = state.isLoading) {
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
                            text = if (state.sourceMode == RecommendationSourceMode.LIBRARY_AND_WEB) {
                                "Gemini аналізує бібліотеку та шукає в інтернеті..."
                            } else {
                                "Gemini підбирає найкраще з вашої бібліотеки..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // Error state card
            AnimatedVisibility(visible = state.error != null) {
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

            // Results list
            if (state.results.isNotEmpty()) {
                Text(
                    text = "Підібрано для вас (${state.results.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    state.results.forEach { item ->
                        val resolvedId = item.libraryId ?: state.addedFilmIdsByKey[item.stableKey]
                        val matchedFilm = resolvedId?.let { filmsById[it] }
                        val isAdding = state.addingKeys.contains(item.stableKey)

                        RecommendationResultCard(
                            item = item,
                            matchedFilm = matchedFilm,
                            isAdding = isAdding,
                            onOpenLibraryFilm = onOpenLibraryFilm,
                            onAddExternal = { onAddExternalRecommendation(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationSourcePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "recSourceBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "recSourceFg"
    )
    Surface(
        shape = shape,
        color = bg,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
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
private fun RecommendationResultCard(
    item: GeminiRecommendationItem,
    matchedFilm: FilmEntity?,
    isAdding: Boolean,
    onOpenLibraryFilm: (FilmEntity) -> Unit,
    onAddExternal: () -> Unit
) {
    val cardShape = RoundedCornerShape(16.dp)
    Surface(
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .then(
                if (matchedFilm != null) {
                    Modifier.clickable { onOpenLibraryFilm(matchedFilm) }
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (matchedFilm != null) {
                PosterImage(
                    posterUrl = matchedFilm.posterUrl,
                    title = matchedFilm.titleUk,
                    cornerRadius = 10.dp,
                    modifier = Modifier.width(54.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Title + year
                val displayTitle = matchedFilm?.titleUk ?: item.title
                val displayYear = matchedFilm?.year ?: item.year
                Text(
                    text = if (displayYear != null) "$displayTitle ($displayYear)" else displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Badges row (Library tab badge + favorite flame OR external media badge)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (matchedFilm != null) {
                        val tabLabel = matchedFilm.customLists.firstOrNull()
                            ?: when {
                                !matchedFilm.isWatched -> BuiltInTabs.labelFor(BuiltInTabs.WATCHLIST_ID)
                                matchedFilm.isRewatch -> BuiltInTabs.labelFor(BuiltInTabs.REWATCH_ID)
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
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (matchedFilm.isFavorite) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Бажане",
                                tint = FavoriteFlameAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = if (item.mediaType.equals("tv", ignoreCase = true)) "Серіал · Інтернет" else "Фільм · Інтернет",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Ukrainian recommendation reason
                if (item.reason.isNotBlank()) {
                    Text(
                        text = item.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Highlighted special/holiday episodes pill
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

            // One-tap '+' add button for external recommendations not yet in library
            if (matchedFilm == null) {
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
                        .clickable(enabled = !isAdding, onClick = onAddExternal)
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
    }
}
