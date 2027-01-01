package ua.kinoteka.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ua.kinoteka.app.BuildConfig
import ua.kinoteka.app.data.local.CustomListEntity
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.AiProviderSettings
import ua.kinoteka.app.data.model.AiRoutingConfig
import ua.kinoteka.app.data.model.AppUser
import ua.kinoteka.app.data.model.BuiltInTabs
import ua.kinoteka.app.data.model.BulkImportProgress
import ua.kinoteka.app.data.model.BulkImportSummary
import ua.kinoteka.app.data.model.ImportHistoryEntry
import ua.kinoteka.app.data.model.FilmNotification
import ua.kinoteka.app.data.model.FirebaseCustomConfig
import ua.kinoteka.app.data.model.GeminiFillSummary
import ua.kinoteka.app.data.model.GeminiRecommendationItem
import ua.kinoteka.app.data.model.MediaCategory
import ua.kinoteka.app.data.model.PeerLibraryIndex
import ua.kinoteka.app.data.model.ResolvedExternalRecommendation
import ua.kinoteka.app.data.model.ResolvedPlotMatch
import ua.kinoteka.app.data.model.SearchQueryParser
import ua.kinoteka.app.data.model.SharedAccountMatch
import ua.kinoteka.app.data.model.SimilarFilmItem
import ua.kinoteka.app.data.model.SortDirection
import ua.kinoteka.app.data.model.SortField
import ua.kinoteka.app.data.model.SpecialEpisodeItem
import ua.kinoteka.app.data.model.TasteDiagnosticsSnapshot
import ua.kinoteka.app.data.model.TasteEvaluationResult
import ua.kinoteka.app.data.model.TmdbCollectionDetails
import ua.kinoteka.app.data.model.TmdbCollectionSearchResult
import ua.kinoteka.app.data.model.TmdbDiscoverQuery
import ua.kinoteka.app.data.model.TmdbSearchResult
import ua.kinoteka.app.data.model.ViewMode
import ua.kinoteka.app.data.preferences.UserPreferences
import ua.kinoteka.app.data.remote.FirebaseAuthSnapshot
import ua.kinoteka.app.data.remote.FirebaseManager
import ua.kinoteka.app.data.remote.SharedSyncStats
import ua.kinoteka.app.data.remote.StreamingSearchResult
import ua.kinoteka.app.data.repository.KinotekaRepository
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.AutoBackupInfo
import ua.kinoteka.app.util.BackupRestoreSummary
import ua.kinoteka.app.util.BulkImportParser
import ua.kinoteka.app.util.LogSource
import ua.kinoteka.app.util.Formatters
import ua.kinoteka.app.ui.util.planBatchCollectionAssignment
import ua.kinoteka.app.util.InstallLaunchOutcome
import ua.kinoteka.app.util.OtaReleaseInfo
import ua.kinoteka.app.util.OtaUpdateManager
import ua.kinoteka.app.util.QuickSignInApplyOutcome
import ua.kinoteka.app.util.UniversalConfigImport
import java.text.Collator
import java.util.Locale

data class LibraryTab(
    val id: String,
    val title: String,
    val isBuiltIn: Boolean,
    val isShared: Boolean,
    val sharedWithUids: List<String>,
    val count: Int,
    val isMain: Boolean = false
)

data class FilterState(
    val sortField: SortField = SortField.DATE_ADDED,
    val sortDirection: SortDirection = SortDirection.DESC,
    val onlyFavorites: Boolean = false,
    val onlyLiked: Boolean = false,
    val selectedCategories: Set<MediaCategory> = emptySet(),
    val selectedGenres: Set<String> = emptySet(),
    val excludedGenres: Set<String> = emptySet(),
    val selectedCountry: String? = null,
    val excludedCountries: Set<String> = emptySet(),
    val selectedYears: Set<Int> = emptySet(),
    val excludedYears: Set<Int> = emptySet(),
    val minImdb: Double? = null,
    val notInLibraryMode: Boolean = false
) {
    val activeFilterCount: Int
        get() = (if (onlyFavorites) 1 else 0) +
            (if (onlyLiked) 1 else 0) +
            selectedCategories.size +
            selectedGenres.size +
            excludedGenres.size +
            (if (selectedCountry != null) 1 else 0) +
            excludedCountries.size +
            selectedYears.size +
            excludedYears.size +
            (if (minImdb != null) 1 else 0) +
            (if (notInLibraryMode) 1 else 0)

    val hasActiveFilters: Boolean
        get() = activeFilterCount > 0
}

sealed class LibraryDisplayItem {
    abstract val stableKey: String

    data class Single(
        val film: FilmEntity,
        val flatIndex: Int
    ) : LibraryDisplayItem() {
        override val stableKey: String get() = film.id
    }

    data class Stack(
        val collectionId: Int,
        val collectionName: String,
        val films: List<FilmEntity>,
        val flatIndices: List<Int>
    ) : LibraryDisplayItem() {
        override val stableKey: String get() = "stack_$collectionId"
    }
}

data class LibraryFacets(
    val genres: List<String> = emptyList(),
    val countries: List<String> = emptyList(),
    val years: List<Int> = emptyList()
)

data class TmdbSearchUiState(
    val query: String = "",
    val results: List<TmdbSearchResult> = emptyList(),
    val collections: List<TmdbCollectionSearchResult> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val addingIds: Set<String> = emptySet()
)

data class DiscoverUiState(
    val results: List<TmdbSearchResult> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

data class BulkImportUiState(
    val isRunning: Boolean = false,
    val progress: BulkImportProgress? = null,
    val summary: BulkImportSummary? = null,
    val error: String? = null
)

data class GeminiAssistantUiState(
    val isLoading: Boolean = false,
    val progressCurrent: Int = 0,
    val progressTotal: Int = 0,
    val progressText: String = "",
    val fillSummary: GeminiFillSummary? = null,
    val autoSortSuggestions: Map<String, List<String>>? = null,
    val error: String? = null
)

data class GeminiRecommendationsUiState(
    val query: String = "",
    val selectedChip: String? = null,
    val isLoading: Boolean = false,
    val fromLibrary: List<GeminiRecommendationItem> = emptyList(),
    val fromImdb: List<ResolvedExternalRecommendation> = emptyList(),
    val addingKeys: Set<String> = emptySet(),
    val addedFilmIdsByKey: Map<String, String> = emptyMap(),
    val scrollFirstVisibleItemIndex: Int = 0,
    val scrollFirstVisibleItemScrollOffset: Int = 0,
    val wasExpanded: Boolean = false,
    val reopenOnReturn: Boolean = false,
    val error: String? = null
)

data class PlotSearchUiState(
    val query: String = "",
    val isLoading: Boolean = false,
    val results: List<ResolvedPlotMatch> = emptyList(),
    val error: String? = null
)

data class OtaUpdateUiState(
    val isChecking: Boolean = false,
    val availableRelease: OtaReleaseInfo? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Int = 0,
    val error: String? = null
)

/**
 * Groups 2+ movies sharing the same TMDB [FilmEntity.collectionId] or TV/animated series episodes
 * (including season 0 specials) belonging to the same show into a chronological
 * [LibraryDisplayItem.Stack] at the first item's position in the current sort order.
 *
 * Season 0 specials (e.g. Doctor Who S00E01..E04) share the `special_tv_<tmdbId>` stack key with the
 * rest of the show's episodes so they collapse under one series stack instead of rendering as flat cards.
 * The parent series card itself (season 0, episode 0) is intentionally excluded from the stack.
 */
fun groupFilmsForStacks(films: List<FilmEntity>): List<LibraryDisplayItem> {
    val grouped = mutableMapOf<String, MutableList<Pair<Int, FilmEntity>>>()

    // 1. First pass: group by collectionId (movie franchise) or by series stack key / parentCanonicalKey / parentTmdbId / tmdbId for TV items.
    films.forEachIndexed { idx, film ->
        val groupKey = when {
            film.collectionId != null && film.collectionId > 0 -> "col_${film.collectionId}"
            film.mediaType.equals("tv", ignoreCase = true) || film.id.startsWith("special_") || film.parentTmdbId > 0 || film.seriesStackKey.isNotBlank() || film.parentCanonicalKey.isNotBlank() -> {
                val baseId = when {
                    film.seriesStackKey.isNotBlank() -> film.seriesStackKey
                    film.parentCanonicalKey.isNotBlank() -> film.parentCanonicalKey
                    film.parentTmdbId > 0 -> film.parentTmdbId.toString()
                    film.tmdbId > 0 -> film.tmdbId.toString()
                    else -> film.id.substringBefore("_S")
                }
                "special_tv_$baseId"
            }
            else -> null
        }
        if (groupKey != null) {
            grouped.getOrPut(groupKey) { mutableListOf() }.add(idx to film)
        }
    }

    val emittedGroups = mutableSetOf<String>()
    val result = mutableListOf<LibraryDisplayItem>()

    films.forEachIndexed { idx, film ->
        val groupKey = when {
            film.collectionId != null && film.collectionId > 0 -> "col_${film.collectionId}"
            film.mediaType.equals("tv", ignoreCase = true) || film.id.startsWith("special_") || film.parentTmdbId > 0 || film.seriesStackKey.isNotBlank() || film.parentCanonicalKey.isNotBlank() -> {
                val baseId = when {
                    film.seriesStackKey.isNotBlank() -> film.seriesStackKey
                    film.parentCanonicalKey.isNotBlank() -> film.parentCanonicalKey
                    film.parentTmdbId > 0 -> film.parentTmdbId.toString()
                    film.tmdbId > 0 -> film.tmdbId.toString()
                    else -> film.id.substringBefore("_S")
                }
                "special_tv_$baseId"
            }
            else -> null
        }
        val bucket = if (groupKey != null) grouped[groupKey] else null
        if (groupKey != null && bucket != null && bucket.size >= 2) {
            if (emittedGroups.add(groupKey)) {
                val chronological = bucket.sortedWith(
                    compareBy<Pair<Int, FilmEntity>> { it.second.year ?: Int.MAX_VALUE }
                        .thenBy { it.second.seasonNumber }
                        .thenBy { it.second.episodeNumber }
                        .thenBy { it.second.addedAt }
                )
                val numericColId = if (groupKey.startsWith("col_")) {
                    film.collectionId ?: (groupKey.substringAfter("col_").toIntOrNull() ?: -film.tmdbId)
                } else {
                    -film.tmdbId
                }
                val baseSeriesName = chronological.firstNotNullOfOrNull { it.second.collectionName?.takeIf { n -> n.isNotBlank() } }
                    ?: chronological.firstOrNull { it.second.seasonNumber > 0 }?.second?.titleUk?.substringBefore(":")
                    ?: chronological.first().second.titleUk.substringBefore(":")
                val isSpecialsGroup = groupKey.startsWith("special_tv_") && chronological.all { it.second.seasonNumber == 0 && it.second.episodeNumber > 0 }
                val colName = if (isSpecialsGroup && !baseSeriesName.contains("Спецвипуски", ignoreCase = true)) {
                    "$baseSeriesName (Спецвипуски)"
                } else {
                    baseSeriesName
                }

                result.add(
                    LibraryDisplayItem.Stack(
                        collectionId = numericColId,
                        collectionName = colName,
                        films = chronological.map { it.second },
                        flatIndices = chronological.map { it.first }
                    )
                )
            }
        } else {
            val inEmittedGroup = groupKey != null && emittedGroups.contains(groupKey)
            if (!inEmittedGroup) {
                result.add(LibraryDisplayItem.Single(film = film, flatIndex = idx))
            }
        }
    }
    return result
}

@OptIn(FlowPreview::class)
class MainViewModel(private val repository: KinotekaRepository) : ViewModel() {

    private val ukCollator = Collator.getInstance(Locale("uk", "UA")).apply {
        strength = Collator.PRIMARY
    }

    private val _prefsLoaded = MutableStateFlow(false)
    val prefsLoaded: StateFlow<Boolean> = _prefsLoaded.asStateFlow()

    val savedPreferences: StateFlow<UserPreferences> = repository.preferences
        .onEach { _prefsLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    private val _previewPreferences = MutableStateFlow<UserPreferences?>(null)

    /** Live effective preferences (reflecting active Settings live preview before Save/Cancel). */
    val preferences: StateFlow<UserPreferences> = combine(
        savedPreferences,
        _previewPreferences
    ) { saved, preview ->
        preview ?: saved
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val authState: StateFlow<FirebaseAuthSnapshot> = repository.authState
    val isSyncing: StateFlow<Boolean> = repository.isSyncing
    val sharedSyncStats: StateFlow<SharedSyncStats> = repository.sharedSyncStats

    val registeredUsers: StateFlow<List<AppUser>> = repository.registeredUsers

    val usersByUid: StateFlow<Map<String, AppUser>> = registeredUsers
        .map { list -> list.associateBy { it.uid } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val isCurrentUserAdmin: StateFlow<Boolean> = combine(
        registeredUsers,
        authState
    ) { users, auth ->
        val meUid = auth.uid.orEmpty()
        val meDoc = users.firstOrNull { it.uid == meUid }
        auth.isSignedIn && meDoc?.isAdmin == true
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** All users (excluding self) for Admin management UI — active first, then pending, alphabetically. */
    val adminManagedUsers: StateFlow<List<AppUser>> = combine(
        registeredUsers,
        authState
    ) { users, auth ->
        val meUid = auth.uid
        users.filter { it.uid != meUid }
            .sortedWith(compareBy<AppUser> { it.isPending }.thenBy { it.label.lowercase() })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * Visibility-filtered user list for list sharing & in-app recommendations:
     * - Admin (synced `users/{uid}.isAdmin == true`) sees all users.
     * - Non-admin users only see users in their `allowedContacts`.
     * - Legacy accounts with uninitialized (`null`) `allowedContacts` default to seeing Admin.
     */
    val otherRegisteredUsers: StateFlow<List<AppUser>> = combine(
        registeredUsers,
        authState,
        preferences
    ) { users, auth, prefs ->
        val meUid = auth.uid?.trim().orEmpty()
        val meEmail = auth.email?.trim()?.lowercase().orEmpty()
        val meDoc = users.firstOrNull { it.uid == meUid }
        val selfNames = buildSet {
            meDoc?.displayName?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { add(it) }
            meDoc?.label?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { add(it) }
            auth.displayName?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { add(it) }
            prefs.displayName.trim().lowercase().takeIf { it.isNotBlank() && it != "користувач" }?.let { add(it) }
        }
        val others = users.filter { candidate ->
            if (meUid.isNotBlank() && candidate.uid == meUid) return@filter false
            if (meEmail.isNotBlank() && candidate.normalizedEmail == meEmail) return@filter false
            val candName = candidate.displayName.trim().lowercase()
            val candLabel = candidate.label.trim().lowercase()
            if (selfNames.isNotEmpty() && (candName in selfNames || candLabel in selfNames)) {
                return@filter false
            }
            true
        }
        if (meDoc?.isAdmin == true) {
            return@combine others
        }
        val allowed = meDoc?.allowedContacts
        if (allowed == null) {
            // Backward compatibility: preserve visibility with Admin by default for existing accounts
            others.filter { it.isAdmin }
        } else {
            others.filter { candidate ->
                allowed.any { entry -> candidate.matchesIdentifier(entry) }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val notifications: StateFlow<List<FilmNotification>> = repository.notifications
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val unreadNotificationsCount: StateFlow<Int> = notifications
        .map { list -> list.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val hasGeminiKey: StateFlow<Boolean> = preferences
        .map { p ->
            p.aiRoutingConfig.hasAnyConfiguredProvider(
                defaultGeminiKey = p.geminiApiKeyOverride.ifBlank { BuildConfig.DEFAULT_GEMINI_API_KEY }
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, BuildConfig.DEFAULT_GEMINI_API_KEY.isNotBlank())

    val allFilms: StateFlow<List<FilmEntity>> = repository.allFilms
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allFilmIds: StateFlow<Set<String>> = allFilms
        .map { list -> list.filter { it.isPersonal }.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val watchedCount: StateFlow<Int> = allFilms
        .map { list -> list.count { it.isPersonal && it.isWatched } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val customLists: StateFlow<List<CustomListEntity>> = repository.customLists
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val tasteDiagnostics: StateFlow<TasteDiagnosticsSnapshot> = repository.tasteDiagnostics

    /**
     * Explicit `shared_lists` film IDs where the shared list has at least one external member
     * (`uid != currentUid` / `email != currentEmail`).
     */
    val sharedListFilmIds: StateFlow<Set<String>> = combine(
        repository.sharedListFilmIds,
        allFilms,
        customLists,
        authState
    ) { repoIds, films, lists, auth ->
        val meUid = auth.uid.orEmpty().trim()
        val meEmail = auth.email.orEmpty().trim().lowercase()
        val sharedNames = lists
            .filter { it.hasExternalMember(meUid, meEmail) }
            .map { it.name.trim().lowercase() }
            .toSet()
        buildSet {
            addAll(repoIds)
            films.forEach { f ->
                if (!f.isPersonal || f.customLists.any { it.trim().lowercase() in sharedNames }) {
                    add(f.id)
                    if (f.tmdbId > 0) add(f.tmdbId.toString())
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /**
     * Cross-account indexed lookup built ONLY from strictly external visible peer accounts'
     * `users/{otherUid}/films` libraries (excluding current UID, email, and username).
     */
    val peerLibraryIndex: StateFlow<PeerLibraryIndex> = combine(
        repository.peerFilmsSnapshot,
        otherRegisteredUsers,
        authState,
        preferences
    ) { peerFilmsMap, visiblePeers, auth, prefs ->
        if (visiblePeers.isEmpty() || peerFilmsMap.isEmpty()) {
            return@combine PeerLibraryIndex()
        }
        val meUid = auth.uid?.trim().orEmpty()
        val meEmail = auth.email?.trim()?.lowercase().orEmpty()
        val selfNames = buildSet {
            auth.displayName?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.let { add(it) }
            prefs.displayName.trim().lowercase().takeIf { it.isNotBlank() && it != "користувач" }?.let { add(it) }
        }
        val visibleByUid = visiblePeers
            .filter { peer ->
                if (peer.isPending || peer.uid.isBlank()) return@filter false
                if (meUid.isNotBlank() && peer.uid == meUid) return@filter false
                if (meEmail.isNotBlank() && peer.normalizedEmail == meEmail) return@filter false
                if (selfNames.isNotEmpty() && (peer.displayName.trim().lowercase() in selfNames || peer.label.trim().lowercase() in selfNames)) {
                    return@filter false
                }
                true
            }
            .associateBy { it.uid }
        if (visibleByUid.isEmpty()) return@combine PeerLibraryIndex()

        val byTmdbId = mutableMapOf<Int, MutableList<SharedAccountMatch>>()
        val byImdbId = mutableMapOf<String, MutableList<SharedAccountMatch>>()
        val byTitleYear = mutableMapOf<String, MutableList<SharedAccountMatch>>()

        peerFilmsMap.forEach { (peerUid, records) ->
            val peerUser = visibleByUid[peerUid] ?: return@forEach
            val peerLabel = peerUser.label
            records.forEach { rec ->
                val match = SharedAccountMatch(
                    uid = peerUid,
                    displayName = peerLabel,
                    addedAt = rec.addedAt,
                    isWatched = rec.isWatched
                )
                if (rec.tmdbId > 0) {
                    val list = byTmdbId.getOrPut(rec.tmdbId) { mutableListOf() }
                    if (list.none { it.uid == peerUid }) list.add(match)
                }
                val normImdb = rec.imdbId?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
                if (normImdb != null) {
                    val list = byImdbId.getOrPut(normImdb) { mutableListOf() }
                    if (list.none { it.uid == peerUid }) list.add(match)
                }
                val normOrig = rec.originalTitle.trim().lowercase()
                if (normOrig.isNotBlank() && rec.year != null) {
                    val key = "${normOrig}_${rec.year}"
                    val list = byTitleYear.getOrPut(key) { mutableListOf() }
                    if (list.none { it.uid == peerUid }) list.add(match)
                }
            }
        }
        PeerLibraryIndex(
            byTmdbId = byTmdbId,
            byImdbId = byImdbId,
            byTitleYear = byTitleYear
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, PeerLibraryIndex())

    init {
        // Observe visible peer accounts according to Admin visibility settings and sync their libraries
        viewModelScope.launch {
            otherRegisteredUsers.collect { visiblePeers ->
                repository.syncVisiblePeerLibraries(visiblePeers)
            }
        }
    }

    private val _selectedTabId = MutableStateFlow(BuiltInTabs.WATCHLIST_ID)
    val selectedTabId: StateFlow<String> = _selectedTabId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _filterPanelExpanded = MutableStateFlow(false)
    val filterPanelExpanded: StateFlow<Boolean> = _filterPanelExpanded.asStateFlow()

    private val _filterState = MutableStateFlow(FilterState())
    val filterState: StateFlow<FilterState> = _filterState.asStateFlow()

    private val _transientFilm = MutableStateFlow<FilmEntity?>(null)
    val transientFilm: StateFlow<FilmEntity?> = _transientFilm.asStateFlow()

    private val _isOpeningExternalFilm = MutableStateFlow(false)
    val isOpeningExternalFilm: StateFlow<Boolean> = _isOpeningExternalFilm.asStateFlow()

    // App requires Firebase login: wait until DataStore + Firebase initialization complete, then require sign-in
    val shouldShowLoginDialog: StateFlow<Boolean> = combine(
        prefsLoaded,
        authState
    ) { loaded, auth ->
        if (!loaded || !auth.isInitialized) return@combine false
        !auth.isSignedIn
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val libraryFacets: StateFlow<LibraryFacets> = allFilms.map { films ->
        val genres = films.flatMap { it.genres }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedWith { a, b -> ukCollator.compare(a, b) }

        val localizedCountries = films.flatMap { it.countries }
            .map { Formatters.localizeCountry(it) }
            .filter { it.isNotBlank() }
            .distinct()
        val hasUsa = localizedCountries.any { it.equals("США", ignoreCase = true) }
        val otherCountries = localizedCountries
            .filterNot { it.equals("США", ignoreCase = true) }
            .sortedWith { a, b -> ukCollator.compare(a, b) }
        val orderedCountries = if (hasUsa) listOf("США") + otherCountries else otherCountries

        val years = films.mapNotNull { it.year }.distinct().sortedDescending()
        LibraryFacets(genres = genres, countries = orderedCountries, years = years)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LibraryFacets())

    private val _optimisticTabOrder = MutableStateFlow<List<String>?>(null)
    private var initialMainTabApplied = false

    val orderedTabs: StateFlow<List<LibraryTab>> = combine(
        preferences,
        _optimisticTabOrder,
        customLists,
        allFilms
    ) { prefs, optimisticOrder, custom, films ->
        val customByName = custom.associateBy { it.name }
        val customNames = custom.map { it.name }
        val visibleBuiltIns = BuiltInTabs.defaultOrder.filterNot { prefs.hiddenBuiltInTabs.contains(it) }
        val allAvailableIds = (visibleBuiltIns + customNames).ifEmpty {
            listOf(BuiltInTabs.WATCHLIST_ID)
        }
        val availableSet = allAvailableIds.toSet()
        val effectiveOrder = optimisticOrder ?: prefs.tabOrder

        // Unified ordering across ALL tabs (built-in + custom/shared)
        val orderedIds = buildList {
            effectiveOrder.forEach { id ->
                if (availableSet.contains(id) && !contains(id)) add(id)
            }
            allAvailableIds.forEach { id ->
                if (!contains(id)) add(id)
            }
        }
        val resolvedMainTabId = prefs.mainTabId.takeIf { orderedIds.contains(it) } ?: orderedIds.first()

        orderedIds.map { tabId ->
            val count = when (tabId) {
                BuiltInTabs.WATCHLIST_ID -> films.count { it.isPersonal && it.inWatchlist && !it.isWatched }
                BuiltInTabs.WATCHED_ID -> films.count { it.isPersonal && it.isWatched }
                BuiltInTabs.REWATCH_ID -> films.count { it.isPersonal && it.isWatched && it.isRewatch }
                else -> films.count { it.customLists.contains(tabId) }
            }
            val entity = customByName[tabId]
            LibraryTab(
                id = tabId,
                title = prefs.builtInTabTitles[tabId]?.takeIf { it.isNotBlank() }
                    ?: BuiltInTabs.labelFor(tabId),
                isBuiltIn = BuiltInTabs.isBuiltIn(tabId),
                isShared = entity?.isShared ?: false,
                sharedWithUids = entity?.sharedWithUids.orEmpty(),
                count = count,
                isMain = tabId == resolvedMainTabId
            )
        }
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val orderedCustomLists: StateFlow<List<CustomListEntity>> = combine(
        preferences,
        _optimisticTabOrder,
        customLists
    ) { prefs, optimisticOrder, custom ->
        val customByName = custom.associateBy { it.name }
        val names = custom.map { it.name }
        val effectiveOrder = optimisticOrder ?: prefs.tabOrder
        val orderedNames = buildList {
            effectiveOrder.forEach { id ->
                if (!BuiltInTabs.isBuiltIn(id) && names.contains(id) && !contains(id)) add(id)
            }
            names.forEach { id ->
                if (!contains(id)) add(id)
            }
        }
        orderedNames.mapNotNull { customByName[it] }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filteredFilms: StateFlow<List<FilmEntity>> = combine(
        allFilms,
        selectedTabId,
        searchQuery,
        filterState
    ) { films, tabId, query, filter ->
        computeFilmsForTab(films, tabId, query, filter)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun computeFilmsForTab(
        films: List<FilmEntity>,
        tabId: String,
        query: String,
        filter: FilterState
    ): List<FilmEntity> {
        val isCustomTab = !BuiltInTabs.isBuiltIn(tabId)
        val tabFilms = when (tabId) {
            BuiltInTabs.WATCHLIST_ID -> films.filter { it.isPersonal && it.inWatchlist && !it.isWatched }
            BuiltInTabs.WATCHED_ID -> films.filter { it.isPersonal && it.isWatched }
            BuiltInTabs.REWATCH_ID -> films.filter { it.isPersonal && it.isWatched && it.isRewatch }
            else -> films.filter { it.customLists.contains(tabId) }
        }
        val sorted = applySearchFilterAndSort(tabFilms, query, filter)
        return if (isCustomTab) {
            val (watched, unwatched) = sorted.partition { it.isWatched }
            unwatched + watched
        } else {
            sorted
        }
    }

    private val _selectedSearchFolder = MutableStateFlow<String?>(null)
    val selectedSearchFolder: StateFlow<String?> = _selectedSearchFolder.asStateFlow()

    // --- Unified Library + Inline IMDb Search & Collections ---
    private val _inlineImdbState = MutableStateFlow(TmdbSearchUiState())
    val inlineImdbState: StateFlow<TmdbSearchUiState> = _inlineImdbState.asStateFlow()

    val inlineImdbResults: StateFlow<List<TmdbSearchResult>> = combine(
        inlineImdbState,
        filterState,
        allFilms,
        _searchQuery
    ) { state, filter, films, query ->
        filterTmdbCandidates(
            candidates = state.results,
            filter = filter,
            allLibraryFilms = films,
            rawQuery = query
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _collectionDetailsMap = MutableStateFlow<Map<Int, TmdbCollectionDetails>>(emptyMap())
    val collectionDetailsMap: StateFlow<Map<Int, TmdbCollectionDetails>> = _collectionDetailsMap.asStateFlow()

    val filteredImdbCollections: StateFlow<List<TmdbCollectionSearchResult>> = combine(
        inlineImdbState,
        collectionDetailsMap,
        allFilmIds
    ) { state, detailsMap, libIds ->
        state.collections.filter { col ->
            val details = detailsMap[col.collectionId]
            if (details == null) {
                true
            } else {
                // Exclude single-item collections or collections where all parts are already in library
                details.parts.size >= 2 && details.parts.any { !libIds.contains(it.compositeId) }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _loadingCollectionIds = MutableStateFlow<Set<Int>>(emptySet())
    val loadingCollectionIds: StateFlow<Set<Int>> = _loadingCollectionIds.asStateFlow()

    private val _addingCollectionIds = MutableStateFlow<Set<Int>>(emptySet())
    val addingCollectionIds: StateFlow<Set<Int>> = _addingCollectionIds.asStateFlow()

    // --- «Не в бібліотеці» TMDB Discover & Search Mode ---
    private val _discoverState = MutableStateFlow(DiscoverUiState())
    val discoverState: StateFlow<DiscoverUiState> = _discoverState.asStateFlow()

    val discoverResults: StateFlow<List<TmdbSearchResult>> = combine(
        discoverState,
        filterState,
        allFilms,
        _searchQuery
    ) { state, filter, films, query ->
        filterTmdbCandidates(
            candidates = state.results,
            filter = filter,
            allLibraryFilms = films,
            rawQuery = query
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // --- Manual IMDb/TMDB Search ---
    private val _tmdbSearchState = MutableStateFlow(TmdbSearchUiState())
    val tmdbSearchState: StateFlow<TmdbSearchUiState> = _tmdbSearchState.asStateFlow()
    private val _tmdbQueryInput = MutableStateFlow("")

    // --- Bulk Import ---
    private val _bulkImportState = MutableStateFlow(BulkImportUiState())
    val bulkImportState: StateFlow<BulkImportUiState> = _bulkImportState.asStateFlow()

    val importHistory: StateFlow<List<ImportHistoryEntry>> = repository.importHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Gemini List Assistant, AI Recommendations & Plot Search ---
    private val _geminiAssistantState = MutableStateFlow(GeminiAssistantUiState())
    val geminiAssistantState: StateFlow<GeminiAssistantUiState> = _geminiAssistantState.asStateFlow()

    private val _recommendationsState = MutableStateFlow(GeminiRecommendationsUiState())
    val recommendationsState: StateFlow<GeminiRecommendationsUiState> = _recommendationsState.asStateFlow()

    private val _plotSearchState = MutableStateFlow(PlotSearchUiState())
    val plotSearchState: StateFlow<PlotSearchUiState> = _plotSearchState.asStateFlow()

    // --- OTA Updates ---
    private val _otaState = MutableStateFlow(OtaUpdateUiState())
    val otaState: StateFlow<OtaUpdateUiState> = _otaState.asStateFlow()
    private var startupOtaCheckDone = false
    private var hasDismissedUpdateInSession = false

    init {
        // Open user's configured Main tab by default once preferences and tabs are loaded
        viewModelScope.launch {
            combine(prefsLoaded, orderedTabs) { loaded, tabs -> loaded to tabs }
                .collect { (loaded, tabs) ->
                    if (loaded && tabs.isNotEmpty() && !initialMainTabApplied) {
                        val mainTab = tabs.firstOrNull { it.isMain } ?: tabs.first()
                        initialMainTabApplied = true
                        _selectedTabId.value = mainTab.id
                    }
                }
        }

        // Unified search bar inline bilingual IMDb + parallel TMDB Collections lookup (450ms debounce, >= 2 chars)
        viewModelScope.launch {
            combine(
                _searchQuery.map { it.trim() },
                _filterState.map { it.selectedYears.singleOrNull() }
            ) { q, yearFilter -> q to yearFilter }
                .debounce(450L)
                .distinctUntilChanged()
                .collect { (q, yearFilter) ->
                    if (q.length < 2) {
                        _inlineImdbState.value = TmdbSearchUiState()
                        return@collect
                    }
                    val parsed = SearchQueryParser.parse(q)
                    val effectiveYear = parsed.extractedYear ?: yearFilter
                    _inlineImdbState.update { it.copy(query = q, isLoading = true, error = null) }
                    val (mediaRes, collectionsRes) = coroutineScope {
                        val mDeferred = async { repository.searchTmdb(q, yearHint = effectiveYear) }
                        val cDeferred = async { repository.searchTmdbCollections(parsed.cleanQuery) }
                        mDeferred.await() to cDeferred.await()
                    }
                    // Discard stale response if user already changed query
                    if (_searchQuery.value.trim() != q) return@collect
                    val collections = collectionsRes.getOrDefault(emptyList())
                    mediaRes.fold(
                        onSuccess = { list ->
                            _inlineImdbState.update {
                                it.copy(
                                    query = q,
                                    results = list,
                                    collections = collections,
                                    isLoading = false,
                                    error = null
                                )
                            }
                        },
                        onFailure = { err ->
                            _inlineImdbState.update {
                                it.copy(
                                    query = q,
                                    results = emptyList(),
                                    collections = collections,
                                    isLoading = false,
                                    error = err.message
                                )
                            }
                        }
                    )
                }
        }

        // «Не в бібліотеці» observer: bilingual TMDB search when query is non-blank, TMDB Discover when query is blank
        viewModelScope.launch {
            combine(
                _filterState,
                _searchQuery.map { it.trim() }
            ) { filter, q -> filter to q }
                .debounce(300L)
                .distinctUntilChanged()
                .collect { (filter, q) ->
                    if (!filter.notInLibraryMode) {
                        _discoverState.value = DiscoverUiState()
                        return@collect
                    }
                    _discoverState.update { it.copy(isLoading = true, error = null) }
                    val res = if (q.length >= 2) {
                        val parsed = SearchQueryParser.parse(q)
                        repository.searchTmdb(q, yearHint = parsed.extractedYear ?: filter.selectedYears.singleOrNull())
                    } else {
                        val genreId = filter.selectedGenres.firstOrNull()?.let { resolveTmdbGenreId(it, allFilms.value) }
                        val countryIso = resolveCountryIso(filter.selectedCountry)
                        val query = TmdbDiscoverQuery(
                            categories = filter.selectedCategories,
                            genreId = genreId,
                            year = filter.selectedYears.singleOrNull(),
                            minRating = filter.minImdb,
                            originCountryIso = countryIso,
                            sortField = filter.sortField,
                            sortDirection = filter.sortDirection
                        )
                        repository.discoverTmdbMedia(query)
                    }
                    if (!_filterState.value.notInLibraryMode || _searchQuery.value.trim() != q) return@collect
                    res.fold(
                        onSuccess = { list ->
                            _discoverState.value = DiscoverUiState(results = list, isLoading = false, error = null)
                        },
                        onFailure = { err ->
                            _discoverState.value = DiscoverUiState(
                                results = emptyList(),
                                isLoading = false,
                                error = err.message ?: "Помилка пошуку нових фільмів"
                            )
                        }
                    )
                }
        }

        viewModelScope.launch {
            _tmdbQueryInput
                .debounce(350L)
                .distinctUntilChanged()
                .collect { q ->
                    if (q.isBlank()) {
                        _tmdbSearchState.update {
                            it.copy(results = emptyList(), isLoading = false, error = null)
                        }
                        return@collect
                    }
                    _tmdbSearchState.update { it.copy(isLoading = true, error = null) }
                    val res = repository.searchTmdb(q)
                    res.fold(
                        onSuccess = { list ->
                            _tmdbSearchState.update {
                                it.copy(results = list, isLoading = false, error = null)
                            }
                        },
                        onFailure = { err ->
                            _tmdbSearchState.update {
                                it.copy(
                                    results = emptyList(),
                                    isLoading = false,
                                    error = err.message ?: "Помилка пошуку IMDb"
                                )
                            }
                        }
                    )
                }
        }
    }

    private fun FilmEntity.matchesTmdbResult(candidate: TmdbSearchResult): Boolean =
        id == candidate.compositeId ||
            (tmdbId == candidate.tmdbId && mediaType.equals(candidate.mediaType, ignoreCase = true))

    /**
     * Filters external TMDB candidates using active filter chips (Category, Genre/Excluded Genres,
     * Year/Excluded Years, Country/Excluded Countries, Min IMDb) and excludes items already in the
     * user's library using non-inverted matching (`personalFilms.none { ... }`).
     */
    private fun filterTmdbCandidates(
        candidates: List<TmdbSearchResult>,
        filter: FilterState,
        allLibraryFilms: List<FilmEntity>,
        rawQuery: String
    ): List<TmdbSearchResult> {
        if (candidates.isEmpty()) return emptyList()
        val personalFilms = allLibraryFilms.filter { it.isPersonal }
        val selectedGenreIds = filter.selectedGenres
            .mapNotNull { resolveTmdbGenreId(it, allLibraryFilms) }
            .toSet()
        val excludedGenreIds = filter.excludedGenres
            .mapNotNull { resolveTmdbGenreId(it, allLibraryFilms) }
            .toSet()
        val extractedYear = SearchQueryParser.parse(rawQuery).extractedYear

        val filtered = candidates.filter { item ->
            // Non-inverted library exclusion check
            if (!personalFilms.none { it.matchesTmdbResult(item) }) return@filter false

            if (filter.selectedCategories.isNotEmpty() &&
                !filter.selectedCategories.contains(item.category)
            ) return@filter false

            if (selectedGenreIds.isNotEmpty() && item.genreIds.none { selectedGenreIds.contains(it) }) {
                return@filter false
            }

            if (excludedGenreIds.isNotEmpty() && item.genreIds.any { excludedGenreIds.contains(it) }) {
                return@filter false
            }

            if (filter.selectedCountry != null && item.originCountries.isNotEmpty()) {
                val matchesCountry = item.originCountries.any {
                    Formatters.localizeCountry(it).equals(filter.selectedCountry, ignoreCase = true)
                }
                if (!matchesCountry) return@filter false
            }

            if (filter.excludedCountries.isNotEmpty() && item.originCountries.isNotEmpty()) {
                val isExcluded = item.originCountries.any { code ->
                    val loc = Formatters.localizeCountry(code)
                    filter.excludedCountries.any { ex -> loc.equals(ex, ignoreCase = true) }
                }
                if (isExcluded) return@filter false
            }

            if (filter.selectedYears.isNotEmpty() && (item.year == null || !filter.selectedYears.contains(item.year))) {
                return@filter false
            }

            if (filter.excludedYears.isNotEmpty() && item.year != null && filter.excludedYears.contains(item.year)) {
                return@filter false
            }

            if (filter.minImdb != null) {
                val r = item.voteAverage ?: return@filter false
                if (r < filter.minImdb) return@filter false
            }

            true
        }

        return if (extractedYear != null && filter.selectedYears.isEmpty()) {
            val (exactYear, others) = filtered.partition { it.year == extractedYear }
            exactYear + others
        } else {
            filtered
        }
    }

    private fun resolveCountryIso(countryUk: String?): String? {
        val clean = countryUk?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        return when {
            clean == "сша" || clean == "usa" || clean == "us" -> "US"
            clean.contains("великобрит") || clean.contains("брит") || clean == "uk" -> "GB"
            clean.contains("україн") -> "UA"
            clean.contains("франц") -> "FR"
            clean.contains("німечч") -> "DE"
            clean.contains("італ") -> "IT"
            clean.contains("іспан") -> "ES"
            clean.contains("канад") -> "CA"
            clean.contains("япон") -> "JP"
            clean.contains("коре") -> "KR"
            clean.contains("австрал") -> "AU"
            clean.contains("польщ") -> "PL"
            clean.contains("швец") -> "SE"
            clean.contains("дан") -> "DK"
            clean.contains("норвег") -> "NO"
            clean.contains("інд") -> "IN"
            clean.contains("кита") -> "CN"
            clean.contains("мексик") -> "MX"
            clean.contains("бразил") -> "BR"
            clean.contains("туреч") -> "TR"
            clean.length == 2 && clean.all { it.isLetter() } -> clean.uppercase(Locale.US)
            else -> null
        }
    }

    private fun applySearchFilterAndSort(
        source: List<FilmEntity>,
        query: String,
        filter: FilterState
    ): List<FilmEntity> {
        val parsed = SearchQueryParser.parse(query)
        val rawQ = parsed.rawQuery.lowercase()
        val normQ = SearchQueryParser.normalize(parsed.cleanQuery)
        val extractedYear = parsed.extractedYear

        val baseFiltered = source.filter { film ->
            val matchesQuery = if (rawQ.isEmpty()) true else {
                val normTitle = SearchQueryParser.normalize(film.titleUk)
                val normOrig = SearchQueryParser.normalize(film.originalTitle)
                val normOverview = SearchQueryParser.normalize(film.overview)
                val normOverviewEn = film.overviewEn?.let { SearchQueryParser.normalize(it) }.orEmpty()
                val normDirector = film.director?.let { SearchQueryParser.normalize(it) }.orEmpty()
                val phoneticDirector = film.director?.let { SearchQueryParser.toPhoneticLatin(it) }.orEmpty()
                val phoneticQ = SearchQueryParser.toPhoneticLatin(parsed.cleanQuery)

                val textMatched = if (normQ.isEmpty()) true else {
                    normTitle.contains(normQ) ||
                        normOrig.contains(normQ) ||
                        (normDirector.isNotEmpty() && normDirector.contains(normQ)) ||
                        film.titleUk.lowercase().contains(parsed.cleanQuery.lowercase()) ||
                        film.originalTitle.lowercase().contains(parsed.cleanQuery.lowercase()) ||
                        (film.director?.lowercase()?.contains(parsed.cleanQuery.lowercase()) == true) ||
                        (phoneticDirector.isNotEmpty() && phoneticQ.isNotEmpty() && phoneticDirector.contains(phoneticQ)) ||
                        normOverview.contains(normQ) ||
                        normOverviewEn.contains(normQ) ||
                        film.genres.any { SearchQueryParser.normalize(it).contains(normQ) } ||
                        (extractedYear == null && film.year?.toString()?.contains(rawQ) == true)
                }
                val yearMatched = extractedYear == null || film.year == extractedYear
                textMatched && yearMatched
            }
            if (!matchesQuery) return@filter false

            if (filter.selectedCategories.isNotEmpty() &&
                !filter.selectedCategories.contains(film.mediaCategory)
            ) return@filter false

            if (filter.selectedGenres.isNotEmpty() &&
                film.genres.none { g -> filter.selectedGenres.any { sel -> g.equals(sel, ignoreCase = true) } }
            ) return@filter false

            if (filter.excludedGenres.isNotEmpty() &&
                film.genres.any { g -> filter.excludedGenres.any { ex -> g.equals(ex, ignoreCase = true) } }
            ) return@filter false

            if (filter.selectedCountry != null &&
                film.countries.none {
                    Formatters.localizeCountry(it).equals(filter.selectedCountry, ignoreCase = true)
                }
            ) return@filter false

            if (filter.excludedCountries.isNotEmpty() &&
                film.countries.any { c ->
                    val loc = Formatters.localizeCountry(c)
                    filter.excludedCountries.any { ex -> loc.equals(ex, ignoreCase = true) }
                }
            ) return@filter false

            if (filter.selectedYears.isNotEmpty() && (film.year == null || !filter.selectedYears.contains(film.year))) {
                return@filter false
            }

            if (filter.excludedYears.isNotEmpty() && film.year != null && filter.excludedYears.contains(film.year)) {
                return@filter false
            }

            if (filter.minImdb != null) {
                val r = film.displayRating ?: return@filter false
                if (r < filter.minImdb) return@filter false
            }

            true
        }

        val filtered1 = if (filter.onlyFavorites) {
            // Keep grouped series/collections intact if at least one movie inside has isFavorite == true
            val favoriteCollectionIds = baseFiltered
                .groupBy { it.collectionId }
                .filter { (cid, list) -> cid != null && cid > 0 && list.size >= 2 && list.any { it.isFavorite } }
                .keys
                .filterNotNull()
                .toSet()
            baseFiltered.filter { film ->
                film.isFavorite || (film.collectionId != null && favoriteCollectionIds.contains(film.collectionId))
            }
        } else {
            baseFiltered
        }

        val filtered = if (filter.onlyLiked) {
            filtered1.filter { it.tasteRating == 1 }
        } else {
            filtered1
        }

        val comparator = when (filter.sortField) {
            SortField.DATE_ADDED -> compareBy<FilmEntity> { it.addedAt }
            SortField.IMDB -> compareBy<FilmEntity> { it.displayRating ?: -1.0 }
            SortField.YEAR -> compareBy<FilmEntity> { it.year ?: 0 }
            SortField.TITLE -> Comparator<FilmEntity> { a, b ->
                ukCollator.compare(a.titleUk, b.titleUk)
            }
        }

        return if (filter.sortDirection == SortDirection.DESC) {
            filtered.sortedWith(comparator.reversed())
        } else {
            filtered.sortedWith(comparator)
        }
    }

    fun filmsForGenre(genreName: String): List<FilmEntity> =
        allFilms.value
            .filter { film -> film.genres.any { it.equals(genreName, ignoreCase = true) } }
            .sortedByDescending { it.addedAt }

    // --- Tab & Search & Filter Controls ---

    fun selectTab(tabId: String) {
        _selectedTabId.value = tabId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.trim().length < 2) {
            _inlineImdbState.value = TmdbSearchUiState()
        }
        if (_plotSearchState.value.query != query.trim()) {
            _plotSearchState.value = PlotSearchUiState()
        }
    }

    fun toggleFilterPanel() {
        _filterPanelExpanded.update { !it }
    }

    fun setFilterPanelExpanded(expanded: Boolean) {
        _filterPanelExpanded.value = expanded
    }

    fun selectSortField(field: SortField) {
        _filterState.update { current ->
            if (current.sortField == field) {
                current.copy(sortDirection = current.sortDirection.toggle())
            } else {
                val defaultDir = if (field == SortField.TITLE) SortDirection.ASC else SortDirection.DESC
                current.copy(sortField = field, sortDirection = defaultDir)
            }
        }
    }

    fun toggleCategory(category: MediaCategory) {
        _filterState.update { current ->
            val next = if (current.selectedCategories.contains(category)) {
                current.selectedCategories - category
            } else {
                current.selectedCategories + category
            }
            current.copy(selectedCategories = next)
        }
    }

    fun setGenreFilter(genre: String?) {
        _filterState.update { current ->
            if (genre == null) {
                current.copy(selectedGenres = emptySet(), excludedGenres = emptySet())
            } else {
                val existing = current.selectedGenres.firstOrNull { it.equals(genre, ignoreCase = true) }
                if (existing != null) {
                    current.copy(selectedGenres = current.selectedGenres - existing)
                } else {
                    val nextExcluded = current.excludedGenres.filterNot { it.equals(genre, ignoreCase = true) }.toSet()
                    current.copy(
                        selectedGenres = current.selectedGenres + genre,
                        excludedGenres = nextExcluded
                    )
                }
            }
        }
    }

    fun toggleExcludedGenre(genre: String) {
        _filterState.update { current ->
            val existing = current.excludedGenres.firstOrNull { it.equals(genre, ignoreCase = true) }
            if (existing != null) {
                current.copy(excludedGenres = current.excludedGenres - existing)
            } else {
                val nextSelected = current.selectedGenres.filterNot { it.equals(genre, ignoreCase = true) }.toSet()
                current.copy(
                    selectedGenres = nextSelected,
                    excludedGenres = current.excludedGenres + genre
                )
            }
        }
    }

    fun setCountryFilter(country: String?) {
        _filterState.update { current ->
            val nextExcluded = if (country != null) {
                current.excludedCountries.filterNot { it.equals(country, ignoreCase = true) }.toSet()
            } else {
                emptySet()
            }
            current.copy(selectedCountry = country, excludedCountries = nextExcluded)
        }
    }

    fun toggleExcludedCountry(country: String) {
        _filterState.update { current ->
            val existing = current.excludedCountries.firstOrNull { it.equals(country, ignoreCase = true) }
            if (existing != null) {
                current.copy(excludedCountries = current.excludedCountries - existing)
            } else {
                val clearIncluded = current.selectedCountry?.equals(country, ignoreCase = true) == true
                current.copy(
                    selectedCountry = if (clearIncluded) null else current.selectedCountry,
                    excludedCountries = current.excludedCountries + country
                )
            }
        }
    }

    fun setYearFilter(year: Int?) {
        _filterState.update { current ->
            if (year == null) {
                current.copy(selectedYears = emptySet(), excludedYears = emptySet())
            } else if (current.selectedYears.contains(year)) {
                current.copy(selectedYears = current.selectedYears - year)
            } else {
                current.copy(
                    selectedYears = current.selectedYears + year,
                    excludedYears = current.excludedYears - year
                )
            }
        }
    }

    fun toggleExcludedYear(year: Int) {
        _filterState.update { current ->
            if (current.excludedYears.contains(year)) {
                current.copy(excludedYears = current.excludedYears - year)
            } else {
                current.copy(
                    selectedYears = current.selectedYears - year,
                    excludedYears = current.excludedYears + year
                )
            }
        }
    }

    fun setMinImdbFilter(minRating: Double?) {
        _filterState.update { it.copy(minImdb = minRating) }
    }

    fun toggleOnlyFavorites() {
        _filterState.update { it.copy(onlyFavorites = !it.onlyFavorites) }
    }

    fun toggleOnlyLiked() {
        _filterState.update { it.copy(onlyLiked = !it.onlyLiked) }
    }

    fun toggleNotInLibraryMode() {
        _filterState.update { it.copy(notInLibraryMode = !it.notInLibraryMode) }
    }

    fun resetFilters() {
        _filterState.update {
            it.copy(
                onlyFavorites = false,
                onlyLiked = false,
                selectedCategories = emptySet(),
                selectedGenres = emptySet(),
                excludedGenres = emptySet(),
                selectedCountry = null,
                excludedCountries = emptySet(),
                selectedYears = emptySet(),
                excludedYears = emptySet(),
                minImdb = null,
                notInLibraryMode = false
            )
        }
    }

    fun groupFilmsWithStacks(films: List<FilmEntity>): List<LibraryDisplayItem> =
        groupFilmsForStacks(films)

    fun loadCollectionDetails(collectionId: Int) {
        if (_collectionDetailsMap.value.containsKey(collectionId)) return
        if (_loadingCollectionIds.value.contains(collectionId)) return
        viewModelScope.launch {
            _loadingCollectionIds.update { it + collectionId }
            val res = repository.fetchCollectionDetails(collectionId)
            res.onSuccess { details ->
                _collectionDetailsMap.update { it + (collectionId to details) }
            }
            _loadingCollectionIds.update { it - collectionId }
        }
    }

    fun addEntireCollection(
        collectionId: Int,
        customLists: List<String> = emptyList(),
        onDone: (addedCount: Int) -> Unit = {}
    ) {
        if (_addingCollectionIds.value.contains(collectionId)) return
        viewModelScope.launch {
            _addingCollectionIds.update { it + collectionId }
            var added = 0
            val details = _collectionDetailsMap.value[collectionId]
                ?: repository.fetchCollectionDetails(collectionId).getOrNull()?.also { d ->
                    _collectionDetailsMap.update { it + (collectionId to d) }
                }
            if (details != null) {
                val existingIds = allFilmIds.value
                details.parts.forEach { part ->
                    if (!existingIds.contains(part.compositeId)) {
                        val res = repository.addFilmFromTmdb(
                            tmdbId = part.tmdbId,
                            mediaType = part.mediaType,
                            isWatched = false,
                            isRewatch = false,
                            customLists = customLists
                        )
                        if (res.isSuccess) added++
                    }
                }
            }
            _addingCollectionIds.update { it - collectionId }
            onDone(added)
        }
    }

    // --- Lightweight Local JSON Backup & Auto-Backup ---

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun getAutoBackupInfo(): AutoBackupInfo? = repository.getAutoBackupInfo()

    fun restoreBackupFromJson(
        rawJson: String,
        onResult: (Result<BackupRestoreSummary>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.restoreBackupFromJson(rawJson)
            onResult(res)
        }
    }

    fun restoreFromAutoBackup(
        onResult: (Result<BackupRestoreSummary>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.restoreFromAutoBackup()
            onResult(res)
        }
    }

    private fun resolveTmdbGenreId(genreName: String?, films: List<FilmEntity>): Int? {
        val target = genreName?.trim()?.takeIf { it.isNotBlank() } ?: return null
        // 1. Check exact mapping from existing library films' genres + genreIds
        films.forEach { film ->
            val count = minOf(film.genres.size, film.genreIds.size)
            for (i in 0 until count) {
                if (film.genres[i].equals(target, ignoreCase = true)) {
                    return film.genreIds[i]
                }
            }
        }
        // 2. Fallback Ukrainian TMDB genre dictionary
        val lower = target.lowercase()
        return when {
            lower.contains("бойовик") || lower.contains("екшн") -> 28
            lower.contains("пригод") -> 12
            lower.contains("мульт") || lower.contains("анімац") -> 16
            lower.contains("комед") -> 35
            lower.contains("кримінал") -> 80
            lower.contains("документал") -> 99
            lower.contains("драм") -> 18
            lower.contains("сімейн") -> 10751
            lower.contains("фентезі") -> 14
            lower.contains("істор") -> 36
            lower.contains("жахи") -> 27
            lower.contains("музик") -> 10402
            lower.contains("детектив") -> 9648
            lower.contains("мелодрам") || lower.contains("романт") -> 10749
            lower.contains("фантаст") -> 878
            lower.contains("трилер") -> 53
            lower.contains("військ") || lower.contains("воєн") -> 10752
            lower.contains("вестерн") -> 37
            else -> null
        }
    }

    /**
     * Synchronously swaps ANY tabs (built-in or custom/shared) during drag-and-drop.
     * Call [commitTabOrder] upon drop to persist to DataStore & Firestore cleanly.
     */
    fun reorderAllTabs(fromIndex: Int, toIndex: Int) {
        val current = orderedTabs.value.map { it.id }.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        _optimisticTabOrder.value = current
    }

    fun moveTabAndCommit(fromIndex: Int, toIndex: Int) {
        val current = orderedTabs.value.map { it.id }.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        _optimisticTabOrder.value = current
        viewModelScope.launch {
            repository.saveTabOrder(current)
            withTimeoutOrNull(1000L) { savedPreferences.first { it.tabOrder == current } }
            if (_optimisticTabOrder.value == current) {
                _optimisticTabOrder.value = null
            }
        }
    }

    fun commitTabOrder() {
        val order = _optimisticTabOrder.value ?: orderedTabs.value.map { it.id }
        _optimisticTabOrder.value = order
        viewModelScope.launch {
            repository.saveTabOrder(order)
            // Keep optimistic order active until DataStore emits the saved order -> zero snap-back
            withTimeoutOrNull(1000L) { savedPreferences.first { it.tabOrder == order } }
            if (_optimisticTabOrder.value == order) {
                _optimisticTabOrder.value = null
            }
        }
    }

    fun cancelTabDrag(didReorder: Boolean) {
        if (didReorder) {
            commitTabOrder()
        } else {
            _optimisticTabOrder.value = null
        }
    }

    fun setMainTab(tabId: String) {
        if (tabId.isBlank()) return
        viewModelScope.launch {
            repository.preferencesRepository.setMainTabId(tabId)
        }
    }

    /**
     * Unified deletion for ANY tab (built-in or custom/shared).
     * Prevents deleting the very last remaining tab. If deleting the Main tab, requires a valid [replacementMainTabId].
     */
    fun deleteTab(tab: LibraryTab, replacementMainTabId: String? = null) {
        val currentTabs = orderedTabs.value
        if (currentTabs.size <= 1) return
        if (tab.isMain && replacementMainTabId.isNullOrBlank()) return

        val remainingIds = currentTabs.map { it.id }.filterNot { it == tab.id }
        val nextMainId = replacementMainTabId?.takeIf { remainingIds.contains(it) }

        viewModelScope.launch {
            if (nextMainId != null) {
                repository.preferencesRepository.setMainTabId(nextMainId)
            }
            if (_selectedTabId.value == tab.id) {
                _selectedTabId.value = nextMainId ?: remainingIds.first()
            }
            if (tab.isBuiltIn) {
                val updatedHidden = savedPreferences.value.hiddenBuiltInTabs + tab.id
                repository.preferencesRepository.setHiddenBuiltInTabs(updatedHidden)
                repository.saveTabOrder(remainingIds)
            } else {
                repository.deleteCustomList(tab.id)
                repository.saveTabOrder(remainingIds)
            }
        }
    }

    fun reorderCustomLists(fromIndex: Int, toIndex: Int) {
        moveTabAndCommit(fromIndex, toIndex)
    }

    // --- Film Mutations ---

    fun toggleWatched(
        film: FilmEntity,
        onToggled: (previousFilm: FilmEntity, updatedFilm: FilmEntity) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val updated = repository.toggleWatched(film)
            onToggled(film, updated)
        }
    }

    fun toggleFavorite(filmId: String) {
        val target = allFilms.value.firstOrNull { it.id == filmId }
            ?: _transientFilm.value?.takeIf { it.id == filmId }
            ?: return
        toggleFavorite(target)
    }

    fun toggleFavorite(film: FilmEntity) {
        val transient = _transientFilm.value
        if (transient != null && transient.id == film.id) {
            _transientFilm.value = transient.copy(isFavorite = !transient.isFavorite)
            return
        }
        viewModelScope.launch {
            repository.toggleFavorite(film)
        }
    }

    fun setFilmTasteRating(filmId: String, rating: Int?) {
        val transient = _transientFilm.value
        if (transient != null && transient.id == filmId) {
            _transientFilm.value = transient.copy(tasteRating = rating)
            return
        }
        viewModelScope.launch {
            repository.setFilmTasteRating(filmId, rating)
        }
    }

    fun setFilmTasteRating(film: FilmEntity, rating: Int?) {
        setFilmTasteRating(film.id, rating)
    }

    fun setFilmsWatchedBatch(films: List<FilmEntity>, watched: Boolean) {
        if (films.isEmpty()) return
        viewModelScope.launch {
            repository.setFilmsWatchedBatch(films, watched)
        }
    }

    fun addFilmsToListBatch(films: List<FilmEntity>, listName: String) {
        if (films.isEmpty() || listName.isBlank()) return
        viewModelScope.launch {
            repository.addFilmsToListBatch(films, listName)
        }
    }

    fun restoreFilm(film: FilmEntity) {
        viewModelScope.launch {
            repository.restoreFilm(film)
        }
    }

    fun restoreFilms(films: List<FilmEntity>) {
        if (films.isEmpty()) return
        viewModelScope.launch {
            repository.restoreFilms(films)
        }
    }

    fun toggleRewatch(film: FilmEntity) {
        viewModelScope.launch {
            repository.toggleRewatch(film)
        }
    }

    fun updateFilmLists(film: FilmEntity, newLists: List<String>, inWatchlist: Boolean = false) {
        viewModelScope.launch {
            repository.updateFilmLists(film, newLists, false)
        }
    }

    fun deleteFilm(film: FilmEntity) {
        viewModelScope.launch {
            repository.deleteFilm(film)
        }
    }

    fun deleteFilms(films: List<FilmEntity>) {
        if (films.isEmpty()) return
        viewModelScope.launch {
            repository.deleteFilms(films)
        }
    }

    suspend fun resolveTrailerKey(film: FilmEntity): String? = repository.resolveTrailerKey(film)

    suspend fun testGeminiConnection(): Result<String> = repository.testGeminiConnection()

    suspend fun searchStreamingLinks(
        titleUk: String,
        originalTitle: String?,
        year: Int?
    ): List<StreamingSearchResult> = repository.searchStreamingLinks(titleUk, originalTitle, year)

    suspend fun forceSyncSharedLists(): Result<String> = repository.forceSyncSharedLists()

    fun checkForOtaUpdateSilentlyOnce() {
        if (startupOtaCheckDone || hasDismissedUpdateInSession) return
        startupOtaCheckDone = true
        viewModelScope.launch {
            val res = repository.checkForOtaUpdate()
            res.onSuccess { release ->
                if (release != null && !hasDismissedUpdateInSession) {
                    _otaState.update { it.copy(availableRelease = release, error = null) }
                }
            }
            // Silent check never shows error toast/snackbar on network failure
        }
    }

    fun checkForOtaUpdateManual(onStatusMessage: (String) -> Unit) {
        if (_otaState.value.isChecking || _otaState.value.isDownloading) return
        hasDismissedUpdateInSession = false
        viewModelScope.launch {
            _otaState.update { it.copy(isChecking = true, error = null) }
            val res = repository.checkForOtaUpdate()
            res.fold(
                onSuccess = { release ->
                    _otaState.update {
                        it.copy(
                            isChecking = false,
                            availableRelease = release,
                            error = null
                        )
                    }
                    if (release == null) {
                        onStatusMessage("У тебе встановлена найновіша версія (${BuildConfig.APP_VERSION_NAME})")
                    }
                },
                onFailure = { err ->
                    _otaState.update { it.copy(isChecking = false) }
                    onStatusMessage("Помилка перевірки оновлень: ${err.message ?: "немає з'єднання"}")
                }
            )
        }
    }

    fun dismissOtaDialog() {
        if (_otaState.value.isDownloading) return
        hasDismissedUpdateInSession = true
        _otaState.update { it.copy(availableRelease = null, error = null, downloadProgress = 0) }
    }

    fun downloadAndInstallOtaUpdate(context: android.content.Context) {
        val release = _otaState.value.availableRelease ?: return
        if (_otaState.value.isDownloading) return
        viewModelScope.launch {
            val cachedApk = OtaUpdateManager.getCachedApkIfValid(context, release)
            val dlRes = if (cachedApk != null) {
                Result.success(cachedApk)
            } else {
                _otaState.update { it.copy(isDownloading = true, downloadProgress = 0, error = null) }
                repository.downloadOtaApk(release) { pct ->
                    _otaState.update { it.copy(downloadProgress = pct) }
                }
            }
            dlRes.fold(
                onSuccess = { apkFile ->
                    _otaState.update { it.copy(isDownloading = false, downloadProgress = 100) }
                    val installRes = OtaUpdateManager.launchPackageInstaller(context, apkFile)
                    installRes.fold(
                        onSuccess = { outcome ->
                            when (outcome) {
                                InstallLaunchOutcome.LAUNCHED -> {
                                    _otaState.update { it.copy(availableRelease = null, error = null) }
                                }
                                InstallLaunchOutcome.PERMISSION_SETTINGS_OPENED -> {
                                    _otaState.update {
                                        it.copy(
                                            error = "Дозвольте встановлення з цього джерела в системних налаштуваннях, поверніться та натисніть «Оновити» ще раз."
                                        )
                                    }
                                }
                            }
                        },
                        onFailure = { err ->
                            _otaState.update {
                                it.copy(
                                    error = err.message ?: "Не вдалося відкрити інсталятор APK"
                                )
                            }
                        }
                    )
                },
                onFailure = { err ->
                    _otaState.update {
                        it.copy(
                            isDownloading = false,
                            error = err.message ?: "Помилка завантаження оновлення"
                        )
                    }
                }
            )
        }
    }

    suspend fun translateFilmOverview(film: FilmEntity): Result<FilmEntity> {
        val res = repository.translateFilmOverview(film)
        res.onSuccess { updated ->
            if (_transientFilm.value?.id == updated.id) {
                _transientFilm.value = updated
            }
        }
        return res
    }

    // --- In-App Sharing, Notifications & Deep Links ---

    suspend fun sendRecommendation(recipientUid: String, film: FilmEntity): Result<Unit> =
        repository.sendRecommendation(recipientUid, film)

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun thankForRecommendation(
        notification: FilmNotification,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.thankForRecommendation(notification)
            onResult(res)
        }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            repository.deleteNotification(notificationId)
        }
    }

    fun clearAllNotifications(onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.clearAllNotifications()
            onResult(res)
        }
    }

    fun openExternalFilm(
        tmdbId: Int,
        mediaType: String,
        preselectedLists: List<String> = emptyList(),
        onReady: (filmId: String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isOpeningExternalFilm.value = true
            val res = repository.getOrFetchFilmForView(tmdbId, mediaType, preselectedLists)
            _isOpeningExternalFilm.value = false
            res.fold(
                onSuccess = { (film, inLibrary) ->
                    _transientFilm.value = if (inLibrary) null else film
                    onReady(film.id)
                },
                onFailure = { err ->
                    onError(err.message ?: "Не вдалося відкрити фільм")
                }
            )
        }
    }

    fun saveTransientFilmToLibrary(
        film: FilmEntity,
        customLists: List<String> = film.customLists,
        inWatchlist: Boolean = film.inWatchlist,
        onSaved: (FilmEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveTransientFilm(film, customLists, inWatchlist)
            if (_transientFilm.value?.id == film.id) {
                _transientFilm.value = saved
            }
            onSaved(saved)
        }
    }

    // --- Custom & Shared Lists ---

    fun createCustomList(
        name: String,
        isShared: Boolean = false,
        sharedWithUids: List<String> = emptyList(),
        onDone: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) {
                onDone(Result.failure(IllegalArgumentException("Введіть назву списку")))
                return@launch
            }
            if (customLists.value.any { it.name.equals(trimmed, ignoreCase = true) }) {
                onDone(Result.failure(IllegalArgumentException("Список з такою назвою вже існує")))
                return@launch
            }
            repository.ensureCustomListExists(
                name = trimmed,
                isShared = isShared,
                sharedWithUids = sharedWithUids
            )
            onDone(Result.success(Unit))
        }
    }

    fun updateCustomListSharing(name: String, isShared: Boolean, sharedWithUids: List<String>) {
        viewModelScope.launch {
            repository.updateCustomListSharing(name, isShared, sharedWithUids)
        }
    }

    fun resetWatchedInList(listName: String, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val count = repository.resetWatchedInList(listName)
            onDone(count)
        }
    }

    fun renameTab(tab: LibraryTab, newName: String, onDone: (Result<Unit>) -> Unit = {}) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            onDone(Result.failure(IllegalArgumentException("Введіть назву вкладки")))
            return
        }
        if (tab.isBuiltIn) {
            viewModelScope.launch {
                repository.preferencesRepository.setBuiltInTabTitle(tab.id, trimmed)
                onDone(Result.success(Unit))
            }
        } else {
            renameCustomList(tab.id, trimmed, onDone)
        }
    }

    fun renameCustomList(oldName: String, newName: String, onDone: (Result<Unit>) -> Unit = {}) {
        val trimmedNew = newName.trim()
        if (trimmedNew.isEmpty()) {
            onDone(Result.failure(IllegalArgumentException("Назва списку не може бути порожньою")))
            return
        }
        if (trimmedNew == oldName) {
            onDone(Result.success(Unit))
            return
        }
        // Exclude current tab's own original name from duplicate check
        if (customLists.value.any { it.name != oldName && it.name.equals(trimmedNew, ignoreCase = true) }) {
            onDone(Result.failure(IllegalArgumentException("Список з такою назвою вже існує")))
            return
        }

        viewModelScope.launch {
            val previousOrder = orderedTabs.value.map { it.id }
            val optimisticOrder = previousOrder.map { if (it == oldName) trimmedNew else it }.distinct()
            val wasSelected = _selectedTabId.value == oldName

            // Lock optimistic order so tab bar never jumps or reorders while Room & Firestore settle
            _optimisticTabOrder.value = optimisticOrder

            val res = repository.renameCustomList(
                oldName = oldName,
                newName = trimmedNew,
                onLocalRenamed = {
                    if (wasSelected) {
                        _selectedTabId.value = trimmedNew
                    }
                }
            )
            if (res.isSuccess) {
                if (wasSelected) {
                    _selectedTabId.value = trimmedNew
                }
                onDone(res)
                withTimeoutOrNull(1500L) {
                    savedPreferences.first { it.tabOrder.contains(trimmedNew) }
                }
                if (_optimisticTabOrder.value == optimisticOrder) {
                    _optimisticTabOrder.value = null
                }
            } else {
                if (_optimisticTabOrder.value == optimisticOrder) {
                    _optimisticTabOrder.value = null
                }
                onDone(res)
            }
        }
    }

    fun deleteCustomList(name: String) {
        viewModelScope.launch {
            if (_selectedTabId.value == name) {
                val fallbackFirst = orderedTabs.value.firstOrNull { it.id != name }?.id
                    ?: BuiltInTabs.WATCHLIST_ID
                _selectedTabId.value = fallbackFirst
            }
            repository.deleteCustomList(name)
        }
    }

    // --- Auth & Firebase & Universal Config ---

    suspend fun signIn(email: String, password: String): Result<Unit> =
        repository.signIn(email, password)

    fun signOut() {
        _previewPreferences.value = null
        _selectedTabId.value = BuiltInTabs.WATCHLIST_ID
        viewModelScope.launch {
            repository.signOut()
        }
    }

    fun clearPersonalLibrary(onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.clearPersonalLibrary()
            if (res.isSuccess) {
                val activeId = _selectedTabId.value
                val isSharedTab = customLists.value.any { it.name == activeId && it.isShared }
                if (!BuiltInTabs.isBuiltIn(activeId) && !isSharedTab) {
                    _selectedTabId.value = BuiltInTabs.WATCHLIST_ID
                }
            }
            onResult(res)
        }
    }

    suspend fun configureCustomFirebase(config: FirebaseCustomConfig): Result<Unit> =
        repository.configureCustomFirebase(config)

    suspend fun applyUniversalConfig(config: UniversalConfigImport): Result<UniversalConfigImport> =
        repository.applyUniversalConfig(config)

    suspend fun applyQuickSignInConfig(config: UniversalConfigImport): Result<QuickSignInApplyOutcome> =
        repository.applyQuickSignInConfig(config)

    suspend fun adminProvisionNewUser(
        email: String,
        password: String,
        displayName: String
    ): Result<AppUser> = repository.adminProvisionNewUser(email, password, displayName)

    suspend fun getEffectiveApiKeys(): Triple<String, String, String> =
        repository.getEffectiveApiKeys()

    fun saveDisplayNameImmediate(newName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveDisplayNameImmediate(newName)
            _previewPreferences.update { current -> current?.copy(displayName = newName.trim()) }
            onDone()
        }
    }

    fun getActiveFirebaseConfig(): FirebaseCustomConfig? =
        savedPreferences.value.customFirebaseConfig ?: repository.firebaseManager.currentConfig()

    // --- Settings Live Preview + Save / Cancel / Reset ---

    fun updateSettingsPreview(transform: (UserPreferences) -> UserPreferences) {
        val base = _previewPreferences.value ?: savedPreferences.value
        val next = transform(base)
        _previewPreferences.value = if (hasEditableDiff(savedPreferences.value, next)) next else null
    }

    fun cancelSettingsPreview() {
        _previewPreferences.value = null
    }

    fun commitSettingsPreview(onDone: () -> Unit = {}) {
        val draft = _previewPreferences.value ?: return
        viewModelScope.launch {
            repository.commitEditableSettings(draft)
            _previewPreferences.value = null
            onDone()
        }
    }

    fun applyCustomAccentColorImmediately(argb: Long) {
        viewModelScope.launch {
            repository.saveCustomAccentColorImmediate(argb)
            // Keep any other unsaved edits in preview while syncing the saved custom accent color
            _previewPreferences.update { current ->
                current?.copy(
                    colorPalette = ua.kinoteka.app.data.model.ColorPalette.CUSTOM,
                    customAccentColorArgb = argb
                )?.takeIf {
                    hasEditableDiff(
                        savedPreferences.value.copy(
                            colorPalette = ua.kinoteka.app.data.model.ColorPalette.CUSTOM,
                            customAccentColorArgb = argb
                        ),
                        it
                    )
                }
            }
        }
    }

    fun resetAllLocalSettingsToDefaults(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.resetAllLocalSettings()
            _optimisticTabOrder.value = null
            _filterState.value = FilterState()
            _selectedTabId.value = BuiltInTabs.WATCHLIST_ID
            // Preserve any unsaved non-appearance edits (displayName / API keys), reset appearance in preview too
            _previewPreferences.update { current ->
                current?.copy(
                    themeMode = ua.kinoteka.app.data.model.ThemeMode.SYSTEM,
                    colorPalette = ua.kinoteka.app.data.model.ColorPalette.SYSTEM,
                    customAccentColorArgb = UserPreferences.DEFAULT_ACCENT_COLOR_ARGB,
                    viewMode = ViewMode.LIST,
                    shelfColumns = UserPreferences.DEFAULT_SHELF_COLUMNS,
                    listDensity = ua.kinoteka.app.data.model.ListDensity.NORMAL,
                    tabOrder = BuiltInTabs.defaultOrder,
                    mainTabId = BuiltInTabs.WATCHLIST_ID,
                    hiddenBuiltInTabs = emptySet(),
                    builtInTabTitles = emptyMap(),
                    showWhereToWatchButton = false,
                    dndEnabled = false,
                    releaseNotificationsEnabled = true,
                    showGeminiTabButton = true
                )?.takeIf { hasEditableDiff(savedPreferences.value, it) }
            }
            onDone()
        }
    }

    fun hasEditableDiff(saved: UserPreferences, current: UserPreferences): Boolean =
        saved.displayName.trim() != current.displayName.trim() ||
            saved.themeMode != current.themeMode ||
            saved.colorPalette != current.colorPalette ||
            saved.customAccentColorArgb != current.customAccentColorArgb ||
            saved.shelfColumns != current.shelfColumns ||
            saved.listDensity != current.listDensity ||
            saved.tmdbApiKeyOverride.trim() != current.tmdbApiKeyOverride.trim() ||
            saved.omdbApiKeyOverride.trim() != current.omdbApiKeyOverride.trim() ||
            saved.geminiApiKeyOverride.trim() != current.geminiApiKeyOverride.trim()

    fun toggleViewMode() {
        val next = if (preferences.value.viewMode == ViewMode.LIST) ViewMode.SHELF else ViewMode.LIST
        viewModelScope.launch { repository.preferencesRepository.setViewMode(next) }
    }

    // --- Notifications & Do Not Disturb Schedule ---

    fun setDndEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesRepository.setDndEnabled(enabled)
        }
    }

    fun setDndStartTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.preferencesRepository.setDndStartTime(hour, minute)
        }
    }

    fun setDndEndTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.preferencesRepository.setDndEndTime(hour, minute)
        }
    }

    fun setDndSilentNotifications(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesRepository.setDndSilentNotifications(enabled)
        }
    }

    fun setReleaseNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setReleaseNotificationsEnabled(enabled)
        }
    }

    fun setShowGeminiTabButton(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesRepository.setShowGeminiTabButton(enabled)
        }
    }

    fun setShowWhereToWatchButton(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesRepository.setShowWhereToWatchButton(enabled)
        }
    }

    fun setTvSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesRepository.setTvSyncEnabled(enabled)
        }
    }

    suspend fun pairTvByCode(code: String): Result<String> =
        repository.pairTvDevice(code)

    fun unpairTvDevice() {
        viewModelScope.launch {
            repository.unpairTvDevice()
        }
    }

    suspend fun sendFilmToTv(
        film: FilmEntity,
        directUrl: String? = null,
        providerName: String? = null
    ): Result<Unit> = repository.sendFilmToTv(film, directUrl, providerName)

    fun observeTvDiagnosticLogs(tvDeviceId: String) =
        repository.observeTvDiagnosticLogs(tvDeviceId)

    suspend fun fetchTvDiagnosticLogsOnce(tvDeviceId: String) =
        repository.fetchTvDiagnosticLogsOnce(tvDeviceId)

    suspend fun clearTvDiagnosticLogs(tvDeviceId: String) =
        repository.clearTvDiagnosticLogs(tvDeviceId)

    // --- Gemini List Assistant ---

    fun resetGeminiAssistantState() {
        _geminiAssistantState.value = GeminiAssistantUiState()
    }

    fun clearGeminiAutoSortSuggestions() {
        _geminiAssistantState.update { it.copy(autoSortSuggestions = null) }
    }

    fun runGeminiFillList(userPrompt: String, targetFolder: String?) {
        viewModelScope.launch {
            _geminiAssistantState.value = GeminiAssistantUiState(
                isLoading = true,
                progressText = "Підбір стрічок..."
            )
            val res = repository.fillListWithGemini(
                userPrompt = userPrompt,
                targetFolder = targetFolder
            ) { current, total, text ->
                _geminiAssistantState.update {
                    it.copy(
                        isLoading = true,
                        progressCurrent = current,
                        progressTotal = total,
                        progressText = text
                    )
                }
            }
            res.fold(
                onSuccess = { summary ->
                    _geminiAssistantState.value = GeminiAssistantUiState(
                        isLoading = false,
                        fillSummary = summary
                    )
                },
                onFailure = { err ->
                    _geminiAssistantState.value = GeminiAssistantUiState(
                        isLoading = false,
                        error = err.message ?: "Помилка обробки запиту"
                    )
                }
            )
        }
    }

    fun runGeminiAutoSort(onlyUncategorizedWatchlist: Boolean = false) {
        viewModelScope.launch {
            val tabNames = orderedCustomLists.value.map { it.name }
            if (tabNames.isEmpty()) {
                _geminiAssistantState.value = GeminiAssistantUiState(
                    isLoading = false,
                    error = "Спочатку створіть хоча б один власний або спільний список."
                )
                return@launch
            }
            val allPersonal = allFilms.value.filter { it.isPersonal }
            val films = if (onlyUncategorizedWatchlist) {
                val watchlistUncategorized = allPersonal.filter { !it.isWatched && it.customLists.isEmpty() }
                watchlistUncategorized.ifEmpty { allPersonal.filter { !it.isWatched } }
            } else {
                allPersonal
            }
            if (films.isEmpty()) {
                _geminiAssistantState.value = GeminiAssistantUiState(
                    isLoading = false,
                    error = "У вкладці «Подивитись» поки немає нерозподілених фільмів для сортування."
                )
                return@launch
            }

            _geminiAssistantState.value = GeminiAssistantUiState(
                isLoading = true,
                progressText = "Аналізую ${films.size} стрічок..."
            )
            val res = repository.suggestAutoSortWithGemini(tabNames, films)
            res.fold(
                onSuccess = { mapping ->
                    if (mapping.isEmpty()) {
                        _geminiAssistantState.value = GeminiAssistantUiState(
                            isLoading = false,
                            error = "Не знайдено нових відповідностей для наявних списків."
                        )
                    } else {
                        _geminiAssistantState.value = GeminiAssistantUiState(
                            isLoading = false,
                            autoSortSuggestions = mapping
                        )
                    }
                },
                onFailure = { err ->
                    _geminiAssistantState.value = GeminiAssistantUiState(
                        isLoading = false,
                        error = err.message ?: "Помилка автосортування"
                    )
                }
            )
        }
    }

    fun applyGeminiAutoSort(
        selectedAssignments: Map<String, List<String>>,
        onDone: (updatedCount: Int) -> Unit
    ) {
        viewModelScope.launch {
            val count = repository.applyAutoSortAssignments(selectedAssignments)
            _geminiAssistantState.update { it.copy(autoSortSuggestions = null) }
            onDone(count)
        }
    }

    // --- Unified AI Recommendations ---

    fun resetRecommendationsState() {
        _recommendationsState.value = GeminiRecommendationsUiState()
    }

    fun updateRecommendationsQuery(query: String) {
        _recommendationsState.update { it.copy(query = query) }
    }

    fun selectRecommendationChip(chip: String?) {
        _recommendationsState.update { it.copy(selectedChip = chip) }
    }

    fun saveRecommendationsScrollSnapshot(
        firstVisibleItemIndex: Int,
        firstVisibleItemScrollOffset: Int,
        reopenOnReturn: Boolean,
        wasExpanded: Boolean = _recommendationsState.value.wasExpanded
    ) {
        _recommendationsState.update {
            it.copy(
                scrollFirstVisibleItemIndex = firstVisibleItemIndex.coerceAtLeast(0),
                scrollFirstVisibleItemScrollOffset = firstVisibleItemScrollOffset.coerceAtLeast(0),
                wasExpanded = wasExpanded,
                reopenOnReturn = reopenOnReturn
            )
        }
    }

    fun clearRecommendationsReopenFlag() {
        _recommendationsState.update { it.copy(reopenOnReturn = false) }
    }

    fun clearRecommendationsSheetStateOnExplicitClose() {
        _recommendationsState.update { it.copy(reopenOnReturn = false, wasExpanded = false) }
    }

    fun runGeminiRecommendations(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val films = allFilms.value.filter { it.isPersonal }
            _recommendationsState.update {
                it.copy(
                    query = clean,
                    isLoading = true,
                    scrollFirstVisibleItemIndex = 0,
                    scrollFirstVisibleItemScrollOffset = 0,
                    error = null
                )
            }
            val res = repository.getUnifiedGeminiRecommendations(
                userPrompt = clean,
                films = films
            )
            res.fold(
                onSuccess = { resolved ->
                    _recommendationsState.update {
                        it.copy(
                            isLoading = false,
                            fromLibrary = resolved.fromLibrary,
                            fromImdb = resolved.fromImdb,
                            error = null
                        )
                    }
                },
                onFailure = { err ->
                    _recommendationsState.update {
                        it.copy(
                            isLoading = false,
                            error = err.message ?: "Помилка отримання рекомендацій"
                        )
                    }
                }
            )
        }
    }

    fun addExternalRecommendationToLibrary(
        resolved: ResolvedExternalRecommendation,
        customLists: List<String> = emptyList(),
        isFavorite: Boolean = false,
        onResult: (Result<FilmEntity>) -> Unit = {}
    ) {
        val key = resolved.tmdb.compositeId
        if (_recommendationsState.value.addingKeys.contains(key)) return
        viewModelScope.launch {
            _recommendationsState.update { it.copy(addingKeys = it.addingKeys + key) }
            val res = repository.addFilmFromTmdb(
                tmdbId = resolved.tmdb.tmdbId,
                mediaType = resolved.tmdb.mediaType,
                isWatched = false,
                isRewatch = false,
                isFavorite = isFavorite,
                customLists = customLists
            )
            res.fold(
                onSuccess = { added ->
                    _recommendationsState.update {
                        it.copy(
                            addingKeys = it.addingKeys - key,
                            addedFilmIdsByKey = it.addedFilmIdsByKey + (key to added.id)
                        )
                    }
                },
                onFailure = {
                    _recommendationsState.update { it.copy(addingKeys = it.addingKeys - key) }
                }
            )
            onResult(res)
        }
    }

    fun batchAddRecommendationsToCollections(
        listNames: List<String>,
        onResult: (Result<Int>) -> Unit = {}
    ) {
        val cleaned = listNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.isEmpty()) {
            onResult(Result.failure(IllegalArgumentException("Оберіть хоча б один список")))
            return
        }
        viewModelScope.launch {
            val state = _recommendationsState.value
            val libraryById = allFilms.value.filter { it.isPersonal }.associateBy { it.id }
            val plan = planBatchCollectionAssignment(state, cleaned, libraryById)
            var processed = 0
            for (film in plan.updateLibraryFilms) {
                try {
                    repository.updateFilmLists(
                        film = film,
                        newLists = (film.customLists + cleaned).distinct(),
                        inWatchlist = false
                    )
                    processed++
                } catch (e: Exception) {
                    AppLogger.error(LogSource.TMDB, "Не вдалося оновити списки для ${film.titleUk}", e)
                }
            }
            for (ext in plan.createFromImdb) {
                try {
                    val added = repository.addFilmFromTmdb(
                        tmdbId = ext.tmdb.tmdbId,
                        mediaType = ext.tmdb.mediaType,
                        isWatched = false,
                        isRewatch = false,
                        isFavorite = false,
                        customLists = cleaned
                    ).getOrThrow()
                    _recommendationsState.update {
                        it.copy(
                            addedFilmIdsByKey = it.addedFilmIdsByKey + (ext.tmdb.compositeId to added.id)
                        )
                    }
                    processed++
                } catch (e: Exception) {
                    AppLogger.error(LogSource.TMDB, "Не вдалося додати ${ext.tmdb.title} у списки", e)
                }
            }
            onResult(Result.success(processed))
        }
    }

    // --- Plot Description Search («✨ Знайти за сюжетом») ---

    fun clearPlotSearch() {
        _plotSearchState.value = PlotSearchUiState()
    }

    fun runPlotSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        if (_plotSearchState.value.isLoading && _plotSearchState.value.query == clean) return
        viewModelScope.launch {
            _plotSearchState.value = PlotSearchUiState(query = clean, isLoading = true)
            val res = repository.searchByPlotWithGemini(clean, allFilms.value)
            if (_searchQuery.value.trim() != clean) return@launch
            res.fold(
                onSuccess = { list ->
                    _plotSearchState.value = PlotSearchUiState(
                        query = clean,
                        isLoading = false,
                        results = list,
                        error = if (list.isEmpty()) "Не вдалося визначити стрічку за цим описом" else null
                    )
                },
                onFailure = { err ->
                    _plotSearchState.value = PlotSearchUiState(
                        query = clean,
                        isLoading = false,
                        error = err.message ?: "Помилка пошуку за сюжетом"
                    )
                }
            )
        }
    }

    // --- Vibe Tags & Taste Evaluation ---

    fun ensureVibeTags(film: FilmEntity, forceRefresh: Boolean = false) {
        if (!film.isPersonal || (!forceRefresh && film.vibeTags.isNotEmpty()) || !hasGeminiKey.value) return
        viewModelScope.launch {
            repository.ensureVibeTagsForFilm(film, forceRefresh = forceRefresh)
        }
    }

    suspend fun refreshVibeTags(film: FilmEntity): Result<List<String>> =
        repository.ensureVibeTagsForFilm(film, forceRefresh = true)

    suspend fun findThemedEpisodesForSeries(
        film: FilmEntity,
        themeQuery: String,
        append: Boolean = true
    ): Result<List<ua.kinoteka.app.data.model.ThemedEpisodeItem>> =
        repository.findAndSaveThemedEpisodes(film, themeQuery, append)

    fun toggleThemedEpisodeWatched(filmId: String, episodeStableKey: String) {
        viewModelScope.launch {
            repository.toggleThemedEpisodeWatched(filmId, episodeStableKey)
        }
    }

    suspend fun evaluateTasteForFilm(film: FilmEntity): Result<TasteEvaluationResult> {
        val personal = allFilms.value.filter { it.isPersonal }
        val watched = personal.filter { it.isWatched }
        val favorites = personal.filter { it.isFavorite }
        return repository.evaluateTasteForFilm(film, watched, favorites)
    }

    // --- Manual Search ---

    fun updateTmdbSearchQuery(query: String) {
        _tmdbSearchState.update { it.copy(query = query) }
        _tmdbQueryInput.value = query
    }

    fun setSelectedSearchFolder(folder: String?) {
        _selectedSearchFolder.value = folder
    }

    fun clearTmdbSearch() {
        _tmdbQueryInput.value = ""
        _tmdbSearchState.value = TmdbSearchUiState()
        _selectedSearchFolder.value = null
    }

    fun addFilmFromInlineSearch(
        result: TmdbSearchResult,
        customLists: List<String> = emptyList(),
        isFavorite: Boolean = false,
        onResult: (Result<FilmEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val id = result.compositeId
            _inlineImdbState.update { it.copy(addingIds = it.addingIds + id) }
            val res = repository.addFilmFromTmdb(
                tmdbId = result.tmdbId,
                mediaType = result.mediaType,
                isWatched = false,
                isRewatch = false,
                isFavorite = isFavorite,
                customLists = customLists
            )
            _inlineImdbState.update { it.copy(addingIds = it.addingIds - id) }
            onResult(res)
        }
    }

    fun addFilmFromSearch(
        result: TmdbSearchResult,
        customLists: List<String> = emptyList(),
        isFavorite: Boolean = false,
        onResult: (Result<FilmEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val id = result.compositeId
            _tmdbSearchState.update { it.copy(addingIds = it.addingIds + id) }
            val res = repository.addFilmFromTmdb(
                tmdbId = result.tmdbId,
                mediaType = result.mediaType,
                isWatched = false,
                isRewatch = false,
                isFavorite = isFavorite,
                customLists = customLists
            )
            _tmdbSearchState.update { it.copy(addingIds = it.addingIds - id) }
            onResult(res)
        }
    }

    /**
     * Persists an individual TV/animated series special or themed episode directly as a distinct [FilmEntity]
     * in Room and Firestore, ensuring it appears in Watchlist or custom lists without overwriting parent show.
     */
    fun addSpecialEpisodeToLibrary(
        item: ua.kinoteka.app.ui.components.SpecialDisplayItem,
        parentFilm: FilmEntity? = null,
        customLists: List<String> = emptyList(),
        inWatchlist: Boolean = customLists.isEmpty(),
        onSaved: (FilmEntity) -> Unit = {}
    ) {
        val safeKey = item.id.replace(Regex("[^a-zA-Z0-9_]"), "_")
        val specialId = "special_${item.tvTmdbId}_$safeKey"

        val cachedPair = repository.getCachedSpecialEpisodeOverlay(
            tmdbId = item.tvTmdbId,
            seasonNumber = item.seasonNumber,
            episodeNumber = item.episodeNumber
        )
        val cachedUkTitle = cachedPair?.first?.trim()?.takeIf { it.isNotBlank() }
        val cachedUkOverview = cachedPair?.second?.trim()?.takeIf { it.isNotBlank() && Formatters.hasUkrainianOverview(it) }

        val baseTitle = cachedUkTitle ?: item.title
        val cleanTitle = if (parentFilm != null && !baseTitle.startsWith(parentFilm.titleUk, ignoreCase = true)) {
            "${parentFilm.titleUk}: $baseTitle"
        } else {
            baseTitle
        }

        val rawOverview = item.overview.trim()
        val (resolvedOverview, resolvedOverviewEn) = when {
            cachedUkOverview != null -> {
                cachedUkOverview to rawOverview.takeIf { it.isNotBlank() && !Formatters.hasUkrainianOverview(it) }
            }
            Formatters.hasUkrainianOverview(rawOverview) -> {
                rawOverview to item.originalTitle.takeIf { it.isNotBlank() }
            }
            rawOverview.isNotBlank() -> {
                rawOverview to rawOverview
            }
            item.originalTitle.isNotBlank() -> {
                item.originalTitle to item.originalTitle
            }
            else -> {
                "" to null
            }
        }

        val now = System.currentTimeMillis()
        val specialEntity = FilmEntity(
            id = specialId,
            tmdbId = item.tvTmdbId,
            mediaType = "tv",
            category = MediaCategory.TV.key,
            titleUk = cleanTitle,
            originalTitle = item.originalTitle.ifBlank { item.title },
            overview = resolvedOverview,
            overviewEn = resolvedOverviewEn,
            posterUrl = parentFilm?.posterUrl,
            year = item.year ?: parentFilm?.year,
            imdbId = parentFilm?.imdbId,
            imdbRating = parentFilm?.imdbRating,
            tmdbRating = parentFilm?.tmdbRating,
            genres = parentFilm?.genres ?: emptyList(),
            genreIds = parentFilm?.genreIds ?: emptyList(),
            countries = parentFilm?.countries ?: emptyList(),
            runtimeMinutes = parentFilm?.runtimeMinutes,
            seasonsCount = parentFilm?.seasonsCount,
            trailerKey = parentFilm?.trailerKey,
            isWatched = item.isWatched,
            isRewatch = false,
            isFavorite = false,
            customLists = customLists,
            inWatchlist = inWatchlist,
            addedBy = "",
            addedByUid = "",
            addedAt = now,
            updatedAt = now,
            isPersonal = true,
            collectionId = parentFilm?.collectionId,
            collectionName = parentFilm?.collectionName,
            seasonNumber = item.seasonNumber,
            episodeNumber = item.episodeNumber
        )
        saveTransientFilmToLibrary(specialEntity, customLists = customLists, inWatchlist = inWatchlist) { saved ->
            onSaved(saved)
            if (!Formatters.hasUkrainianOverview(saved.overview)) {
                viewModelScope.launch {
                    if (repository.hasAnyAiConfigured()) {
                        runCatching { repository.translateFilmOverview(saved) }
                    }
                }
            }
        }
    }

    // --- Admin User Management & Unified AI Routing ---

    suspend fun adminAddPendingUser(email: String, displayName: String): Result<AppUser> =
        repository.adminAddPendingUser(email, displayName)

    suspend fun adminUpdateAllowedContacts(targetUid: String, allowedContacts: List<String>): Result<Unit> =
        repository.adminUpdateAllowedContacts(targetUid, allowedContacts)

    suspend fun adminUpdateUserProfileAndCredentials(
        targetUser: AppUser,
        newDisplayName: String,
        newEmail: String,
        currentPassword: String,
        newPassword: String
    ): Result<String> = repository.adminUpdateUserProfileAndCredentials(
        targetUser = targetUser,
        newDisplayName = newDisplayName,
        newEmail = newEmail,
        currentPassword = currentPassword,
        newPassword = newPassword
    )

    suspend fun adminSendPasswordReset(email: String): Result<Unit> =
        repository.adminSendPasswordReset(email)

    suspend fun adminDeleteUserPreservingHistory(targetUser: AppUser): Result<Unit> =
        repository.adminDeleteUserPreservingHistory(targetUser)

    fun saveAiRoutingConfig(config: AiRoutingConfig, allowClearKey: Boolean = false, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveAiRoutingConfig(config, allowClearKey = allowClearKey)
            onDone()
        }
    }

    suspend fun testAiProvider(settings: AiProviderSettings): Result<String> =
        repository.testAiProvider(settings)

    // --- Card Features: Special Episodes, Themed Episodes, Block Order, Similar Films & Watch Target ---



    fun setShowRegularSeasons(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesRepository.setShowRegularSeasons(enabled)
        }
    }

    fun setShowThemedEpisodes(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesRepository.setShowThemedEpisodes(enabled)
        }
    }

    fun setShowTitleInfo(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesRepository.setShowTitleInfo(enabled)
        }
    }

    fun setShowSimilarFilms(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesRepository.setShowSimilarFilms(enabled)
        }
    }

    fun setSeriesBlockOrder(order: List<ua.kinoteka.app.data.model.SeriesAccordionBlock>) {
        viewModelScope.launch {
            repository.preferencesRepository.setSeriesBlockOrder(order)
        }
    }

    fun resetSeriesBlockOrder() {
        setSeriesBlockOrder(ua.kinoteka.app.data.model.SeriesAccordionBlock.defaultOrder)
    }

    suspend fun loadTvRegularSeasons(
        tmdbId: Int,
        seasonsCount: Int
    ): List<SpecialEpisodeItem> = repository.getTvRegularSeasons(tmdbId, seasonsCount)

    suspend fun loadTvSpecialEpisodes(
        tmdbId: Int,
        seasonsCount: Int? = null,
        typicalRuntimeMinutes: Int? = null
    ): List<SpecialEpisodeItem> =
        repository.getTvSpecialEpisodes(tmdbId, seasonsCount = seasonsCount, typicalRuntimeMinutes = typicalRuntimeMinutes)

    suspend fun enrichTvSpecialEpisodesOnExpand(
        film: FilmEntity,
        episodes: List<SpecialEpisodeItem>,
        appLanguage: String = "uk"
    ): List<SpecialEpisodeItem> =
        repository.enrichTvSpecialEpisodesOnExpand(film, episodes, appLanguage)

    fun toggleWatchedSpecialEpisode(episodeKey: String) {
        viewModelScope.launch {
            repository.toggleWatchedSpecialEpisode(episodeKey)
        }
    }

    fun setEpisodesWatchedBatch(episodeKeys: List<String>, markWatched: Boolean) {
        viewModelScope.launch {
            repository.setEpisodesWatchedBatch(episodeKeys, markWatched)
        }
    }

    suspend fun loadSimilarFilms(film: FilmEntity): List<SimilarFilmItem> =
        repository.getSimilarFilms(film)

    // --- Bulk Import ---

    fun startBulkImport(
        rawInput: String,
        extraTargetList: String? = null,
        preferredCountryIso: String? = null
    ) {
        val parsed = BulkImportParser.parseDetailed(rawInput)
        if (parsed.totalRows == 0) {
            _bulkImportState.value = BulkImportUiState(
                error = "Список для імпорту порожній"
            )
            return
        }
        val items = parsed.items
        val country = preferredCountryIso
            ?.trim()?.uppercase(Locale.US)
            ?.takeIf { it.length == 2 && it.all(Char::isLetter) }
            ?: preferences.value.importCountryIso
        viewModelScope.launch {
            _bulkImportState.value = BulkImportUiState(isRunning = true)
            try {
                val summary = repository.bulkImport(
                    items = items,
                    extraTargetList = extraTargetList,
                    preferredCountryIso = country,
                    invalidRows = parsed.invalidRows,
                    onProgress = { progress ->
                        _bulkImportState.update { it.copy(progress = progress) }
                    }
                )
                _bulkImportState.value = BulkImportUiState(
                    isRunning = false,
                    summary = summary
                )
            } catch (e: Exception) {
                _bulkImportState.value = BulkImportUiState(
                    isRunning = false,
                    error = e.message ?: "Помилка масового імпорту"
                )
            }
        }
    }

    fun resetBulkImportState() {
        _bulkImportState.value = BulkImportUiState()
    }

    fun setImportCountryIso(iso: String?) {
        viewModelScope.launch {
            repository.preferencesRepository.setImportCountryIso(iso)
        }
    }

    fun deleteImportHistoryBatch(entryId: String, onComplete: (Result<Int>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.rollbackImportHistoryEntry(entryId)
            onComplete(res)
        }
    }

    suspend fun getTitleInfoDetails(
        tmdbId: Int,
        mediaType: String,
        forceRefresh: Boolean = false
    ): Result<ua.kinoteka.app.data.model.TitleInfoDetails> =
        repository.getTitleInfoDetails(tmdbId, mediaType, forceRefresh)

    suspend fun browseTitles(
        request: ua.kinoteka.app.data.model.TitleBrowseRequest
    ): Result<List<TmdbSearchResult>> =
        repository.browseTitles(request)

    suspend fun addFilmFromTmdb(
        tmdbId: Int,
        mediaType: String
    ): Result<Unit> =
        repository.addFilmFromTmdb(tmdbId = tmdbId, mediaType = mediaType).map { }

    class Factory(private val repository: KinotekaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
