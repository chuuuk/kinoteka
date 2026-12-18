package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.model.ThemedEpisodeItem

private val THEMED_PRESETS = listOf(
    "Різдвяні / Новорічні",
    "Геловінські",
    "Інші святкові"
)

/**
 * Collapsible «Тематичні та святкові серії» block for TV series detail screens.
 * Discovers real episodes from regular seasons matching preset holiday themes or custom queries,
 * and persists results + watched states in Firestore (`users/{uid}/films/{id}`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemedEpisodesAccordion(
    filmId: String,
    episodes: List<ThemedEpisodeItem>,
    hasAiConfigured: Boolean,
    onFindThemedEpisodes: suspend (themeQuery: String, append: Boolean) -> Result<List<ThemedEpisodeItem>>,
    onToggleWatched: (episodeStableKey: String) -> Unit,
    onAddThemedEpisode: ((ThemedEpisodeItem, String?) -> Unit)? = null,
    availableCustomLists: List<String> = emptyList(),
    initialExpanded: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var expanded by remember(filmId) { mutableStateOf(initialExpanded) }
    androidx.compose.runtime.LaunchedEffect(filmId, initialExpanded) {
        if (initialExpanded) expanded = true
    }
    var customThemeInput by remember(filmId) { mutableStateOf("") }
    var activeQueryLabel by remember(filmId) { mutableStateOf<String?>(null) }
    var isSearching by remember(filmId) { mutableStateOf(false) }
    var errorMessage by remember(filmId) { mutableStateOf<String?>(null) }
    var emptySearchNote by remember(filmId) { mutableStateOf<String?>(null) }
    var showMenuForEpKey by remember { mutableStateOf<String?>(null) }

    val watchedCount = episodes.count { it.isWatched }
    val cardShape = RoundedCornerShape(16.dp)

    fun runThemeSearch(query: String, append: Boolean = true) {
        val clean = query.trim()
        if (clean.isBlank() || isSearching) return
        isSearching = true
        activeQueryLabel = clean
        errorMessage = null
        emptySearchNote = null
        scope.launch {
            val res = onFindThemedEpisodes(clean, append)
            isSearching = false
            res.fold(
                onSuccess = { found ->
                    if (found.isEmpty()) {
                        emptySearchNote = "За темою «$clean» підходящих серій не знайдено."
                    }
                },
                onFailure = { err ->
                    errorMessage = err.message ?: "Не вдалося підібрати тематичні серії"
                }
            )
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        if (!expanded && episodes.isNotEmpty()) {
            // Layer 2 (back peeking card)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(top = 9.dp)
                    .height(60.dp)
                    .align(Alignment.BottomCenter)
            ) {}
            // Layer 1 (middle peeking card)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 7.dp)
                    .padding(top = 5.dp)
                    .height(64.dp)
                    .align(Alignment.BottomCenter)
            ) {}
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = if (expanded) 0.dp else 8.dp),
            shape = cardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outlineVariant
            ),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Тематичні та святкові серії",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (episodes.isNotEmpty()) {
                            val themes = episodes.map { it.themeLabel }.filter { it.isNotBlank() }.distinct()
                            if (themes.isNotEmpty()) themes.joinToString(" · ")
                            else "Збережено серій: ${episodes.size}"
                        } else {
                            "Пошук святкових і тематичних серій зі звичайних сезонів"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (episodes.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "$watchedCount з ${episodes.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Згорнути" else "Розгорнути",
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
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    if (!hasAiConfigured && episodes.isEmpty()) {
                        Text(
                            text = "Щоб шукати тематичні серії, адміністратор має підключити ШІ-сервіс у Налаштуваннях.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (hasAiConfigured) {
                        if (episodes.isEmpty() && !isSearching && errorMessage == null && emptySearchNote == null) {
                            Text(
                                text = "Натисніть на пресет або введіть власну тему, щоб підібрати тематичні серії зі звичайних сезонів.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        // Quick preset chips
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            THEMED_PRESETS.forEach { preset ->
                                val chipShape = RoundedCornerShape(10.dp)
                                Surface(
                                    shape = chipShape,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                    modifier = Modifier
                                        .clip(chipShape)
                                        .clickable(enabled = !isSearching) {
                                            runThemeSearch(preset, append = true)
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = preset,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }

                        // Custom theme query input + Search button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customThemeInput,
                                onValueChange = {
                                    customThemeInput = it
                                    errorMessage = null
                                },
                                enabled = !isSearching,
                                label = { Text("Власна тема") },
                                placeholder = { Text("День подяки, подорожі в часі...") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        if (customThemeInput.isNotBlank()) {
                                            runThemeSearch(customThemeInput, append = true)
                                        }
                                    }
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { runThemeSearch(customThemeInput, append = true) },
                                enabled = !isSearching && customThemeInput.isNotBlank(),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Знайти",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (isSearching) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = activeQueryLabel?.let { "Шукаю серії за темою «$it»..." }
                                    ?: "Шукаю тематичні серії...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    emptySearchNote?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (episodes.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        if (hasAiConfigured) {
                            val lastTheme = episodes.lastOrNull()?.themeLabel?.takeIf { it.isNotBlank() }
                                ?: THEMED_PRESETS.first()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Збережені серії",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = { runThemeSearch(lastTheme, append = true) },
                                    enabled = !isSearching,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Оновити підбірку",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        episodes.forEachIndexed { idx, ep ->
                            if (idx > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = ep.titleUk,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = if (ep.isWatched) MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (ep.originalTitle.isNotBlank() &&
                                        !ep.originalTitle.equals(ep.titleUk, ignoreCase = true)
                                    ) {
                                        Text(
                                            text = ep.originalTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val metaLine = buildString {
                                        append(ep.codeLabel)
                                        append(" · ")
                                        append(ep.ukEpisodeLabel)
                                        ep.year?.let { append(" · $it") }
                                    }
                                    Text(
                                        text = metaLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (ep.reasonUk.isNotBlank()) {
                                        Text(
                                            text = ep.reasonUk,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (onAddThemedEpisode != null) {
                                    Box {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    if (availableCustomLists.isNotEmpty()) {
                                                        showMenuForEpKey = ep.stableKey
                                                    } else {
                                                        onAddThemedEpisode.invoke(ep, null)
                                                    }
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Додати серію",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        if (showMenuForEpKey == ep.stableKey && availableCustomLists.isNotEmpty()) {
                                            DropdownMenu(
                                                expanded = true,
                                                onDismissRequest = { showMenuForEpKey = null }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Подивитись (Watchlist)") },
                                                    onClick = {
                                                        showMenuForEpKey = null
                                                        onAddThemedEpisode.invoke(ep, null)
                                                    }
                                                )
                                                availableCustomLists.forEach { folder ->
                                                    DropdownMenuItem(
                                                        text = { Text(folder) },
                                                        onClick = {
                                                            showMenuForEpKey = null
                                                            onAddThemedEpisode.invoke(ep, folder)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = if (ep.isWatched) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        1.dp,
                                        if (ep.isWatched) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onToggleWatched(ep.stableKey)
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (ep.isWatched) Icons.Rounded.Visibility
                                            else Icons.Rounded.VisibilityOff,
                                            contentDescription = if (ep.isWatched) "Переглянуто" else "Позначити переглянутим",
                                            tint = if (ep.isWatched) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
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
