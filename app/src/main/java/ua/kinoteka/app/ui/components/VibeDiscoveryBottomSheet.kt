package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.ResolvedExternalRecommendation
import ua.kinoteka.app.ui.viewmodel.GeminiRecommendationsUiState

/**
 * Dedicated clickable Vibe Tag Discovery Bottom Sheet:
 * 1. Immediately filters and displays matching movies/series already in the user's library/synced lists
 *    sharing the selected vibe tag (zero AI tokens).
 * 2. Provides an on-demand provider-neutral «Підібрати через ШІ» action using the app's multi-provider
 *    AI fallback chain to recommend additional library & IMDb/TMDB titles matching the vibe tag.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VibeDiscoveryBottomSheet(
    vibeTag: String,
    allFilms: List<FilmEntity>,
    aiState: GeminiRecommendationsUiState,
    hasAiConfigured: Boolean,
    onDismiss: () -> Unit,
    onRunAiDiscovery: () -> Unit,
    onOpenLibraryFilm: (FilmEntity) -> Unit,
    onToggleLibraryFavorite: (FilmEntity) -> Unit,
    onToggleLibraryWatched: (FilmEntity) -> Unit,
    onOpenExternalFilm: (tmdbId: Int, mediaType: String) -> Unit,
    onAddExternalRecommendation: (ResolvedExternalRecommendation, isFavorite: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val normalizedTag = remember(vibeTag) { vibeTag.trim().lowercase() }

    val matchingLibraryFilms = remember(allFilms, normalizedTag) {
        allFilms
            .filter { film ->
                film.vibeTags.any { it.trim().equals(normalizedTag, ignoreCase = true) }
            }
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<FilmEntity> { it.isPersonal }
                    .thenByDescending { it.displayRating ?: 0.0 }
                    .thenByDescending { it.addedAt }
            )
    }

    val filmsById = remember(allFilms) { allFilms.associateBy { it.id } }
    val aiMatchesForThisTag = aiState.query.contains(vibeTag.trim(), ignoreCase = true)

    ModalBottomSheet(
        onDismissRequest = { if (!aiState.isLoading) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        SyncDialogWindowSystemBars()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = vibeTag,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Пошук за вайб-тегом у бібліотеці та каталозі",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // 1. Instant local / synced library matches (0 AI tokens)
            Text(
                text = if (matchingLibraryFilms.isNotEmpty()) {
                    "У вашій бібліотеці · ${matchingLibraryFilms.size}"
                } else {
                    "У вашій бібліотеці"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (matchingLibraryFilms.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "У бібліотеці поки немає інших стрічок із тегом «$vibeTag».",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    matchingLibraryFilms.forEach { film ->
                        LibraryRecommendationSolidCard(
                            film = film,
                            reason = film.vibeTags.joinToString(" · "),
                            onClick = { onOpenLibraryFilm(film) },
                            onToggleFavorite = { onToggleLibraryFavorite(film) },
                            onToggleWatched = { onToggleLibraryWatched(film) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            // 2. On-demand AI Discovery action
            if (hasAiConfigured) {
                Button(
                    onClick = onRunAiDiscovery,
                    enabled = !aiState.isLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (aiState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Підбираємо стрічки...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (aiMatchesForThisTag && (aiState.fromLibrary.isNotEmpty() || aiState.fromImdb.isNotEmpty())) {
                                "Оновити підбірку через ШІ"
                            } else {
                                "Підібрати через ШІ"
                            }
                        )
                    }
                }
            } else {
                Text(
                    text = "ШІ-підбір недоступний, поки адміністратор не налаштує ШІ-провайдер.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = aiState.isLoading) {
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
                            text = "Шукаємо найкращі стрічки з вайбом «$vibeTag»...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            AnimatedVisibility(visible = aiMatchesForThisTag && aiState.error != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = aiState.error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // AI-matched additional library items (excluding those already listed above)
            if (aiMatchesForThisTag) {
                val directIds = remember(matchingLibraryFilms) { matchingLibraryFilms.map { it.id }.toSet() }
                val extraAiLibrary = remember(aiState.fromLibrary, filmsById, directIds) {
                    aiState.fromLibrary.mapNotNull { rec ->
                        val film = rec.libraryId?.let { filmsById[it] } ?: return@mapNotNull null
                        if (film.id in directIds) null else film to rec.reason
                    }
                }
                if (extraAiLibrary.isNotEmpty()) {
                    Text(
                        text = "Схожі за настроєм у бібліотеці · ${extraAiLibrary.size}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        extraAiLibrary.forEach { (film, reason) ->
                            LibraryRecommendationSolidCard(
                                film = film,
                                reason = reason,
                                onClick = { onOpenLibraryFilm(film) },
                                onToggleFavorite = { onToggleLibraryFavorite(film) },
                                onToggleWatched = { onToggleLibraryWatched(film) }
                            )
                        }
                    }
                }

                if (aiState.fromImdb.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Нові рекомендації з каталогу · ${aiState.fromImdb.size}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        aiState.fromImdb.forEach { resolved ->
                            val addedId = aiState.addedFilmIdsByKey[resolved.tmdb.compositeId]
                            val savedFilm = addedId?.let { filmsById[it] } ?: filmsById[resolved.tmdb.compositeId]
                            if (savedFilm != null) {
                                LibraryRecommendationSolidCard(
                                    film = savedFilm,
                                    reason = resolved.item.reason,
                                    episodes = resolved.item.episodes,
                                    onClick = { onOpenLibraryFilm(savedFilm) },
                                    onToggleFavorite = { onToggleLibraryFavorite(savedFilm) },
                                    onToggleWatched = { onToggleLibraryWatched(savedFilm) }
                                )
                            } else {
                                val isAdding = aiState.addingKeys.contains(resolved.tmdb.compositeId)
                                ExternalRecommendationDashedCard(
                                    resolved = resolved,
                                    isAdding = isAdding,
                                    onClick = { onOpenExternalFilm(resolved.tmdb.tmdbId, resolved.tmdb.mediaType) },
                                    onQuickAdd = { onAddExternalRecommendation(resolved, false) },
                                    onAddAsFavorite = { onAddExternalRecommendation(resolved, true) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
