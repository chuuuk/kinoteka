package ua.kinoteka.app.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.AppUser
import ua.kinoteka.app.data.model.TasteEvaluationResult
import ua.kinoteka.app.data.model.TasteVerdict
import ua.kinoteka.app.data.model.TmdbCollectionDetails
import ua.kinoteka.app.data.model.TmdbSearchResult
import ua.kinoteka.app.data.remote.StreamingSearchResult
import ua.kinoteka.app.ui.components.ActionBannerModel
import ua.kinoteka.app.ui.components.FavoriteFlameButton
import ua.kinoteka.app.ui.components.FilmListsBottomSheet
import ua.kinoteka.app.ui.components.FullscreenPosterViewer
import ua.kinoteka.app.ui.components.GenreTagChip
import ua.kinoteka.app.ui.components.ImdbRatingInline
import ua.kinoteka.app.ui.components.KinotekaActionBannerHost
import ua.kinoteka.app.ui.components.PosterImage
import ua.kinoteka.app.ui.components.WhereToWatchBottomSheet
import ua.kinoteka.app.ui.viewmodel.MainViewModel
import ua.kinoteka.app.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilmDetailPagerScreen(
    filmIdsSnapshot: List<String>,
    initialIndex: Int,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenOtherFilm: (tmdbId: Int, mediaType: String) -> Unit = { _, _ -> }
) {
    val allFilms by viewModel.allFilms.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val transientFilm by viewModel.transientFilm.collectAsState()
    val customLists by viewModel.customLists.collectAsState()
    val otherUsers by viewModel.otherRegisteredUsers.collectAsState()
    val usersByUid by viewModel.usersByUid.collectAsState()
    val hasGeminiKey by viewModel.hasGeminiKey.collectAsState()
    val watchedCount by viewModel.watchedCount.collectAsState()
    val collectionDetailsMap by viewModel.collectionDetailsMap.collectAsState()
    val loadingCollectionIds by viewModel.loadingCollectionIds.collectAsState()
    val inlineImdbState by viewModel.inlineImdbState.collectAsState()
    var activeBanner by remember { mutableStateOf<ActionBannerModel?>(null) }
    var listsSheetFilmId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val filmsById = remember(allFilms) { allFilms.associateBy { it.id } }
    val activeEntries = remember(filmIdsSnapshot, filmsById, transientFilm) {
        filmIdsSnapshot.mapNotNull { id ->
            val roomFilm = filmsById[id]
            when {
                roomFilm != null && roomFilm.isPersonal -> roomFilm to true
                transientFilm?.id == id -> transientFilm!! to false
                roomFilm != null -> roomFilm to false
                else -> null
            }
        }
    }

    LaunchedEffect(activeEntries.isEmpty()) {
        if (activeEntries.isEmpty()) onBack()
    }

    if (activeEntries.isEmpty()) return

    val safeInitial = initialIndex.coerceIn(0, activeEntries.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = safeInitial,
        pageCount = { activeEntries.size }
    )

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    if (activeEntries.size > 1) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${activeEntries.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Назад"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            val (film, isInLibrary) = activeEntries[page]
            val collectionId = film.collectionId
            val resolvedAuthorName = usersByUid[film.addedByUid]?.label?.takeIf { it.isNotBlank() }
                ?: film.addedBy
            LaunchedEffect(collectionId) {
                if (collectionId != null) {
                    viewModel.loadCollectionDetails(collectionId)
                }
            }
            LaunchedEffect(film.id, isInLibrary, hasGeminiKey) {
                if (isInLibrary && film.vibeTags.isEmpty() && hasGeminiKey) {
                    viewModel.ensureVibeTags(film)
                }
            }
            FilmDetailPage(
                film = film,
                resolvedAuthorName = resolvedAuthorName,
                isInLibrary = isInLibrary,
                availableCustomLists = customLists.map { it.name },
                otherUsers = otherUsers,
                hasGeminiKey = hasGeminiKey,
                watchedCount = watchedCount,
                collectionDetails = collectionId?.let { collectionDetailsMap[it] },
                isLoadingCollection = collectionId != null && loadingCollectionIds.contains(collectionId),
                personalFilmsById = filmsById.filterValues { it.isPersonal },
                addingPartIds = inlineImdbState.addingIds,
                onSaveToLibrary = { selectedLists ->
                    viewModel.saveTransientFilmToLibrary(film, selectedLists) { saved ->
                        activeBanner = ActionBannerModel.AddedFromImdb(
                            addedFilm = saved,
                            folderName = selectedLists.firstOrNull()
                        )
                    }
                },
                onToggleWatched = {
                    viewModel.toggleWatched(film) { previous, updated ->
                        activeBanner = if (updated.isWatched) {
                            ActionBannerModel.Watched(previousFilm = previous, updatedFilm = updated)
                        } else {
                            ActionBannerModel.Unwatched(previousFilm = previous, updatedFilm = updated)
                        }
                    }
                },
                onToggleFavorite = { viewModel.toggleFavorite(film.id) },
                onToggleRewatch = { viewModel.toggleRewatch(film) },
                onSaveCustomLists = { newLists -> viewModel.updateFilmLists(film, newLists) },
                onCreateCustomList = { name -> viewModel.createCustomList(name) },
                onResolveTrailer = { viewModel.resolveTrailerKey(film) },
                onSendInAppRecommendation = { user ->
                    scope.launch {
                        val res = viewModel.sendRecommendation(user.uid, film)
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
                onTranslateOverview = {
                    val res = viewModel.translateFilmOverview(film)
                    res.onFailure { err ->
                        activeBanner = ActionBannerModel.Info(err.message ?: "Помилка перекладу")
                    }
                },
                onGenreClick = onOpenGenre,
                onOpenCollectionPart = { part ->
                    if (part.compositeId != film.id) {
                        onOpenOtherFilm(part.tmdbId, part.mediaType)
                    }
                },
                onAddCollectionPart = { part ->
                    viewModel.addFilmFromInlineSearch(part) { res ->
                        res.fold(
                            onSuccess = { added ->
                                activeBanner = ActionBannerModel.AddedFromImdb(addedFilm = added)
                            },
                            onFailure = { err ->
                                activeBanner = ActionBannerModel.Info(err.message ?: "Не вдалося додати")
                            }
                        )
                    }
                },
                showWhereToWatchButton = prefs.showWhereToWatchButton,
                onSearchStreaming = { uk, orig, yr ->
                    viewModel.searchStreamingLinks(uk, orig, yr)
                },
                onEvaluateTaste = { viewModel.evaluateTasteForFilm(film) },
                onDelete = { viewModel.deleteFilm(film) }
            )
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
        onUndoAdded = { added -> viewModel.deleteFilm(added) },
        onOpenListsForAdded = { added -> listsSheetFilmId = added.id },
        onToggleFavoriteForAdded = { added -> viewModel.toggleFavorite(added.id) },
        modifier = Modifier.align(Alignment.BottomCenter)
    )
    }

    listsSheetFilmId?.let { targetId ->
        val sheetFilm = allFilms.firstOrNull { it.id == targetId }
        if (sheetFilm != null) {
            FilmListsBottomSheet(
                film = sheetFilm,
                availableCustomLists = customLists.map { it.name },
                onDismiss = { listsSheetFilmId = null },
                onSaveLists = { updatedLists ->
                    viewModel.updateFilmLists(sheetFilm, updatedLists)
                    activeBanner = ActionBannerModel.Info("Списки оновлено для «${sheetFilm.titleUk}»")
                },
                onCreateList = { name -> viewModel.createCustomList(name) }
            )
        } else {
            listsSheetFilmId = null
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilmDetailPage(
    film: FilmEntity,
    resolvedAuthorName: String,
    isInLibrary: Boolean,
    availableCustomLists: List<String>,
    otherUsers: List<AppUser>,
    hasGeminiKey: Boolean,
    watchedCount: Int,
    collectionDetails: TmdbCollectionDetails?,
    isLoadingCollection: Boolean,
    personalFilmsById: Map<String, FilmEntity>,
    addingPartIds: Set<String>,
    onSaveToLibrary: (List<String>) -> Unit,
    onToggleWatched: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleRewatch: () -> Unit,
    onSaveCustomLists: (List<String>) -> Unit,
    onCreateCustomList: (String) -> Unit,
    onResolveTrailer: suspend () -> String?,
    onSendInAppRecommendation: (AppUser) -> Unit,
    onTranslateOverview: suspend () -> Unit,
    onGenreClick: (String) -> Unit,
    onOpenCollectionPart: (TmdbSearchResult) -> Unit,
    onAddCollectionPart: (TmdbSearchResult) -> Unit,
    showWhereToWatchButton: Boolean,
    onSearchStreaming: suspend (titleUk: String, originalTitle: String?, year: Int?) -> List<StreamingSearchResult>,
    onEvaluateTaste: suspend () -> Result<TasteEvaluationResult>,
    onDelete: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    var resolvedTrailerKey by remember(film.id, film.trailerKey) { mutableStateOf(film.trailerKey) }
    var showListsEditor by remember(film.id) { mutableStateOf(false) }
    var draftLists by remember(film.id, film.customLists) { mutableStateOf(film.customLists.toSet()) }
    var newListInput by remember(film.id) { mutableStateOf("") }
    var showDeleteConfirm by remember(film.id) { mutableStateOf(false) }
    var showShareMenu by remember(film.id) { mutableStateOf(false) }
    var showUserPickerDialog by remember(film.id) { mutableStateOf(false) }
    var isTranslating by remember(film.id) { mutableStateOf(false) }
    var showFullscreenPoster by remember(film.id) { mutableStateOf(false) }
    var showWhereToWatch by remember(film.id) { mutableStateOf(false) }
    var showTasteDialog by remember(film.id) { mutableStateOf(false) }
    var isLoadingTaste by remember(film.id) { mutableStateOf(false) }
    var tasteResult by remember(film.id) { mutableStateOf<TasteEvaluationResult?>(null) }
    var tasteError by remember(film.id) { mutableStateOf<String?>(null) }

    val listsModified = draftLists != film.customLists.toSet()

    LaunchedEffect(film.id) {
        if (resolvedTrailerKey.isNullOrBlank()) {
            resolvedTrailerKey = onResolveTrailer()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        // 1. Compact Horizontal Header: 120dp Poster on left + Info Column on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            PosterImage(
                posterUrl = film.posterUrl,
                title = film.titleUk,
                cornerRadius = 12.dp,
                modifier = Modifier
                    .width(120.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !film.posterUrl.isNullOrBlank()) {
                        showFullscreenPoster = true
                    }
            )

            Spacer(Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    if (isInLibrary) {
                        FavoriteFlameButton(
                            isFavorite = film.isFavorite,
                            onToggle = onToggleFavorite
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = film.titleUk,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (film.originalTitle.isNotBlank() &&
                    !film.originalTitle.equals(film.titleUk, ignoreCase = true)
                ) {
                    Text(
                        text = film.originalTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Metadata: ★ IMDb · Year · Country · Runtime/Seasons
                val ratingStr = Formatters.formatImdbRating(film.displayRating)
                val durationText = if (film.mediaType == "tv") {
                    Formatters.formatSeasons(film.seasonsCount) ?: Formatters.formatRuntime(film.runtimeMinutes)
                } else {
                    Formatters.formatRuntime(film.runtimeMinutes)
                }
                val localizedCountries = film.countries
                    .map { Formatters.localizeCountry(it) }
                    .filter { it.isNotBlank() }
                    .distinct()
                val metaTail = listOfNotNull(
                    film.year?.toString(),
                    localizedCountries.take(2).joinToString(", ").takeIf { it.isNotBlank() },
                    durationText
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (ratingStr != null) {
                        ImdbRatingInline(ratingText = ratingStr, labelSuffix = "IMDb")
                    }
                    metaTail.forEachIndexed { idx, part ->
                        if (ratingStr != null || idx > 0) {
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = part,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (film.genres.isNotEmpty() || film.vibeTags.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        film.genres.forEach { genre ->
                            GenreTagChip(
                                genre = genre,
                                onClick = { onGenreClick(genre) }
                            )
                        }
                        film.vibeTags.forEach { vibeTag ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                ),
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = vibeTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Prominent «+ Додати в бібліотеку» button when opened from Search / Notification / Deep link
        AnimatedVisibility(
            visible = !isInLibrary,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            val addLabel = when (draftLists.size) {
                0 -> "Додати в бібліотеку"
                1 -> "Додати в «${draftLists.first()}»"
                else -> "Додати в бібліотеку (${draftLists.size} папки)"
            }
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSaveToLibrary(draftLists.toList())
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
                    .height(46.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(addLabel)
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2. Quick Action Bar: Око (in library), Добірки (always available), Трейлер, Поділитися
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isInLibrary) {
                QuickActionButton(
                    label = if (film.isWatched) "Подивитись" else "Переглянутий",
                    icon = if (film.isWatched) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    active = film.isWatched,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleWatched()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            val listsCount = if (isInLibrary) film.customLists.size else draftLists.size
            QuickActionButton(
                label = if (listsCount > 0) "Добірки ($listsCount)" else "Добірки",
                icon = Icons.Outlined.BookmarkBorder,
                active = showListsEditor || listsCount > 0,
                onClick = { showListsEditor = !showListsEditor },
                modifier = Modifier.weight(1f)
            )

            AnimatedVisibility(
                visible = !resolvedTrailerKey.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.weight(1f)
            ) {
                QuickActionButton(
                    label = "Трейлер",
                    icon = Icons.Outlined.PlayArrow,
                    active = false,
                    onClick = {
                        val key = resolvedTrailerKey ?: return@QuickActionButton
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://www.youtube.com/watch?v=$key")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // «Поділитися» with rounded 20dp choice bubble menu (In-App vs External)
            Box(modifier = Modifier.weight(1f)) {
                QuickActionButton(
                    label = "Поділитися",
                    icon = Icons.Rounded.Share,
                    active = showShareMenu,
                    onClick = { showShareMenu = true },
                    modifier = Modifier.fillMaxWidth()
                )

                DropdownMenu(
                    expanded = showShareMenu,
                    onDismissRequest = { showShareMenu = false },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 6.dp
                ) {
                    DropdownMenuItem(
                        text = { Text("Поділитися в Кінотеці") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        onClick = {
                            showShareMenu = false
                            showUserPickerDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Поділитися зовні") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        onClick = {
                            showShareMenu = false
                            val shareText = buildShareMovieText(film)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "Поділитися"))
                            }
                        }
                    )
                }
            }
        }

        // Inline «Добірки» Editor Panel (available both in library and before adding from Search)
        AnimatedVisibility(
            visible = showListsEditor,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Списки та добірки",
                        style = MaterialTheme.typography.titleSmall
                    )

                    val allOptions = (availableCustomLists + draftLists).distinct()
                    if (allOptions.isEmpty()) {
                        Text(
                            text = "Створіть свій перший список нижче",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        allOptions.forEach { listName ->
                            val checked = draftLists.contains(listName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        draftLists = if (checked) {
                                            draftLists - listName
                                        } else {
                                            draftLists + listName
                                        }
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        draftLists = if (isChecked) {
                                            draftLists + listName
                                        } else {
                                            draftLists - listName
                                        }
                                    }
                                )
                                Text(
                                    text = listName,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newListInput,
                            onValueChange = { newListInput = it },
                            placeholder = { Text("Новий список...") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val trimmed = newListInput.trim()
                                if (trimmed.isNotEmpty()) {
                                    onCreateCustomList(trimmed)
                                    draftLists = draftLists + trimmed
                                    newListInput = ""
                                }
                            },
                            enabled = newListInput.isNotBlank()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Додати список")
                        }
                    }

                    AnimatedVisibility(
                        visible = isInLibrary && listsModified,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { draftLists = film.customLists.toSet() }
                            ) {
                                Text("Скасувати")
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onSaveCustomLists(draftLists.toList())
                                    showListsEditor = false
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Зберегти")
                            }
                        }
                    }
                }
            }
        }

        // 3. Conditional «Переглянути ще раз» Button
        AnimatedVisibility(
            visible = isInLibrary && film.isWatched,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            OutlinedButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleRewatch()
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (film.isRewatch) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Replay,
                    contentDescription = null,
                    tint = if (film.isRewatch) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (film.isRewatch) {
                        "У вкладці «Переглянути ще раз»"
                    } else {
                        "Переглянути ще раз"
                    },
                    color = if (film.isRewatch) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // 3.5. «Де подивитись» Ukrainian Streaming Search Button (controlled by Settings -> Джерела toggle)
        if (showWhereToWatchButton) {
            OutlinedButton(
                onClick = { showWhereToWatch = true },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TravelExplore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Де подивитись",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // 4. Full Description (Strict Ukrainian Rule + optional «Перекласти» button)
        Spacer(Modifier.height(14.dp))
        val hasUkOverview = Formatters.hasUkrainianOverview(film.overview)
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
                        text = "Опис",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    AnimatedVisibility(visible = !hasUkOverview && hasGeminiKey) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isTranslating = true
                                    onTranslateOverview()
                                    isTranslating = false
                                }
                            },
                            enabled = !isTranslating,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            if (isTranslating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Переклад...", style = MaterialTheme.typography.labelSmall)
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Translate,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text("Перекласти", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Text(
                    text = Formatters.displayOverviewOrPlaceholder(film.overview),
                    style = MaterialTheme.typography.bodyLarge,
                    fontStyle = if (hasUkOverview) FontStyle.Normal else FontStyle.Italic,
                    color = if (hasUkOverview) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        // 4.5. Franchise Watch Order Section: «Порядок перегляду» (strictly hidden for standalone titles)
        val collectionParts = collectionDetails?.parts.orEmpty()
        val showWatchOrderCard = film.collectionId != null && (isLoadingCollection || collectionParts.size > 1)
        if (showWatchOrderCard) {
            Spacer(Modifier.height(14.dp))
            val parts = collectionParts
            val totalParts = parts.size
            val watchedParts = parts.count { part -> personalFilmsById[part.compositeId]?.isWatched == true }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Порядок перегляду",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val subtitleText = buildString {
                                film.collectionName?.takeIf { it.isNotBlank() }?.let {
                                    append(it)
                                    if (totalParts > 0) append(" · ")
                                }
                                if (totalParts > 0) {
                                    append("переглянуто $watchedParts з $totalParts")
                                }
                            }
                            if (subtitleText.isNotBlank()) {
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (isLoadingCollection && parts.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Завантаження частин серії...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (parts.isNotEmpty()) {
                        parts.forEachIndexed { idx, part ->
                            if (idx > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            }
                            val libFilm = personalFilmsById[part.compositeId]
                            val isCurrent = part.compositeId == film.id
                            val isAddingPart = addingPartIds.contains(part.compositeId)
                            val rowShape = RoundedCornerShape(10.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .clickable(enabled = !isCurrent) { onOpenCollectionPart(part) }
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp
                                ) {
                                    Text(
                                        text = "#${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                PosterImage(
                                    posterUrl = part.posterUrl,
                                    title = part.title,
                                    cornerRadius = 8.dp,
                                    modifier = Modifier.width(38.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = part.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isCurrent) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                tonalElevation = 0.dp,
                                                shadowElevation = 0.dp
                                            ) {
                                                Text(
                                                    text = "Поточний",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        part.year?.let {
                                            Text(
                                                text = it.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (libFilm != null) {
                                            Text(
                                                text = if (libFilm.isWatched) "· Переглянуто" else "· У бібліотеці",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (libFilm.isWatched) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if (libFilm == null && !isCurrent) {
                                    val addBtnShape = RoundedCornerShape(8.dp)
                                    Surface(
                                        shape = addBtnShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(addBtnShape)
                                            .clickable(enabled = !isAddingPart) {
                                                onAddCollectionPart(part)
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (isAddingPart) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Додати",
                                                    tint = MaterialTheme.colorScheme.primary,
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

        val showTasteCheckButton = watchedCount >= 15 && hasGeminiKey

        if (isInLibrary) {
            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))

            // 5. Footer: Додав: [DisplayName] · [DD.MM.YYYY] + Delete button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (showTasteCheckButton) 12.dp else 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Додав: $resolvedAuthorName · ${Formatters.formatDate(film.addedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { showDeleteConfirm = true }) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Видалити",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        } else if (!showTasteCheckButton) {
            Spacer(Modifier.height(24.dp))
        } else {
            Spacer(Modifier.height(18.dp))
        }

        // 6. Personalized Taste Evaluation («✨ Чи підійде мені?») — strictly shown only when >= 15 watched & Gemini key configured
        if (showTasteCheckButton) {
            val tasteShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = tasteShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .clip(tasteShape)
                        .clickable {
                            showTasteDialog = true
                            if (tasteResult == null && !isLoadingTaste) {
                                isLoadingTaste = true
                                tasteError = null
                                scope.launch {
                                    onEvaluateTaste().fold(
                                        onSuccess = { evaluation ->
                                            tasteResult = evaluation
                                            isLoadingTaste = false
                                        },
                                        onFailure = { err ->
                                            tasteError = err.message ?: "Не вдалося отримати аналіз Gemini"
                                            isLoadingTaste = false
                                        }
                                    )
                                }
                            }
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Чи підійде мені?",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    // Personalized Taste Evaluation Dialog («Чи підійде мені?»)
    if (showTasteDialog) {
        val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
        Dialog(onDismissRequest = { showTasteDialog = false }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Чи підійде мені?",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    when {
                        isLoadingTaste -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Gemini аналізує ваш смак…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        !tasteError.isNullOrBlank() -> {
                            Text(
                                text = tasteError!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        tasteResult != null -> {
                            val result = tasteResult!!
                            val (pillBg, pillBorder, pillContent, pillIcon) = when (result.verdict) {
                                TasteVerdict.RECOMMEND -> {
                                    if (isDarkTheme) {
                                        TastePillColors(
                                            bg = Color(0xFF133322),
                                            border = Color(0xFF4ADE80).copy(alpha = 0.38f),
                                            content = Color(0xFF6EE7B7),
                                            icon = Icons.Rounded.CheckCircle
                                        )
                                    } else {
                                        TastePillColors(
                                            bg = Color(0xFFD8F3E5),
                                            border = Color(0xFF2E8B57).copy(alpha = 0.35f),
                                            content = Color(0xFF145A32),
                                            icon = Icons.Rounded.CheckCircle
                                        )
                                    }
                                }

                                TasteVerdict.MIXED -> {
                                    if (isDarkTheme) {
                                        TastePillColors(
                                            bg = Color(0xFF3A2A0B),
                                            border = Color(0xFFFBBF24).copy(alpha = 0.38f),
                                            content = Color(0xFFFCD34D),
                                            icon = Icons.Rounded.AutoAwesome
                                        )
                                    } else {
                                        TastePillColors(
                                            bg = Color(0xFFFEF3C7),
                                            border = Color(0xFFD97706).copy(alpha = 0.35f),
                                            content = Color(0xFF92400E),
                                            icon = Icons.Rounded.AutoAwesome
                                        )
                                    }
                                }

                                TasteVerdict.NOT_RECOMMEND -> TastePillColors(
                                    bg = MaterialTheme.colorScheme.errorContainer,
                                    border = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                                    content = MaterialTheme.colorScheme.error,
                                    icon = Icons.Rounded.ThumbDownOffAlt
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = pillBg,
                                border = BorderStroke(1.dp, pillBorder),
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = pillIcon,
                                        contentDescription = null,
                                        tint = pillContent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = result.verdictLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = pillContent
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                result.reasons.forEach { reason ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "•",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = pillContent
                                        )
                                        Text(
                                            text = reason,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showTasteDialog = false }) {
                            Text("Закрити")
                        }
                    }
                }
            }
        }
    }

    // In-App Recommendation Recipient Picker Dialog
    if (showUserPickerDialog) {
        Dialog(onDismissRequest = { showUserPickerDialog = false }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Поділитися в Кінотеці",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (otherUsers.isEmpty()) {
                        Text(
                            text = "Інших користувачів у цьому Firebase-проєкті поки не знайдено. Як тільки інший користувач увійде в застосунок, він з'явиться тут.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            otherUsers.forEach { user ->
                                val rowShape = RoundedCornerShape(12.dp)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .clickable {
                                            showUserPickerDialog = false
                                            onSendInAppRecommendation(user)
                                        },
                                    shape = rowShape,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = user.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            if (user.email.isNotBlank()) {
                                                Text(
                                                    text = user.email,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Надіслати",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showUserPickerDialog = false }) {
                            Text("Закрити")
                        }
                    }
                }
            }
        }
    }

    if (showFullscreenPoster && !film.posterUrl.isNullOrBlank()) {
        FullscreenPosterViewer(
            previewPosterUrl = film.posterUrl,
            title = film.titleUk,
            onDismiss = { showFullscreenPoster = false }
        )
    }

    if (showWhereToWatch) {
        WhereToWatchBottomSheet(
            film = film,
            onSearch = onSearchStreaming,
            onDismiss = { showWhereToWatch = false }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Видалити з бібліотеки?") },
            text = {
                Text("«${film.titleUk}» буде видалено з вашої Кінотеки.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) {
                    Text("Видалити", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Скасувати")
                }
            }
        )
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = if (active) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    letterSpacing = (-0.1).sp
                ),
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal fun buildShareMovieText(film: FilmEntity): String {
    val sb = StringBuilder()

    val hasDistinctOrig = film.originalTitle.isNotBlank() &&
        !film.originalTitle.equals(film.titleUk, ignoreCase = true)
    val parenContent = listOfNotNull(
        film.originalTitle.takeIf { hasDistinctOrig },
        film.year?.toString()
    ).joinToString(", ")

    sb.append("🎬 ").append(film.titleUk)
    if (parenContent.isNotEmpty()) {
        sb.append(" (").append(parenContent).append(")")
    }

    val ratingStr = Formatters.formatImdbRating(film.displayRating)
    if (ratingStr != null) {
        sb.append("\n⭐ IMDb: ").append(ratingStr)
    }

    if (Formatters.hasUkrainianOverview(film.overview)) {
        val cleanDesc = film.overview.trim()
        val shortDesc = if (cleanDesc.length > 200) {
            val cut = cleanDesc.take(200)
            val lastSpace = cut.lastIndexOf(' ')
            (if (lastSpace > 120) cut.substring(0, lastSpace) else cut).trimEnd('.', ',', ';', ' ') + "…"
        } else {
            cleanDesc
        }
        sb.append("\n\n").append(shortDesc)
    }

    val webLink = if (!film.imdbId.isNullOrBlank() && film.imdbId.startsWith("tt")) {
        "https://www.imdb.com/title/${film.imdbId}/"
    } else {
        val typeSeg = if (film.mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
        "https://www.themoviedb.org/$typeSeg/${film.tmdbId}"
    }

    sb.append("\n\n🔗 ").append(webLink)

    return sb.toString()
}

private data class TastePillColors(
    val bg: Color,
    val border: Color,
    val content: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)
