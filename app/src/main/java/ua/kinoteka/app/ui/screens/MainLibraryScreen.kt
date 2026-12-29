package ua.kinoteka.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import android.content.Intent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.AppUser
import ua.kinoteka.app.data.model.BuiltInTabs
import ua.kinoteka.app.data.model.FilmNotification
import ua.kinoteka.app.data.model.GeminiRecommendationItem
import ua.kinoteka.app.data.model.ResolvedExternalRecommendation
import ua.kinoteka.app.data.model.TmdbSearchResult
import ua.kinoteka.app.data.model.ViewMode
import ua.kinoteka.app.ui.components.ActionBannerModel
import ua.kinoteka.app.ui.components.ExternalRecommendationDashedCard
import ua.kinoteka.app.ui.components.FavoriteFlameAccent
import ua.kinoteka.app.ui.components.FavoriteFlameButton
import ua.kinoteka.app.ui.components.FilmListCard
import ua.kinoteka.app.ui.components.FilmListsBottomSheet
import ua.kinoteka.app.ui.components.FilmQuickPreviewSheet
import ua.kinoteka.app.ui.components.FilmShelfCard
import ua.kinoteka.app.ui.components.GeminiAssistantBottomSheet
import ua.kinoteka.app.ui.components.GeminiAssistantMode
import ua.kinoteka.app.ui.components.GeminiRecommendationsBottomSheet
import ua.kinoteka.app.ui.components.GridFastScrollBar
import ua.kinoteka.app.ui.components.ImdbRatingInline
import ua.kinoteka.app.ui.components.InlineFilterPanel
import ua.kinoteka.app.ui.components.InlineImdbCollectionCard
import ua.kinoteka.app.ui.components.KinotekaActionBannerHost
import ua.kinoteka.app.ui.components.KinotekaDynamicLogo
import ua.kinoteka.app.ui.components.LibraryGridStackCard
import ua.kinoteka.app.ui.components.LibraryListStackCard
import ua.kinoteka.app.ui.components.LibraryRecommendationSolidCard
import ua.kinoteka.app.ui.components.LibraryStackBottomSheet
import ua.kinoteka.app.ui.components.ListFastScrollBar
import ua.kinoteka.app.ui.components.PosterImage
import ua.kinoteka.app.ui.components.ReorderableTabRow
import ua.kinoteka.app.ui.components.ScrollToTopButton
import ua.kinoteka.app.ui.components.SpecialDisplayItem
import ua.kinoteka.app.ui.components.SpecialsStackedBarCard
import ua.kinoteka.app.ui.components.TabDeleteConfirmDialog
import ua.kinoteka.app.ui.components.VibeDiscoveryBottomSheet
import ua.kinoteka.app.ui.components.WhereToWatchBottomSheet
import ua.kinoteka.app.ui.components.isFilmShared
import ua.kinoteka.app.ui.theme.ImdbGold
import ua.kinoteka.app.ui.util.rememberAdaptiveWindowInfo
import ua.kinoteka.app.ui.util.rememberImeDismissal
import ua.kinoteka.app.ui.viewmodel.LibraryDisplayItem
import ua.kinoteka.app.ui.viewmodel.LibraryTab
import ua.kinoteka.app.ui.viewmodel.MainViewModel
import ua.kinoteka.app.util.Formatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MainLibraryScreen(
    viewModel: MainViewModel,
    onOpenFilmDetail: (filmIds: List<String>, index: Int, fromPreview: Boolean, scrollToThemedEpisodes: Boolean) -> Unit = { _, _, _, _ -> },
    onOpenNotificationFilm: (FilmNotification) -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenExternalFilm: (tmdbId: Int, mediaType: String, preselectedLists: List<String>) -> Unit,
    onOpenSearchTmdb: () -> Unit,
    onOpenSettings: () -> Unit,
    tabRowState: LazyListState = rememberLazyListState(),
    listStates: MutableMap<String, LazyListState> = remember { mutableStateMapOf() },
    gridStates: MutableMap<String, LazyGridState> = remember { mutableStateMapOf() },
    discoverListState: LazyListState = rememberLazyListState(),
    isDetailOverlayOpen: Boolean = false
) {
    val prefs by viewModel.preferences.collectAsState()
    val tabs by viewModel.orderedTabs.collectAsState()
    val selectedTabId by viewModel.selectedTabId.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val filterExpanded by viewModel.filterPanelExpanded.collectAsState()
    val filterState by viewModel.filterState.collectAsState()
    val facets by viewModel.libraryFacets.collectAsState()
    val allFilms by viewModel.allFilms.collectAsState()
    val authState by viewModel.authState.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val films by viewModel.filteredFilms.collectAsState()
    val customLists by viewModel.orderedCustomLists.collectAsState()
    val otherUsers by viewModel.otherRegisteredUsers.collectAsState()
    val peerLibraryIndex by viewModel.peerLibraryIndex.collectAsState()
    val sharedListFilmIds by viewModel.sharedListFilmIds.collectAsState()
    val notifications by viewModel.notifications.collectAsState()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsState()
    val inlineImdbState by viewModel.inlineImdbState.collectAsState()
    val inlineImdbResults by viewModel.inlineImdbResults.collectAsState()
    val filteredImdbCollections by viewModel.filteredImdbCollections.collectAsState()
    val libraryIds by viewModel.allFilmIds.collectAsState()
    val collectionDetailsMap by viewModel.collectionDetailsMap.collectAsState()
    val loadingCollectionIds by viewModel.loadingCollectionIds.collectAsState()
    val addingCollectionIds by viewModel.addingCollectionIds.collectAsState()
    val discoverState by viewModel.discoverState.collectAsState()
    val discoverResults by viewModel.discoverResults.collectAsState()
    val hasGeminiKey by viewModel.hasGeminiKey.collectAsState()
    val watchedCount by viewModel.watchedCount.collectAsState()
    val geminiAssistantState by viewModel.geminiAssistantState.collectAsState()
    val recommendationsState by viewModel.recommendationsState.collectAsState()
    val plotSearchState by viewModel.plotSearchState.collectAsState()

    // Silent OTA update check once per app session when main screen opens
    LaunchedEffect(Unit) {
        viewModel.checkForOtaUpdateSilentlyOnce()
    }

    val context = LocalContext.current
    val windowInfo = rememberAdaptiveWindowInfo()
    val isWideListGrid = windowInfo.widthClass.isAtLeastMedium
    val usesGridLayout = prefs.viewMode != ViewMode.LIST || isWideListGrid
    val isTvPaired = prefs.isTvSyncEnabled && prefs.pairedTvDeviceId.isNotBlank()
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val dismissIme = rememberImeDismissal()
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isImeVisible = WindowInsets.isImeVisible
    val searchFocusRequester = remember { FocusRequester() }
    var isSearchFocused by remember { mutableStateOf(false) }
    var isSearchBarVisible by remember { mutableStateOf(true) }

    // Navigation callbacks: dismiss the IME and clear text-field focus before leaving the library
    // (including the in-composition detail overlay, where MainLibraryScreen stays mounted).
    val onOpenFilmDetailWrapped: (List<String>, Int, Boolean, Boolean) -> Unit = { filmIds, index, fromPreview, scrollToThemed ->
        dismissIme.dismiss()
        onOpenFilmDetail(filmIds, index, fromPreview, scrollToThemed)
    }
    val onOpenNotificationFilmWrapped: (FilmNotification) -> Unit = { notif ->
        dismissIme.dismiss()
        onOpenNotificationFilm(notif)
    }
    val onOpenExternalFilmWrapped: (Int, String, List<String>) -> Unit = { tmdbId, mediaType, preselectedLists ->
        dismissIme.dismiss()
        onOpenExternalFilm(tmdbId, mediaType, preselectedLists)
    }
    val onOpenSearchTmdbWrapped: () -> Unit = {
        dismissIme.dismiss()
        onOpenSearchTmdb()
    }
    val onOpenSettingsWrapped: () -> Unit = {
        dismissIme.dismiss()
        onOpenSettings()
    }

    // Step-by-step Back navigation hierarchy before ever closing the app:
    // 1. IME visible -> system dismisses keyboard first (enabled = false while IME visible).
    // 2. Search focused (IME hidden) -> clear focus.
    // 3. Search query active -> clear query & plot search and return to active library tab.
    BackHandler(enabled = !isImeVisible && (isSearchFocused || searchQuery.isNotEmpty())) {
        when {
            isSearchFocused -> {
                dismissIme.dismiss()
                isSearchFocused = false
            }
            searchQuery.isNotEmpty() -> {
                viewModel.updateSearchQuery("")
                viewModel.clearPlotSearch()
            }
        }
    }

    // Clear search focus on ON_STOP so returning from background never pops up the keyboard unexpectedly
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && isSearchFocused) {
                dismissIme.dismiss()
                isSearchFocused = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Auto-trigger Plot Search once when a descriptive query (>= 22 chars) returns 0 local + TMDB matches
    var autoTriggeredPlotQuery by remember { mutableStateOf("") }
    val searchWordCount = remember(searchQuery) {
        searchQuery.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    LaunchedEffect(searchQuery, inlineImdbState.isLoading, inlineImdbState.query, films.size, inlineImdbResults.size, hasGeminiKey) {
        val q = searchQuery.trim()
        if (q.length < 22) {
            autoTriggeredPlotQuery = ""
            return@LaunchedEffect
        }
        if (hasGeminiKey &&
            !inlineImdbState.isLoading &&
            inlineImdbState.query == q &&
            films.isEmpty() &&
            inlineImdbResults.isEmpty() &&
            autoTriggeredPlotQuery != q
        ) {
            autoTriggeredPlotQuery = q
            viewModel.runPlotSearch(q)
        }
    }

    val expandedLibraryStacks = remember { mutableStateMapOf<Int, Boolean>() }
    val expandedImdbCollections = remember { mutableStateMapOf<Int, Boolean>() }
    var activeGridStackSheet by remember { mutableStateOf<LibraryDisplayItem.Stack?>(null) }

    val isCustomTab = !BuiltInTabs.isBuiltIn(selectedTabId)
    val watchedInCurrentCustomTab = remember(films, isCustomTab) {
        if (isCustomTab) films.count { it.isWatched } else 0
    }

    var activeBanner by remember { mutableStateOf<ActionBannerModel?>(null) }
    var listsSheetFilmId by remember { mutableStateOf<String?>(null) }
    var whereToWatchFilm by remember { mutableStateOf<FilmEntity?>(null) }
    var lastDeletedScrollAnchor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val scope = rememberCoroutineScope()

    // tabRowState, listStates, gridStates & discoverListState are hoisted above detail overlay
    // so all scroll positions stay intact when opening/closing FilmDetailPagerScreen.

    // Reset viewport cleanly to index 0 ONLY on user-initiated sort or filter changes so
    // LazyListState/LazyGridState key-anchoring never yanks the screen to the bottom when
    // toggling e.g. IMDb ↓ -> IMDb ↑. Never keyed on film mutations, watched toggles, or detail open/close.
    var previousSortFilterKey by remember { mutableStateOf<List<Any?>?>(null) }
    val currentSortFilterKey = remember(
        selectedTabId,
        filterState.sortField,
        filterState.sortDirection,
        filterState.onlyFavorites,
        filterState.selectedCategories,
        filterState.selectedGenres,
        filterState.excludedGenres,
        filterState.selectedCountry,
        filterState.excludedCountries,
        filterState.selectedYears,
        filterState.excludedYears,
        filterState.minImdb,
        filterState.notInLibraryMode
    ) {
        listOf(
            selectedTabId,
            filterState.sortField,
            filterState.sortDirection,
            filterState.onlyFavorites,
            filterState.selectedCategories,
            filterState.selectedGenres,
            filterState.excludedGenres,
            filterState.selectedCountry,
            filterState.excludedCountries,
            filterState.selectedYears,
            filterState.excludedYears,
            filterState.minImdb,
            filterState.notInLibraryMode
        )
    }
    LaunchedEffect(currentSortFilterKey) {
        val prev = previousSortFilterKey
        previousSortFilterKey = currentSortFilterKey
        if (prev == null) return@LaunchedEffect
        val sortOrFilterChanged = prev.drop(1) != currentSortFilterKey.drop(1)
        if (!sortOrFilterChanged) return@LaunchedEffect

        listStates[selectedTabId]?.scrollToItem(0)
        gridStates[selectedTabId]?.scrollToItem(0)
        discoverListState.scrollToItem(0)
        // Re-assert top position on the next frame after recomputed sorted items lay out
        // so Compose's anchored-item tracking cannot jump to the moved item at the bottom.
        androidx.compose.runtime.withFrameNanos {}
        listStates[selectedTabId]?.scrollToItem(0)
        gridStates[selectedTabId]?.scrollToItem(0)
        discoverListState.scrollToItem(0)
    }

    // Synchronized HorizontalPager across all folders
    val initialPage = remember(tabs.isEmpty()) {
        tabs.indexOfFirst { it.id == selectedTabId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { tabs.size }
    )
    var programmaticTargetTabId by remember { mutableStateOf<String?>(null) }
    var isDraggingTab by remember { mutableStateOf(false) }
    var isEditMode by remember { mutableStateOf(false) }
    var pendingEditTabId by remember { mutableStateOf<String?>(null) }
    var selectedFilmIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val latestTabs by rememberUpdatedState(tabs)
    val latestSelectedTabId by rememberUpdatedState(selectedTabId)

    fun exitEditMode() {
        isEditMode = false
        selectedFilmIds = emptySet()
    }

    fun toggleFilmSelection(filmId: String) {
        selectedFilmIds = if (selectedFilmIds.contains(filmId)) {
            selectedFilmIds - filmId
        } else {
            selectedFilmIds + filmId
        }
    }

    BackHandler(enabled = isEditMode) {
        exitEditMode()
    }

    // Single source of truth for active tab pill highlight:
    // During programmatic tab switches, lock highlight immediately to programmaticTargetTabId
    // so intermediate pages never flash during HorizontalPager.animateScrollToPage.
    val activeTabIdForHighlight by remember(tabs, pagerState) {
        derivedStateOf {
            val programmatic = programmaticTargetTabId
            if (programmatic != null && tabs.any { it.id == programmatic }) {
                return@derivedStateOf programmatic
            }
            val targetIdx = pagerState.targetPage.takeIf { it in tabs.indices }
                ?: pagerState.currentPage.takeIf { it in tabs.indices }
                ?: 0
            tabs.getOrNull(targetIdx)?.id ?: latestSelectedTabId
        }
    }

    fun scrollToTabById(tabId: String) {
        if (isEditMode && tabId != selectedTabId) {
            exitEditMode()
        }
        viewModel.selectTab(tabId)
        val idx = tabs.indexOfFirst { it.id == tabId }
        if (idx >= 0 && idx != pagerState.currentPage) {
            programmaticTargetTabId = tabId
            scope.launch {
                try {
                    pagerState.animateScrollToPage(
                        page = idx,
                        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                    )
                } finally {
                    if (programmaticTargetTabId == tabId) {
                        programmaticTargetTabId = null
                    }
                }
            }
        }
    }

    // Two-way sync: User swipe -> ViewModel selectedTabId
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                if (programmaticTargetTabId == null && !isDraggingTab) {
                    val tab = latestTabs.getOrNull(page)
                    if (tab != null && tab.id != latestSelectedTabId) {
                        viewModel.selectTab(tab.id)
                    }
                }
            }
    }

    val tabIdsKey = remember(tabs) { tabs.map { it.id } }

    // Two-way sync: External selectedTabId / tab structure changes (created, renamed, deleted, reordered) -> Pager
    LaunchedEffect(selectedTabId, tabIdsKey, isDraggingTab) {
        if (latestTabs.isEmpty() || isDraggingTab) return@LaunchedEffect
        val targetIdx = latestTabs.indexOfFirst { it.id == selectedTabId }
        if (targetIdx < 0) {
            val fallbackTab = latestTabs.first()
            programmaticTargetTabId = fallbackTab.id
            viewModel.selectTab(fallbackTab.id)
            try {
                pagerState.scrollToPage(0)
            } finally {
                if (programmaticTargetTabId == fallbackTab.id) {
                    programmaticTargetTabId = null
                }
            }
            return@LaunchedEffect
        }
        if (targetIdx != pagerState.currentPage && !pagerState.isScrollInProgress) {
            programmaticTargetTabId = selectedTabId
            try {
                pagerState.animateScrollToPage(
                    page = targetIdx,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                )
            } finally {
                if (programmaticTargetTabId == selectedTabId) {
                    programmaticTargetTabId = null
                }
            }
        }
    }

    val activeListState = listStates.getOrPut(selectedTabId) { LazyListState() }
    val activeGridState = gridStates.getOrPut(selectedTabId) { LazyGridState() }

    val showScrollToTop by remember(usesGridLayout, activeListState, activeGridState) {
        derivedStateOf {
            if (!usesGridLayout) {
                activeListState.firstVisibleItemIndex >= 5
            } else {
                activeGridState.firstVisibleItemIndex >= 5
            }
        }
    }

    var notificationsPopupOpen by remember { mutableStateOf(false) }
    val notificationsTransitionState = remember { MutableTransitionState(false) }.apply {
        targetState = notificationsPopupOpen
    }
    var activeNotifMenuId by remember { mutableStateOf<String?>(null) }
    var newlyThankedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun closeNotificationsPopover() {
        activeNotifMenuId = null
        notificationsPopupOpen = false
    }
    var showQuickCreateListDialog by remember { mutableStateOf(false) }
    var showGeminiAssistantSheet by remember { mutableStateOf(false) }
    var geminiAssistantInitialMode by remember { mutableStateOf<GeminiAssistantMode?>(null) }
    var geminiFillTargetTabId by remember { mutableStateOf<String?>(null) }
    var geminiAutoSortOnlyWatchlist by remember { mutableStateOf(false) }
    var showGeminiRecommendationsSheet by remember { mutableStateOf(false) }
    var activeVibeDiscoveryTag by remember { mutableStateOf<String?>(null) }
    var showGeminiKeyRequiredDialog by remember { mutableStateOf(false) }
    var shareTargetTab by remember { mutableStateOf<LibraryTab?>(null) }
    var renameTargetTab by remember { mutableStateOf<LibraryTab?>(null) }
    var configureTargetTab by remember { mutableStateOf<LibraryTab?>(null) }
    var showBatchMoveDialog by remember { mutableStateOf(false) }
    var deleteTargetTab by remember { mutableStateOf<LibraryTab?>(null) }
    var showRefreshListConfirm by remember { mutableStateOf(false) }
    var quickPreviewFilmId by remember { mutableStateOf<String?>(null) }
    var anyFilterDropdownOpen by remember { mutableStateOf(false) }
    var filterScrollCollapsePx by remember { mutableFloatStateOf(0f) }
    var filterInteractionToken by remember { mutableIntStateOf(0) }
    val filterCollapseThresholdPx = with(density) { 180.dp.toPx() }
    val latestFilterExpanded by rememberUpdatedState(filterExpanded)
    val latestAnyFilterDropdownOpen by rememberUpdatedState(anyFilterDropdownOpen)

    LaunchedEffect(filterExpanded, filterInteractionToken) {
        filterScrollCollapsePx = 0f
    }

    // Auto-collapse filter panel when user scrolls list/grid down >= 2 items (unless a filter dropdown is open)
    LaunchedEffect(activeListState, activeGridState, filterExpanded, anyFilterDropdownOpen, usesGridLayout, filterInteractionToken) {
        if (!filterExpanded || anyFilterDropdownOpen) return@LaunchedEffect
        val startIdx = if (!usesGridLayout) {
            activeListState.firstVisibleItemIndex
        } else {
            activeGridState.firstVisibleItemIndex
        }
        snapshotFlow {
            if (!usesGridLayout) activeListState.firstVisibleItemIndex
            else activeGridState.firstVisibleItemIndex
        }
            .distinctUntilChanged()
            .collect { idx ->
                if (latestFilterExpanded && !latestAnyFilterDropdownOpen && idx >= maxOf(2, startIdx + 2)) {
                    filterScrollCollapsePx = 0f
                    viewModel.setFilterPanelExpanded(false)
                }
            }
    }

    // Smart guard: never collapse search bar while focused, non-empty, or filter active (hidden during multi-select edit mode)
    val lockSearchBarVisible by rememberUpdatedState(
        isSearchFocused || searchQuery.isNotBlank() || filterState.hasActiveFilters || filterExpanded
    )
    val effectiveSearchBarVisible = !isEditMode && (isSearchBarVisible || lockSearchBarVisible)

    // Switching folder tabs always reveals the Search & Filter bar smoothly, exits edit mode (unless entering via tab menu), and clears stale banner
    LaunchedEffect(selectedTabId) {
        isSearchBarVisible = true
        activeBanner = null
        if (pendingEditTabId == selectedTabId) {
            pendingEditTabId = null
            isEditMode = true
            selectedFilmIds = emptySet()
        } else {
            exitEditMode()
        }
    }

    val searchBarNestedScroll = remember(filterCollapseThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (latestFilterExpanded && !latestAnyFilterDropdownOpen) {
                    if (dy < 0f) {
                        filterScrollCollapsePx += (-dy)
                        if (filterScrollCollapsePx >= filterCollapseThresholdPx) {
                            filterScrollCollapsePx = 0f
                            viewModel.setFilterPanelExpanded(false)
                        }
                    } else if (dy > 0f) {
                        filterScrollCollapsePx = (filterScrollCollapsePx - dy).coerceAtLeast(0f)
                        if (!latestFilterExpanded && !latestAnyFilterDropdownOpen) {
                            viewModel.setFilterPanelExpanded(true)
                        }
                    }
                } else {
                    filterScrollCollapsePx = 0f
                }

                if (dy < -12f && !lockSearchBarVisible) {
                    isSearchBarVisible = false
                } else if (dy > 10f) {
                    isSearchBarVisible = true
                }
                return Offset.Zero
            }
        }
    }

    val headerSurfaceColor = lerp(
        MaterialTheme.colorScheme.surfaceContainer,
        MaterialTheme.colorScheme.primary,
        0.04f
    )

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
        containerColor = Color.Transparent,
        floatingActionButton = {
            ScrollToTopButton(
                visible = showScrollToTop,
                onClick = {
                    isSearchBarVisible = true
                    scope.launch {
                        if (!usesGridLayout) {
                            activeListState.animateScrollToItem(0)
                        } else {
                            activeGridState.animateScrollToItem(0)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (windowInfo.useNavigationRail && tabs.isNotEmpty()) {
                NavigationRail(
                    containerColor = headerSurfaceColor,
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        tabs.forEach { tab ->
                            val isSelected = tab.id == activeTabIdForHighlight
                            val tabIcon = when {
                                tab.id == BuiltInTabs.WATCHLIST_ID -> Icons.Rounded.Home
                                tab.id == BuiltInTabs.WATCHED_ID -> Icons.Rounded.Visibility
                                tab.isShared -> Icons.Rounded.Group
                                else -> Icons.Rounded.Folder
                            }
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { scrollToTabById(tab.id) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon,
                                        contentDescription = tab.title,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "${tab.title} (${tab.count})",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                alwaysShowLabel = true
                            )
                        }
                        NavigationRailItem(
                            selected = false,
                            onClick = { showQuickCreateListDialog = true },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Новий список",
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "Створити",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            alwaysShowLabel = true
                        )
                    }
                }
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
            // Distinct Tonal Header Block
            Surface(
                color = headerSurfaceColor,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    // Smoothly morph between standard TopAppBar and contextual Multi-Select Edit Bar
                    AnimatedContent(
                        targetState = isEditMode,
                        transitionSpec = {
                            (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 4 })
                                .togetherWith(
                                    fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                                        slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { -it / 4 }
                                )
                        },
                        label = "headerEditModeMorph"
                    ) { editing ->
                        if (editing) {
                            val activeTab = tabs.firstOrNull { it.id == selectedTabId }
                            val currentTabFilmIds = remember(films) { films.map { it.id }.toSet() }
                            val selectedFilms = remember(films, selectedFilmIds) {
                                films.filter { selectedFilmIds.contains(it.id) }.distinctBy { it.id }
                            }
                            val allSelected = currentTabFilmIds.isNotEmpty() &&
                                currentTabFilmIds.all { selectedFilmIds.contains(it) }
                            val selectedCount = selectedFilms.size
                            val allSelectedWatched = selectedFilms.isNotEmpty() && selectedFilms.all { it.isWatched }

                            TopAppBar(
                                navigationIcon = {
                                    IconButton(onClick = { exitEditMode() }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Готово"
                                        )
                                    }
                                },
                                 title = {
                                     AnimatedContent(
                                         targetState = selectedCount,
                                         transitionSpec = {
                                             fadeIn(tween(160)) togetherWith fadeOut(tween(120))
                                         },
                                         label = "editSelectedCount"
                                     ) { cnt ->
                                         Text(
                                             text = "Вибрано: $cnt",
                                             style = MaterialTheme.typography.titleMedium,
                                             fontWeight = FontWeight.SemiBold,
                                             maxLines = 1,
                                             softWrap = false,
                                             overflow = TextOverflow.Ellipsis
                                         )
                                     }
                                 },
                                 windowInsets = WindowInsets(0, 0, 0, 0),
                                 colors = TopAppBarDefaults.topAppBarColors(
                                     containerColor = Color.Transparent,
                                     scrolledContainerColor = Color.Transparent
                                 ),
                                  actions = {
                                      var showEditOverflowMenu by remember { mutableStateOf(false) }
                                      Row(
                                          horizontalArrangement = Arrangement.spacedBy((-4).dp),
                                          verticalAlignment = Alignment.CenterVertically
                                      ) {
                                          if (selectedCount == 0) {
                                              if (activeTab != null) {
                                                  IconButton(onClick = { renameTargetTab = activeTab }) {
                                                      Icon(
                                                          imageVector = Icons.Rounded.Edit,
                                                          contentDescription = "Перейменувати",
                                                          tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                      )
                                                  }
                                              }
                                              IconButton(
                                                  onClick = {
                                                      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                      selectedFilmIds = if (allSelected) emptySet() else currentTabFilmIds
                                                  }
                                              ) {
                                                  Icon(
                                                      imageVector = Icons.Rounded.SelectAll,
                                                      contentDescription = if (allSelected) "Зняти виділення" else "Вибрати всі",
                                                      tint = if (allSelected) MaterialTheme.colorScheme.primary
                                                      else MaterialTheme.colorScheme.onSurfaceVariant
                                                  )
                                              }
                                          } else {
                                              IconButton(
                                                  onClick = {
                                                      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                      val targetWatched = !allSelectedWatched
                                                      viewModel.setFilmsWatchedBatch(selectedFilms, targetWatched)
                                                      activeBanner = ActionBannerModel.Info(
                                                          if (targetWatched) "Позначено переглянутими: ${selectedFilms.size}"
                                                          else "Позначено непереглянутими: ${selectedFilms.size}"
                                                      )
                                                      exitEditMode()
                                                  }
                                              ) {
                                                  Icon(
                                                      imageVector = if (allSelectedWatched) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                      contentDescription = if (allSelectedWatched) "Позначити непереглянутими" else "Позначити переглянутими",
                                                      tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                  )
                                              }
                                              IconButton(
                                                  onClick = {
                                                      if (selectedFilms.isNotEmpty()) {
                                                          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                          val savedIndex = if (!usesGridLayout) {
                                                              activeListState.firstVisibleItemIndex
                                                          } else {
                                                              activeGridState.firstVisibleItemIndex
                                                          }
                                                          val savedOffset = if (!usesGridLayout) {
                                                              activeListState.firstVisibleItemScrollOffset
                                                          } else {
                                                              activeGridState.firstVisibleItemScrollOffset
                                                          }
                                                          lastDeletedScrollAnchor = savedIndex to savedOffset
                                                          viewModel.deleteFilms(selectedFilms)
                                                          exitEditMode()
                                                          activeBanner = ActionBannerModel.Deleted(selectedFilms)
                                                      }
                                                  }
                                              ) {
                                                  Icon(
                                                      imageVector = Icons.Rounded.DeleteOutline,
                                                      contentDescription = "Видалити",
                                                      tint = MaterialTheme.colorScheme.error
                                                  )
                                              }
                                              Box {
                                                  IconButton(onClick = { showEditOverflowMenu = true }) {
                                                      Icon(
                                                          imageVector = Icons.Rounded.MoreVert,
                                                          contentDescription = "Більше дій",
                                                          tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                      )
                                                  }
                                                  DropdownMenu(
                                                      expanded = showEditOverflowMenu,
                                                      onDismissRequest = { showEditOverflowMenu = false }
                                                  ) {
                                                      if (activeTab != null) {
                                                          DropdownMenuItem(
                                                              text = { Text("Перейменувати") },
                                                              leadingIcon = {
                                                                  Icon(
                                                                      imageVector = Icons.Rounded.Edit,
                                                                      contentDescription = null
                                                                  )
                                                              },
                                                              onClick = {
                                                                  showEditOverflowMenu = false
                                                                  renameTargetTab = activeTab
                                                              }
                                                          )
                                                      }
                                                      if (customLists.isNotEmpty()) {
                                                          DropdownMenuItem(
                                                              text = { Text("Додати у список") },
                                                              leadingIcon = {
                                                                  Icon(
                                                                      imageVector = Icons.AutoMirrored.Rounded.DriveFileMove,
                                                                      contentDescription = null
                                                                  )
                                                              },
                                                              onClick = {
                                                                  showEditOverflowMenu = false
                                                                  showBatchMoveDialog = true
                                                              }
                                                          )
                                                      }
                                                      DropdownMenuItem(
                                                          text = { Text(if (allSelected) "Зняти виділення" else "Вибрати всі") },
                                                          leadingIcon = {
                                                              Icon(
                                                                  imageVector = Icons.Rounded.SelectAll,
                                                                  contentDescription = null
                                                              )
                                                          },
                                                          onClick = {
                                                              showEditOverflowMenu = false
                                                              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                              selectedFilmIds = if (allSelected) emptySet() else currentTabFilmIds
                                                          }
                                                      )
                                                  }
                                              }
                                          }
                                      }
                                  }
                            )
                        } else {
                            TopAppBar(
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        KinotekaDynamicLogo(size = 26.dp)
                                        Text(
                                            text = "Кінотека",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                },
                                windowInsets = WindowInsets(0, 0, 0, 0),
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent,
                                    scrolledContainerColor = Color.Transparent
                                ),
                                actions = {
                                    // Unified top-right action icon tint across Bell, Grid/List, and Settings
                                    val topBarActionTint = MaterialTheme.colorScheme.onSurfaceVariant

                                    // Notifications Bell directly to the LEFT of View Mode toggle
                                    val bellBounce = remember { Animatable(1f) }
                                    val bellContainerColor by animateColorAsState(
                                        targetValue = if (notificationsPopupOpen) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        } else {
                                            Color.Transparent
                                        },
                                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                                        label = "bellContainerColor"
                                    )
                                    val bellIconTint by animateColorAsState(
                                        targetValue = if (notificationsPopupOpen) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            topBarActionTint
                                        },
                                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                                        label = "bellIconTint"
                                    )
                                    IconButton(
                                        onClick = {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            notificationsPopupOpen = !notificationsPopupOpen
                                            scope.launch {
                                                bellBounce.snapTo(0.92f)
                                                bellBounce.animateTo(
                                                    targetValue = 1f,
                                                    animationSpec = spring(
                                                        dampingRatio = 0.55f,
                                                        stiffness = 500f
                                                    )
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .graphicsLayer {
                                                scaleX = bellBounce.value
                                                scaleY = bellBounce.value
                                            }
                                            .clip(CircleShape)
                                            .background(bellContainerColor)
                                    ) {
                                        Box {
                                            AnimatedContent(
                                                targetState = notificationsPopupOpen,
                                                transitionSpec = {
                                                    fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                                                },
                                                label = "bellIconCrossfade"
                                            ) { isOpen ->
                                                Icon(
                                                    imageVector = if (isOpen) {
                                                        Icons.Rounded.Notifications
                                                    } else {
                                                        Icons.Outlined.Notifications
                                                    },
                                                    contentDescription = "Сповіщення",
                                                    tint = bellIconTint
                                                )
                                            }
                                            if (unreadCount > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.error)
                                                )
                                            }
                                        }
                                    }

                                    // Rounded GridView / List toggle with clean crossfade
                                    IconButton(onClick = { viewModel.toggleViewMode() }) {
                                        AnimatedContent(
                                            targetState = prefs.viewMode,
                                            transitionSpec = {
                                                fadeIn(tween(180)) togetherWith fadeOut(tween(150))
                                            },
                                            label = "viewModeIcon"
                                        ) { mode ->
                                            Icon(
                                                imageVector = if (mode == ViewMode.LIST) {
                                                    Icons.Rounded.GridView
                                                } else {
                                                    Icons.AutoMirrored.Rounded.FormatListBulleted
                                                },
                                                contentDescription = if (mode == ViewMode.LIST) "Полиця" else "Список",
                                                tint = topBarActionTint
                                            )
                                        }
                                    }

                                    // Direct Settings gear button
                                    IconButton(onClick = onOpenSettings) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = "Налаштування",
                                            tint = topBarActionTint
                                        )
                                    }
                                }
                            )
                        }
                    }

                    // Collapsible Unified Search & Filter Row (hides on scroll down, reveals on scroll up / tab switch)
                    AnimatedVisibility(
                        visible = effectiveSearchBarVisible,
                        enter = expandVertically(
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                            expandFrom = Alignment.Top
                        ) + fadeIn(tween(200, easing = FastOutSlowInEasing)),
                        exit = shrinkVertically(
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                            shrinkTowards = Alignment.Top
                        ) + fadeOut(tween(180, easing = FastOutSlowInEasing))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    text = "Пошук у бібліотеці та IMDb...",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            BasicTextField(
                                                value = searchQuery,
                                                onValueChange = viewModel::updateSearchQuery,
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                    color = MaterialTheme.colorScheme.onSurface
                                                ),
                                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .focusRequester(searchFocusRequester)
                                                    .onFocusChanged { isSearchFocused = it.isFocused }
                                            )
                                        }
                                        AnimatedContent(
                                            targetState = searchQuery.isNotEmpty(),
                                            transitionSpec = {
                                                fadeIn(tween(160, easing = FastOutSlowInEasing)) togetherWith
                                                    fadeOut(tween(130, easing = FastOutSlowInEasing))
                                            },
                                            label = "searchTrailingAction"
                                        ) { hasQuery ->
                                            if (hasQuery) {
                                                IconButton(
                                                    onClick = { viewModel.updateSearchQuery("") },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Очистити пошук",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            } else if (prefs.showGeminiTabButton) {
                                                IconButton(
                                                    onClick = {
                                                        focusManager.clearFocus()
                                                        keyboardController?.hide()
                                                         if (!hasGeminiKey) {
                                                             showGeminiKeyRequiredDialog = true
                                                         } else {
                                                             showGeminiRecommendationsSheet = true
                                                         }
                                                    },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AutoAwesome,
                                                        contentDescription = "Рекомендації",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                            } else {
                                                Spacer(Modifier.size(0.dp))
                                            }
                                        }
                                    }
                                }

                                val filterBtnShape = RoundedCornerShape(12.dp)
                                val filterActive = filterExpanded || filterState.hasActiveFilters
                                val filterBg by animateColorAsState(
                                    targetValue = if (filterActive) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLowest,
                                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                                    label = "filterBtnBg"
                                )
                                val filterBorder by animateColorAsState(
                                    targetValue = if (filterActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                                    label = "filterBtnBorder"
                                )
                                val filterIconTint by animateColorAsState(
                                    targetValue = if (filterActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                                    label = "filterBtnTint"
                                )
                                Surface(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(filterBtnShape)
                                        .clickable { viewModel.toggleFilterPanel() },
                                    shape = filterBtnShape,
                                    color = filterBg,
                                    border = BorderStroke(1.dp, filterBorder)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = "Фільтри",
                                            tint = filterIconTint
                                        )
                                        if (filterState.hasActiveFilters) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = filterState.activeFilterCount.coerceAtMost(9).let {
                                                        if (filterState.activeFilterCount > 9) "9+" else it.toString()
                                                    },
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 9.sp,
                                                        lineHeight = 9.sp
                                                    ),
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            InlineFilterPanel(
                                visible = filterExpanded,
                                filterState = filterState,
                                facets = facets,
                                onSortSelected = viewModel::selectSortField,
                                onToggleOnlyFavorites = viewModel::toggleOnlyFavorites,
                                onToggleOnlyLiked = viewModel::toggleOnlyLiked,
                                onCategoryToggle = viewModel::toggleCategory,
                                onGenreSelected = viewModel::setGenreFilter,
                                onToggleExcludedGenre = viewModel::toggleExcludedGenre,
                                onCountrySelected = viewModel::setCountryFilter,
                                onToggleExcludedCountry = viewModel::toggleExcludedCountry,
                                onYearSelected = viewModel::setYearFilter,
                                onToggleExcludedYear = viewModel::toggleExcludedYear,
                                onMinImdbSelected = viewModel::setMinImdbFilter,
                                onToggleNotInLibrary = viewModel::toggleNotInLibraryMode,
                                onResetFilters = viewModel::resetFilters,
                                onAnyDropdownOpenChanged = { anyFilterDropdownOpen = it },
                                onFilterInteraction = {
                                    filterScrollCollapsePx = 0f
                                    filterInteractionToken++
                                }
                            )
                        }
                    }

                    // Horizontal Tabs (hidden on wide landscape tablets where NavigationRail displays tabs on the left)
                    if (!windowInfo.useNavigationRail) {
                    ReorderableTabRow(
                        tabs = tabs,
                        selectedTabId = activeTabIdForHighlight,
                        headerSurfaceColor = headerSurfaceColor,
                        rowState = tabRowState,
                        onTabSelected = ::scrollToTabById,
                        onMoveTab = viewModel::reorderAllTabs,
                        onTabDragStart = {
                            isDraggingTab = true
                        },
                        onTabDragEnd = { draggedTabId, finalIndex, didReorder ->
                            if (didReorder) {
                                viewModel.commitTabOrder()
                                val syncTargetId = latestSelectedTabId
                                val syncIdx = if (draggedTabId == syncTargetId && finalIndex >= 0) {
                                    finalIndex
                                } else {
                                    latestTabs.indexOfFirst { it.id == syncTargetId }
                                }
                                if (syncIdx >= 0 && syncIdx != pagerState.currentPage) {
                                    programmaticTargetTabId = syncTargetId
                                    scope.launch {
                                        try {
                                            pagerState.scrollToPage(syncIdx)
                                        } finally {
                                            if (programmaticTargetTabId == syncTargetId) {
                                                programmaticTargetTabId = null
                                            }
                                            isDraggingTab = false
                                        }
                                    }
                                } else {
                                    isDraggingTab = false
                                }
                            } else {
                                isDraggingTab = false
                            }
                        },
                        onTabDragCancel = { didReorder ->
                            viewModel.cancelTabDrag(didReorder)
                            isDraggingTab = false
                        },
                        onSetMainTab = { tab ->
                            viewModel.setMainTab(tab.id)
                            activeBanner = ActionBannerModel.Info("Головна вкладка: «${tab.title}»")
                        },
                        onConfigureTab = { tab ->
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            closeNotificationsPopover()
                            configureTargetTab = tab
                        },
                        onShareCustomTab = { tab -> shareTargetTab = tab },
                        onDeleteTab = { tab -> deleteTargetTab = tab },
                        onAddTabClick = { showQuickCreateListDialog = true },
                        showGeminiActionsInMenu = prefs.showGeminiTabButton,
                        onGeminiFillTab = { tab ->
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            if (!hasGeminiKey) {
                                showGeminiKeyRequiredDialog = true
                            } else {
                                viewModel.resetGeminiAssistantState()
                                geminiFillTargetTabId = tab.id
                                geminiAutoSortOnlyWatchlist = false
                                geminiAssistantInitialMode = GeminiAssistantMode.FILL_LIST
                                showGeminiAssistantSheet = true
                            }
                        },
                        onGeminiAutoSortWatchlist = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            if (!hasGeminiKey) {
                                showGeminiKeyRequiredDialog = true
                            } else {
                                viewModel.resetGeminiAssistantState()
                                geminiFillTargetTabId = BuiltInTabs.WATCHLIST_ID
                                geminiAutoSortOnlyWatchlist = true
                                geminiAssistantInitialMode = GeminiAssistantMode.AUTO_SORT
                                showGeminiAssistantSheet = true
                            }
                        }
                    )
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    )
                }
            }

            // Plot Description Search («✨ Знайти за сюжетом») — shown for >= 3-word queries, 0 tokens for 1–2 word searches
            AnimatedVisibility(visible = searchWordCount >= 3 && hasGeminiKey && !isEditMode) {
                val personalById = remember(allFilms) { allFilms.filter { it.isPersonal }.associateBy { it.id } }
                val targetListsForPlot = if (isCustomTab) listOf(selectedTabId) else emptyList()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val pillShape = RoundedCornerShape(12.dp)
                        Surface(
                            shape = pillShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .clip(pillShape)
                                .clickable(enabled = !plotSearchState.isLoading) {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    viewModel.runPlotSearch(searchQuery)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (plotSearchState.isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = if (plotSearchState.isLoading) "Шукаємо за сюжетом..." else "Знайти за сюжетом",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        if (plotSearchState.results.isNotEmpty() || plotSearchState.error != null) {
                            TextButton(
                                onClick = { viewModel.clearPlotSearch() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Сховати", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    plotSearchState.error?.let { errText ->
                        Text(
                            text = errText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (plotSearchState.results.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            plotSearchState.results.forEach { resolved ->
                                val savedFilm = resolved.libraryFilmId?.let { personalById[it] }
                                    ?: resolved.tmdbResult?.compositeId?.let { personalById[it] }
                                if (savedFilm != null) {
                                    LibraryRecommendationSolidCard(
                                        film = savedFilm,
                                        reason = resolved.match.matchReason,
                                        onClick = { onOpenFilmDetailWrapped(listOf(savedFilm.id), 0, false, savedFilm.mediaType.equals("tv", ignoreCase = true) && savedFilm.themedEpisodesJson != "[]") },
                                        onToggleFavorite = { viewModel.toggleFavorite(savedFilm.id) },
                                        onToggleWatched = { handleToggleWatched(savedFilm) }
                                    )
                                } else if (resolved.tmdbResult != null) {
                                    val tmdb = resolved.tmdbResult
                                    val isAdding = inlineImdbState.addingIds.contains(tmdb.compositeId)
                                    val wrapped = ResolvedExternalRecommendation(
                                        item = GeminiRecommendationItem(
                                            title = resolved.match.title,
                                            originalTitle = resolved.match.originalTitle,
                                            year = resolved.match.year,
                                            mediaType = resolved.match.mediaType,
                                            reason = resolved.match.matchReason
                                        ),
                                        tmdb = tmdb
                                    )
                                    ExternalRecommendationDashedCard(
                                        resolved = wrapped,
                                        isAdding = isAdding,
                                        onClick = { onOpenExternalFilmWrapped(tmdb.tmdbId, tmdb.mediaType, targetListsForPlot) },
                                        onQuickAdd = {
                                            viewModel.addFilmFromInlineSearch(
                                                result = tmdb,
                                                customLists = targetListsForPlot
                                            ) { res ->
                                                res.fold(
                                                    onSuccess = { added ->
                                                        activeBanner = ActionBannerModel.AddedFromImdb(
                                                            addedFilm = added,
                                                            folderName = targetListsForPlot.firstOrNull()
                                                        )
                                                    },
                                                    onFailure = { err ->
                                                        activeBanner = ActionBannerModel.Info(err.message ?: "Не вдалося додати")
                                                    }
                                                )
                                            }
                                        },
                                        onAddAsFavorite = {
                                            viewModel.addFilmFromInlineSearch(
                                                result = tmdb,
                                                customLists = targetListsForPlot,
                                                isFavorite = true
                                            ) { res ->
                                                res.fold(
                                                    onSuccess = { added ->
                                                        activeBanner = ActionBannerModel.AddedFromImdb(
                                                            addedFilm = added,
                                                            folderName = targetListsForPlot.firstOrNull()
                                                        )
                                                    },
                                                    onFailure = { err ->
                                                        activeBanner = ActionBannerModel.Info(err.message ?: "Не вдалося додати")
                                                    }
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Subtle «Оновити список» bar inside custom/shared lists when >=1 item is watched
            AnimatedVisibility(visible = isCustomTab && watchedInCurrentCustomTab > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Переглянуто у списку: $watchedInCurrentCustomTab",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val refreshShape = RoundedCornerShape(8.dp)
                    Surface(
                        shape = refreshShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(refreshShape)
                            .clickable { showRefreshListConfirm = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Оновити список",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Main Content: Smooth Swipeable HorizontalPager across all folders
            if (isSyncing && allFilms.isEmpty()) {
                SyncingLibraryPlaceholder()
            } else if (tabs.isNotEmpty()) {
                val itemFadeInSpec = remember { tween<Float>(220, easing = FastOutSlowInEasing) }
                val itemFadeOutSpec = remember { tween<Float>(180, easing = FastOutSlowInEasing) }
                val itemPlacementSpec = remember {
                    tween<IntOffset>(durationMillis = 200, easing = FastOutSlowInEasing)
                }
                val gridItemPlacementSpec: androidx.compose.animation.core.FiniteAnimationSpec<IntOffset>? = null

                val showInlineImdbSection = searchQuery.trim().length >= 2 &&
                    (inlineImdbState.isLoading || inlineImdbResults.isNotEmpty() || filteredImdbCollections.isNotEmpty())

                // «Не в бібліотеці» TMDB Search & Discover Mode (works with or without search query)
                if (filterState.notInLibraryMode) {
                    val targetListsForDiscover = if (isCustomTab) listOf(selectedTabId) else emptyList()

                    LazyColumn(
                        state = discoverListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .nestedScroll(searchBarNestedScroll),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 84.dp + bottomInset),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "discover_header") {
                            InlineImdbSectionHeader(
                                title = "Не в бібліотеці · IMDb",
                                isLoading = discoverState.isLoading,
                                hasLibraryItemsAbove = false
                            )
                        }

                        if (discoverState.error != null && discoverResults.isEmpty()) {
                            item(key = "discover_error") {
                                Text(
                                    text = discoverState.error.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        } else if (!discoverState.isLoading && discoverResults.isEmpty()) {
                            item(key = "discover_empty") {
                                Text(
                                    text = if (searchQuery.trim().isNotEmpty()) {
                                        "За запитом «${searchQuery.trim()}» нових стрічок поза бібліотекою не знайдено."
                                    } else {
                                        "За обраними фільтрами нових стрічок не знайдено."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 20.dp)
                                )
                            }
                        } else {
                            items(
                                items = discoverResults,
                                key = { "discover_${it.compositeId}" }
                            ) { extItem ->
                                val isAdding = inlineImdbState.addingIds.contains(extItem.compositeId)
                                InlineImdbResultCard(
                                    item = extItem,
                                    isAdding = isAdding,
                                    onCardClick = {
                                        onOpenExternalFilmWrapped(
                                            extItem.tmdbId,
                                            extItem.mediaType,
                                            targetListsForDiscover
                                        )
                                    },
                                    onQuickAdd = {
                                        viewModel.addFilmFromInlineSearch(
                                            result = extItem,
                                            customLists = targetListsForDiscover
                                        ) { res ->
                                            res.fold(
                                                onSuccess = { added ->
                                                    activeBanner = ActionBannerModel.AddedFromImdb(
                                                        addedFilm = added,
                                                        folderName = targetListsForDiscover.firstOrNull()
                                                    )
                                                },
                                                onFailure = { err ->
                                                    activeBanner = ActionBannerModel.Info(
                                                        err.message ?: "Не вдалося додати"
                                                    )
                                                }
                                            )
                                        }
                                    },
                                    onToggleFavorite = {
                                        if (!isAdding) {
                                            viewModel.addFilmFromInlineSearch(
                                                result = extItem,
                                                customLists = targetListsForDiscover,
                                                isFavorite = true
                                            ) { res ->
                                                res.fold(
                                                    onSuccess = { added ->
                                                        activeBanner = ActionBannerModel.AddedFromImdb(
                                                            addedFilm = added,
                                                            folderName = targetListsForDiscover.firstOrNull()
                                                        )
                                                    },
                                                    onFailure = { err ->
                                                        activeBanner = ActionBannerModel.Info(
                                                            err.message ?: "Не вдалося додати"
                                                        )
                                                    }
                                                )
                                            }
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
                    }
                } else {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !isEditMode,
                    beyondViewportPageCount = 1,
                    key = { page -> tabs.getOrNull(page)?.id ?: page },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .nestedScroll(searchBarNestedScroll)
                ) { pageIndex ->
                    val pageTab = tabs.getOrNull(pageIndex) ?: return@HorizontalPager
                    val pageIsCustomTab = !pageTab.isBuiltIn
                    val targetListsForPage = if (pageIsCustomTab) listOf(pageTab.id) else emptyList()
                    val pageFilms = remember(pageTab.id, allFilms, searchQuery, filterState) {
                        viewModel.computeFilmsForTab(allFilms, pageTab.id, searchQuery, filterState)
                    }
                    val displayItems = remember(pageFilms) {
                        viewModel.groupFilmsWithStacks(pageFilms)
                    }
                    val pageFilmIds = remember(pageFilms) { pageFilms.map { it.id } }
                    val pageListState = listStates.getOrPut(pageTab.id) { LazyListState() }
                    val pageGridState = gridStates.getOrPut(pageTab.id) { LazyGridState() }

                    if (pageFilms.isEmpty() && !showInlineImdbSection) {
                        EmptyLibraryPlaceholder(
                            hasQueryOrFilters = searchQuery.isNotBlank() || filterState.hasActiveFilters,
                            onReset = {
                                viewModel.updateSearchQuery("")
                                viewModel.resetFilters()
                            },
                            onFocusSearch = {
                                isSearchBarVisible = true
                                runCatching { searchFocusRequester.requestFocus() }
                                    .onFailure { onOpenSearchTmdbWrapped() }
                            },
                            onGeminiFill = if (pageIsCustomTab && prefs.showGeminiTabButton) {
                                {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    if (!hasGeminiKey) {
                                        showGeminiKeyRequiredDialog = true
                                    } else {
                                        viewModel.resetGeminiAssistantState()
                                        geminiFillTargetTabId = pageTab.id
                                        geminiAutoSortOnlyWatchlist = false
                                        geminiAssistantInitialMode = GeminiAssistantMode.FILL_LIST
                                        showGeminiAssistantSheet = true
                                    }
                                }
                            } else null
                        )
                    } else {
                        AnimatedContent(
                            targetState = prefs.viewMode,
                            transitionSpec = {
                                fadeIn(tween(220, easing = FastOutSlowInEasing))
                                    .togetherWith(fadeOut(tween(190, easing = FastOutSlowInEasing)))
                            },
                            label = "viewModeTransition_${pageTab.id}",
                            modifier = Modifier.fillMaxSize()
                        ) { mode ->
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (mode == ViewMode.LIST && !isWideListGrid) {
                                     LazyColumn(
                                         state = pageListState,
                                         modifier = Modifier.fillMaxSize(),
                                         contentPadding = PaddingValues(
                                             start = 16.dp,
                                             end = 16.dp,
                                             top = 8.dp,
                                             bottom = 84.dp + bottomInset
                                         ),
                                        verticalArrangement = Arrangement.spacedBy(prefs.listDensity.listSpacingDp.dp)
                                    ) {
                                        items(displayItems, key = { it.stableKey }) { displayItem ->
                                            when (displayItem) {
                                                is LibraryDisplayItem.Single -> {
                                                    val filmItem = displayItem.film
                                                    val pageInEdit = isEditMode && pageTab.id == selectedTabId
                                                    val sharedListNamesSet = remember(customLists, authState.uid, authState.email) {
                                                        val myUid = authState.uid.orEmpty()
                                                        val myEmail = authState.email.orEmpty()
                                                        customLists.filter { it.hasExternalMember(myUid, myEmail) }.map { it.name }.toSet()
                                                    }
                                                    val hasPeerOverlap = peerLibraryIndex.findMatches(
                                                        tmdbId = filmItem.tmdbId,
                                                        imdbId = filmItem.imdbId,
                                                        originalTitle = filmItem.originalTitle,
                                                        year = filmItem.year
                                                    ).isNotEmpty()
                                                    val isFilmShared = hasPeerOverlap ||
                                                        filmItem.id in sharedListFilmIds ||
                                                        (filmItem.tmdbId > 0 && filmItem.tmdbId.toString() in sharedListFilmIds) ||
                                                        isFilmShared(
                                                            film = filmItem,
                                                            sharedListNames = sharedListNamesSet,
                                                            inSharedTab = pageTab.isShared && pageTab.title in sharedListNamesSet
                                                        )
                                                    FilmListCard(
                                                        film = filmItem,
                                                        density = prefs.listDensity,
                                                        muted = pageIsCustomTab && filmItem.isWatched,
                                                        isEditMode = pageInEdit,
                                                        isSelected = selectedFilmIds.contains(filmItem.id),
                                                        isSharedFilm = isFilmShared,
                                                        onClick = {
                                                            if (pageInEdit) {
                                                                toggleFilmSelection(filmItem.id)
                                                            } else {
                                                                onOpenFilmDetailWrapped(pageFilmIds, displayItem.flatIndex, false, filmItem.mediaType.equals("tv", ignoreCase = true) && filmItem.themedEpisodesJson != "[]")
                                                            }
                                                        },
                                                        onLongClick = {
                                                            closeNotificationsPopover()
                                                            if (pageInEdit) {
                                                                toggleFilmSelection(filmItem.id)
                                                            } else {
                                                                quickPreviewFilmId = filmItem.id
                                                            }
                                                        },
                                                        onToggleWatched = { handleToggleWatched(filmItem) },
                                                        onToggleFavorite = { viewModel.toggleFavorite(filmItem.id) },
                                                        onGenreClick = onOpenGenre,
                                                        modifier = Modifier.animateItem(
                                                            fadeInSpec = itemFadeInSpec,
                                                            fadeOutSpec = itemFadeOutSpec,
                                                            placementSpec = itemPlacementSpec
                                                        )
                                                    )
                                                }
                                                is LibraryDisplayItem.Stack -> {
                                                    val isStackExpanded = expandedLibraryStacks[displayItem.collectionId] == true
                                                    val pageInEdit = isEditMode && pageTab.id == selectedTabId
                                                    val sharedListNamesSet = remember(customLists, authState.uid, authState.email) {
                                                        val myUid = authState.uid.orEmpty()
                                                        val myEmail = authState.email.orEmpty()
                                                        customLists.filter { it.hasExternalMember(myUid, myEmail) }.map { it.name }.toSet()
                                                    }
                                                    LibraryListStackCard(
                                                        stack = displayItem,
                                                        density = prefs.listDensity,
                                                        isCustomTab = pageIsCustomTab,
                                                        expanded = isStackExpanded || pageInEdit,
                                                        onToggleExpand = {
                                                            expandedLibraryStacks[displayItem.collectionId] = !isStackExpanded
                                                        },
                                                        onFilmClick = { flatIdx ->
                                                            val clickedFilm = pageFilms.getOrNull(flatIdx)
                                                            val scrollToThemed = displayItem.collectionId < 0 || (clickedFilm != null && (clickedFilm.mediaType.equals("tv", ignoreCase = true) || clickedFilm.themedEpisodesJson != "[]"))
                                                            onOpenFilmDetailWrapped(pageFilmIds, flatIdx, false, scrollToThemed)
                                                        },
                                                        onFilmLongClick = { f ->
                                                            closeNotificationsPopover()
                                                            if (pageInEdit) {
                                                                toggleFilmSelection(f.id)
                                                            } else {
                                                                quickPreviewFilmId = f.id
                                                            }
                                                        },
                                                        onToggleWatched = { f -> handleToggleWatched(f) },
                                                        onToggleFavorite = { f -> viewModel.toggleFavorite(f.id) },
                                                        onGenreClick = onOpenGenre,
                                                        isEditMode = pageInEdit,
                                                        selectedFilmIds = selectedFilmIds,
                                                        onToggleSelectFilm = { f -> toggleFilmSelection(f.id) },
                                                        isFilmShared = { f ->
                                                            peerLibraryIndex.findMatches(
                                                                tmdbId = f.tmdbId,
                                                                imdbId = f.imdbId,
                                                                originalTitle = f.originalTitle,
                                                                year = f.year
                                                            ).isNotEmpty() ||
                                                                f.id in sharedListFilmIds ||
                                                                (f.tmdbId > 0 && f.tmdbId.toString() in sharedListFilmIds) ||
                                                                isFilmShared(
                                                                    film = f,
                                                                    sharedListNames = sharedListNamesSet,
                                                                    inSharedTab = pageTab.isShared && pageTab.title in sharedListNamesSet
                                                                )
                                                        },
                                                        modifier = Modifier.animateItem(
                                                            fadeInSpec = itemFadeInSpec,
                                                            fadeOutSpec = itemFadeOutSpec,
                                                            placementSpec = itemPlacementSpec
                                                        )
                                                    )
                                                }
                                            }
                                        }

                                        if (showInlineImdbSection) {
                                            item(key = "imdb_section_header") {
                                                InlineImdbSectionHeader(
                                                    title = "Знайдено в IMDb",
                                                    isLoading = inlineImdbState.isLoading,
                                                    hasLibraryItemsAbove = pageFilms.isNotEmpty()
                                                )
                                            }
                                            items(
                                                items = filteredImdbCollections,
                                                key = { "imdb_col_${it.collectionId}" }
                                            ) { col ->
                                                val isColExpanded = expandedImdbCollections[col.collectionId] == true
                                                InlineImdbCollectionCard(
                                                    collection = col,
                                                    details = collectionDetailsMap[col.collectionId],
                                                    isLoadingDetails = loadingCollectionIds.contains(col.collectionId),
                                                    isAddingWhole = addingCollectionIds.contains(col.collectionId),
                                                    expanded = isColExpanded,
                                                    libraryIds = libraryIds,
                                                    addingItemIds = inlineImdbState.addingIds,
                                                    onToggleExpand = {
                                                        val next = !isColExpanded
                                                        expandedImdbCollections[col.collectionId] = next
                                                        if (next) viewModel.loadCollectionDetails(col.collectionId)
                                                    },
                                                    onPartClick = { part ->
                                                        onOpenExternalFilmWrapped(part.tmdbId, part.mediaType, targetListsForPage)
                                                    },
                                                    onAddPart = { part ->
                                                        viewModel.addFilmFromInlineSearch(
                                                            result = part,
                                                            customLists = targetListsForPage
                                                        ) { res ->
                                                            res.fold(
                                                                onSuccess = { added ->
                                                                    activeBanner = ActionBannerModel.AddedFromImdb(
                                                                        addedFilm = added,
                                                                        folderName = targetListsForPage.firstOrNull()
                                                                    )
                                                                },
                                                                onFailure = { err ->
                                                                    activeBanner = ActionBannerModel.Info(
                                                                        err.message ?: "Не вдалося додати"
                                                                    )
                                                                }
                                                            )
                                                        }
                                                    },
                                                    onAddWholeCollection = {
                                                        viewModel.addEntireCollection(col.collectionId, targetListsForPage) { count ->
                                                            activeBanner = ActionBannerModel.Info(
                                                                if (count > 0) "Додано частин серії: $count"
                                                                else "Усі частини вже у бібліотеці"
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier.animateItem(
                                                        fadeInSpec = itemFadeInSpec,
                                                        fadeOutSpec = itemFadeOutSpec,
                                                        placementSpec = itemPlacementSpec
                                                    )
                                                )
                                            }
                                            items(
                                                items = inlineImdbResults,
                                                key = { "imdb_${it.compositeId}" }
                                            ) { extItem ->
                                                val isAdding = inlineImdbState.addingIds.contains(extItem.compositeId)
                                                InlineImdbResultCard(
                                                    item = extItem,
                                                    isAdding = isAdding,
                                                    onCardClick = {
                                                        onOpenExternalFilmWrapped(
                                                            extItem.tmdbId,
                                                            extItem.mediaType,
                                                            targetListsForPage
                                                        )
                                                    },
                                                    onQuickAdd = {
                                                        viewModel.addFilmFromInlineSearch(
                                                            result = extItem,
                                                            customLists = targetListsForPage
                                                        ) { res ->
                                                            res.fold(
                                                                onSuccess = { added ->
                                                                    activeBanner = ActionBannerModel.AddedFromImdb(
                                                                        addedFilm = added,
                                                                        folderName = targetListsForPage.firstOrNull()
                                                                    )
                                                                },
                                                                onFailure = { err ->
                                                                    activeBanner = ActionBannerModel.Info(
                                                                        err.message ?: "Не вдалося додати"
                                                                    )
                                                                }
                                                            )
                                                        }
                                                    },
                                                    onToggleFavorite = {
                                                        if (!isAdding) {
                                                            viewModel.addFilmFromInlineSearch(
                                                                result = extItem,
                                                                customLists = targetListsForPage,
                                                                isFavorite = true
                                                            ) { res ->
                                                                res.fold(
                                                                    onSuccess = { added ->
                                                                        activeBanner = ActionBannerModel.AddedFromImdb(
                                                                            addedFilm = added,
                                                                            folderName = targetListsForPage.firstOrNull()
                                                                        )
                                                                    },
                                                                    onFailure = { err ->
                                                                        activeBanner = ActionBannerModel.Info(
                                                                            err.message ?: "Не вдалося додати"
                                                                        )
                                                                    }
                                                                )
                                                            }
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
                                    }
                                    ListFastScrollBar(
                                        listState = pageListState,
                                        totalItems = displayItems.size + if (showInlineImdbSection) inlineImdbResults.size + filteredImdbCollections.size else 0,
                                        modifier = Modifier.align(Alignment.CenterEnd)
                                    )
                                } else if (mode == ViewMode.LIST && isWideListGrid) {
                                     LazyVerticalGrid(
                                         state = pageGridState,
                                         columns = GridCells.Adaptive(minSize = 320.dp),
                                         modifier = Modifier.fillMaxSize(),
                                         contentPadding = PaddingValues(
                                             start = 16.dp,
                                             end = 16.dp,
                                             top = 8.dp,
                                             bottom = 84.dp + bottomInset
                                         ),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(prefs.listDensity.listSpacingDp.dp)
                                    ) {
                                        items(
                                            items = displayItems,
                                            key = { it.stableKey },
                                            span = { item ->
                                                if (item is LibraryDisplayItem.Stack && expandedLibraryStacks[item.collectionId] == true) {
                                                    GridItemSpan(maxLineSpan)
                                                } else {
                                                    GridItemSpan(1)
                                                }
                                            }
                                        ) { displayItem ->
                                            val pageInEdit = isEditMode && pageTab.id == selectedTabId
                                            val sharedListNamesSet = remember(customLists, authState.uid, authState.email) {
                                                val myUid = authState.uid.orEmpty()
                                                val myEmail = authState.email.orEmpty()
                                                customLists.filter { it.hasExternalMember(myUid, myEmail) }.map { it.name }.toSet()
                                            }
                                            when (displayItem) {
                                                is LibraryDisplayItem.Single -> {
                                                    val filmItem = displayItem.film
                                                    val hasPeerOverlap = peerLibraryIndex.findMatches(
                                                        tmdbId = filmItem.tmdbId,
                                                        imdbId = filmItem.imdbId,
                                                        originalTitle = filmItem.originalTitle,
                                                        year = filmItem.year
                                                    ).isNotEmpty()
                                                    val isFilmShared = hasPeerOverlap ||
                                                        filmItem.id in sharedListFilmIds ||
                                                        (filmItem.tmdbId > 0 && filmItem.tmdbId.toString() in sharedListFilmIds) ||
                                                        isFilmShared(
                                                            film = filmItem,
                                                            sharedListNames = sharedListNamesSet,
                                                            inSharedTab = pageTab.isShared && pageTab.title in sharedListNamesSet
                                                        )
                                                    FilmListCard(
                                                        film = filmItem,
                                                        density = prefs.listDensity,
                                                        muted = pageIsCustomTab && filmItem.isWatched,
                                                        isEditMode = pageInEdit,
                                                        isSelected = selectedFilmIds.contains(filmItem.id),
                                                        isSharedFilm = isFilmShared,
                                                        onClick = {
                                                            if (pageInEdit) {
                                                                toggleFilmSelection(filmItem.id)
                                                            } else {
                                                                onOpenFilmDetailWrapped(pageFilmIds, displayItem.flatIndex, false, filmItem.mediaType.equals("tv", ignoreCase = true) && filmItem.themedEpisodesJson != "[]")
                                                            }
                                                        },
                                                        onLongClick = {
                                                            closeNotificationsPopover()
                                                            if (pageInEdit) {
                                                                toggleFilmSelection(filmItem.id)
                                                            } else {
                                                                quickPreviewFilmId = filmItem.id
                                                            }
                                                        },
                                                        onToggleWatched = { handleToggleWatched(filmItem) },
                                                        onToggleFavorite = { viewModel.toggleFavorite(filmItem.id) },
                                                        onGenreClick = onOpenGenre,
                                                        modifier = Modifier.animateItem(
                                                            fadeInSpec = itemFadeInSpec,
                                                            fadeOutSpec = itemFadeOutSpec,
                                                            placementSpec = itemPlacementSpec
                                                        )
                                                    )
                                                }
                                                is LibraryDisplayItem.Stack -> {
                                                    val isStackExpanded = expandedLibraryStacks[displayItem.collectionId] == true
                                                    LibraryListStackCard(
                                                        stack = displayItem,
                                                        density = prefs.listDensity,
                                                        isCustomTab = pageIsCustomTab,
                                                        expanded = isStackExpanded || pageInEdit,
                                                        onToggleExpand = {
                                                            expandedLibraryStacks[displayItem.collectionId] = !isStackExpanded
                                                        },
                                                        onFilmClick = { flatIdx ->
                                                            val clickedFilm = pageFilms.getOrNull(flatIdx)
                                                            val scrollToThemed = displayItem.collectionId < 0 || (clickedFilm != null && (clickedFilm.mediaType.equals("tv", ignoreCase = true) || clickedFilm.themedEpisodesJson != "[]"))
                                                            onOpenFilmDetailWrapped(pageFilmIds, flatIdx, false, scrollToThemed)
                                                        },
                                                        onFilmLongClick = { f ->
                                                            closeNotificationsPopover()
                                                            if (pageInEdit) {
                                                                toggleFilmSelection(f.id)
                                                            } else {
                                                                quickPreviewFilmId = f.id
                                                            }
                                                        },
                                                        onToggleWatched = { f -> handleToggleWatched(f) },
                                                        onToggleFavorite = { f -> viewModel.toggleFavorite(f.id) },
                                                        onGenreClick = onOpenGenre,
                                                        isEditMode = pageInEdit,
                                                        selectedFilmIds = selectedFilmIds,
                                                        onToggleSelectFilm = { f -> toggleFilmSelection(f.id) },
                                                        isFilmShared = { f ->
                                                            peerLibraryIndex.findMatches(
                                                                tmdbId = f.tmdbId,
                                                                imdbId = f.imdbId,
                                                                originalTitle = f.originalTitle,
                                                                year = f.year
                                                            ).isNotEmpty() ||
                                                                f.id in sharedListFilmIds ||
                                                                (f.tmdbId > 0 && f.tmdbId.toString() in sharedListFilmIds) ||
                                                                isFilmShared(
                                                                    film = f,
                                                                    sharedListNames = sharedListNamesSet,
                                                                    inSharedTab = pageTab.isShared && pageTab.title in sharedListNamesSet
                                                                )
                                                        },
                                                        modifier = Modifier.animateItem(
                                                            fadeInSpec = itemFadeInSpec,
                                                            fadeOutSpec = itemFadeOutSpec,
                                                            placementSpec = itemPlacementSpec
                                                        )
                                                    )
                                                }
                                            }
                                        }

                                        if (showInlineImdbSection) {
                                            item(
                                                key = "wide_imdb_section_header",
                                                span = { GridItemSpan(maxLineSpan) }
                                            ) {
                                                InlineImdbSectionHeader(
                                                    title = "Знайдено в IMDb",
                                                    isLoading = inlineImdbState.isLoading,
                                                    hasLibraryItemsAbove = pageFilms.isNotEmpty()
                                                )
                                            }
                                            items(
                                                items = filteredImdbCollections,
                                                key = { "wide_imdb_col_${it.collectionId}" },
                                                span = { GridItemSpan(maxLineSpan) }
                                            ) { col ->
                                                val isColExpanded = expandedImdbCollections[col.collectionId] == true
                                                InlineImdbCollectionCard(
                                                    collection = col,
                                                    details = collectionDetailsMap[col.collectionId],
                                                    isLoadingDetails = loadingCollectionIds.contains(col.collectionId),
                                                    isAddingWhole = addingCollectionIds.contains(col.collectionId),
                                                    expanded = isColExpanded,
                                                    libraryIds = libraryIds,
                                                    addingItemIds = inlineImdbState.addingIds,
                                                    onToggleExpand = {
                                                        val next = !isColExpanded
                                                        expandedImdbCollections[col.collectionId] = next
                                                        if (next) viewModel.loadCollectionDetails(col.collectionId)
                                                    },
                                                    onPartClick = { part ->
                                                        onOpenExternalFilmWrapped(part.tmdbId, part.mediaType, targetListsForPage)
                                                    },
                                                    onAddPart = { part ->
                                                        viewModel.addFilmFromInlineSearch(
                                                            result = part,
                                                            customLists = targetListsForPage
                                                        ) { res ->
                                                            res.fold(
                                                                onSuccess = { added ->
                                                                    activeBanner = ActionBannerModel.AddedFromImdb(
                                                                        addedFilm = added,
                                                                        folderName = targetListsForPage.firstOrNull()
                                                                    )
                                                                },
                                                                onFailure = { err ->
                                                                    activeBanner = ActionBannerModel.Info(
                                                                        err.message ?: "Не вдалося додати"
                                                                    )
                                                                }
                                                            )
                                                        }
                                                    },
                                                    onAddWholeCollection = {
                                                        viewModel.addEntireCollection(col.collectionId, targetListsForPage) { count ->
                                                            activeBanner = ActionBannerModel.Info(
                                                                if (count > 0) "Додано частин серії: $count"
                                                                else "Усі частини вже у бібліотеці"
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier.animateItem(
                                                        fadeInSpec = itemFadeInSpec,
                                                        fadeOutSpec = itemFadeOutSpec,
                                                        placementSpec = itemPlacementSpec
                                                    )
                                                )
                                            }
                                            items(
                                                items = inlineImdbResults,
                                                key = { "wide_imdb_${it.compositeId}" }
                                            ) { extItem ->
                                                val isAdding = inlineImdbState.addingIds.contains(extItem.compositeId)
                                                InlineImdbResultCard(
                                                    item = extItem,
                                                    isAdding = isAdding,
                                                    onCardClick = {
                                                        onOpenExternalFilmWrapped(
                                                            extItem.tmdbId,
                                                            extItem.mediaType,
                                                            targetListsForPage
                                                        )
                                                    },
                                                    onQuickAdd = {
                                                        viewModel.addFilmFromInlineSearch(
                                                            result = extItem,
                                                            customLists = targetListsForPage
                                                        ) { res ->
                                                            res.fold(
                                                                onSuccess = { added ->
                                                                    activeBanner = ActionBannerModel.AddedFromImdb(
                                                                        addedFilm = added,
                                                                        folderName = targetListsForPage.firstOrNull()
                                                                    )
                                                                },
                                                                onFailure = { err ->
                                                                    activeBanner = ActionBannerModel.Info(
                                                                        err.message ?: "Не вдалося додати"
                                                                    )
                                                                }
                                                            )
                                                        }
                                                    },
                                                    onToggleFavorite = {
                                                        if (!isAdding) {
                                                            viewModel.addFilmFromInlineSearch(
                                                                result = extItem,
                                                                customLists = targetListsForPage,
                                                                isFavorite = true
                                                            ) { res ->
                                                                res.fold(
                                                                    onSuccess = { added ->
                                                                        activeBanner = ActionBannerModel.AddedFromImdb(
                                                                            addedFilm = added,
                                                                            folderName = targetListsForPage.firstOrNull()
                                                                        )
                                                                    },
                                                                    onFailure = { err ->
                                                                        activeBanner = ActionBannerModel.Info(
                                                                            err.message ?: "Не вдалося додати"
                                                                        )
                                                                    }
                                                                )
                                                            }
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
                                    }
                                    GridFastScrollBar(
                                        gridState = pageGridState,
                                        totalItems = displayItems.size,
                                        columns = (windowInfo.screenWidthDp.value / 340f).toInt().coerceAtLeast(2),
                                        modifier = Modifier.align(Alignment.CenterEnd)
                                    )
                                } else {
                                     LazyVerticalGrid(
                                         state = pageGridState,
                                         columns = if (isWideListGrid) GridCells.Adaptive(minSize = 136.dp) else GridCells.Fixed(prefs.shelfColumns),
                                         modifier = Modifier.fillMaxSize(),
                                         contentPadding = PaddingValues(
                                             start = 16.dp,
                                             end = 16.dp,
                                             top = 8.dp,
                                             bottom = 84.dp + bottomInset
                                         ),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(displayItems, key = { it.stableKey }) { displayItem ->
                                            when (displayItem) {
                                                is LibraryDisplayItem.Single -> {
                                                    val filmItem = displayItem.film
                                                    val pageInEdit = isEditMode && pageTab.id == selectedTabId
                                                    FilmShelfCard(
                                                        film = filmItem,
                                                        muted = pageIsCustomTab && filmItem.isWatched,
                                                        isEditMode = pageInEdit,
                                                        isSelected = selectedFilmIds.contains(filmItem.id),
                                                        onClick = {
                                                            if (pageInEdit) {
                                                                toggleFilmSelection(filmItem.id)
                                                            } else {
                                                                onOpenFilmDetailWrapped(pageFilmIds, displayItem.flatIndex, false, filmItem.mediaType.equals("tv", ignoreCase = true) && filmItem.themedEpisodesJson != "[]")
                                                            }
                                                        },
                                                        onLongClick = {
                                                            closeNotificationsPopover()
                                                            if (pageInEdit) {
                                                                toggleFilmSelection(filmItem.id)
                                                            } else {
                                                                quickPreviewFilmId = filmItem.id
                                                            }
                                                        },
                                                        onToggleWatched = { handleToggleWatched(filmItem) },
                                                        onToggleFavorite = { viewModel.toggleFavorite(filmItem.id) },
                                                        modifier = Modifier.animateItem(
                                                            fadeInSpec = itemFadeInSpec,
                                                            fadeOutSpec = itemFadeOutSpec,
                                                            placementSpec = gridItemPlacementSpec
                                                        )
                                                    )
                                                }
                                                is LibraryDisplayItem.Stack -> {
                                                    val pageInEdit = isEditMode && pageTab.id == selectedTabId
                                                    val stackIds = displayItem.films.map { it.id }
                                                    val allInStackSelected = stackIds.isNotEmpty() &&
                                                        stackIds.all { selectedFilmIds.contains(it) }
                                                    val leadFilm = remember(displayItem.films) {
                                                        displayItem.films.minWithOrNull(
                                                            compareBy<FilmEntity> { it.year ?: Int.MAX_VALUE }
                                                                .thenBy { it.addedAt }
                                                        ) ?: displayItem.films.first()
                                                    }
                                                    val leadIdx = displayItem.films.indexOf(leadFilm).coerceAtLeast(0)
                                                    val flatIdx = displayItem.flatIndices.getOrNull(leadIdx) ?: displayItem.flatIndices.firstOrNull() ?: 0
                                                    LibraryGridStackCard(
                                                        stack = displayItem,
                                                        isEditMode = pageInEdit,
                                                        isSelected = allInStackSelected,
                                                        onClick = {
                                                            if (pageInEdit) {
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                selectedFilmIds = if (allInStackSelected) {
                                                                    selectedFilmIds - stackIds.toSet()
                                                                } else {
                                                                    selectedFilmIds + stackIds
                                                                }
                                                            } else {
                                                                onOpenFilmDetailWrapped(pageFilmIds, flatIdx, false, true)
                                                            }
                                                        },
                                                        modifier = Modifier.animateItem(
                                                            fadeInSpec = itemFadeInSpec,
                                                            fadeOutSpec = itemFadeOutSpec,
                                                            placementSpec = gridItemPlacementSpec
                                                        )
                                                    )
                                                }
                                            }
                                        }

                                        if (showInlineImdbSection) {
                                            item(
                                                key = "imdb_section_header",
                                                span = { GridItemSpan(maxLineSpan) }
                                            ) {
                                                InlineImdbSectionHeader(
                                                    title = "Знайдено в IMDb",
                                                    isLoading = inlineImdbState.isLoading,
                                                    hasLibraryItemsAbove = pageFilms.isNotEmpty()
                                                )
                                            }
                                            items(
                                                items = filteredImdbCollections,
                                                key = { "imdb_col_${it.collectionId}" },
                                                span = { GridItemSpan(maxLineSpan) }
                                            ) { col ->
                                                val isColExpanded = expandedImdbCollections[col.collectionId] == true
                                                InlineImdbCollectionCard(
                                                    collection = col,
                                                    details = collectionDetailsMap[col.collectionId],
                                                    isLoadingDetails = loadingCollectionIds.contains(col.collectionId),
                                                    isAddingWhole = addingCollectionIds.contains(col.collectionId),
                                                    expanded = isColExpanded,
                                                    libraryIds = libraryIds,
                                                    addingItemIds = inlineImdbState.addingIds,
                                                    onToggleExpand = {
                                                        val next = !isColExpanded
                                                        expandedImdbCollections[col.collectionId] = next
                                                        if (next) viewModel.loadCollectionDetails(col.collectionId)
                                                    },
                                                    onPartClick = { part ->
                                                        onOpenExternalFilmWrapped(part.tmdbId, part.mediaType, targetListsForPage)
                                                    },
                                                    onAddPart = { part ->
                                                        viewModel.addFilmFromInlineSearch(
                                                            result = part,
                                                            customLists = targetListsForPage
                                                        ) { res ->
                                                            res.fold(
                                                                onSuccess = { added ->
                                                                    activeBanner = ActionBannerModel.AddedFromImdb(
                                                                        addedFilm = added,
                                                                        folderName = targetListsForPage.firstOrNull()
                                                                    )
                                                                },
                                                                onFailure = { err ->
                                                                    activeBanner = ActionBannerModel.Info(
                                                                        err.message ?: "Не вдалося додати"
                                                                    )
                                                                }
                                                            )
                                                        }
                                                    },
                                                    onAddWholeCollection = {
                                                        viewModel.addEntireCollection(col.collectionId, targetListsForPage) { count ->
                                                            activeBanner = ActionBannerModel.Info(
                                                                if (count > 0) "Додано частин серії: $count"
                                                                else "Усі частини вже у бібліотеці"
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier.animateItem(
                                                        fadeInSpec = itemFadeInSpec,
                                                        fadeOutSpec = itemFadeOutSpec,
                                                        placementSpec = itemPlacementSpec
                                                    )
                                                )
                                            }
                                            items(
                                                items = inlineImdbResults,
                                                key = { "imdb_${it.compositeId}" },
                                                span = { GridItemSpan(maxLineSpan) }
                                            ) { extItem ->
                                                val isAdding = inlineImdbState.addingIds.contains(extItem.compositeId)
                                                InlineImdbResultCard(
                                                    item = extItem,
                                                    isAdding = isAdding,
                                                    onCardClick = {
                                                        onOpenExternalFilmWrapped(
                                                            extItem.tmdbId,
                                                            extItem.mediaType,
                                                            targetListsForPage
                                                        )
                                                    },
                                                    onQuickAdd = {
                                                        viewModel.addFilmFromInlineSearch(
                                                            result = extItem,
                                                            customLists = targetListsForPage
                                                        ) { res ->
                                                            res.fold(
                                                                onSuccess = { added ->
                                                                    activeBanner = ActionBannerModel.AddedFromImdb(
                                                                        addedFilm = added,
                                                                        folderName = targetListsForPage.firstOrNull()
                                                                    )
                                                                },
                                                                onFailure = { err ->
                                                                    activeBanner = ActionBannerModel.Info(
                                                                        err.message ?: "Не вдалося додати"
                                                                    )
                                                                }
                                                            )
                                                        }
                                                    },
                                                    onToggleFavorite = {
                                                        if (!isAdding) {
                                                            viewModel.addFilmFromInlineSearch(
                                                                result = extItem,
                                                                customLists = targetListsForPage,
                                                                isFavorite = true
                                                            ) { res ->
                                                                res.fold(
                                                                    onSuccess = { added ->
                                                                        activeBanner = ActionBannerModel.AddedFromImdb(
                                                                            addedFilm = added,
                                                                            folderName = targetListsForPage.firstOrNull()
                                                                        )
                                                                    },
                                                                    onFailure = { err ->
                                                                        activeBanner = ActionBannerModel.Info(
                                                                            err.message ?: "Не вдалося додати"
                                                                        )
                                                                    }
                                                                )
                                                            }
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
                                    }
                                    GridFastScrollBar(
                                        gridState = pageGridState,
                                        totalItems = displayItems.size,
                                        columns = if (isWideListGrid) {
                                            (windowInfo.screenWidthDp.value / 150f).toInt().coerceAtLeast(prefs.shelfColumns)
                                        } else {
                                            prefs.shelfColumns
                                        },
                                        modifier = Modifier.align(Alignment.CenterEnd)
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

    // Custom Branded Light Elevated Action Banner Host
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
        onUndoDeleted = { deletedFilms ->
            val anchor = lastDeletedScrollAnchor
            viewModel.restoreFilms(deletedFilms)
            if (anchor != null) {
                scope.launch {
                    delay(60L)
                    if (!usesGridLayout) {
                        activeListState.scrollToItem(anchor.first, anchor.second)
                    } else {
                        activeGridState.scrollToItem(anchor.first, anchor.second)
                    }
                }
            }
        },
        modifier = Modifier.align(Alignment.BottomCenter)
    )

    // Cleanly anchored top-right Notifications Popover rendered directly in root overlay
    // Driven by MutableTransitionState so both enter (~240ms spring) and exit (~170ms) animate cleanly on frame 1
    if (notificationsTransitionState.currentState || notificationsTransitionState.targetState) {
        val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
        val maxPopoverWidth = (screenWidthDp - 32.dp).coerceAtMost(332.dp).coerceAtLeast(260.dp)
        BackHandler(enabled = notificationsPopupOpen) {
            closeNotificationsPopover()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { closeNotificationsPopover() }
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 58.dp, bottom = 14.dp)
        ) {
            AnimatedVisibility(
                visibleState = notificationsTransitionState,
                enter = expandVertically(
                    expandFrom = Alignment.Top,
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                ) + fadeIn(
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ),
                exit = shrinkVertically(
                    shrinkTowards = Alignment.Top,
                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                ) + fadeOut(
                    animationSpec = tween(160, easing = FastOutSlowInEasing)
                )
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant
                    ),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier.widthIn(min = 260.dp, max = maxPopoverWidth)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(tween(220, easing = FastOutSlowInEasing))
                    ) {
                            Text(
                                text = "Сповіщення",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )

                            if (notifications.isEmpty()) {
                                Text(
                                    text = "Поки що немає сповіщень",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                                )
                            } else {
                                val visibleNotifs = remember(notifications) { notifications.take(20) }
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 330.dp),
                                    contentPadding = PaddingValues(vertical = 4.dp)
                                ) {
                                    items(visibleNotifs, key = { it.id }) { notif ->
                                        val rowShape = RoundedCornerShape(14.dp)
                                        val itemAlpha by animateFloatAsState(
                                            targetValue = if (notif.isRead) 0.64f else 1f,
                                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                                            label = "notifReadAlpha_${notif.id}"
                                        )
                                        val heartScale by animateFloatAsState(
                                            targetValue = if (notif.isThanked) 1f else 0.5f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            ),
                                            label = "heartPop_${notif.id}"
                                        )

                                        Box(
                                            modifier = Modifier
                                                .animateItem()
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(rowShape)
                                                    .background(
                                                        if (!notif.isRead) {
                                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                                        } else {
                                                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.35f)
                                                        }
                                                    )
                                                    .combinedClickable(
                                                        onClick = {
                                                            focusManager.clearFocus()
                                                            keyboardController?.hide()
                                                            closeNotificationsPopover()
                                                            onOpenNotificationFilmWrapped(notif)
                                                        },
                                                        onLongClick = {
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            activeNotifMenuId = notif.id
                                                        }
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                                    .alpha(itemAlpha),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                PosterImage(
                                                    posterUrl = notif.posterUrl,
                                                    title = notif.titleUk,
                                                    cornerRadius = 8.dp,
                                                    modifier = Modifier.width(36.dp)
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    val releaseBadge = notif.releaseBadgeLabel
                                                    if (releaseBadge != null) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                        ) {
                                                            Surface(
                                                                shape = RoundedCornerShape(6.dp),
                                                                color = when (notif.type) {
                                                                    FilmNotification.TYPE_RELEASE_DIGITAL ->
                                                                        MaterialTheme.colorScheme.tertiaryContainer
                                                                    FilmNotification.TYPE_RELEASE_EPISODE ->
                                                                        if (notif.isPriorityFavorite) {
                                                                            FavoriteFlameAccent.copy(alpha = 0.16f)
                                                                        } else {
                                                                            MaterialTheme.colorScheme.secondaryContainer
                                                                        }
                                                                    else -> MaterialTheme.colorScheme.primaryContainer
                                                                }
                                                            ) {
                                                                Text(
                                                                    text = releaseBadge,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = when (notif.type) {
                                                                        FilmNotification.TYPE_RELEASE_DIGITAL ->
                                                                            MaterialTheme.colorScheme.onTertiaryContainer
                                                                        FilmNotification.TYPE_RELEASE_EPISODE ->
                                                                            if (notif.isPriorityFavorite) {
                                                                                FavoriteFlameAccent
                                                                            } else {
                                                                                MaterialTheme.colorScheme.onSecondaryContainer
                                                                            }
                                                                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                                                                    },
                                                                    maxLines = 1,
                                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                                )
                                                            }
                                                            if (notif.isPriorityFavorite) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(6.dp),
                                                                    color = FavoriteFlameAccent.copy(alpha = 0.14f)
                                                                ) {
                                                                    Row(
                                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Rounded.LocalFireDepartment,
                                                                            contentDescription = "Бажане",
                                                                            tint = FavoriteFlameAccent,
                                                                            modifier = Modifier.size(12.dp)
                                                                        )
                                                                        Text(
                                                                            text = "Бажане",
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            fontWeight = FontWeight.SemiBold,
                                                                            color = FavoriteFlameAccent,
                                                                            maxLines = 1
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    } else {
                                                        Text(
                                                            text = if (notif.isThankYou) {
                                                                "Подяка за рекомендацію"
                                                            } else {
                                                                "Від: ${notif.senderName}"
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        text = when {
                                                            notif.isReleaseAlert ->
                                                                notif.messageBody?.takeIf { it.isNotBlank() } ?: notif.titleUk
                                                            notif.isThankYou ->
                                                                notif.messageBody?.takeIf { it.isNotBlank() }
                                                                    ?: "${notif.senderName} дякує за «${notif.titleUk}»!"
                                                            else -> notif.titleUk
                                                        },
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (!notif.isRead) FontWeight.SemiBold else FontWeight.Normal,
                                                        maxLines = if (notif.isThankYou || notif.isReleaseAlert) 3 else 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (notif.isThanked && !notif.isReleaseAlert) {
                                                    Spacer(Modifier.width(6.dp))
                                                    Box(
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .graphicsLayer {
                                                                scaleX = heartScale
                                                                scaleY = heartScale
                                                            }
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Favorite,
                                                            contentDescription = "Подяку надіслано",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                } else if (!notif.isRead) {
                                                    Spacer(Modifier.width(6.dp))
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary)
                                                    )
                                                }
                                            }

                                            // Long-press action menu: release alerts show ONLY Видалити; recommendations show Перейти / Подякувати / Видалити
                                            DropdownMenu(
                                                expanded = activeNotifMenuId == notif.id,
                                                onDismissRequest = { activeNotifMenuId = null },
                                                shape = RoundedCornerShape(16.dp),
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                shadowElevation = 6.dp
                                            ) {
                                                if (!notif.isReleaseAlert) {
                                                    DropdownMenuItem(
                                                        text = { Text("Перейти") },
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(19.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            focusManager.clearFocus()
                                                            keyboardController?.hide()
                                                            closeNotificationsPopover()
                                                            onOpenNotificationFilmWrapped(notif)
                                                        }
                                                    )
                                                }
                                                if (!notif.isThankYou && !notif.isReleaseAlert) {
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = if (notif.isThanked) "Подяку надіслано" else "Подякувати",
                                                                color = if (notif.isThanked) {
                                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                                } else {
                                                                    MaterialTheme.colorScheme.onSurface
                                                                }
                                                            )
                                                        },
                                                        enabled = !notif.isThanked,
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Favorite,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(19.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            activeNotifMenuId = null
                                                            newlyThankedIds = newlyThankedIds + notif.id
                                                            viewModel.thankForRecommendation(notif) { res ->
                                                                res.fold(
                                                                    onSuccess = {
                                                                        activeBanner = ActionBannerModel.Info(
                                                                            "Подяку надіслано ${notif.senderName}"
                                                                        )
                                                                    },
                                                                    onFailure = { err ->
                                                                        activeBanner = ActionBannerModel.Info(
                                                                            err.message ?: "Помилка надсилання подяки"
                                                                        )
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    )
                                                }
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = "Видалити",
                                                            color = MaterialTheme.colorScheme.error
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DeleteOutline,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    },
                                                    onClick = {
                                                        activeNotifMenuId = null
                                                        viewModel.deleteNotification(notif.id)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    TextButton(
                                        onClick = {
                                            closeNotificationsPopover()
                                            viewModel.clearAllNotifications { res ->
                                                res.onFailure { err ->
                                                    activeBanner = ActionBannerModel.Info(
                                                        err.message ?: "Не вдалося очистити сповіщення"
                                                    )
                                                }
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Очистити всі",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

    // Grid Franchise Stack Bottom Sheet
    activeGridStackSheet?.let { stack ->
        val latestFilms = remember(films, stack.collectionId) {
            films.filter { it.collectionId == stack.collectionId }
                .sortedWith(compareBy<FilmEntity> { it.year ?: Int.MAX_VALUE }.thenBy { it.tmdbId })
        }
        val latestIndices = remember(films, latestFilms) {
            latestFilms.map { f -> films.indexOfFirst { it.id == f.id }.coerceAtLeast(0) }
        }
        val snapshotIds = remember(films) { films.map { it.id } }
        if (latestFilms.isNotEmpty()) {
            LibraryStackBottomSheet(
                stack = stack.copy(films = latestFilms, flatIndices = latestIndices),
                isCustomTab = isCustomTab,
                onDismiss = { activeGridStackSheet = null },
                onFilmClick = { flatIdx ->
                    val clickedFilm = latestFilms.getOrNull(flatIdx)
                    val scrollToThemed = stack.collectionId < 0 || (clickedFilm != null && (clickedFilm.mediaType.equals("tv", ignoreCase = true) || clickedFilm.themedEpisodesJson != "[]"))
                    onOpenFilmDetailWrapped(snapshotIds, flatIdx, false, scrollToThemed)
                },
                onToggleWatched = { f -> handleToggleWatched(f) }
            )
        } else {
            activeGridStackSheet = null
        }
    }

    // Quick Preview ModalBottomSheet
    quickPreviewFilmId?.let { previewId ->
        val previewIndex = films.indexOfFirst { it.id == previewId }
        val previewFilm = films.getOrNull(previewIndex)
        if (previewFilm != null) {
            val snapshotIds = remember(films) { films.map { it.id } }
            val sharedListNames = remember(customLists, authState.uid, authState.email) {
                val myUid = authState.uid.orEmpty()
                val myEmail = authState.email.orEmpty()
                customLists.filter { it.hasExternalMember(myUid, myEmail) }.map { it.name }.toSet()
            }
            val activeTabIsShared = remember(tabs, selectedTabId, sharedListNames) {
                val t = tabs.firstOrNull { it.id == selectedTabId }
                t != null && t.isShared && t.title in sharedListNames
            }
            val previewHasPeerOverlap = peerLibraryIndex.findMatches(
                tmdbId = previewFilm.tmdbId,
                imdbId = previewFilm.imdbId,
                originalTitle = previewFilm.originalTitle,
                year = previewFilm.year
            ).isNotEmpty()
            val previewInExplicitSharedList = !previewFilm.isPersonal ||
                previewFilm.id in sharedListFilmIds ||
                (previewFilm.tmdbId > 0 && previewFilm.tmdbId.toString() in sharedListFilmIds) ||
                isFilmShared(
                    film = previewFilm,
                    sharedListNames = sharedListNames,
                    inSharedTab = activeTabIsShared
                )
            val previewIsShared = previewHasPeerOverlap || previewInExplicitSharedList
            FilmQuickPreviewSheet(
                film = previewFilm,
                customLists = customLists.map { it.name },
                otherUsers = otherUsers,
                isSharedFilm = previewIsShared,
                warnOnSharedListDelete = previewInExplicitSharedList,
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
                onGenreClick = onOpenGenre,
                onVibeTagClick = { tag ->
                    viewModel.resetRecommendationsState()
                    activeVibeDiscoveryTag = tag
                },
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
                onOpenFullCard = { onOpenFilmDetailWrapped(snapshotIds, previewIndex, true, previewFilm.mediaType.equals("tv", ignoreCase = true) && previewFilm.themedEpisodesJson != "[]") },
                onWhereToWatch = if (prefs.showWhereToWatchButton || isTvPaired) {
                    { whereToWatchFilm = previewFilm }
                } else null,
                onEvaluateTaste = if (watchedCount >= 15 && hasGeminiKey) {
                    { viewModel.evaluateTasteForFilm(previewFilm) }
                } else null,
                onDeleteFromLibrary = {
                    val savedIndex = if (!usesGridLayout) {
                        activeListState.firstVisibleItemIndex
                    } else {
                        activeGridState.firstVisibleItemIndex
                    }
                    val savedOffset = if (!usesGridLayout) {
                        activeListState.firstVisibleItemScrollOffset
                    } else {
                        activeGridState.firstVisibleItemScrollOffset
                    }
                    lastDeletedScrollAnchor = savedIndex to savedOffset
                    viewModel.deleteFilm(previewFilm)
                    activeBanner = ActionBannerModel.Deleted(listOf(previewFilm))
                }
            )
        } else {
            quickPreviewFilmId = null
        }
    }

    // «Де подивитись» Ukrainian Streaming & CloudStream Search Bottom Sheet
    whereToWatchFilm?.let { targetFilm ->
        WhereToWatchBottomSheet(
            film = targetFilm,
            onSearch = { uk, orig, yr -> viewModel.searchStreamingLinks(uk, orig, yr) },
            onOpenOnTv = if (isTvPaired) {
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

    // Keyboard-safe «Списки та добірки» Bottom Sheet (opened from «У список» action banner button)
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

    // Gemini List Assistant Bottom Sheet (opened from tab context menu: «✨ Наповнити» / «✨ Автосортувати»)
    if (showGeminiAssistantSheet) {
        GeminiAssistantBottomSheet(
            activeTabId = geminiFillTargetTabId ?: activeTabIdForHighlight,
            customListNames = customLists.map { it.name },
            personalFilms = allFilms.filter { it.isPersonal },
            state = geminiAssistantState,
            initialMode = geminiAssistantInitialMode,
            onDismiss = { showGeminiAssistantSheet = false },
            onRunFillList = { prompt, targetFolder ->
                viewModel.runGeminiFillList(prompt, targetFolder)
            },
            onRunAutoSort = {
                viewModel.runGeminiAutoSort(onlyUncategorizedWatchlist = geminiAutoSortOnlyWatchlist)
            },
            onClearAutoSortSuggestions = {
                viewModel.clearGeminiAutoSortSuggestions()
            },
            onApplyAutoSort = { confirmed ->
                viewModel.applyGeminiAutoSort(confirmed) { updatedCount ->
                    showGeminiAssistantSheet = false
                    activeBanner = ActionBannerModel.Info(
                        if (updatedCount > 0) "Відсортовано фільмів: $updatedCount"
                        else "Змін у списках не було"
                    )
                }
            }
        )
    }

    var wasDetailOverlayOpen by remember { mutableStateOf(isDetailOverlayOpen) }
    LaunchedEffect(isDetailOverlayOpen) {
        if (wasDetailOverlayOpen && !isDetailOverlayOpen && recommendationsState.reopenOnReturn) {
            showGeminiRecommendationsSheet = true
            viewModel.clearRecommendationsReopenFlag()
        }
        wasDetailOverlayOpen = isDetailOverlayOpen
    }

    // Unified Gemini AI Recommendations Bottom Sheet (opened directly from search bar ✨ button)
    if (showGeminiRecommendationsSheet) {
        // Default Gemini/share imports to Watchlist ("Подивитись") with no auto-attached active tab filter.
        val targetListsForRec = emptyList<String>()
        GeminiRecommendationsBottomSheet(
            personalFilms = allFilms.filter { it.isPersonal },
            state = recommendationsState,
            customListNames = customLists.map { it.name },
            onDismiss = {
                viewModel.clearRecommendationsSheetStateOnExplicitClose()
                showGeminiRecommendationsSheet = false
            },
            onQueryChange = { q -> viewModel.updateRecommendationsQuery(q) },
            onChipSelect = { chip -> viewModel.selectRecommendationChip(chip) },
            onRunQuery = { prompt -> viewModel.runGeminiRecommendations(prompt) },
            onSaveScrollSnapshot = { idx, offset, reopen, wasExpanded ->
                viewModel.saveRecommendationsScrollSnapshot(idx, offset, reopen, wasExpanded)
            },
            onOpenLibraryFilm = { film ->
                showGeminiRecommendationsSheet = false
                onOpenFilmDetailWrapped(listOf(film.id), 0, false, film.mediaType.equals("tv", ignoreCase = true) && film.themedEpisodesJson != "[]")
            },
            onToggleLibraryFavorite = { film -> viewModel.toggleFavorite(film.id) },
            onToggleLibraryWatched = { film -> handleToggleWatched(film) },
            onOpenExternalFilm = { tmdbId, mediaType ->
                showGeminiRecommendationsSheet = false
                onOpenExternalFilmWrapped(tmdbId, mediaType, targetListsForRec)
            },
            onAddExternalRecommendation = { resolved, isFav ->
                viewModel.addExternalRecommendationToLibrary(
                    resolved = resolved,
                    customLists = targetListsForRec,
                    isFavorite = isFav
                ) { res ->
                    res.fold(
                        onSuccess = { added ->
                            activeBanner = ActionBannerModel.AddedFromImdb(
                                addedFilm = added,
                                folderName = targetListsForRec.firstOrNull()
                            )
                        },
                        onFailure = { err ->
                            activeBanner = ActionBannerModel.Info(
                                err.message ?: "Не вдалося додати стрічку"
                            )
                        }
                    )
                }
            },
            onBatchAddToCollections = { listNames ->
                viewModel.batchAddRecommendationsToCollections(listNames) { res ->
                    res.fold(
                        onSuccess = { count ->
                            activeBanner = ActionBannerModel.Info("Додано до ${count} списків(ів)")
                        },
                        onFailure = { err ->
                            activeBanner = ActionBannerModel.Info(err.message ?: "Не вдалося додати до списків")
                        }
                    )
                }
            }
        )
    }

    activeVibeDiscoveryTag?.let { selectedTag ->
        val targetListsForVibe = if (isCustomTab) listOf(selectedTabId) else emptyList()
        VibeDiscoveryBottomSheet(
            vibeTag = selectedTag,
            allFilms = allFilms,
            aiState = recommendationsState,
            hasAiConfigured = hasGeminiKey,
            onDismiss = { activeVibeDiscoveryTag = null },
            onRunAiDiscovery = {
                viewModel.runGeminiRecommendations("Стрічки з вайбом «$selectedTag»")
            },
            onOpenLibraryFilm = { film ->
                activeVibeDiscoveryTag = null
                onOpenFilmDetailWrapped(listOf(film.id), 0, false, film.mediaType.equals("tv", ignoreCase = true) && film.themedEpisodesJson != "[]")
            },
            onToggleLibraryFavorite = { film -> viewModel.toggleFavorite(film.id) },
            onToggleLibraryWatched = { film -> handleToggleWatched(film) },
            onOpenExternalFilm = { tmdbId, mediaType ->
                activeVibeDiscoveryTag = null
                onOpenExternalFilmWrapped(tmdbId, mediaType, targetListsForVibe)
            },
            onAddExternalRecommendation = { resolved, isFav ->
                viewModel.addExternalRecommendationToLibrary(
                    resolved = resolved,
                    customLists = targetListsForVibe,
                    isFavorite = isFav
                ) { res ->
                    res.fold(
                        onSuccess = { added ->
                            activeBanner = ActionBannerModel.AddedFromImdb(
                                addedFilm = added,
                                folderName = targetListsForVibe.firstOrNull()
                            )
                        },
                        onFailure = { err ->
                            activeBanner = ActionBannerModel.Info(
                                err.message ?: "Не вдалося додати стрічку"
                            )
                        }
                    )
                }
            }
        )
    }

    if (showGeminiKeyRequiredDialog) {
        AlertDialog(
            onDismissRequest = { showGeminiKeyRequiredDialog = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "Потрібно налаштувати ШІ",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "Щоб користуватись функціями «Наповнити», «Автосортування» та «Рекомендації», адміністратор має підключити ШІ-провайдер у Налаштуваннях.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showGeminiKeyRequiredDialog = false
                        onOpenSettingsWrapped()
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Налаштування")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGeminiKeyRequiredDialog = false }) {
                    Text("Скасувати")
                }
            }
        )
    }

    // Quick Create Custom List Dialog (with Per-User Shared Access selector)
    if (showQuickCreateListDialog) {
        QuickCreateListDialog(
            otherUsers = otherUsers,
            onDismiss = { showQuickCreateListDialog = false },
            onConfirm = { name, isShared, sharedUids, onError ->
                viewModel.createCustomList(
                    name = name,
                    isShared = isShared,
                    sharedWithUids = sharedUids
                ) { res ->
                    res.fold(
                        onSuccess = {
                            showQuickCreateListDialog = false
                            viewModel.selectTab(name.trim())
                        },
                        onFailure = { err -> onError(err.message ?: "Помилка") }
                    )
                }
            }
        )
    }

    // Per-User Shared Access Dialog (opened from tab popup bubble -> Спільний доступ)
    shareTargetTab?.let { tab ->
        val latest = customLists.find { it.name == tab.id }
        SharedListAccessDialog(
            targetKey = tab.id,
            listName = tab.title,
            initialShared = latest?.isShared ?: tab.isShared,
            initialSelectedUids = latest?.sharedWithUids ?: tab.sharedWithUids,
            otherUsers = otherUsers,
            onDismiss = { shareTargetTab = null },
            onSave = { isShared, selectedUids ->
                viewModel.updateCustomListSharing(tab.id, isShared, selectedUids)
                shareTargetTab = null
            }
        )
    }

    // Unified Tab Settings Dialog («Налаштувати» — merges rename + edit contents)
    configureTargetTab?.let { targetTab ->
        TabSettingsDialog(
            tab = targetTab,
            onDismiss = { configureTargetTab = null },
            onSaveName = { newName, onError ->
                viewModel.renameTab(targetTab, newName) { res ->
                    res.fold(
                        onSuccess = {
                            configureTargetTab = null
                            activeBanner = ActionBannerModel.Info("Вкладку перейменовано: «${newName.trim()}»")
                        },
                        onFailure = { onError(it.message ?: "Помилка") }
                    )
                }
            },
            onEditContents = {
                configureTargetTab = null
                if (targetTab.id == selectedTabId) {
                    isEditMode = true
                    selectedFilmIds = emptySet()
                } else {
                    pendingEditTabId = targetTab.id
                    scrollToTabById(targetTab.id)
                }
            }
        )
    }

    // Rename Tab Dialog (supports both built-in tabs and custom lists)
    renameTargetTab?.let { targetTab ->
        RenameListDialog(
            oldName = targetTab.title,
            onDismiss = { renameTargetTab = null },
            onConfirm = { newName, onError ->
                viewModel.renameTab(targetTab, newName) { res ->
                    res.fold(
                        onSuccess = {
                            renameTargetTab = null
                            activeBanner = ActionBannerModel.Info("Вкладку перейменовано: «${newName.trim()}»")
                        },
                        onFailure = { onError(it.message ?: "Помилка") }
                    )
                }
            }
        )
    }

    // Batch Move to Custom List Dialog (from Tab Edit Mode)
    if (showBatchMoveDialog) {
        val batchFilms = remember(films, selectedFilmIds) {
            films.filter { selectedFilmIds.contains(it.id) }.distinctBy { it.id }
        }
        AlertDialog(
            onDismissRequest = { showBatchMoveDialog = false },
            title = { Text("Додати у список (${batchFilms.size})") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    customLists.forEach { listItem ->
                        val rowShape = RoundedCornerShape(12.dp)
                        Surface(
                            shape = rowShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .clickable {
                                    viewModel.addFilmsToListBatch(batchFilms, listItem.name)
                                    showBatchMoveDialog = false
                                    exitEditMode()
                                    activeBanner = ActionBannerModel.Info(
                                        "Додано у список «${listItem.name}»: ${batchFilms.size}"
                                    )
                                }
                        ) {
                            Text(
                                text = listItem.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showBatchMoveDialog = false }) {
                    Text("Скасувати")
                }
            }
        )
    }

    // Unified Delete Tab Confirmation Dialog (built-in warning + Main tab replacement picker)
    deleteTargetTab?.let { target ->
        val remaining = tabs.filter { it.id != target.id }
        TabDeleteConfirmDialog(
            tab = target,
            remainingTabs = remaining,
            onDismiss = { deleteTargetTab = null },
            onConfirmDelete = { replacementMainId ->
                if (target.id == selectedTabId) {
                    val nextId = replacementMainId ?: remaining.firstOrNull()?.id ?: BuiltInTabs.WATCHLIST_ID
                    programmaticTargetTabId = nextId
                }
                viewModel.deleteTab(target, replacementMainId)
                deleteTargetTab = null
                activeBanner = ActionBannerModel.Info("Вкладку «${target.title}» видалено")
            }
        )
    }

    // «Оновити список» Confirmation Dialog
    if (showRefreshListConfirm && isCustomTab) {
        AlertDialog(
            onDismissRequest = { showRefreshListConfirm = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Оновити список «$selectedTabId»?") },
            text = {
                Text("Усі переглянуті фільми в цьому списку ($watchedInCurrentCustomTab) знову стануть непереглянутими, щоб ти міг переглянути добірку заново.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRefreshListConfirm = false
                        viewModel.resetWatchedInList(selectedTabId) { resetCount ->
                            activeBanner = ActionBannerModel.Info("Оновлено список: скинуто $resetCount фільмів")
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Оновити")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRefreshListConfirm = false }) {
                    Text("Скасувати")
                }
            }
        )
    }
}

@Composable
fun SharedListAccessDialog(
    listName: String,
    initialShared: Boolean,
    initialSelectedUids: List<String>,
    otherUsers: List<AppUser>,
    onDismiss: () -> Unit,
    onSave: (isShared: Boolean, selectedUids: List<String>) -> Unit,
    targetKey: String = listName
) {
    // Snapshot local dialog state strictly ONCE when opened for targetKey so live Firestore
    // updates never overwrite checkboxes or flip the switch while the user is editing.
    var isShared by remember(targetKey) { mutableStateOf(initialShared) }
    var selectedUids by remember(targetKey) { mutableStateOf(initialSelectedUids.toSet()) }
    var snapshotUsers by remember(targetKey) { mutableStateOf(otherUsers) }

    LaunchedEffect(targetKey) {
        isShared = initialShared
        selectedUids = initialSelectedUids.toSet()
        snapshotUsers = otherUsers
    }

    val usersListState = rememberLazyListState()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Спільний доступ · $listName",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Спільний список", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "Оберіть користувачів, яким буде доступний цей список",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = isShared, onCheckedChange = { isShared = it })
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Always-mounted bounded container eliminates Dialog height oscillation / shaking
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 220.dp)
                        .alpha(if (isShared) 1f else 0.45f)
                ) {
                    if (snapshotUsers.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Інших зареєстрованих користувачів поки не знайдено.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            state = usersListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(snapshotUsers, key = { it.uid }) { user ->
                                val checked = selectedUids.contains(user.uid)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = isShared) {
                                            selectedUids = if (checked) {
                                                selectedUids - user.uid
                                            } else {
                                                selectedUids + user.uid
                                            }
                                        }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        enabled = isShared,
                                        onCheckedChange = { c ->
                                            if (isShared) {
                                                selectedUids = if (c) {
                                                    selectedUids + user.uid
                                                } else {
                                                    selectedUids - user.uid
                                                }
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (user.email.isNotBlank()) {
                                            Text(
                                                text = user.email,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Скасувати") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(isShared, selectedUids.toList()) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Зберегти")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCreateListDialog(
    otherUsers: List<AppUser>,
    onDismiss: () -> Unit,
    onConfirm: (name: String, isShared: Boolean, sharedUids: List<String>, onError: (String) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var isShared by remember { mutableStateOf(false) }
    var selectedUids by remember { mutableStateOf<Set<String>>(emptySet()) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
                    .animateContentSize(
                        animationSpec = tween(240, easing = FastOutSlowInEasing)
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Новий список",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text("Назва списку") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Спільний список",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Поділитися з обраними користувачами",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = isShared,
                        onCheckedChange = { isShared = it }
                    )
                }

                AnimatedVisibility(
                    visible = isShared,
                    enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) +
                        fadeIn(tween(200, easing = FastOutSlowInEasing)),
                    exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) +
                        fadeOut(tween(150, easing = FastOutSlowInEasing))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        if (otherUsers.isEmpty()) {
                            Text(
                                text = "Інших зареєстрованих користувачів поки не знайдено.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            otherUsers.forEach { user ->
                                val checked = selectedUids.contains(user.uid)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedUids = if (checked) {
                                                selectedUids - user.uid
                                            } else {
                                                selectedUids + user.uid
                                            }
                                        }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { c ->
                                            selectedUids = if (c) selectedUids + user.uid else selectedUids - user.uid
                                        }
                                    )
                                    Column {
                                        Text(user.label, style = MaterialTheme.typography.bodyMedium)
                                        if (user.email.isNotBlank()) {
                                            Text(
                                                text = user.email,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Скасувати")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(name, isShared, selectedUids.toList()) { error = it } },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Створити")
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncingLibraryPlaceholder() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                modifier = Modifier.size(64.dp),
                strokeWidth = 3.dp,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Йде синхронізація бібліотеки, зачекайте...",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun InlineImdbSectionHeader(
    title: String = "Знайдено в IMDb",
    isLoading: Boolean,
    hasLibraryItemsAbove: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = if (hasLibraryItemsAbove) 12.dp else 2.dp,
                bottom = 2.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        )
    }
}

@Composable
private fun InlineImdbResultCard(
    item: TmdbSearchResult,
    isAdding: Boolean,
    onCardClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {}
) {
    val cardShape = RoundedCornerShape(12.dp)
    val dashColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "inlineImdbScale"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .drawBehind {
                val strokeWidth = 1.dp.toPx()
                val radiusPx = 12.dp.toPx()
                drawRoundRect(
                    color = dashColor,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(
                        width = strokeWidth,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 9f), 0f)
                    )
                )
            }
            .clip(cardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onCardClick
            ),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PosterImage(
                posterUrl = item.posterUrl,
                title = item.title,
                cornerRadius = 10.dp,
                modifier = Modifier.width(54.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.originalTitle.isNotBlank() &&
                    !item.originalTitle.equals(item.title, ignoreCase = true)
                ) {
                    Text(
                        text = item.originalTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Compact «IMDb» badge distinguishing external results from saved library items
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
                        text = if (item.year != null) "${item.category.labelUk} • ${item.year}" else item.category.labelUk,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Formatters.formatImdbRating(item.voteAverage)?.let { r ->
                    Spacer(Modifier.height(3.dp))
                    ImdbRatingInline(ratingText = r, labelSuffix = "")
                }
            }
            Spacer(Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FavoriteFlameButton(
                    isFavorite = isFavorite,
                    onToggle = onToggleFavorite
                )

                val addBtnShape = RoundedCornerShape(10.dp)
                Surface(
                    shape = addBtnShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(addBtnShape)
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
    }
}

@Composable
private fun EmptyLibraryPlaceholder(
    hasQueryOrFilters: Boolean,
    onReset: () -> Unit,
    onFocusSearch: () -> Unit,
    onGeminiFill: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Movie,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (hasQueryOrFilters) "Нічого не знайдено" else "Тут поки порожньо",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (hasQueryOrFilters) {
                "Спробуйте змінити пошуковий запит або скинути активні фільтри."
            } else {
                "Введіть назву в пошуку вище, щоб знайти фільм, серіал чи мультфільм у IMDb, або поділіться скриншотом."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        if (hasQueryOrFilters) {
            TextButton(onClick = onReset) {
                Text("Скинути пошук і фільтри")
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onGeminiFill != null) {
                    val fillShape = RoundedCornerShape(12.dp)
                    Surface(
                        shape = fillShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .clip(fillShape)
                            .clickable(onClick = onGeminiFill)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Наповнити",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Button(
                    onClick = onFocusSearch,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Знайти у IMDb")
                }
            }
        }
    }
}

@Composable
private fun TabSettingsDialog(
    tab: LibraryTab,
    onDismiss: () -> Unit,
    onSaveName: (String, (String) -> Unit) -> Unit,
    onEditContents: () -> Unit
) {
    var nameValue by remember(tab.id, tab.title) { mutableStateOf(tab.title) }
    var error by remember(tab.id) { mutableStateOf<String?>(null) }
    var isSaving by remember(tab.id) { mutableStateOf(false) }
    val hasNameChange = nameValue.trim().isNotEmpty() && nameValue.trim() != tab.title

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Налаштувати підбірку",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nameValue,
                    onValueChange = {
                        if (!isSaving) {
                            nameValue = it
                            error = null
                        }
                    },
                    enabled = !isSaving,
                    label = { Text("Назва підбірки") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                AnimatedVisibility(visible = !isSaving && error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                val editRowShape = RoundedCornerShape(12.dp)
                Surface(
                    shape = editRowShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(editRowShape)
                        .clickable(enabled = !isSaving, onClick = onEditContents)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Checklist,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Редагувати наповнення",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Вибрати фільми, змінити статус або видалити",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isSaving) return@Button
                    val trimmed = nameValue.trim()
                    if (trimmed.isEmpty() || trimmed == tab.title) {
                        onDismiss()
                        return@Button
                    }
                    isSaving = true
                    error = null
                    onSaveName(trimmed) { errMsg ->
                        isSaving = false
                        error = errMsg
                    }
                },
                enabled = !isSaving && nameValue.isNotBlank(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    when {
                        isSaving -> "Збереження..."
                        hasNameChange -> "Зберегти"
                        else -> "Готово"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSaving,
                onClick = onDismiss
            ) {
                Text("Скасувати")
            }
        }
    )
}

@Composable
fun RenameListDialog(
    oldName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, (String) -> Unit) -> Unit
) {
    var value by remember(oldName) { mutableStateOf(oldName) }
    var error by remember(oldName) { mutableStateOf<String?>(null) }
    var isSaving by remember(oldName) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Перейменувати список") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = {
                        if (!isSaving) {
                            value = it
                            error = null
                        }
                    },
                    enabled = !isSaving,
                    label = { Text("Назва списку") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                AnimatedVisibility(visible = !isSaving && error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isSaving) return@Button
                    val trimmed = value.trim()
                    if (trimmed.isEmpty()) return@Button
                    if (trimmed == oldName) {
                        onDismiss()
                        return@Button
                    }
                    // Freeze validation and lock inputs immediately so duplicate error never flashes while dismissing
                    isSaving = true
                    error = null
                    onConfirm(trimmed) { errMsg ->
                        isSaving = false
                        error = errMsg
                    }
                },
                enabled = !isSaving && value.isNotBlank(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(if (isSaving) "Збереження..." else "Зберегти")
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSaving,
                onClick = onDismiss
            ) {
                Text("Скасувати")
            }
        }
    )
}
