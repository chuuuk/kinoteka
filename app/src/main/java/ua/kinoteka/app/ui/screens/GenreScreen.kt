package ua.kinoteka.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.MediaCategory
import ua.kinoteka.app.data.model.ViewMode
import ua.kinoteka.app.ui.components.ActionBannerModel
import ua.kinoteka.app.ui.components.FilmListCard
import ua.kinoteka.app.ui.components.FilmQuickPreviewSheet
import ua.kinoteka.app.ui.components.FilmShelfCard
import ua.kinoteka.app.ui.components.GridFastScrollBar
import ua.kinoteka.app.ui.components.KinotekaActionBannerHost
import ua.kinoteka.app.ui.components.ListFastScrollBar
import ua.kinoteka.app.ui.components.ScrollToTopButton
import ua.kinoteka.app.ui.components.WhereToWatchBottomSheet
import ua.kinoteka.app.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenreScreen(
    genreName: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenFilmDetail: (index: Int, fromPreview: Boolean) -> Unit
) {
    val allFilms by viewModel.allFilms.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val customLists by viewModel.customLists.collectAsState()
    val otherUsers by viewModel.otherRegisteredUsers.collectAsState()
    val peerLibraryIndex by viewModel.peerLibraryIndex.collectAsState()
    val sharedListFilmIds by viewModel.sharedListFilmIds.collectAsState()
    val matchedCategory = remember(genreName) { MediaCategory.fromLabelUk(genreName) }
    val genreFilms = remember(allFilms, genreName, matchedCategory) {
        allFilms.filter { film ->
            if (matchedCategory != null) {
                MediaCategory.resolve(film.mediaType, film.genreIds) == matchedCategory ||
                    film.genres.any { it.equals(genreName, ignoreCase = true) }
            } else {
                film.genres.any { it.equals(genreName, ignoreCase = true) }
            }
        }.sortedByDescending { it.addedAt }
    }

    var activeBanner by remember { mutableStateOf<ActionBannerModel?>(null) }
    val scope = rememberCoroutineScope()
    var quickPreviewFilmId by remember { mutableStateOf<String?>(null) }
    var whereToWatchFilm by remember { mutableStateOf<FilmEntity?>(null) }

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val showScrollToTop by remember(prefs.viewMode, listState, gridState) {
        derivedStateOf {
            if (prefs.viewMode == ViewMode.LIST) {
                listState.firstVisibleItemIndex >= 5
            } else {
                gridState.firstVisibleItemIndex >= 5
            }
        }
    }

    fun handleToggleWatched(film: FilmEntity) {
        viewModel.toggleWatched(film) { previous, updated ->
            activeBanner = if (updated.isWatched) {
                ActionBannerModel.Watched(previousFilm = previous, updatedFilm = updated)
            } else {
                ActionBannerModel.Unwatched(previousFilm = previous, updatedFilm = updated)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ScrollToTopButton(
                visible = showScrollToTop,
                onClick = {
                    scope.launch {
                        if (prefs.viewMode == ViewMode.LIST) {
                            listState.animateScrollToItem(0)
                        } else {
                            gridState.animateScrollToItem(0)
                        }
                    }
                }
            )
        },
        topBar = {
            val headerSurfaceColor = lerp(
        MaterialTheme.colorScheme.surfaceContainer,
        MaterialTheme.colorScheme.primary,
        0.04f
    )
            val isScrolled by remember(prefs.viewMode, listState, gridState) {
                derivedStateOf {
                    if (prefs.viewMode == ViewMode.LIST) {
                        listState.canScrollBackward
                    } else {
                        gridState.canScrollBackward
                    }
                }
            }
            val genreHeaderAlpha by animateFloatAsState(
                targetValue = if (isScrolled) 1f else 0f,
                animationSpec = tween(200, easing = FastOutSlowInEasing),
                label = "genreHeaderAlpha"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerSurfaceColor.copy(alpha = genreHeaderAlpha))
            ) {
                TopAppBar(
                    title = {
                        Text(
                            text = "$genreName (${genreFilms.size})",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.toggleViewMode() }) {
                            Icon(
                                imageVector = if (prefs.viewMode == ViewMode.LIST) {
                                    Icons.Rounded.GridView
                                } else {
                                    Icons.AutoMirrored.Rounded.FormatListBulleted
                                },
                                contentDescription = "Змінити вигляд"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f * genreHeaderAlpha))
            }
        }
    ) { innerPadding ->
        val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val itemFadeInSpec = remember { tween<Float>(220, easing = FastOutSlowInEasing) }
        val itemFadeOutSpec = remember { tween<Float>(180, easing = FastOutSlowInEasing) }
        val itemPlacementSpec = remember {
            tween<IntOffset>(durationMillis = 220, easing = FastOutSlowInEasing)
        }
        AnimatedContent(
            targetState = prefs.viewMode,
            transitionSpec = {
                fadeIn(tween(220, easing = FastOutSlowInEasing))
                    .togetherWith(fadeOut(tween(190, easing = FastOutSlowInEasing)))
            },
            label = "genreViewModeTransition",
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    start = innerPadding.calculateStartPadding(LocalLayoutDirection.current),
                    end = innerPadding.calculateEndPadding(LocalLayoutDirection.current)
                )
        ) { mode ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (mode == ViewMode.LIST) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + bottomInset),
                        verticalArrangement = Arrangement.spacedBy(prefs.listDensity.listSpacingDp.dp)
                    ) {
                        itemsIndexed(genreFilms, key = { _, f -> f.id }) { index, film ->
                            val isShared = peerLibraryIndex.findMatches(
                                tmdbId = film.tmdbId,
                                imdbId = film.imdbId,
                                originalTitle = film.originalTitle,
                                year = film.year
                            ).isNotEmpty() || film.id in sharedListFilmIds ||
                                (film.tmdbId > 0 && film.tmdbId.toString() in sharedListFilmIds)
                            FilmListCard(
                                film = film,
                                density = prefs.listDensity,
                                isSharedFilm = isShared,
                                onClick = { onOpenFilmDetail(index, false) },
                                onLongClick = { quickPreviewFilmId = film.id },
                                onToggleWatched = { handleToggleWatched(film) },
                                onToggleFavorite = { viewModel.toggleFavorite(film.id) },
                                onGenreClick = { tapped ->
                                    if (!tapped.equals(genreName, ignoreCase = true)) {
                                        onOpenGenre(tapped)
                                    }
                                },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = itemFadeInSpec,
                                    fadeOutSpec = itemFadeOutSpec,
                                    placementSpec = itemPlacementSpec
                                )
                            )
                        }
                    }
                    ListFastScrollBar(
                        listState = listState,
                        totalItems = genreFilms.size,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(prefs.shelfColumns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + bottomInset),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(genreFilms, key = { _, f -> f.id }) { index, film ->
                            FilmShelfCard(
                                film = film,
                                onClick = { onOpenFilmDetail(index, false) },
                                onLongClick = { quickPreviewFilmId = film.id },
                                onToggleWatched = { handleToggleWatched(film) },
                                onToggleFavorite = { viewModel.toggleFavorite(film.id) },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = itemFadeInSpec,
                                    fadeOutSpec = itemFadeOutSpec,
                                    placementSpec = itemPlacementSpec
                                )
                            )
                        }
                    }
                    GridFastScrollBar(
                        gridState = gridState,
                        totalItems = genreFilms.size,
                        columns = prefs.shelfColumns,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        }
    }

    KinotekaActionBannerHost(
        banner = activeBanner,
        onDismiss = { activeBanner = null },
        onUndoWatched = { previous -> viewModel.restoreFilm(previous) },
        onAddToRewatch = { updated ->
            if (!updated.isRewatch) {
                viewModel.toggleRewatch(updated)
            }
        },
        onUndoDeleted = { deletedFilms -> viewModel.restoreFilms(deletedFilms) },
        onSetTasteRating = { filmId, rating -> viewModel.setFilmTasteRating(filmId, rating) },
        modifier = Modifier.align(Alignment.BottomCenter)
    )
    }

    quickPreviewFilmId?.let { previewId ->
        val previewIndex = genreFilms.indexOfFirst { it.id == previewId }
        val previewFilm = genreFilms.getOrNull(previewIndex)
        if (previewFilm != null) {
            val previewExplicitShared = !previewFilm.isPersonal ||
                previewFilm.id in sharedListFilmIds ||
                (previewFilm.tmdbId > 0 && previewFilm.tmdbId.toString() in sharedListFilmIds)
            val previewIsShared = previewExplicitShared || peerLibraryIndex.findMatches(
                tmdbId = previewFilm.tmdbId,
                imdbId = previewFilm.imdbId,
                originalTitle = previewFilm.originalTitle,
                year = previewFilm.year
            ).isNotEmpty()
            FilmQuickPreviewSheet(
                film = previewFilm,
                customLists = customLists.map { it.name },
                isSharedFilm = previewIsShared,
                warnOnSharedListDelete = previewExplicitShared,
                onDismiss = { quickPreviewFilmId = null },
                onToggleWatched = { handleToggleWatched(previewFilm) },
                onToggleCustomList = { listName ->
                    val updatedLists = if (previewFilm.customLists.contains(listName)) {
                        previewFilm.customLists - listName
                    } else {
                        previewFilm.customLists + listName
                    }
                    viewModel.updateFilmLists(previewFilm, updatedLists)
                },
                onGenreClick = { tapped ->
                    if (!tapped.equals(genreName, ignoreCase = true)) {
                        onOpenGenre(tapped)
                    }
                },
                otherUsers = otherUsers,
                onSendInAppRecommendation = { user ->
                    scope.launch {
                        val res = viewModel.sendRecommendation(user.uid, previewFilm)
                        res.fold(
                            onSuccess = {
                                activeBanner = ActionBannerModel.Info("Надіслано користувачу ${user.label}")
                            },
                            onFailure = { err ->
                                activeBanner = ActionBannerModel.Info(err.message ?: "Помилка надсилання")
                            }
                        )
                    }
                },
                onOpenFullCard = { onOpenFilmDetail(previewIndex, true) },
                onWhereToWatch = if (prefs.showWhereToWatchButton || (prefs.isTvSyncEnabled && prefs.pairedTvDeviceId.isNotBlank())) {
                    { whereToWatchFilm = previewFilm }
                } else null,
                onDeleteFromLibrary = {
                    viewModel.deleteFilm(previewFilm)
                    activeBanner = ActionBannerModel.Deleted(listOf(previewFilm))
                }
            )
        } else {
            quickPreviewFilmId = null
        }
    }

    whereToWatchFilm?.let { targetFilm ->
        WhereToWatchBottomSheet(
            film = targetFilm,
            onSearch = { uk, orig, yr -> viewModel.searchStreamingLinks(uk, orig, yr) },
            onOpenOnTv = if (prefs.isTvSyncEnabled && prefs.pairedTvDeviceId.isNotBlank()) {
                { directUrl, providerName ->
                    val res = viewModel.sendFilmToTv(targetFilm, directUrl, providerName)
                    res.fold(
                        onSuccess = {
                            activeBanner = ActionBannerModel.Info("Відправлено на TV: $providerName")
                        },
                        onFailure = { err ->
                            activeBanner = ActionBannerModel.Info(err.message ?: "Помилка відправки на TV")
                        }
                    )
                    res
                }
            } else null,
            onDismiss = { whereToWatchFilm = null }
        )
    }
}
