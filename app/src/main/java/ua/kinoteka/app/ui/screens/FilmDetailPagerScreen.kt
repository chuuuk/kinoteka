package ua.kinoteka.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.filled.SentimentNeutral
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.outlined.SentimentNeutral
import androidx.compose.material.icons.outlined.ThumbDownOffAlt
import androidx.compose.material.icons.outlined.ThumbUpOffAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.AppUser
import ua.kinoteka.app.data.model.MediaCategory
import ua.kinoteka.app.data.model.SeriesAccordionBlock
import ua.kinoteka.app.data.model.SharedAccountMatch
import ua.kinoteka.app.data.model.SimilarFilmItem
import ua.kinoteka.app.data.model.SpecialEpisodeItem
import ua.kinoteka.app.data.model.SpecialEpisodeTheme
import ua.kinoteka.app.data.model.TasteEvaluationResult
import ua.kinoteka.app.data.model.ThemedEpisodeItem
import ua.kinoteka.app.data.model.ThemedEpisodeSerializer
import ua.kinoteka.app.data.model.TmdbCollectionDetails
import ua.kinoteka.app.data.model.TmdbSearchResult
import ua.kinoteka.app.data.remote.StreamingSearchResult
import ua.kinoteka.app.ui.components.ActionBannerModel
import ua.kinoteka.app.ui.components.FavoriteFlameAccent
import ua.kinoteka.app.ui.components.FavoriteFlameButton
import ua.kinoteka.app.ui.components.FilmListsBottomSheet
import ua.kinoteka.app.ui.components.FullscreenPosterViewer
import ua.kinoteka.app.ui.components.GenreTagChip
import ua.kinoteka.app.ui.components.ImdbRatingInline
import ua.kinoteka.app.ui.components.KinotekaActionBannerHost
import ua.kinoteka.app.ui.components.PosterImage
import ua.kinoteka.app.ui.components.SharedBadge
import ua.kinoteka.app.ui.components.RegularSeasonsAccordion
import ua.kinoteka.app.ui.components.SpecialDisplayItem
import ua.kinoteka.app.ui.components.SpecialsStackedBarCard
import ua.kinoteka.app.ui.components.TasteCheckCapsuleButton
import ua.kinoteka.app.ui.components.TasteEvaluationDialog
import ua.kinoteka.app.ui.components.VibeDiscoveryBottomSheet
import ua.kinoteka.app.ui.components.WhereToWatchBottomSheet
import ua.kinoteka.app.ui.components.isFilmShared
import ua.kinoteka.app.ui.util.rememberAdaptiveWindowInfo
import ua.kinoteka.app.ui.util.rememberImeDismissal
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
    onOpenOtherFilm: (tmdbId: Int, mediaType: String) -> Unit = { _, _ -> },
    scrollToThemedEpisodes: Boolean = false
) {
    val allFilms by viewModel.allFilms.collectAsState()
    val authState by viewModel.authState.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val transientFilm by viewModel.transientFilm.collectAsState()
    val customLists by viewModel.customLists.collectAsState()
    val otherUsers by viewModel.otherRegisteredUsers.collectAsState()
    val peerLibraryIndex by viewModel.peerLibraryIndex.collectAsState()
    val sharedListFilmIds by viewModel.sharedListFilmIds.collectAsState()
    val usersByUid by viewModel.usersByUid.collectAsState()
    val hasGeminiKey by viewModel.hasGeminiKey.collectAsState()
    val watchedCount by viewModel.watchedCount.collectAsState()
    val collectionDetailsMap by viewModel.collectionDetailsMap.collectAsState()
    val loadingCollectionIds by viewModel.loadingCollectionIds.collectAsState()
    val inlineImdbState by viewModel.inlineImdbState.collectAsState()
    val recommendationsState by viewModel.recommendationsState.collectAsState()
    var activeBanner by remember { mutableStateOf<ActionBannerModel?>(null) }
    var listsSheetFilmId by remember { mutableStateOf<String?>(null) }
    var vibeDiscoveryQuery by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val dismissIme = rememberImeDismissal()

    // A detail screen must not inherit the keyboard or focus left behind by the previous screen.
    LaunchedEffect(Unit) {
        dismissIme.dismiss()
    }
    val onOpenOtherFilmWrapped: (Int, String) -> Unit = { tmdbId, mediaType ->
        dismissIme.dismiss()
        onOpenOtherFilm(tmdbId, mediaType)
    }
    val topBarHaptics = LocalHapticFeedback.current
    val isTvPaired = prefs.isTvSyncEnabled && prefs.pairedTvDeviceId.isNotBlank()
    val currentUid = authState.uid.orEmpty().trim()
    val currentEmail = authState.email.orEmpty().trim().lowercase()
    val selfNames = remember(authState, prefs.displayName, usersByUid) {
        buildSet {
            usersByUid[currentUid]?.displayName?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { add(it) }
            usersByUid[currentUid]?.label?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { add(it) }
            authState.displayName?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { add(it) }
            prefs.displayName.trim().lowercase().takeIf { it.isNotBlank() && it != "користувач" }?.let { add(it) }
        }
    }
    val sharedListNames = remember(customLists, currentUid, currentEmail) {
        customLists.filter { it.hasExternalMember(currentUid, currentEmail) }.map { it.name }.toSet()
    }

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
    val pageScrollStates = remember { mutableStateMapOf<Int, androidx.compose.foundation.ScrollState>() }
    var pendingScrollToThemed by remember(filmIdsSnapshot, initialIndex, scrollToThemedEpisodes) {
        mutableStateOf(scrollToThemedEpisodes)
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            val currentFilm = activeEntries.getOrNull(pagerState.currentPage)?.first
            val isTitleScrolled by remember(pagerState.currentPage, pageScrollStates) {
                derivedStateOf {
                    val currentScroll = pageScrollStates[pagerState.currentPage]?.value ?: 0
                    currentScroll > 100
                }
            }

            val headerAlpha by animateFloatAsState(
                targetValue = if (isTitleScrolled && currentFilm != null) 1f else 0f,
                animationSpec = tween(200, easing = FastOutSlowInEasing),
                label = "topBarHeaderAlpha"
            )

            val themeHeaderColor = lerp(
        MaterialTheme.colorScheme.surfaceContainer,
        MaterialTheme.colorScheme.primary,
        0.04f
    )
            val animatedTopBarBg = themeHeaderColor.copy(alpha = headerAlpha)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = animatedTopBarBg,
                shadowElevation = 0.dp
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(onClick = { dismissIme.dismiss(); onBack() }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Назад",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            },
                            title = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (activeEntries.size > 1) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer { alpha = (1f - headerAlpha).coerceIn(0f, 1f) },
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text(
                                                text = "${pagerState.currentPage + 1} / ${activeEntries.size}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    if (currentFilm != null) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer { alpha = headerAlpha },
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            androidx.compose.runtime.key(currentFilm.id) {
                                                val topMarqueeModifier = remember {
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .basicMarquee(
                                                            iterations = Int.MAX_VALUE,
                                                            repeatDelayMillis = 3000,
                                                            initialDelayMillis = 1500,
                                                            velocity = 30.dp
                                                        )
                                                }
                                                Column(
                                                    verticalArrangement = Arrangement.Center,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = currentFilm.titleUk,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Clip,
                                                        modifier = topMarqueeModifier
                                                    )
                                                    if (currentFilm.originalTitle.isNotBlank() &&
                                                        !currentFilm.originalTitle.equals(currentFilm.titleUk, ignoreCase = true)
                                                    ) {
                                                        Text(
                                                            text = currentFilm.originalTitle,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Clip,
                                                            modifier = topMarqueeModifier
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                scrolledContainerColor = Color.Transparent
                            )
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f * headerAlpha),
                            thickness = 1.dp
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    start = innerPadding.calculateStartPadding(LocalLayoutDirection.current),
                    end = innerPadding.calculateEndPadding(LocalLayoutDirection.current)
                )
        ) { page ->
            val pageScrollState = pageScrollStates.getOrPut(page) { rememberScrollState() }
            val (film, isInLibrary) = activeEntries[page]
            val collectionId = film.collectionId
            val resolvedAuthorName = usersByUid[film.addedByUid]?.label?.takeIf { it.isNotBlank() }
                ?: film.addedBy
            val sharedPeerMatches = peerLibraryIndex.findMatches(
                tmdbId = film.tmdbId,
                imdbId = film.imdbId,
                originalTitle = film.originalTitle,
                year = film.year
            ).filter { match ->
                val normName = match.displayName.trim().lowercase()
                (currentUid.isBlank() || match.uid != currentUid) &&
                    (selfNames.isEmpty() || normName !in selfNames)
            }
            val isInExplicitSharedList = !film.isPersonal ||
                film.id in sharedListFilmIds ||
                (film.tmdbId > 0 && film.tmdbId.toString() in sharedListFilmIds) ||
                isFilmShared(
                    film = film,
                    sharedListNames = sharedListNames
                )
            // Only external peer accounts are shown inside the floating popover (never current user)
            val popoverPeerMatches = if (sharedPeerMatches.isNotEmpty()) {
                sharedPeerMatches
            } else if (isInExplicitSharedList) {
                val matchingSharedLists = customLists.filter { list ->
                    list.hasExternalMember(currentUid, currentEmail) &&
                        film.customLists.any { it.trim().equals(list.name.trim(), ignoreCase = true) }
                }
                val externalUids = matchingSharedLists
                    .flatMap { listOf(it.ownerUid) + it.sharedWithUids }
                    .map { it.trim() }
                    .filter { it.isNotBlank() && it != currentUid }
                    .distinct()
                externalUids.mapNotNull { extUid ->
                    val extUser = usersByUid[extUid] ?: otherUsers.firstOrNull { it.uid == extUid }
                    val label = extUser?.label?.trim().orEmpty()
                    if (label.isBlank() || label.lowercase() in selfNames) return@mapNotNull null
                    if (currentEmail.isNotBlank() && extUser?.normalizedEmail == currentEmail) return@mapNotNull null
                    SharedAccountMatch(
                        uid = extUid,
                        displayName = label,
                        addedAt = film.addedAt,
                        isWatched = false
                    )
                }
            } else {
                emptyList()
            }
            val isSharedFilm = sharedPeerMatches.isNotEmpty() || isInExplicitSharedList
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
                scrollState = pageScrollState,
                viewModel = viewModel,
                scrollToThemedEpisodes = page == pagerState.currentPage && pendingScrollToThemed,
                onClearScrollToThemedEpisodes = { pendingScrollToThemed = false },
                resolvedAuthorName = resolvedAuthorName,
                currentPagerPage = pagerState.currentPage,
                isActivePage = page == pagerState.currentPage,
                isInLibrary = isInLibrary,
                isSharedFilm = isSharedFilm,
                isInExplicitSharedList = isInExplicitSharedList,
                sharedPeerMatches = popoverPeerMatches,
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
                onSetTasteRating = { rating -> viewModel.setFilmTasteRating(film.id, rating) },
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
                onGenreClick = { genre ->
                    dismissIme.dismiss()
                    onOpenGenre(genre)
                },
                onOpenCollectionPart = { part ->
                    if (part.compositeId != film.id) {
                        onOpenOtherFilmWrapped(part.tmdbId, part.mediaType)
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
                onAddSpecialEpisode = { item, targetLists ->
                    viewModel.addSpecialEpisodeToLibrary(item, film, customLists = targetLists) { saved ->
                        activeBanner = ActionBannerModel.AddedFromImdb(
                            addedFilm = saved,
                            folderName = targetLists.firstOrNull()
                        )
                    }
                },
                showWhereToWatchButton = prefs.showWhereToWatchButton || isTvPaired,
                showRegularSeasons = prefs.showRegularSeasons,
                showThemedEpisodes = prefs.showThemedEpisodes,
                showTitleInfo = prefs.showTitleInfo,
                showSimilarFilms = prefs.showSimilarFilms,
                seriesBlockOrder = prefs.seriesBlockOrder,
                watchedSpecialEpisodes = prefs.watchedSpecialEpisodes,
                isTvReady = isTvPaired,
                onVibeTagClick = { tag ->
                    viewModel.resetRecommendationsState()
                    vibeDiscoveryQuery = tag
                },
                onRefreshVibeTags = { viewModel.refreshVibeTags(film) },
                onShowBanner = { msg -> activeBanner = ActionBannerModel.Info(msg) },
                onLoadSpecialEpisodes = {
                    viewModel.loadTvSpecialEpisodes(film.tmdbId, film.seasonsCount, film.runtimeMinutes)
                },
                onEnrichSpecialEpisodes = { episodes ->
                    viewModel.enrichTvSpecialEpisodesOnExpand(film, episodes, appLanguage = "uk")
                },
                onToggleWatchedSpecialEpisode = { key -> viewModel.toggleWatchedSpecialEpisode(key) },
                onLoadSimilarFilms = { viewModel.loadSimilarFilms(film) },
                onSearchStreaming = { uk, orig, yr ->
                    viewModel.searchStreamingLinks(uk, orig, yr)
                },
                onOpenOnTv = { directUrl, providerName ->
                    val res = viewModel.sendFilmToTv(film, directUrl, providerName)
                    res.fold(
                        onSuccess = {
                            activeBanner = ActionBannerModel.Info("Відправлено на TV: $providerName")
                        },
                        onFailure = { err ->
                            activeBanner = ActionBannerModel.Info(err.message ?: "Помилка відправки на TV")
                        }
                    )
                    res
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
        onSetTasteRating = { filmId, rating -> viewModel.setFilmTasteRating(filmId, rating) },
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
                onSaveLists = { updatedLists, inWatchlist ->
                    viewModel.updateFilmLists(sheetFilm, updatedLists, inWatchlist)
                    activeBanner = ActionBannerModel.Info("Списки оновлено для «${sheetFilm.titleUk}»")
                },
                onCreateList = { name -> viewModel.createCustomList(name) }
            )
        } else {
            listsSheetFilmId = null
        }
    }

    vibeDiscoveryQuery?.let { selectedTag ->
        VibeDiscoveryBottomSheet(
            vibeTag = selectedTag,
            allFilms = allFilms,
            aiState = recommendationsState,
            hasAiConfigured = hasGeminiKey,
            onDismiss = { vibeDiscoveryQuery = null },
            onRunAiDiscovery = {
                viewModel.runGeminiRecommendations("Стрічки з вайбом «$selectedTag»")
            },
            onOpenLibraryFilm = { recFilm ->
                vibeDiscoveryQuery = null
                onOpenOtherFilmWrapped(recFilm.tmdbId, recFilm.mediaType)
            },
            onToggleLibraryFavorite = { recFilm -> viewModel.toggleFavorite(recFilm.id) },
            onToggleLibraryWatched = { recFilm ->
                viewModel.toggleWatched(recFilm) { previous, updated ->
                    activeBanner = if (updated.isWatched) {
                        ActionBannerModel.Watched(previousFilm = previous, updatedFilm = updated)
                    } else {
                        ActionBannerModel.Unwatched(previousFilm = previous, updatedFilm = updated)
                    }
                }
            },
            onOpenExternalFilm = { tmdbId, mediaType ->
                vibeDiscoveryQuery = null
                onOpenOtherFilmWrapped(tmdbId, mediaType)
            },
            onAddExternalRecommendation = { resolved, isFav ->
                viewModel.addExternalRecommendationToLibrary(
                    resolved = resolved,
                    customLists = emptyList(),
                    isFavorite = isFav
                ) { res ->
                    res.fold(
                        onSuccess = { added ->
                            activeBanner = ActionBannerModel.AddedFromImdb(addedFilm = added)
                        },
                        onFailure = { err ->
                            activeBanner = ActionBannerModel.Info(err.message ?: "Не вдалося додати стрічку")
                        }
                    )
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun FilmDetailPage(
    film: FilmEntity,
    scrollState: ScrollState,
    viewModel: MainViewModel,
    scrollToThemedEpisodes: Boolean = false,
    onClearScrollToThemedEpisodes: () -> Unit = {},
    resolvedAuthorName: String,
    currentPagerPage: Int,
    isActivePage: Boolean,
    isInLibrary: Boolean,
    isSharedFilm: Boolean,
    isInExplicitSharedList: Boolean,
    sharedPeerMatches: List<SharedAccountMatch>,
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
    onSetTasteRating: (Int?) -> Unit = {},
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
    onAddSpecialEpisode: (SpecialDisplayItem, List<String>) -> Unit,
    showWhereToWatchButton: Boolean,
    showRegularSeasons: Boolean,
    showThemedEpisodes: Boolean,
    showTitleInfo: Boolean,
    showSimilarFilms: Boolean,
    seriesBlockOrder: List<SeriesAccordionBlock>,
    watchedSpecialEpisodes: Set<String>,
    isTvReady: Boolean,
    onVibeTagClick: (String) -> Unit,
    onRefreshVibeTags: suspend () -> Result<List<String>>,
    onShowBanner: (String) -> Unit,
    onLoadSpecialEpisodes: suspend () -> List<SpecialEpisodeItem>,
    onEnrichSpecialEpisodes: suspend (List<SpecialEpisodeItem>) -> List<SpecialEpisodeItem>,
    onToggleWatchedSpecialEpisode: (String) -> Unit,
    onLoadSimilarFilms: suspend () -> List<SimilarFilmItem>,
    onSearchStreaming: suspend (titleUk: String, originalTitle: String?, year: Int?) -> List<StreamingSearchResult>,
    onOpenOnTv: suspend (directUrl: String, providerName: String) -> Result<Unit>,
    onEvaluateTaste: suspend () -> Result<TasteEvaluationResult>,
    onDelete: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val windowInfo = rememberAdaptiveWindowInfo()
    val rightPaneScrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val dismissIme = rememberImeDismissal()

    var resolvedTrailerKey by remember(film.id, film.trailerKey) { mutableStateOf(film.trailerKey) }
    var showListsEditor by remember(film.id) { mutableStateOf(false) }

    // Closing the lists editor (which contains a text field) must not leave the keyboard stuck.
    LaunchedEffect(showListsEditor) {
        if (!showListsEditor) dismissIme.dismiss()
    }
    var draftLists by remember(film.id, film.customLists) { mutableStateOf(film.customLists.toSet()) }
    var newListInput by remember(film.id) { mutableStateOf("") }
    var showDeleteConfirm by remember(film.id) { mutableStateOf(false) }
    var showShareMenu by remember(film.id) { mutableStateOf(false) }
    var showUserPickerDialog by remember(film.id) { mutableStateOf(false) }
    var isTranslating by remember(film.id) { mutableStateOf(false) }
    var isRefreshingVibeTags by remember(film.id) { mutableStateOf(false) }
    var showFullscreenPoster by remember(film.id) { mutableStateOf(false) }
    var showWhereToWatch by remember(film.id) { mutableStateOf(false) }
    var showTasteDialog by remember(film.id) { mutableStateOf(false) }
    var showSharedAuthorPopover by remember(film.id) { mutableStateOf(false) }

    val themedEpisodes = remember(film.themedEpisodesJson) {
        ThemedEpisodeSerializer.fromJson(film.themedEpisodesJson)
    }

    // Card spoilers (all closed by default)
    var watchOrderExpanded by remember(film.id) { mutableStateOf(false) }
    var seasonsExpanded by remember(film.id) { mutableStateOf(false) }
    var specialsExpanded by remember(film.id) { mutableStateOf(false) }
    var specialEpisodes by remember(film.id) { mutableStateOf<List<SpecialEpisodeItem>>(emptyList()) }
    var specialsLoaded by remember(film.id) { mutableStateOf(false) }
    var specialsEnriched by remember(film.id) { mutableStateOf(false) }
    var isEnrichingSpecials by remember(film.id) { mutableStateOf(false) }

    var similarExpanded by remember(film.id) { mutableStateOf(false) }
    var similarItems by remember(film.id) { mutableStateOf<List<SimilarFilmItem>>(emptyList()) }
    var similarLoaded by remember(film.id) { mutableStateOf(false) }
    var isLoadingSimilar by remember(film.id) { mutableStateOf(false) }

    // Collapsible "Про фільм / серіал" info block (collapsed by default; lazy load on first expand)
    var titleInfoExpanded by remember(film.id) { mutableStateOf(false) }
    var titleInfoDetails by remember(film.id) { mutableStateOf<ua.kinoteka.app.data.model.TitleInfoDetails?>(null) }
    var isLoadingTitleInfo by remember(film.id) { mutableStateOf(false) }
    var titleInfoError by remember(film.id) { mutableStateOf<String?>(null) }
    var activeBrowseRequest by remember(film.id) { mutableStateOf<ua.kinoteka.app.data.model.TitleBrowseRequest?>(null) }

    val density = LocalDensity.current

    val listsModified = draftLists != film.customLists.toSet()
    var themedYPosition by remember(film.id) { mutableFloatStateOf(-1f) }

    LaunchedEffect(scrollToThemedEpisodes, themedYPosition, isActivePage) {
        if (scrollToThemedEpisodes && isActivePage && themedYPosition >= 0f) {
            val topBarHeightPx = with(density) { 64.dp.toPx() }
            val targetScroll = (themedYPosition + scrollState.value - topBarHeightPx).coerceAtLeast(0f).toInt()
            scrollState.animateScrollTo(targetScroll)
            onClearScrollToThemedEpisodes()
        }
    }

    LaunchedEffect(film.id) {
        if (resolvedTrailerKey.isNullOrBlank()) {
            resolvedTrailerKey = onResolveTrailer()
        }
    }

    // Pre-check Season 0 specials strictly once when this TV show page becomes active
    var regularSeasons by remember(film.id) { mutableStateOf<List<SpecialEpisodeItem>>(emptyList()) }
    var regularSeasonsLoaded by remember(film.id) { mutableStateOf(false) }

    LaunchedEffect(film.id, isActivePage) {
        if (!film.mediaType.equals("tv", ignoreCase = true) || film.tmdbId <= 0) {
            specialEpisodes = emptyList()
            specialsLoaded = false
            specialsEnriched = false
            regularSeasons = emptyList()
            regularSeasonsLoaded = false
        } else if (isActivePage) {
            if (!specialsLoaded) {
                specialEpisodes = runCatching { onLoadSpecialEpisodes() }.getOrDefault(emptyList())
                specialsLoaded = true
            }
            if (!regularSeasonsLoaded) {
                regularSeasons = runCatching { viewModel.loadTvRegularSeasons(film.tmdbId, film.seasonsCount ?: 1) }.getOrDefault(emptyList())
                regularSeasonsLoaded = true
            }
        }
    }

    // Single batched AI localization & summary enrichment strictly on first expand (cached per show + language)
    LaunchedEffect(film.id, specialsExpanded, specialsLoaded) {
        if (specialsExpanded && specialsLoaded && specialEpisodes.isNotEmpty() && !specialsEnriched && !isEnrichingSpecials) {
            isEnrichingSpecials = true
            specialEpisodes = runCatching { onEnrichSpecialEpisodes(specialEpisodes) }
                .getOrDefault(specialEpisodes)
            specialsEnriched = true
            isEnrichingSpecials = false
        }
    }

    // Lazy fetch «Схожі» strictly on expand (cached in repository)
    LaunchedEffect(film.id, similarExpanded, showSimilarFilms) {
        if (showSimilarFilms && similarExpanded && !similarLoaded && !isLoadingSimilar && film.tmdbId > 0) {
            isLoadingSimilar = true
            similarItems = runCatching { onLoadSimilarFilms() }.getOrDefault(emptyList())
            similarLoaded = true
            isLoadingSimilar = false
        }
    }

    LaunchedEffect(scrollState.isScrollInProgress, rightPaneScrollState.isScrollInProgress) {
        if ((scrollState.isScrollInProgress || rightPaneScrollState.isScrollInProgress) && showSharedAuthorPopover) {
            showSharedAuthorPopover = false
        }
    }

    LaunchedEffect(currentPagerPage) {
        if (showSharedAuthorPopover) {
            showSharedAuthorPopover = false
        }
    }

    val triggerVibeRefresh: () -> Unit = {
        if (!isRefreshingVibeTags) {
            isRefreshingVibeTags = true
            scope.launch {
                val res = onRefreshVibeTags()
                isRefreshingVibeTags = false
                res.fold(
                    onSuccess = { tags ->
                        if (tags.isEmpty()) {
                            onShowBanner("Не вдалося підібрати вайб-теги")
                        }
                    },
                    onFailure = { err ->
                        onShowBanner(err.message ?: "Помилка оновлення вайб-тегів")
                    }
                )
            }
        }
    }

    val vibeTagsBlock: @Composable (Boolean) -> Unit = { horizontalFlow ->
        if (film.vibeTags.isNotEmpty()) {
            if (horizontalFlow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        film.vibeTags.forEach { vibeTag ->
                            VibeTagPill(vibeTag = vibeTag, onClick = { onVibeTagClick(vibeTag) })
                        }
                    }
                    if (isInLibrary && hasGeminiKey) {
                        IconButton(
                            onClick = triggerVibeRefresh,
                            enabled = !isRefreshingVibeTags,
                            modifier = Modifier.size(28.dp)
                        ) {
                            if (isRefreshingVibeTags) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 1.8.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Оновити вайб-теги",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    film.vibeTags.forEachIndexed { idx, vibeTag ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            VibeTagPill(vibeTag = vibeTag, onClick = { onVibeTagClick(vibeTag) })
                            if (idx == 0 && isInLibrary && hasGeminiKey) {
                                IconButton(
                                    onClick = triggerVibeRefresh,
                                    enabled = !isRefreshingVibeTags,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    if (isRefreshingVibeTags) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 1.6.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Оновити вайб-теги",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (isInLibrary && hasGeminiKey) {
            val tagShape = RoundedCornerShape(10.dp)
            Surface(
                shape = tagShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .heightIn(min = 24.dp)
                    .padding(top = if (horizontalFlow) 0.dp else 2.dp, bottom = if (horizontalFlow) 12.dp else 0.dp)
                    .clip(tagShape)
                    .clickable(enabled = !isRefreshingVibeTags) { triggerVibeRefresh() }
            ) {
                Box(
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                    if (isRefreshingVibeTags) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 1.8.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = if (isRefreshingVibeTags) "Підбираємо теги..." else "Підібрати вайб-теги",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

    val headerBlock: @Composable (Boolean) -> Unit = { includeVibeTags ->
        // 1. Compact Horizontal Header: 120dp Poster on left + Info Column on right (Reference 1 & 2)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.width(130.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PosterImage(
                    posterUrl = film.posterUrl,
                    title = film.titleUk,
                    cornerRadius = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(130f/196f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !film.posterUrl.isNullOrBlank()) {
                            showFullscreenPoster = true
                        }
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val detailMarqueeModifier = remember {
                    Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        repeatDelayMillis = 3000,
                        initialDelayMillis = 2000
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val copyTitleToClipboard: (String) -> Unit = { titleToCopy ->
                            val clean = titleToCopy.trim()
                            if (clean.isNotBlank()) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                runCatching {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Кінотека", clean))
                                }
                                Toast.makeText(context, "Скопійовано: $clean", Toast.LENGTH_SHORT).show()
                            }
                        }
                        Text(
                            text = film.titleUk,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Start,
                            maxLines = 2,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                                onLongClick = { copyTitleToClipboard(film.titleUk) }
                            )
                        )
                        if (film.originalTitle.isNotBlank() &&
                            !film.originalTitle.equals(film.titleUk, ignoreCase = true)
                        ) {
                            Text(
                                text = film.originalTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {},
                                        onLongClick = { copyTitleToClipboard(film.originalTitle) }
                                    )
                                    .then(detailMarqueeModifier)
                            )
                        }
                        if (film.seasonNumber != null && film.episodeNumber != null && (film.seasonNumber > 0 || film.episodeNumber > 0)) {
                            val seasonEpisodeText = if (film.seasonNumber > 0) {
                                "Сезон ${film.seasonNumber} • Серія ${film.episodeNumber}"
                            } else {
                                "Сезон 0 • Серія ${film.episodeNumber}"
                            }
                            Text(
                                text = seasonEpisodeText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        film.collectionName?.takeIf { it.isNotBlank() }?.let { colName ->
                            Text(
                                text = "У добірці · $colName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                modifier = Modifier.basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    repeatDelayMillis = 3000,
                                    initialDelayMillis = 2000,
                                    velocity = 30.dp
                                )
                            )
                        }
                    }
                    if (isInLibrary) {
                        Spacer(Modifier.width(8.dp))
                        FavoriteFlameButton(
                            isFavorite = film.isFavorite,
                            onToggle = onToggleFavorite,
                            buttonSize = 36.dp
                        )
                    }
                }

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
                val countriesText = localizedCountries.take(2).joinToString(", ").takeIf { it.isNotBlank() }
                val line1Tail = listOfNotNull(film.year?.toString(), countriesText).joinToString(" · ")

                // Line 1: ★ <imdb> IMDb · <year> · <country> (smooth marquee when overflowing, zero dangling ·)
                if (ratingStr != null || line1Tail.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(detailMarqueeModifier),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (ratingStr != null) {
                            ImdbRatingInline(ratingText = ratingStr, labelSuffix = "IMDb")
                        }
                        if (ratingStr != null && line1Tail.isNotBlank()) {
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        if (line1Tail.isNotBlank()) {
                            Text(
                                text = line1Tail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Line 2: <duration> + interactive «👥 Спільне» pill chip with author popover tooltip
                if (!durationText.isNullOrBlank() || isSharedFilm) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!durationText.isNullOrBlank()) {
                            Text(
                                text = durationText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                        }
                        if (isSharedFilm) {
                            Box {
                                SharedBadge(
                                    onClick = if (sharedPeerMatches.isNotEmpty()) {
                                        { showSharedAuthorPopover = !showSharedAuthorPopover }
                                    } else null
                                )

                                if (showSharedAuthorPopover && sharedPeerMatches.isNotEmpty()) {
                                    Popup(
                                        alignment = Alignment.TopStart,
                                        offset = IntOffset(
                                            x = with(density) { (-36).dp.roundToPx() },
                                            y = with(density) { 28.dp.roundToPx() }
                                        ),
                                        onDismissRequest = { showSharedAuthorPopover = false },
                                        properties = PopupProperties(focusable = true)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            shadowElevation = 8.dp,
                                            tonalElevation = 2.dp
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                sharedPeerMatches.forEach { match ->
                                                    val initial = match.displayName
                                                        .trim()
                                                        .firstOrNull()
                                                        ?.uppercaseChar()
                                                        ?.toString()
                                                        ?: "?"
                                                    val statusPrefix = if (match.isWatched) "Переглянуто" else "У списку"
                                                    val statusLine = if (match.addedAt > 0L) {
                                                        "$statusPrefix · ${Formatters.formatDate(match.addedAt)}"
                                                    } else {
                                                        statusPrefix
                                                    }
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                                                )
                                                                .border(
                                                                    1.25.dp,
                                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                                                    CircleShape
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = initial,
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                            Text(
                                                                text = statusLine,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                softWrap = false
                                                            )
                                                            Text(
                                                                text = match.displayName,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1,
                                                                softWrap = false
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

                val mediaCategory = MediaCategory.resolve(film.mediaType, film.genreIds)
                val displayGenres = remember(mediaCategory, film.genres) {
                    MediaCategory.deduplicateGenres(mediaCategory, film.genres)
                }
                Spacer(Modifier.height(2.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GenreTagChip(
                        genre = mediaCategory.labelUkSingular,
                        onClick = { onGenreClick(mediaCategory.labelUkSingular) }
                    )
                    displayGenres.forEach { genre ->
                        GenreTagChip(
                            genre = genre,
                            onClick = { onGenreClick(genre) }
                        )
                    }
                }

                // Vertical stack of rounded pill vibe-tag chips inside the right column (Reference 1 & 2)
                if (includeVibeTags) {
                    vibeTagsBlock(false)
                }
            }
        }
    }

    val actionControlsBlock: @Composable () -> Unit = {
        // Prominent «+ Додати в бібліотеку» button when opened from Search / Notification / Deep link
        AnimatedVisibility(
            visible = !isInLibrary && !isSharedFilm,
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
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isInLibrary || isSharedFilm) {
                WatchStatusToggleButton(
                    isWatched = film.isWatched,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleWatched()
                    },
                    modifier = Modifier
                        .weight(1f, fill = true)
                        .fillMaxHeight()
                )
            }

            val listsCount = if (isInLibrary) film.customLists.size else draftLists.size
            QuickActionButton(
                label = if (listsCount > 0) "Добірки ($listsCount)" else "Добірки",
                icon = Icons.Rounded.BookmarkBorder,
                active = showListsEditor || listsCount > 0,
                onClick = { showListsEditor = !showListsEditor },
                modifier = Modifier
                    .weight(1f, fill = true)
                    .fillMaxHeight()
            )

            AnimatedVisibility(
                visible = !resolvedTrailerKey.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .weight(1f, fill = true)
                    .fillMaxHeight()
            ) {
                QuickActionButton(
                    label = "Трейлер",
                    icon = Icons.Rounded.PlayArrow,
                    active = false,
                    onClick = {
                        val key = resolvedTrailerKey ?: return@QuickActionButton
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://www.youtube.com/watch?v=$key")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // «Поділитися» with rounded 20dp choice bubble menu (In-App vs External)
            Box(
                modifier = Modifier
                    .weight(1f, fill = true)
                    .fillMaxHeight()
            ) {
                QuickActionButton(
                    label = "Поділитися",
                    icon = Icons.Rounded.Share,
                    active = showShareMenu,
                    onClick = { showShareMenu = true },
                    modifier = Modifier.fillMaxSize()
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

        // 3.5. Full-width «Де подивитись?» Button (routes to local CloudStream / TV / Ukrainian sites inside the sheet)

    }

    val descriptionCardBlock: @Composable () -> Unit = {
        // 4. Full Description (Strict Ukrainian Rule + optional «Перекласти» button)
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
                                    imageVector = Icons.Rounded.Translate,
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
    }

    val titleInfoCardBlock: @Composable () -> Unit = {
        if (showTitleInfo) {
            Spacer(Modifier.height(12.dp))
            ua.kinoteka.app.ui.components.TitleInfoAccordion(
            mediaType = film.mediaType,
            genreIds = film.genreIds,
            originalLanguage = titleInfoDetails?.originalLanguage,
            details = titleInfoDetails,
            isLoading = isLoadingTitleInfo,
            errorMessage = titleInfoError,
            expanded = titleInfoExpanded,
            onToggleExpand = {
                val next = !titleInfoExpanded
                titleInfoExpanded = next
                if (next && titleInfoDetails == null && !isLoadingTitleInfo) {
                    scope.launch {
                        isLoadingTitleInfo = true
                        titleInfoError = null
                        val res = viewModel.getTitleInfoDetails(
                            tmdbId = film.tmdbId,
                            mediaType = film.mediaType
                        )
                        isLoadingTitleInfo = false
                        res.fold(
                            onSuccess = { loaded -> titleInfoDetails = loaded },
                            onFailure = { err ->
                                titleInfoError = err.message ?: "Не вдалося завантажити деталі"
                            }
                        )
                    }
                }
            },
            onRetry = {
                if (!isLoadingTitleInfo) {
                    scope.launch {
                        isLoadingTitleInfo = true
                        titleInfoError = null
                        val res = viewModel.getTitleInfoDetails(
                            tmdbId = film.tmdbId,
                            mediaType = film.mediaType,
                            forceRefresh = true
                        )
                        isLoadingTitleInfo = false
                        res.fold(
                            onSuccess = { loaded -> titleInfoDetails = loaded },
                            onFailure = { err ->
                                titleInfoError = err.message ?: "Не вдалося завантажити деталі"
                            }
                        )
                    }
                }
            },
                onBrowseRequest = { req ->
                    activeBrowseRequest = req
                }
            )
        }
    }

    val watchOrderCardBlock: @Composable () -> Unit = {
        // 4.5. Franchise Watch Order Spoiler: «Порядок перегляду» (collapsed by default; hidden for standalone titles)
        val collectionParts = collectionDetails?.parts.orEmpty()
        val showWatchOrderCard = film.collectionId != null && (isLoadingCollection || collectionParts.size > 1)
        if (showWatchOrderCard) {
            Spacer(Modifier.height(12.dp))
            val parts = collectionParts
            val totalParts = parts.size
            val watchedParts = parts.count { part -> personalFilmsById[part.compositeId]?.isWatched == true }
            val watchOrderShape = RoundedCornerShape(16.dp)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = watchOrderShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(watchOrderShape)
                            .clickable { watchOrderExpanded = !watchOrderExpanded }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Порядок перегляду",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            film.collectionName?.takeIf { it.isNotBlank() }?.let { colName ->
                                Text(
                                    text = colName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip
                                )
                            }
                        }
                        if (totalParts > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            ) {
                                Text(
                                    text = "$watchedParts з $totalParts",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Icon(
                            imageVector = if (watchOrderExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (watchOrderExpanded) "Згорнути" else "Розгорнути",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = watchOrderExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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
                                                    overflow = TextOverflow.Clip,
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
            }
        }
    }

    val similarAccordionBlock: @Composable () -> Unit = {
        // 4.7. Similar Films / Series Spoiler («Схожі» — lazy-loaded on expand with caching; hidden when empty)
        val showSimilarCard = showSimilarFilms && film.tmdbId > 0 && (!similarLoaded || similarItems.isNotEmpty())
        if (showSimilarCard) {
            Spacer(Modifier.height(12.dp))
            val similarShape = RoundedCornerShape(16.dp)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = similarShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(similarShape)
                            .clickable { similarExpanded = !similarExpanded }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Схожі",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (similarLoaded) {
                                    "Знайдено рекомендацій: ${similarItems.size}"
                                } else {
                                    "Натисніть, щоб підібрати схожі стрічки"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                        if (isLoadingSimilar) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        }
                        Icon(
                            imageVector = if (similarExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (similarExpanded) "Згорнути" else "Розгорнути",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = similarExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            if (isLoadingSimilar && similarItems.isEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(vertical = 6.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = "Підбираємо схожі стрічки...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                similarItems.forEachIndexed { idx, simItem ->
                                    if (idx > 0) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                    }
                                    val cand = simItem.tmdbResult
                                    val alreadyInLib = personalFilmsById[cand.compositeId] != null
                                    val isAddingSim = addingPartIds.contains(cand.compositeId)
                                    val rowShape = RoundedCornerShape(10.dp)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(rowShape)
                                            .clickable { onOpenCollectionPart(cand) }
                                            .padding(vertical = 4.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        PosterImage(
                                            posterUrl = cand.posterUrl,
                                            title = cand.title,
                                            cornerRadius = 8.dp,
                                            modifier = Modifier.width(42.dp)
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = cand.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Clip,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                cand.year?.let { yr ->
                                                    Text(
                                                        text = yr.toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (simItem.reasonUk.isNotBlank()) {
                                                Text(
                                                    text = simItem.reasonUk,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Clip
                                                )
                                            }
                                        }
                                        val btnShape = RoundedCornerShape(8.dp)
                                        Surface(
                                            shape = btnShape,
                                            color = if (alreadyInLib) MaterialTheme.colorScheme.surfaceContainerHigh
                                            else MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(btnShape)
                                                .clickable(enabled = !alreadyInLib && !isAddingSim) {
                                                    onAddCollectionPart(cand)
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                when {
                                                    isAddingSim -> CircularProgressIndicator(
                                                        modifier = Modifier.size(14.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                    alreadyInLib -> Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = "У бібліотеці",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                    else -> Icon(
                                                        imageVector = Icons.Rounded.Add,
                                                        contentDescription = "Додати",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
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

    val seasonsAccordionBlock: @Composable () -> Unit = {
        val showSeasonsCard = showRegularSeasons &&
            film.mediaType.equals("tv", ignoreCase = true) &&
            regularSeasonsLoaded &&
            (regularSeasons.isNotEmpty() || specialEpisodes.isNotEmpty())
        if (showSeasonsCard) {
            Spacer(Modifier.height(12.dp))
            val seasonItems = remember(regularSeasons, watchedSpecialEpisodes) {
                regularSeasons.map { ep ->
                    SpecialDisplayItem.Special(
                        episode = ep,
                        isWatched = watchedSpecialEpisodes.contains(ep.stableKey)
                    )
                }
            }
            val specialItems = remember(specialEpisodes, watchedSpecialEpisodes) {
                specialEpisodes.map { ep ->
                    SpecialDisplayItem.Special(
                        episode = ep,
                        isWatched = watchedSpecialEpisodes.contains(ep.stableKey)
                    )
                }
            }

            RegularSeasonsAccordion(
                title = "Сезони та серії",
                mediaId = film.id,
                items = seasonItems,
                specialItems = specialItems,
                showThemedEpisodes = showThemedEpisodes,
                expanded = seasonsExpanded,
                onToggleExpand = { seasonsExpanded = !seasonsExpanded },
                onToggleWatched = { item ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleWatchedSpecialEpisode(item.id)
                },
                onToggleSeasonWatched = { seasonNum, markWatched ->
                    val keys = regularSeasons.filter { it.seasonNumber == seasonNum }.map { it.stableKey }
                    viewModel.setEpisodesWatchedBatch(keys, markWatched)
                },
                onToggleCategoryWatched = { cat, markWatched ->
                    val keys = specialEpisodes.filter { it.category == cat }.map { it.stableKey }
                    viewModel.setEpisodesWatchedBatch(keys, markWatched)
                },
                onAddSeasonItem = { item, targetList ->
                    val targetLists = if (targetList != null) listOf(targetList) else emptyList()
                    onAddSpecialEpisode(item, targetLists)
                },
                customLists = availableCustomLists
            )
        }
    }

    val reorderableAccordionsBlock: @Composable () -> Unit = {
        seriesBlockOrder.distinct().forEach { block ->
            when (block) {
                SeriesAccordionBlock.TITLE_INFO -> titleInfoCardBlock()
                SeriesAccordionBlock.SEASONS -> seasonsAccordionBlock()
                SeriesAccordionBlock.SIMILAR -> similarAccordionBlock()
                SeriesAccordionBlock.SPECIAL_EPISODES -> { /* Themed episodes render inside `seasonsAccordionBlock` when enabled; no separate accordion. */ }
            }
        }
    }

    val footerAndTasteBlock: @Composable () -> Unit = {
        val showTasteCheckButton = watchedCount >= 15 && hasGeminiKey && !film.isWatched

        if (isInLibrary) {
            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))

            // 5. Footer: Додав: [DisplayName] · [DD.MM.YYYY] + Delete button (Reference 1 & 2)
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
                        imageVector = Icons.Rounded.DeleteOutline,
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

        // 6. Personalized Taste Evaluation («✨ Чи підійде мені?») — shown only when >= 15 watched & AI configured
        if (showTasteCheckButton) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                TasteCheckCapsuleButton(
                    onClick = { showTasteDialog = true }
                )
            }
        }
    }

        // Adaptive Layout: Two-Column Pane on Expanded (>= 840dp), Single Column on Compact / Medium
        if (windowInfo.useTwoPaneDetail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(380.dp)
                        .fillMaxHeight()
                        .verticalScroll(scrollState)
                        .padding(bottom = 16.dp)
                        .navigationBarsPadding()
                ) {
                    headerBlock(false)
                    actionControlsBlock()

                    // Rating + «Переглянути ще раз?» row — shown only for watched films
                    AnimatedVisibility(
                        visible = (isInLibrary || isSharedFilm) && film.isWatched,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                                .animateContentSize()
                        ) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val halfWidth = (maxWidth - 8.dp) / 2
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilmTasteRatingBlock(
                            tasteRating = film.tasteRating,
                            onSetTasteRating = onSetTasteRating,
                            modifier = Modifier.width(halfWidth)
                        )
                        FilmRewatchBlock(
                            isRewatch = film.isRewatch,
                            onToggleRewatch = onToggleRewatch,
                            modifier = Modifier.width(halfWidth)
                        )
                    }
                }
                        }
                    }

                    if (showWhereToWatchButton) {
                        OutlinedButton(
                            onClick = { showWhereToWatch = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TravelExplore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Де подивитись?",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    footerAndTasteBlock()
                }
                VerticalDivider(
                    modifier = Modifier.fillMaxSize(),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rightPaneScrollState)
                        .padding(bottom = 24.dp)
                        .navigationBarsPadding()
                ) {
                    vibeTagsBlock(true)
                    descriptionCardBlock()
                    watchOrderCardBlock()
                    reorderableAccordionsBlock()
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding()
            ) {
                headerBlock(true)
                actionControlsBlock()

                // Rating + «Переглянути ще раз?» row — shown only for watched films
                AnimatedVisibility(
                    visible = (isInLibrary || isSharedFilm) && film.isWatched,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .animateContentSize()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilmTasteRatingBlock(
                                tasteRating = film.tasteRating,
                                onSetTasteRating = onSetTasteRating,
                                modifier = Modifier.weight(1f)
                            )
                            FilmRewatchBlock(
                                isRewatch = film.isRewatch,
                                onToggleRewatch = onToggleRewatch,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (showWhereToWatchButton) {
                    OutlinedButton(
                        onClick = { showWhereToWatch = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TravelExplore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Де подивитись?",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                descriptionCardBlock()
                watchOrderCardBlock()
                reorderableAccordionsBlock()
                footerAndTasteBlock()
            }
        }

    // Personalized Taste Evaluation Dialog («Чи підійде мені?»)
    if (showTasteDialog) {
        TasteEvaluationDialog(
            filmId = film.id,
            onEvaluateTaste = onEvaluateTaste,
            onDismiss = { showTasteDialog = false }
        )
    }

    activeBrowseRequest?.let { browseReq ->
        val browseAllFilms by viewModel.allFilms.collectAsState()
        val browseSharedIds by viewModel.sharedListFilmIds.collectAsState()
        val browsePeerIndex by viewModel.peerLibraryIndex.collectAsState()
        val browsePersonalById = remember(browseAllFilms) {
            browseAllFilms.filter { it.isPersonal }.associateBy { it.id }
        }
        val browsePeerIds = remember(browsePeerIndex) {
            buildSet {
                browsePeerIndex.byTmdbId.keys.forEach { add(it.toString()) }
            }
        }
        ua.kinoteka.app.ui.components.TitleBrowseBottomSheet(
            request = browseReq,
            personalFilmsById = browsePersonalById,
            sharedFilmIds = browseSharedIds,
            peerFilmIds = browsePeerIds,
            onLoad = { req -> viewModel.browseTitles(req) },
            onQuickAdd = { item ->
                viewModel.addFilmFromTmdb(item.tmdbId, item.mediaType)
            },
            onToggleFavorite = { targetFilm ->
                viewModel.toggleFavorite(targetFilm)
            },
            onOpenTitle = { tmdbId, mediaType ->
                onOpenCollectionPart(
                    TmdbSearchResult(
                        tmdbId = tmdbId,
                        mediaType = mediaType,
                        title = "",
                        originalTitle = "",
                        overview = "",
                        posterPath = null,
                        year = null,
                        voteAverage = null,
                        genreIds = emptyList()
                    )
                )
            },
            onDismiss = { activeBrowseRequest = null }
        )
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
            onOpenOnTv = if (isTvReady) {
                { directUrl, providerName ->
                    onOpenOnTv(directUrl, providerName)
                }
            } else null,
            onDismiss = { showWhereToWatch = false }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = {
                Text(if (isInExplicitSharedList) "Увага: це спільний список" else "Видалити з бібліотеки?")
            },
            text = {
                Text(
                    if (isInExplicitSharedList) {
                        "Фільм «${film.titleUk}» знаходиться у спільному списку. Видалення прибере його для всіх учасників."
                    } else {
                        "«${film.titleUk}» буде видалено з вашої Кінотеки."
                    }
                )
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
private fun FilmTasteRatingBlock(
    tasteRating: Int?,
    onSetTasteRating: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val hasRating = tasteRating != null

    val colorSpec = remember { tween<Color>(durationMillis = 200, easing = FastOutSlowInEasing) }
    val contentSpec = remember { tween<Float>(durationMillis = 200, easing = FastOutSlowInEasing) }

    Column(
        modifier = modifier.animateContentSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedContent(
            targetState = hasRating,
            transitionSpec = {
                (fadeIn(animationSpec = contentSpec) + scaleIn(initialScale = 0.92f, animationSpec = contentSpec))
                    .togetherWith(fadeOut(animationSpec = contentSpec) + scaleOut(targetScale = 0.92f, animationSpec = contentSpec))
            },
            label = "RatingBlockTransition"
        ) { rated ->
            if (!rated) {
                // State 1: unrated — three equal tap targets, no dividers, no indication/ripple clipping
                val containerColor by animateColorAsState(
                    targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
                    animationSpec = colorSpec,
                    label = "ratingBlockUnratedContainer"
                )
                val borderColor by animateColorAsState(
                    targetValue = MaterialTheme.colorScheme.outlineVariant,
                    animationSpec = colorSpec,
                    label = "ratingBlockUnratedBorder"
                )
                val contentColor by animateColorAsState(
                    targetValue = MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = colorSpec,
                    label = "ratingBlockUnratedContent"
                )
                Surface(
                    modifier = modifier.height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = containerColor,
                    border = BorderStroke(1.dp, borderColor),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val third = (maxWidth - 8.dp) / 3
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TasteRatingButton(
                                imageVector = Icons.Outlined.ThumbUpOffAlt,
                                label = "Сподобалось",
                                tint = contentColor,
                                modifier = Modifier.width(third),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSetTasteRating(1)
                                }
                            )
                            TasteRatingButton(
                                imageVector = Icons.Outlined.SentimentNeutral,
                                label = "Нейтрально",
                                tint = contentColor,
                                modifier = Modifier.width(third),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSetTasteRating(0)
                                }
                            )
                            TasteRatingButton(
                                imageVector = Icons.Outlined.ThumbDownOffAlt,
                                label = "Не сподобалось",
                                tint = contentColor,
                                modifier = Modifier.width(third),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSetTasteRating(-1)
                                }
                            )
                        }
                    }
                }
            } else {
                // State 2: rated — single full-block button
                val ratedIcon = when (tasteRating) {
                    0 -> Icons.Filled.SentimentNeutral
                    -1 -> Icons.Filled.ThumbDown
                    else -> Icons.Filled.ThumbUp
                }
                val ratedLabel = when (tasteRating) {
                    0 -> "Нейтрально"
                    -1 -> "Не сподобалось"
                    else -> "Сподобалось"
                }

                val containerColor by animateColorAsState(
                    targetValue = MaterialTheme.colorScheme.primaryContainer,
                    animationSpec = colorSpec,
                    label = "ratingBlockRatedContainer"
                )
                val borderColor by animateColorAsState(
                    targetValue = MaterialTheme.colorScheme.primary,
                    animationSpec = colorSpec,
                    label = "ratingBlockRatedBorder"
                )
                val iconColor by animateColorAsState(
                    targetValue = MaterialTheme.colorScheme.primary,
                    animationSpec = colorSpec,
                    label = "ratingBlockRatedIcon"
                )
                val textColor by animateColorAsState(
                    targetValue = MaterialTheme.colorScheme.onPrimaryContainer,
                    animationSpec = colorSpec,
                    label = "ratingBlockRatedText"
                )

                Surface(
                    modifier = modifier
                        .height(48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSetTasteRating(null)
                        }
                        .semantics {
                            contentDescription = "$ratedLabel. Натисніть, щоб змінити оцінку"
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = containerColor,
                    border = BorderStroke(1.dp, borderColor),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (tasteRating == 0) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SentimentNeutral,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = ratedIcon,
                                contentDescription = null,
                                tint = iconColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = ratedLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = textColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilmRewatchBlock(
    isRewatch: Boolean,
    onToggleRewatch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current

    val colorSpec = remember { tween<Color>(durationMillis = 200, easing = FastOutSlowInEasing) }
    val contentSpec = remember { tween<Float>(durationMillis = 200, easing = FastOutSlowInEasing) }

    val containerColor by animateColorAsState(
        targetValue = if (isRewatch) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = colorSpec,
        label = "rewatchBlockContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isRewatch) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = colorSpec,
        label = "rewatchBlockBorder"
    )
    val iconColor by animateColorAsState(
        targetValue = if (isRewatch) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = colorSpec,
        label = "rewatchBlockIcon"
    )
    val textColor by animateColorAsState(
        targetValue = if (isRewatch) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurface,
        animationSpec = colorSpec,
        label = "rewatchBlockText"
    )

    Column(
        modifier = modifier.animateContentSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedContent(
            targetState = isRewatch,
            transitionSpec = {
                (fadeIn(animationSpec = contentSpec) + scaleIn(initialScale = 0.92f, animationSpec = contentSpec))
                    .togetherWith(fadeOut(animationSpec = contentSpec) + scaleOut(targetScale = 0.92f, animationSpec = contentSpec))
            },
            label = "RewatchBlockTransition"
        ) { active ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleRewatch()
                    }
                    .semantics {
                        contentDescription = if (active) {
                            "Ще раз — додано до списку переглянути ще раз"
                        } else {
                            "Ще раз?"
                        }
                    },
                shape = RoundedCornerShape(14.dp),
                color = containerColor,
                border = BorderStroke(1.dp, borderColor),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (active) Icons.Rounded.Visibility else Icons.Rounded.Replay,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (active) "Ще раз" else "Ще раз?",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun TasteRatingButton(
    imageVector: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .semantics { contentDescription = label }
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun VibeTagPill(
    vibeTag: String,
    onClick: () -> Unit
) {
    val tagShape = RoundedCornerShape(6.dp)
    Surface(
        modifier = Modifier
            .heightIn(min = 24.dp)
            .clip(tagShape)
            .clickable(onClick = onClick),
        shape = tagShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = vibeTag,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
private fun WatchStatusToggleButton(
    isWatched: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val colorSpec = remember { tween<Color>(durationMillis = 200, easing = FastOutSlowInEasing) }
    val containerColor by animateColorAsState(
        targetValue = if (isWatched) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = colorSpec,
        label = "watchStatusContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isWatched) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = colorSpec,
        label = "watchStatusBorder"
    )
    val iconColor by animateColorAsState(
        targetValue = if (isWatched) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = colorSpec,
        label = "watchStatusIcon"
    )
    val textColor by animateColorAsState(
        targetValue = if (isWatched) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurface,
        animationSpec = colorSpec,
        label = "watchStatusText"
    )
    val label = if (isWatched) "Переглянуто" else "Дивитись"

    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 3.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AnimatedContent(
                targetState = isWatched,
                transitionSpec = {
                    fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                },
                label = "watchStatusIconTransition"
            ) { watched ->
                Icon(
                    imageVector = if (watched) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = label,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    letterSpacing = (-0.1).sp
                ),
                fontWeight = if (isWatched) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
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
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 3.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(4.dp))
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
                overflow = TextOverflow.Clip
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
