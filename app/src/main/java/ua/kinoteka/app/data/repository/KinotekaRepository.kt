package ua.kinoteka.app.data.repository

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ua.kinoteka.app.BuildConfig
import ua.kinoteka.app.data.local.CustomListDao
import ua.kinoteka.app.data.local.CustomListEntity
import ua.kinoteka.app.data.local.FilmDao
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.local.LocalNotificationDao
import ua.kinoteka.app.data.model.AiProviderSettings
import ua.kinoteka.app.data.model.AiRoutingConfig
import ua.kinoteka.app.data.model.AppUser
import ua.kinoteka.app.data.model.BulkImportReasonCode
import ua.kinoteka.app.data.model.BulkImportRowDiagnostic
import ua.kinoteka.app.data.model.BulkImportStatus
import ua.kinoteka.app.data.model.BuiltInTabs
import ua.kinoteka.app.data.model.BulkImportItem
import ua.kinoteka.app.data.model.BulkImportProgress
import ua.kinoteka.app.data.model.BulkImportSummary
import ua.kinoteka.app.data.model.ImportHistoryEntry
import ua.kinoteka.app.data.model.ImportHistoryRollbackPlanner
import ua.kinoteka.app.data.model.FilmNotification
import ua.kinoteka.app.data.model.FirebaseCustomConfig
import ua.kinoteka.app.data.model.GeminiExtractionResult
import ua.kinoteka.app.data.model.GeminiFillSummary
import ua.kinoteka.app.data.model.GeminiRecommendationItem
import ua.kinoteka.app.data.model.MediaCategory
import ua.kinoteka.app.data.model.PeerFilmRecord
import ua.kinoteka.app.data.model.ResolvedExternalRecommendation
import ua.kinoteka.app.data.model.ResolvedPlotMatch
import ua.kinoteka.app.data.model.SearchQueryParser
import ua.kinoteka.app.data.model.SimilarFilmItem
import ua.kinoteka.app.data.model.SpecialEpisodeItem
import ua.kinoteka.app.data.model.TasteDiagnosticsSnapshot
import ua.kinoteka.app.data.model.TasteEvaluationResult
import ua.kinoteka.app.data.model.TmdbCollectionDetails
import ua.kinoteka.app.data.model.TmdbCollectionSearchResult
import ua.kinoteka.app.data.model.TmdbDetailedItem
import ua.kinoteka.app.data.model.TmdbDiscoverQuery
import ua.kinoteka.app.data.model.TmdbSearchResult
import ua.kinoteka.app.data.model.UnifiedRecommendationsResolved
import ua.kinoteka.app.data.preferences.PreferencesRepository
import ua.kinoteka.app.data.preferences.UserPreferences
import okhttp3.OkHttpClient
import ua.kinoteka.app.data.remote.FirebaseAuthSnapshot
import ua.kinoteka.app.data.remote.FirebaseManager
import ua.kinoteka.app.data.remote.GeminiApiService
import ua.kinoteka.app.data.remote.OmdbApiService
import ua.kinoteka.app.data.remote.SharedApiKeys
import ua.kinoteka.app.data.remote.SharedSyncStats
import ua.kinoteka.app.data.remote.StreamingSearchResult
import ua.kinoteka.app.data.remote.TmdbApiService
import ua.kinoteka.app.data.remote.TmdbBulkImportLookup
import ua.kinoteka.app.data.remote.WhereToWatchService
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.AutoBackupInfo
import ua.kinoteka.app.util.BackupManager
import ua.kinoteka.app.util.BackupRestoreSummary
import ua.kinoteka.app.util.BulkImportImportSettings
import ua.kinoteka.app.util.BulkImportItemResolution
import ua.kinoteka.app.util.BulkImportLookupCache
import ua.kinoteka.app.util.BulkImportResolver
import ua.kinoteka.app.util.BulkImportWriteExecutor
import ua.kinoteka.app.util.BulkImportWriteRequest
import ua.kinoteka.app.util.buildBulkImportSummary
import ua.kinoteka.app.util.canonicalImportKey
import ua.kinoteka.app.util.canonicalKeyForFilm
import ua.kinoteka.app.util.canonicalSeriesKey
import ua.kinoteka.app.util.isRateLimitedOrTimeout
import ua.kinoteka.app.util.logDiagnostic
import ua.kinoteka.app.util.toDiagnostic
import ua.kinoteka.app.util.groupImportItemsBySeries
import ua.kinoteka.app.util.mergeCustomLists
import ua.kinoteka.app.util.prepareBulkImport
import ua.kinoteka.app.util.ResolvedBulkImportTarget
import ua.kinoteka.app.util.Formatters
import ua.kinoteka.app.util.ImdbKeyNormalizer
import ua.kinoteka.app.util.LogSource
import ua.kinoteka.app.util.NotificationHelper
import ua.kinoteka.app.util.OtaReleaseInfo
import ua.kinoteka.app.util.OtaUpdateManager
import ua.kinoteka.app.util.RecommendationChipProvider
import ua.kinoteka.app.util.ShareLookupCache
import ua.kinoteka.app.util.TitleLocalizationHelper
import ua.kinoteka.app.util.QuickSignInApplyOutcome
import ua.kinoteka.app.util.UniversalConfigImport
import ua.kinoteka.app.worker.NotificationAlarmScheduler
import ua.kinoteka.app.worker.NotificationPollWorker
import ua.kinoteka.app.worker.ReleaseCheckWorker
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@OptIn(FlowPreview::class)
class KinotekaRepository(
    private val appContext: Context,
    private val filmDao: FilmDao,
    private val customListDao: CustomListDao,
    private val localNotificationDao: LocalNotificationDao,
    val preferencesRepository: PreferencesRepository,
    val firebaseManager: FirebaseManager,
    private val tmdbApi: TmdbApiService,
    private val omdbApi: OmdbApiService,
    private val geminiApi: GeminiApiService,
    private val whereToWatchService: WhereToWatchService,
    private val httpClient: OkHttpClient
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMergeMutex = Mutex()

    // Authoritative in-memory merge state for personal vs shared Firestore sources
    private var personalFilmsCache: Map<String, FilmEntity> = emptyMap()
    private val sharedListFilmsCache = mutableMapOf<String, Map<String, FilmEntity>>()
    private var personalListsCache: Map<String, CustomListEntity> = emptyMap()
    private var sharedListsCache: Map<String, CustomListEntity> = emptyMap()
    private var hasReceivedPersonalServerSnap = false
    private val collectionDetailsCache = ConcurrentHashMap<Int, TmdbCollectionDetails>()
    private val vibeTagsInFlight = ConcurrentHashMap<String, Boolean>()
    private val tasteEvalCache = ConcurrentHashMap<String, TasteEvaluationResult>()
    private val recentlyRemovedSharedFilms = ConcurrentHashMap<String, Long>()
    private val cloudWriteDebounceMs = 2000L
    private val pendingCloudFilms = ConcurrentHashMap<String, Pair<FilmEntity, List<String>>>()
    private val cloudFlushJobs = ConcurrentHashMap<String, kotlinx.coroutines.Job>()
    private var collectionBackfillStarted = false
    @Volatile
    private var lastLocalTabOrderSaveAtMs: Long = 0L

    @Volatile
    private var latestAiRoutingConfig: AiRoutingConfig = AiRoutingConfig()

    private val specialEpisodesCache = ConcurrentHashMap<Int, List<SpecialEpisodeItem>>()
    private val specialEpisodesInFlight = ConcurrentHashMap<Int, kotlinx.coroutines.Deferred<List<SpecialEpisodeItem>>>()
    private val enrichedSpecialsCache = ConcurrentHashMap<String, List<SpecialEpisodeItem>>()
    private val similarFilmsCache = ConcurrentHashMap<String, List<SimilarFilmItem>>()
    private val titleInfoCache = ConcurrentHashMap<String, ua.kinoteka.app.data.model.TitleInfoDetails>()
    private val titleInfoCacheDir by lazy {
        File(appContext.cacheDir, "title_info_cache").apply { if (!exists()) mkdirs() }
    }
    @Volatile
    private var releaseEvalJob: kotlinx.coroutines.Job? = null

    /**
     * Runs a Firebase/repository write on the application-lifetime [repoScope] so that closing a
     * dialog or navigating away from a screen never cancels an in-flight write with
     * `The coroutine scope left the composition`.
     */
    private suspend fun <T> runOnAppScope(block: suspend CoroutineScope.() -> T): T =
        repoScope.async(block = block).await()

    val allFilms: Flow<List<FilmEntity>> = filmDao.observeAllFilms()
    val allFilmIds: Flow<List<String>> = filmDao.observeAllFilmIds()
    val customLists: Flow<List<CustomListEntity>> = customListDao.observeAllLists()
    val preferences: Flow<UserPreferences> = preferencesRepository.preferencesFlow
    val authState: StateFlow<FirebaseAuthSnapshot> = firebaseManager.authState
    val isSyncing: StateFlow<Boolean> = firebaseManager.isSyncing
    val sharedSyncStats: StateFlow<SharedSyncStats> = firebaseManager.sharedSyncStats
    val registeredUsers: StateFlow<List<AppUser>> = firebaseManager.registeredUsers
    val peerFilmsSnapshot: StateFlow<Map<String, List<PeerFilmRecord>>> = firebaseManager.peerFilmsSnapshot
    private val _sharedListFilmIds = MutableStateFlow<Set<String>>(emptySet())
    val sharedListFilmIds: StateFlow<Set<String>> = _sharedListFilmIds.asStateFlow()
    val tasteDiagnostics: StateFlow<TasteDiagnosticsSnapshot> = geminiApi.tasteDiagnostics

    private val isCurrentUserAdminNow: Boolean
        get() {
            val meUid = firebaseManager.authState.value.uid.orEmpty()
            val meDoc = registeredUsers.value.firstOrNull { it.uid == meUid }
            return meDoc?.isAdmin == true
        }

    fun syncVisiblePeerLibraries(visiblePeers: List<AppUser>) {
        firebaseManager.syncVisiblePeerLibraries(visiblePeers)
    }
    val notifications: Flow<List<FilmNotification>> = combine(
        firebaseManager.notifications,
        localNotificationDao.observeAll()
    ) { remoteList, localList ->
        val uid = firebaseManager.currentUid.orEmpty()
        (remoteList + localList.map { it.toFilmNotification(uid) })
            .sortedByDescending { it.createdAt }
    }

    init {
        TitleLocalizationHelper.ensureInitialized(appContext)
        geminiApi.routingConfigProvider = { latestAiRoutingConfig }

        // Keep live AI routing configuration synchronized with GeminiApiService/AiRouterService
        repoScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                latestAiRoutingConfig = prefs.aiRoutingConfig
            }
        }

        repoScope.launch {
            val prefs = preferencesRepository.getPreferencesOnce()
            latestAiRoutingConfig = prefs.aiRoutingConfig
            NotificationHelper.saveDndConfig(appContext, prefs)
            firebaseManager.initialize(prefs.customFirebaseConfig)
            if (firebaseManager.isSignedIn) {
                val restoredName = restoreOrUpsertDisplayName(prefs.displayName)
                firebaseManager.migrateLegacyFilmsIfEligible(restoredName)
                startCloudSync()
                pullSharedApiKeysIfAvailable()
                NotificationPollWorker.schedule(appContext)
                NotificationAlarmScheduler.scheduleNext(appContext)
                ReleaseCheckWorker.schedulePeriodic(appContext)
                launch {
                    delay(2500L)
                    evaluateReleasesNow()
                }
                launch {
                    delay(4000L)
                    runSilentCollectionBackfillOnce()
                }
            }
        }

        // Silent debounced local auto-backup (never deleted on logout)
        repoScope.launch {
            combine(allFilms, customLists) { films, lists -> films to lists }
                .debounce(2500L)
                .collect { (films, lists) ->
                    if (films.any { it.isPersonal }) {
                        BackupManager.writeAutoBackup(appContext, films, lists)
                    }
                }
        }
    }

    suspend fun effectiveTmdbKey(): String {
        val prefs = preferencesRepository.getPreferencesOnce()
        return prefs.tmdbApiKeyOverride.ifBlank { BuildConfig.DEFAULT_TMDB_API_KEY }
    }

    suspend fun effectiveOmdbKey(): String {
        val prefs = preferencesRepository.getPreferencesOnce()
        return prefs.omdbApiKeyOverride.ifBlank { BuildConfig.DEFAULT_OMDB_API_KEY }
    }

    suspend fun effectiveGeminiKey(): String {
        val prefs = preferencesRepository.getPreferencesOnce()
        return prefs.aiRoutingConfig.geminiSettings.apiKey
            .ifBlank { prefs.geminiApiKeyOverride }
            .ifBlank { BuildConfig.DEFAULT_GEMINI_API_KEY }
    }

    suspend fun hasAnyAiConfigured(): Boolean {
        val prefs = preferencesRepository.getPreferencesOnce()
        return prefs.aiRoutingConfig.hasAnyConfiguredProvider(
            defaultGeminiKey = prefs.geminiApiKeyOverride.ifBlank { BuildConfig.DEFAULT_GEMINI_API_KEY }
        )
    }

    suspend fun effectiveAddedBy(): String {
        val prefs = preferencesRepository.getPreferencesOnce()
        if (prefs.displayName.isNotBlank()) return prefs.displayName.trim()
        val fbUser = firebaseManager.authState.value
        if (!fbUser.displayName.isNullOrBlank()) return fbUser.displayName
        if (!fbUser.email.isNullOrBlank()) return fbUser.email.substringBefore("@")
        return "Користувач"
    }

    private suspend fun applySharedKeysLocally(shared: SharedApiKeys) {
        val current = preferencesRepository.getPreferencesOnce()
        val isAdmin = isCurrentUserAdminNow
        // Admin's Firebase config is the single source of truth for regular users;
        // for Admin, preserve non-blank local overrides.
        if (shared.tmdbKey.isNotBlank() && (!isAdmin || current.tmdbApiKeyOverride.isBlank())) {
            preferencesRepository.setTmdbApiKey(shared.tmdbKey)
        }
        if (shared.omdbKey.isNotBlank() && (!isAdmin || current.omdbApiKeyOverride.isBlank())) {
            preferencesRepository.setOmdbApiKey(shared.omdbKey)
        }
        if (shared.geminiKey.isNotBlank() && (!isAdmin || current.geminiApiKeyOverride.isBlank())) {
            preferencesRepository.setGeminiApiKey(shared.geminiKey)
        }
        if (shared.aiRoutingConfigJson.isNotBlank()) {
            val remoteAi = AiRoutingConfig.fromJson(shared.aiRoutingConfigJson, decryptKeys = false)
            val merged = if (!isAdmin) {
                current.aiRoutingConfig.mergePreservingExistingKeys(remoteAi, allowOverwriteWithRemote = true)
            } else {
                current.aiRoutingConfig.mergePreservingExistingKeys(remoteAi, allowOverwriteWithRemote = false)
            }
            preferencesRepository.setAiRoutingConfig(merged, allowClearKey = false)
            latestAiRoutingConfig = merged
        }
    }

    private suspend fun pullSharedApiKeysIfAvailable() {
        val shared = firebaseManager.fetchSharedApiKeys() ?: return
        if (shared.hasAny) {
            applySharedKeysLocally(shared)
        }
    }

    /**
     * Merges isolated personal films (`users/{uid}/films`) + visible shared list films (`shared_lists/{listId}/films`)
     * into Room cleanly without leaking shared-only films into personal tabs.
     * Keying shared caches by canonical `listId` ensures owner renames update recipients in place without duplicates.
     */
    private suspend fun rebuildMergedRoomState() {
        val renamedSharedTabs = mutableListOf<Pair<String, String>>()
        syncMergeMutex.withLock {
            // 1. Merge custom lists (personal + shared)
            val existingLists = customListDao.getAllListsOnce()
            val existingByListId = existingLists
                .filter { it.listId.isNotBlank() }
                .associateBy { it.listId }

            val mergedLists = linkedMapOf<String, CustomListEntity>()
            personalListsCache.values.forEach { mergedLists[it.name] = it }
            sharedListsCache.values.forEach { shared ->
                val prevById = if (shared.listId.isNotBlank()) existingByListId[shared.listId] else null
                if (prevById != null && prevById.name != shared.name) {
                    renamedSharedTabs.add(prevById.name to shared.name)
                }
                val local = mergedLists[shared.name] ?: prevById
                mergedLists[shared.name] = shared.copy(
                    sortOrder = local?.sortOrder ?: shared.sortOrder,
                    createdAt = local?.createdAt ?: shared.createdAt
                )
            }
            // Auto-discover any personal list name referenced by personal films
            personalFilmsCache.values.flatMap { it.customLists }.distinct().forEach { listName ->
                if (listName.isNotBlank() && !mergedLists.containsKey(listName)) {
                    mergedLists[listName] = CustomListEntity(
                        name = listName,
                        sortOrder = mergedLists.size,
                        isShared = false,
                        ownerUid = firebaseManager.currentUid.orEmpty()
                    )
                }
            }

            // Sync custom lists table in Room
            existingLists.filter { !mergedLists.containsKey(it.name) }.forEach { stale ->
                customListDao.deleteByName(stale.name)
            }
            mergedLists.values.forEach { customListDao.upsert(it) }

            // 2. Build shared-list memberships per filmId, mapping canonical docId -> current title
            val sharedMembershipsByFilm = mutableMapOf<String, MutableList<String>>()
            val sharedFilmFallback = mutableMapOf<String, FilmEntity>()
            val myUid = firebaseManager.currentUid.orEmpty().trim()
            val myEmail = firebaseManager.authState.value.email.orEmpty().trim().lowercase()
            val activeSharedIds = mutableSetOf<String>()
            sharedListFilmsCache.forEach { (docId, filmsMap) ->
                val listMeta = sharedListsCache[docId]
                val resolvedTitle = listMeta?.name ?: docId
                val hasExternalMember = listMeta == null || listMeta.hasExternalMember(myUid, myEmail)
                filmsMap.forEach { (filmId, film) ->
                    sharedMembershipsByFilm.getOrPut(filmId) { mutableListOf() }.add(resolvedTitle)
                    if (hasExternalMember) {
                        activeSharedIds.add(filmId)
                        if (film.tmdbId > 0) activeSharedIds.add(film.tmdbId.toString())
                    }
                    if (!sharedFilmFallback.containsKey(filmId)) {
                        sharedFilmFallback[filmId] = film
                    }
                }
            }
            _sharedListFilmIds.value = activeSharedIds.toSet()

            val knownSharedListNames = sharedListsCache.values
                .map { it.name.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
            val existingLocalById = filmDao.getAllFilmsOnce().associateBy { it.id }
            val allIds = (personalFilmsCache.keys + sharedFilmFallback.keys).distinct()
            val mergedFilms = allIds.mapNotNull { filmId ->
                val personal = personalFilmsCache[filmId]
                val localExisting = existingLocalById[filmId]
                val sharedListsForFilm = sharedMembershipsByFilm[filmId].orEmpty()
                if (personal != null) {
                    val personalOnlyLists = personal.customLists.filter {
                        it.trim().lowercase() !in knownSharedListNames
                    }
                    val combinedLists = (personalOnlyLists + sharedListsForFilm).distinct()
                    val preservedVibes = personal.vibeTags.ifEmpty { localExisting?.vibeTags.orEmpty() }
                    val preservedThemed = if (personal.themedEpisodesJson.isNotBlank() && personal.themedEpisodesJson != "[]") {
                        personal.themedEpisodesJson
                    } else {
                        localExisting?.themedEpisodesJson?.takeIf { it.isNotBlank() } ?: "[]"
                    }
                    personal.copy(
                        customLists = combinedLists,
                        isPersonal = true,
                        vibeTags = preservedVibes,
                        themedEpisodesJson = preservedThemed
                    )
                } else {
                    val sharedFilm = sharedFilmFallback[filmId] ?: return@mapNotNull null
                    val preservedVibes = sharedFilm.vibeTags.ifEmpty { localExisting?.vibeTags.orEmpty() }
                    val preservedThemed = if (sharedFilm.themedEpisodesJson.isNotBlank() && sharedFilm.themedEpisodesJson != "[]") {
                        sharedFilm.themedEpisodesJson
                    } else {
                        localExisting?.themedEpisodesJson?.takeIf { it.isNotBlank() } ?: "[]"
                    }
                    sharedFilm.copy(
                        customLists = sharedListsForFilm.distinct(),
                        isPersonal = false,
                        inWatchlist = false,
                        vibeTags = preservedVibes,
                        themedEpisodesJson = preservedThemed
                    )
                }
            }

            if (mergedFilms.isNotEmpty()) {
                filmDao.upsertAll(mergedFilms)
            }
            if (hasReceivedPersonalServerSnap) {
                if (allIds.isEmpty()) {
                    filmDao.deleteAll()
                } else {
                    filmDao.deleteNotIn(allIds)
                }
            }
        }

        // Preserve exact tab order & mainTabId in place when an owner renames an incoming shared list
        if (renamedSharedTabs.isNotEmpty()) {
            val prefs = preferencesRepository.getPreferencesOnce()
            var nextOrder = prefs.tabOrder
            var nextMain = prefs.mainTabId
            renamedSharedTabs.forEach { (oldName, newName) ->
                if (nextOrder.contains(oldName)) {
                    nextOrder = nextOrder.map { if (it == oldName) newName else it }.distinct()
                }
                if (nextMain == oldName) {
                    nextMain = newName
                }
            }
            if (nextOrder != prefs.tabOrder) {
                preferencesRepository.setTabOrder(nextOrder)
            }
            if (nextMain != prefs.mainTabId) {
                preferencesRepository.setMainTabId(nextMain)
            }
        }
    }

    /**
     * Synchronizes the user's profile in `users/{uid}` (setting `isAdmin` and auto-merging any
     * pre-added `users/pending_{email}` doc), and restores their saved nickname locally.
     */
    private suspend fun restoreOrUpsertDisplayName(localFallback: String): String {
        val resolved = firebaseManager.syncCurrentUserProfileAndMergePending(localFallback)
        if (resolved.isNotBlank()) {
            preferencesRepository.setDisplayName(resolved)
        }
        return resolved
    }

    private fun evaluateReleasesNow() {
        releaseEvalJob?.cancel()
        releaseEvalJob = repoScope.launch {
            // Coalesce bursty startup + initial Firestore snapshot triggers into a single evaluation
            delay(1200L)
            runCatching {
                ReleaseCheckWorker.evaluateAndScheduleDueReleases(
                    context = appContext,
                    allFilms = filmDao.getAllFilmsOnce(),
                    localNotifDao = localNotificationDao
                )
            }
        }
    }

    fun startCloudSync() {
        hasReceivedPersonalServerSnap = false
        personalFilmsCache = emptyMap()
        sharedListFilmsCache.clear()
        personalListsCache = emptyMap()
        sharedListsCache = emptyMap()

        firebaseManager.startAccountSync(
            onPersonalFilms = { films, isFromServer ->
                repoScope.launch {
                    personalFilmsCache = films.associateBy { it.id }
                    if (isFromServer) hasReceivedPersonalServerSnap = true
                    rebuildMergedRoomState()
                    if (isFromServer) {
                        evaluateReleasesNow()
                    }
                }
            },
            onPersonalLists = { lists, _ ->
                repoScope.launch {
                    personalListsCache = lists.associateBy { it.name }
                    rebuildMergedRoomState()
                }
            },
            onSharedLists = { lists, _ ->
                repoScope.launch {
                    sharedListsCache = lists.associateBy { it.cloudDocId }
                    rebuildMergedRoomState()
                }
            },
            onSharedListFilms = { listDocId, films ->
                repoScope.launch {
                    val now = System.currentTimeMillis()
                    val filtered = films.filter { film ->
                        val key = "${listDocId}_${film.id}"
                        val removedAt = recentlyRemovedSharedFilms[key] ?: 0L
                        if (now - removedAt < 5000L) {
                            false
                        } else {
                            if (removedAt > 0L) recentlyRemovedSharedFilms.remove(key)
                            true
                        }
                    }
                    sharedListFilmsCache[listDocId] = filtered.associateBy { it.id }
                    rebuildMergedRoomState()
                }
            },
            onSharedListRemoved = { listDocId ->
                repoScope.launch {
                    sharedListFilmsCache.remove(listDocId)
                    rebuildMergedRoomState()
                }
            },
            onSharedKeys = { sharedKeys ->
                repoScope.launch {
                    applySharedKeysLocally(sharedKeys)
                }
            },
            onRemoteTabOrder = { remoteOrder ->
                repoScope.launch {
                    // Never allow a stale Firestore snapshot right after a local drag to revert tab order
                    if (System.currentTimeMillis() - lastLocalTabOrderSaveAtMs < 6000L) return@launch
                    val currentOrder = preferencesRepository.getPreferencesOnce().tabOrder
                    if (remoteOrder.isNotEmpty() && remoteOrder != currentOrder) {
                        preferencesRepository.setTabOrder(remoteOrder)
                    }
                }
            },
            onRemoteDisplayName = { remoteName ->
                repoScope.launch {
                    if (remoteName.isNotBlank()) {
                        preferencesRepository.setDisplayName(remoteName)
                    }
                }
            }
        )
    }

    suspend fun signIn(email: String, password: String): Result<Unit> {
        val res = firebaseManager.signIn(email, password)
        if (res.isSuccess) {
            val fallbackName = res.getOrNull()?.displayName
                ?.takeIf { it.isNotBlank() }
                ?: email.trim().substringBefore("@").ifBlank { "Користувач" }

            // Auto-merge any pre-added pending profile, set admin role, and restore saved nickname
            val resolvedName = firebaseManager.syncCurrentUserProfileAndMergePending(fallbackName)
            preferencesRepository.setDisplayName(resolvedName)

            // Ensure clean local Room before pulling new user's isolated data
            filmDao.deleteAll()
            customListDao.deleteAll()
            localNotificationDao.deleteAll()

            // Run one-time legacy migration if eligible & start isolated cloud sync
            repoScope.launch {
                firebaseManager.migrateLegacyFilmsIfEligible(resolvedName)
                startCloudSync()
                pullSharedApiKeysIfAvailable()
                NotificationPollWorker.schedule(appContext)
                NotificationAlarmScheduler.scheduleNext(appContext)
                ReleaseCheckWorker.schedulePeriodic(appContext)
            }
        }
        return res.map { }
    }

    /**
     * Logs out and completely wipes local Room cache (films, custom_lists, local_notifications),
     * local nickname, and notification history so switching accounts never leaks data from the previous user.
     */
    suspend fun signOut() {
        NotificationAlarmScheduler.cancel(appContext)
        NotificationPollWorker.cancelAll(appContext)
        ReleaseCheckWorker.cancelAll(appContext)
        firebaseManager.signOut()
        preferencesRepository.setDisplayName("")
        syncMergeMutex.withLock {
            personalFilmsCache = emptyMap()
            sharedListFilmsCache.clear()
            personalListsCache = emptyMap()
            sharedListsCache = emptyMap()
            hasReceivedPersonalServerSnap = false
            filmDao.deleteAll()
            customListDao.deleteAll()
            localNotificationDao.deleteAll()
        }
        NotificationHelper.clearNotifiedHistory(appContext)
        AppLogger.info(LogSource.APP, "Локальний кеш і нікнейм очищено після виходу")
    }

    /**
     * Clears ALL personal films and personal lists from both local Room and Firestore
     * (`users/{uid}/films` & `users/{uid}/lists`), keeping all `shared_lists` completely untouched.
     */
    suspend fun clearPersonalLibrary(): Result<Unit> {
        val cloudRes = firebaseManager.clearPersonalCloudData()
        if (cloudRes.isFailure) return cloudRes

        syncMergeMutex.withLock {
            personalFilmsCache = emptyMap()
            personalListsCache = emptyMap()
            hasReceivedPersonalServerSnap = true
        }
        customListDao.deleteAllPersonal()
        rebuildMergedRoomState()
        return Result.success(Unit)
    }

    suspend fun configureCustomFirebase(config: FirebaseCustomConfig): Result<Unit> = runOnAppScope {
        runCatching {
            preferencesRepository.setCustomFirebaseConfig(config)
            firebaseManager.initialize(config)
            if (firebaseManager.isSignedIn) {
                val prefs = preferencesRepository.getPreferencesOnce()
                val restoredName = restoreOrUpsertDisplayName(prefs.displayName)
                firebaseManager.migrateLegacyFilmsIfEligible(restoredName)
                startCloudSync()
                pullSharedApiKeysIfAvailable()
                NotificationPollWorker.schedule(appContext)
                NotificationAlarmScheduler.scheduleNext(appContext)
                ReleaseCheckWorker.schedulePeriodic(appContext)
            }
        }
    }

    suspend fun saveTabOrder(order: List<String>) {
        lastLocalTabOrderSaveAtMs = System.currentTimeMillis()
        preferencesRepository.setTabOrder(order)
        if (firebaseManager.isSignedIn) {
            repoScope.launch {
                firebaseManager.pushUserTabOrder(order)
            }
        }
    }

    suspend fun saveCustomAccentColorImmediate(argb: Long) {
        preferencesRepository.setCustomAccentColorImmediate(argb)
    }

    suspend fun commitEditableSettings(draft: UserPreferences) = runOnAppScope {
        val before = preferencesRepository.getPreferencesOnce()
        val previousName = before.displayName.trim()
        val newName = draft.displayName.trim()
        preferencesRepository.commitEditableSettings(draft)
        if (firebaseManager.isSignedIn) {
            if (newName != previousName) {
                firebaseManager.upsertCurrentUser(newName, preferRemote = false)
            }
            if (isCurrentUserAdminNow) {
                val savedNow = preferencesRepository.getPreferencesOnce()
                val keysChanged = savedNow.tmdbApiKeyOverride.trim() != before.tmdbApiKeyOverride.trim() ||
                    savedNow.omdbApiKeyOverride.trim() != before.omdbApiKeyOverride.trim() ||
                    savedNow.geminiApiKeyOverride.trim() != before.geminiApiKeyOverride.trim() ||
                    savedNow.aiRoutingConfig != before.aiRoutingConfig
                if (keysChanged) {
                    firebaseManager.pushSharedApiKeys(
                        tmdbKey = savedNow.tmdbApiKeyOverride,
                        omdbKey = savedNow.omdbApiKeyOverride,
                        geminiKey = savedNow.geminiApiKeyOverride,
                        aiRoutingConfigJson = savedNow.aiRoutingConfig.toJson(encryptKeys = false)
                    )
                }
            }
            if (newName.isNotBlank() && newName != previousName) {
                val uid = firebaseManager.currentUid.orEmpty()
                // Update local Room entries authored by this user right away
                val localFilms = filmDao.getAllFilmsOnce()
                val updatedLocal = localFilms.filter {
                    (it.addedByUid.isNotBlank() && it.addedByUid == uid) ||
                        (it.isPersonal && it.addedByUid.isBlank())
                }.map { it.copy(addedBy = newName, addedByUid = uid) }
                if (updatedLocal.isNotEmpty()) {
                    filmDao.upsertAll(updatedLocal)
                }
                // Run background Firestore batch update across personal & shared lists
                repoScope.launch {
                    firebaseManager.batchUpdateAuthorNickname(newName)
                }
            }
        }
    }

    suspend fun saveAiRoutingConfig(config: AiRoutingConfig, allowClearKey: Boolean = false) = runOnAppScope {
        if (!isCurrentUserAdminNow) {
            AppLogger.warn(LogSource.APP, "Зміна ШІ-конфігурації дозволена лише адміністратору")
            return@runOnAppScope
        }
        val before = preferencesRepository.getPreferencesOnce()
        val beforeJson = before.aiRoutingConfig.toJson(encryptKeys = false)
        preferencesRepository.setAiRoutingConfig(config, allowClearKey = allowClearKey)
        val updated = preferencesRepository.getPreferencesOnce()
        latestAiRoutingConfig = updated.aiRoutingConfig
        val updatedJson = updated.aiRoutingConfig.toJson(encryptKeys = false)
        val changed = updatedJson != beforeJson ||
            updated.geminiApiKeyOverride.trim() != before.geminiApiKeyOverride.trim()
        if (firebaseManager.isSignedIn && changed) {
            firebaseManager.pushSharedApiKeys(
                tmdbKey = updated.tmdbApiKeyOverride,
                omdbKey = updated.omdbApiKeyOverride,
                geminiKey = updated.geminiApiKeyOverride,
                aiRoutingConfigJson = updatedJson
            )
        }
    }

    suspend fun testAiProvider(settings: AiProviderSettings): Result<String> =
        geminiApi.testProvider(settings)

    suspend fun adminUpdateUserProfileAndCredentials(
        targetUser: AppUser,
        newDisplayName: String,
        newEmail: String,
        currentPassword: String,
        newPassword: String
    ): Result<String> = runOnAppScope {
        firebaseManager.adminUpdateUserProfileAndCredentials(
            targetUser = targetUser,
            newDisplayName = newDisplayName,
            newEmail = newEmail,
            currentPassword = currentPassword,
            newPassword = newPassword
        )
    }

    suspend fun adminSendPasswordReset(email: String): Result<Unit> = runOnAppScope {
        firebaseManager.adminSendPasswordReset(email)
    }

    suspend fun adminDeleteUserPreservingHistory(targetUser: AppUser): Result<Unit> = runOnAppScope {
        firebaseManager.adminDeleteUserPreservingHistory(targetUser)
    }

    suspend fun getTvRegularSeasons(
        tmdbId: Int,
        numSeasons: Int
    ): List<SpecialEpisodeItem> {
        if (tmdbId <= 0) return emptyList()
        val apiKey = effectiveTmdbKey()
        if (apiKey.isBlank()) return emptyList()
        return tmdbApi.fetchTvRegularSeasons(tmdbId, apiKey, numSeasons)
    }

    /**
     * Fetches collapsible "Про фільм / серіал" details lazily with in-memory + disk TTL caching
     * (24h ongoing/watch providers, 14d ended/movies, capped <= 6 months). Optional OMDb enrichment
     * never breaks the block on failure.
     */
    suspend fun getTitleInfoDetails(
        tmdbId: Int,
        mediaType: String,
        forceRefresh: Boolean = false
    ): Result<ua.kinoteka.app.data.model.TitleInfoDetails> = runCatching {
        val normType = if (mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
        val cacheKey = "${normType}_$tmdbId"
        val diskFile = File(titleInfoCacheDir, "$cacheKey.json")

        val cached = titleInfoCache[cacheKey] ?: runCatching {
            if (diskFile.exists()) {
                ua.kinoteka.app.data.model.TitleInfoDetails.fromJsonString(diskFile.readText())
                    ?.also { titleInfoCache[cacheKey] = it }
            } else null
        }.getOrNull()

        if (!forceRefresh && cached != null && !cached.isExpired) {
            return@runCatching cached
        }

        val tmdbKey = effectiveTmdbKey()
        if (tmdbKey.isBlank()) {
            return@runCatching cached ?: error("TMDB API-ключ не задано")
        }

        try {
            val base = tmdbApi.fetchTitleInfoDetails(tmdbId, normType, tmdbKey)
            val omdbKey = effectiveOmdbKey()
            val omdb = if (!base.imdbId.isNullOrBlank() && omdbKey.isNotBlank()) {
                runCatching { omdbApi.fetchEnrichment(base.imdbId, omdbKey) }.getOrNull()
            } else null
            val enriched = if (omdb != null) {
                base.copy(
                    imdbRating = omdb.imdbRating ?: base.imdbRating,
                    awards = omdb.awards ?: base.awards
                )
            } else base

            titleInfoCache[cacheKey] = enriched
            runCatching { diskFile.writeText(enriched.toJsonString()) }
            enriched
        } catch (e: Exception) {
            // Fall back to stale cache if available on transient/429 failure
            cached ?: throw e
        }
    }

    suspend fun browseTitles(
        request: ua.kinoteka.app.data.model.TitleBrowseRequest
    ): Result<List<TmdbSearchResult>> = runCatching {
        val tmdbKey = effectiveTmdbKey()
        require(tmdbKey.isNotBlank()) { "TMDB API-ключ не задано" }
        when (request.mode) {
            ua.kinoteka.app.data.model.TitleBrowseMode.PERSON ->
                tmdbApi.fetchPersonCredits(request.id, tmdbKey)
            ua.kinoteka.app.data.model.TitleBrowseMode.NETWORK ->
                tmdbApi.discoverByNetwork(request.id, tmdbKey)
            ua.kinoteka.app.data.model.TitleBrowseMode.STUDIO ->
                tmdbApi.discoverByStudio(request.id, tmdbKey)
        }
    }

    /**
     * Loads TMDB Season 0 special episodes for a TV series (cached in memory per tmdbId,
     * with in-flight deduplication so `/tv/{id}/season/0` is requested strictly once),
     * immediately merging any locally cached AI-localized titles/summaries if already available.
     */
    suspend fun getTvSpecialEpisodes(
        tmdbId: Int,
        appLanguage: String = "uk",
        seasonsCount: Int? = null,
        typicalRuntimeMinutes: Int? = null
    ): List<SpecialEpisodeItem> {
        if (tmdbId <= 0) return emptyList()
        val lang = appLanguage.trim().lowercase().ifBlank { "uk" }
        val enrichKey = "${tmdbId}_$lang"
        enrichedSpecialsCache[enrichKey]?.let { return it }
        specialEpisodesCache[tmdbId]?.let { cached ->
            var localOverlay = readLocalSpecialsCache(enrichKey)
            if (localOverlay.isNullOrEmpty() && firebaseManager.isSignedIn) {
                val remoteMap = firebaseManager.fetchCachedSpecialEpisodes(enrichKey)
                if (!remoteMap.isNullOrEmpty()) {
                    writeLocalSpecialsCache(enrichKey, remoteMap)
                    localOverlay = remoteMap
                }
            }
            return if (!localOverlay.isNullOrEmpty()) {
                val merged = applySpecialsEnrichment(cached, localOverlay)
                enrichedSpecialsCache[enrichKey] = merged
                merged
            } else {
                cached
            }
        }
        val apiKey = effectiveTmdbKey()
        if (apiKey.isBlank()) return emptyList()

        val deferred = specialEpisodesInFlight.computeIfAbsent(tmdbId) {
            repoScope.async {
                try {
                    val raw = tmdbApi.fetchTvSpecialEpisodes(tmdbId, apiKey, seasonsCount, typicalRuntimeMinutes)
                    if (raw.isEmpty()) {
                        specialEpisodesCache[tmdbId] = emptyList()
                        emptyList()
                    } else {
                        val invalidTitles = raw.map { it.title }
                            .filter { !TitleLocalizationHelper.isValidDisplayTitle(it) }
                            .distinct()
                        val translated = if (invalidTitles.isNotEmpty()) translateTitlesWithCache(invalidTitles) else emptyMap()
                        val finalList = raw.map { ep ->
                            val cleanTitle = translated[ep.title] ?: ep.title
                            ep.copy(title = cleanTitle)
                        }
                        specialEpisodesCache[tmdbId] = finalList
                        finalList
                    }
                } finally {
                    specialEpisodesInFlight.remove(tmdbId)
                }
            }
        }

        val finalList = deferred.await()
        var localOverlay = readLocalSpecialsCache(enrichKey)
        if (localOverlay.isNullOrEmpty() && firebaseManager.isSignedIn) {
            val remoteMap = firebaseManager.fetchCachedSpecialEpisodes(enrichKey)
            if (!remoteMap.isNullOrEmpty()) {
                writeLocalSpecialsCache(enrichKey, remoteMap)
                localOverlay = remoteMap
            }
        }
        return if (!localOverlay.isNullOrEmpty() && finalList.isNotEmpty()) {
            val merged = applySpecialsEnrichment(finalList, localOverlay)
            enrichedSpecialsCache[enrichKey] = merged
            merged
        } else {
            finalList
        }
    }

    fun getCachedSpecialEpisodeOverlay(
        tmdbId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
        appLanguage: String = "uk"
    ): Pair<String?, String?>? {
        val enrichKey = "${tmdbId}_${appLanguage.trim().lowercase().ifBlank { "uk" }}"
        val inMemory = enrichedSpecialsCache[enrichKey]?.firstOrNull {
            it.seasonNumber == seasonNumber && it.episodeNumber == episodeNumber
        }
        if (inMemory != null && (inMemory.isAiEnriched || Formatters.hasUkrainianOverview(inMemory.overview))) {
            return inMemory.title to inMemory.overview
        }
        val localMap = readLocalSpecialsCache(enrichKey)
        return localMap?.get(episodeNumber)
    }

    /**
     * Runs once when the user first expands «Спеціальні епізоди» for a TV show:
     * checks memory -> local SharedPreferences -> Firestore (`tv_specials_cache/{tmdbId}_{lang}`),
     * and if uncached, executes ONE single batched AI request per show for only those episodes
     * whose title or description needs localization or concise summary generation.
     */
    suspend fun enrichTvSpecialEpisodesOnExpand(
        film: FilmEntity,
        rawEpisodes: List<SpecialEpisodeItem>,
        appLanguage: String = "uk"
    ): List<SpecialEpisodeItem> {
        if (film.tmdbId <= 0 || rawEpisodes.isEmpty()) return rawEpisodes
        val lang = appLanguage.trim().lowercase().ifBlank { "uk" }
        val cacheKey = "${film.tmdbId}_$lang"

        // 1. In-memory cache
        enrichedSpecialsCache[cacheKey]?.let { return it }

        // 2. Persistent local SharedPreferences cache
        readLocalSpecialsCache(cacheKey)?.takeIf { it.isNotEmpty() }?.let { localMap ->
            val merged = applySpecialsEnrichment(rawEpisodes, localMap)
            enrichedSpecialsCache[cacheKey] = merged
            return merged
        }

        // 3. Shared Firestore cache (`tv_specials_cache/{tmdbId}_{lang}`)
        firebaseManager.fetchCachedSpecialEpisodes(cacheKey)?.takeIf { it.isNotEmpty() }?.let { remoteMap ->
            writeLocalSpecialsCache(cacheKey, remoteMap)
            val merged = applySpecialsEnrichment(rawEpisodes, remoteMap)
            enrichedSpecialsCache[cacheKey] = merged
            return merged
        }

        // 4. Inspect episodes against active app language — leave already-localized episodes untouched
        val toEnrich = rawEpisodes.filter { specialEpisodeNeedsEnrichment(it, lang) }
        if (toEnrich.isEmpty()) {
            enrichedSpecialsCache[cacheKey] = rawEpisodes
            return rawEpisodes
        }

        if (!hasAnyAiConfigured()) {
            return rawEpisodes
        }

        val batchRes = geminiApi.enrichSpecialEpisodesBatch(
            showTitle = film.titleUk,
            showOriginalTitle = film.originalTitle,
            appLanguage = lang,
            episodes = toEnrich,
            apiKey = effectiveGeminiKey()
        )
        val enrichedMap = batchRes.getOrElse { err ->
            AppLogger.warn(
                LogSource.GEMINI,
                "Локалізація спецвипусків «${film.titleUk}» не вдалась (залишено TMDB fallback): ${err.message}"
            )
            return rawEpisodes
        }

        if (enrichedMap.isEmpty()) {
            return rawEpisodes
        }

        val merged = applySpecialsEnrichment(rawEpisodes, enrichedMap)
        enrichedSpecialsCache[cacheKey] = merged
        writeLocalSpecialsCache(cacheKey, enrichedMap)
        repoScope.launch {
            firebaseManager.saveCachedSpecialEpisodes(cacheKey, enrichedMap)
        }
        return merged
    }

    private fun specialEpisodeNeedsEnrichment(ep: SpecialEpisodeItem, appLanguage: String): Boolean {
        val overview = ep.overview.trim()
        val title = ep.title.trim()
        val hasGenericTitle = Regex(
            "^(серія|епізод|випуск|спецвипуск|episode|special|ep\\.?|#)?\\s*\\d+$",
            RegexOption.IGNORE_CASE
        ).matches(title)
        if (hasGenericTitle) return true
        if (overview.isBlank()) return true

        val isEnglish = appLanguage.startsWith("en")
        return if (isEnglish) {
            // Needs translation if overview or title is Cyrillic in English mode
            overview.any { it in '\u0400'..'\u04FF' } || title.any { it in '\u0400'..'\u04FF' }
        } else {
            val hasRussianOnly = overview.any { it in "ЫыЭэЪъЁё" }
            val hasUkOverview = Formatters.hasUkrainianOverview(overview) && !hasRussianOnly
            val hasNonUkTitle = title.any { it.isLetter() } && !TitleLocalizationHelper.containsUkrainianCyrillic(title)
            !hasUkOverview || hasNonUkTitle
        }
    }

    private fun applySpecialsEnrichment(
        episodes: List<SpecialEpisodeItem>,
        enrichment: Map<Int, Pair<String?, String?>>
    ): List<SpecialEpisodeItem> {
        if (enrichment.isEmpty()) return episodes
        return episodes.map { ep ->
            val pair = enrichment[ep.episodeNumber] ?: return@map ep
            val nextTitle = pair.first?.trim()?.takeIf { it.isNotBlank() && TitleLocalizationHelper.isValidDisplayTitle(it) }
                ?: ep.title
            val nextOverview = pair.second?.trim()?.takeIf { it.isNotBlank() } ?: ep.overview
            ep.copy(
                title = nextTitle,
                overview = nextOverview,
                isAiEnriched = true
            )
        }
    }

    private fun specialsCachePrefs() =
        appContext.getSharedPreferences("kinoteka_specials_cache_v1", Context.MODE_PRIVATE)

    private fun readLocalSpecialsCache(cacheKey: String): Map<Int, Pair<String?, String?>>? {
        val raw = specialsCachePrefs().getString(cacheKey, null)?.trim().orEmpty()
        if (raw.isBlank()) return null
        return runCatching {
            val root = org.json.JSONObject(raw)
            val result = linkedMapOf<Int, Pair<String?, String?>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val epNum = k.toIntOrNull() ?: continue
                val obj = root.optJSONObject(k) ?: continue
                val title = obj.optString("title", "").trim().takeIf { it.isNotBlank() }
                val overview = obj.optString("overview", "").trim().takeIf { it.isNotBlank() }
                if (title != null || overview != null) {
                    result[epNum] = title to overview
                }
            }
            result.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun writeLocalSpecialsCache(
        cacheKey: String,
        entries: Map<Int, Pair<String?, String?>>
    ) {
        if (entries.isEmpty()) return
        runCatching {
            val root = org.json.JSONObject()
            entries.forEach { (epNum, pair) ->
                val obj = org.json.JSONObject()
                pair.first?.takeIf { it.isNotBlank() }?.let { obj.put("title", it) }
                pair.second?.takeIf { it.isNotBlank() }?.let { obj.put("overview", it) }
                if (obj.length() > 0) {
                    root.put(epNum.toString(), obj)
                }
            }
            if (root.length() > 0) {
                specialsCachePrefs().edit().putString(cacheKey, root.toString()).apply()
            }
        }
    }

    suspend fun toggleWatchedSpecialEpisode(episodeKey: String): Boolean =
        preferencesRepository.toggleWatchedSpecialEpisode(episodeKey)

    suspend fun setEpisodesWatchedBatch(episodeKeys: List<String>, markWatched: Boolean) =
        preferencesRepository.setEpisodesWatchedBatch(episodeKeys, markWatched)

    /**
     * Lazily loads similar movies/TV shows for [film] (cached in memory per film.id).
     * Uses TMDB recommendations/similar and enriches with brief Ukrainian «Чому схоже» notes
     * via the unified AI router (with automatic TMDB genre/theme fallback when AI is unavailable).
     */
    suspend fun getSimilarFilms(film: FilmEntity): List<SimilarFilmItem> {
        if (film.tmdbId <= 0) return emptyList()
        similarFilmsCache[film.id]?.let { return it }
        val tmdbKey = effectiveTmdbKey()
        if (tmdbKey.isBlank()) return emptyList()

        val rawCandidates = tmdbApi.fetchSimilarItems(
            tmdbId = film.tmdbId,
            mediaType = film.mediaType,
            apiKey = tmdbKey,
            limit = 8
        )
        if (rawCandidates.isEmpty()) {
            similarFilmsCache[film.id] = emptyList()
            return emptyList()
        }
        val normalized = normalizeSearchResultsTitles(rawCandidates)

        val aiReasons: Map<String, String> = if (hasAnyAiConfigured()) {
            geminiApi.generateSimilarReasons(
                sourceTitle = film.titleUk,
                sourceGenres = film.genres,
                sourceOverview = film.overview,
                candidates = normalized.map { Triple(it.compositeId, it.title, it.year) },
                apiKey = effectiveGeminiKey()
            ).getOrDefault(emptyMap())
        } else {
            emptyMap()
        }

        val resolved = normalized.map { cand ->
            val reason = aiReasons[cand.compositeId]?.takeIf { it.isNotBlank() }
                ?: buildFallbackSimilarReason(film, cand)
            SimilarFilmItem(tmdbResult = cand, reasonUk = reason)
        }
        similarFilmsCache[film.id] = resolved
        return resolved
    }

    private fun buildFallbackSimilarReason(source: FilmEntity, candidate: TmdbSearchResult): String {
        val genreMap = mapOf(
            28 to "Бойовик", 12 to "Пригоди", 16 to "Мультфільм", 35 to "Комедія",
            80 to "Кримінал", 99 to "Документальний", 18 to "Драма", 10751 to "Сімейний",
            14 to "Фентезі", 36 to "Історія", 27 to "Жахи", 10402 to "Музика",
            9648 to "Детектив", 10749 to "Мелодрама", 878 to "Фантастика", 53 to "Трилер",
            10752 to "Військовий", 37 to "Вестерн", 10759 to "Екшн і пригоди", 10765 to "Фантастика та фентезі"
        )
        val candGenres = candidate.genreIds.mapNotNull { genreMap[it] }
        val shared = candGenres.filter { g -> source.genres.any { it.equals(g, ignoreCase = true) } }
        return when {
            shared.size >= 2 -> "Спільна атмосфера та жанри: ${shared.take(2).joinToString(", ")}"
            shared.size == 1 -> "Схожий настрій у жанрі «${shared.first()}»"
            candGenres.isNotEmpty() -> "Рекомендація IMDb • ${candGenres.take(2).joinToString(", ")}"
            else -> "Рекомендація IMDb для шанувальників «${source.titleUk}»"
        }
    }

    suspend fun resetAllLocalSettings() {
        preferencesRepository.resetAllLocalSettingsToDefaults()
        if (firebaseManager.isSignedIn) {
            repoScope.launch {
                firebaseManager.pushUserTabOrder(BuiltInTabs.defaultOrder)
            }
        }
    }

    suspend fun saveDisplayNameImmediate(rawName: String) {
        val current = preferencesRepository.getPreferencesOnce()
        val updated = current.copy(displayName = rawName.trim())
        commitEditableSettings(updated)
    }

    suspend fun getEffectiveApiKeys(): Triple<String, String, String> {
        val prefs = preferencesRepository.getPreferencesOnce()
        val tmdb = prefs.tmdbApiKeyOverride.trim().ifBlank { BuildConfig.DEFAULT_TMDB_API_KEY.trim() }
        val omdb = prefs.omdbApiKeyOverride.trim().ifBlank { BuildConfig.DEFAULT_OMDB_API_KEY.trim() }
        val gemini = prefs.geminiApiKeyOverride.trim().ifBlank { BuildConfig.DEFAULT_GEMINI_API_KEY.trim() }
        return Triple(tmdb, omdb, gemini)
    }

    suspend fun adminProvisionNewUser(
        email: String,
        password: String,
        displayName: String
    ): Result<AppUser> = runOnAppScope {
        firebaseManager.adminProvisionNewUser(email, password, displayName)
    }

    /**
     * Standard cloud-first Quick Sign-In import:
     * Applies ONLY Firebase project configuration and account login credentials (`email` + `password`).
     * Any legacy AI key fields present in older `.json` files are ignored gracefully and NEVER overwrite
     * `app_config/shared_keys`; AI keys/models, watchlists, and profile data sync automatically from Firestore.
     */
    suspend fun applyQuickSignInConfig(config: UniversalConfigImport): Result<QuickSignInApplyOutcome> =
        runOnAppScope {
            runCatching {
                config.displayName?.takeIf { it.isNotBlank() }?.let { name ->
                    preferencesRepository.setDisplayName(name)
                }

                config.firebaseConfig?.let { fb ->
                    preferencesRepository.setCustomFirebaseConfig(fb)
                    firebaseManager.initialize(fb)
                }

                if (config.hasCredentials) {
                    val signInRes = signIn(config.email!!, config.password!!)
                    if (signInRes.isFailure) {
                        throw signInRes.exceptionOrNull()
                            ?: IllegalStateException("Не вдалося виконати вхід із даними файлу")
                    }
                    AppLogger.info(
                        LogSource.APP,
                        "Quick sign-in completed for ${config.email} (cloud-first sync active)"
                    )
                    return@runCatching QuickSignInApplyOutcome(
                        config = config,
                        signedIn = true,
                        message = "Вхід виконано (${config.email}) — дані та ШІ синхронізуються з хмари"
                    )
                }

                if (firebaseManager.isSignedIn && config.firebaseConfig != null) {
                    val updated = preferencesRepository.getPreferencesOnce()
                    val restoredName = restoreOrUpsertDisplayName(updated.displayName)
                    firebaseManager.migrateLegacyFilmsIfEligible(restoredName)
                    startCloudSync()
                    pullSharedApiKeysIfAvailable()
                    NotificationPollWorker.schedule(appContext)
                    NotificationAlarmScheduler.scheduleNext(appContext)
                }

                val message = if (!firebaseManager.isSignedIn && config.firebaseConfig != null) {
                    "Firebase підключено — введіть Email та пароль"
                } else {
                    "Підключено хмарну базу (${config.firebaseConfig?.projectId ?: "Firebase"})"
                }
                AppLogger.info(LogSource.APP, "Quick sign-in config applied (firebase=${config.firebaseConfig != null})")
                QuickSignInApplyOutcome(
                    config = config,
                    signedIn = firebaseManager.isSignedIn,
                    message = message
                )
            }
        }

    /**
     * Admin-only technical config import (Settings -> «Джерела» -> «Повний конфіг»):
     * Connects Firebase and, if signed in as Admin, optionally imports TMDB/OMDb service keys
     * without clobbering existing AI routing config.
     */
    suspend fun applyUniversalConfig(config: UniversalConfigImport): Result<UniversalConfigImport> =
        runOnAppScope {
            runCatching {
                if (isCurrentUserAdminNow) {
                    config.tmdbKey?.let { preferencesRepository.setTmdbApiKey(it) }
                    config.omdbKey?.let { preferencesRepository.setOmdbApiKey(it) }
                }
                applyQuickSignInConfig(config).getOrThrow()
                if (isCurrentUserAdminNow && (!config.tmdbKey.isNullOrBlank() || !config.omdbKey.isNullOrBlank())) {
                    val updated = preferencesRepository.getPreferencesOnce()
                    firebaseManager.pushSharedApiKeys(
                        tmdbKey = updated.tmdbApiKeyOverride,
                        omdbKey = updated.omdbApiKeyOverride,
                        geminiKey = updated.geminiApiKeyOverride,
                        aiRoutingConfigJson = updated.aiRoutingConfig.toJson(encryptKeys = false)
                    )
                }
                config
            }
        }

    suspend fun sendRecommendation(recipientUid: String, film: FilmEntity): Result<Unit> = runOnAppScope {
        val senderName = effectiveAddedBy()
        firebaseManager.sendRecommendationNotification(recipientUid, senderName, film)
    }

    suspend fun markNotificationRead(notificationId: String) = runOnAppScope {
        if (localNotificationDao.getById(notificationId) != null) {
            localNotificationDao.markRead(notificationId)
            NotificationHelper.markNotifiedLocally(appContext, notificationId)
        } else {
            firebaseManager.markNotificationRead(notificationId)
        }
    }

    suspend fun thankForRecommendation(notification: FilmNotification): Result<Unit> = runOnAppScope {
        val myName = effectiveAddedBy()
        firebaseManager.thankForRecommendation(notification, myName)
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> = runOnAppScope {
        if (localNotificationDao.getById(notificationId) != null) {
            preferencesRepository.addNotifiedReleaseKey(notificationId)
            localNotificationDao.deleteById(notificationId)
            NotificationHelper.cancelSystemNotification(appContext, notificationId)
            Result.success(Unit)
        } else {
            firebaseManager.deleteNotification(notificationId)
        }
    }

    suspend fun clearAllNotifications(): Result<Unit> {
        val allLocalIds = localNotificationDao.getAllIdsOnce().toSet()
        preferencesRepository.addNotifiedReleaseKeys(allLocalIds)
        localNotificationDao.deleteAll()
        return firebaseManager.clearAllNotifications()
    }

    suspend fun setReleaseNotificationsEnabled(enabled: Boolean) {
        preferencesRepository.setReleaseNotificationsEnabled(enabled)
        if (enabled) {
            ReleaseCheckWorker.schedulePeriodic(appContext)
            evaluateReleasesNow()
        } else {
            ReleaseCheckWorker.cancelNextReleaseAlarm(appContext)
        }
    }

    private suspend fun translateTitlesWithCache(rawTitles: List<String>): Map<String, String> {
        val cleaned = rawTitles.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleaned.isEmpty()) return emptyMap()
        val resolved = linkedMapOf<String, String>()
        val missing = mutableListOf<String>()
        cleaned.forEach { title ->
            val cached = TitleLocalizationHelper.getCachedTranslation(title)
            if (cached != null) {
                resolved[title] = cached
            } else {
                missing.add(title)
            }
        }
        if (missing.isNotEmpty()) {
            val geminiKey = effectiveGeminiKey()
            if (geminiKey.isNotBlank() || hasAnyAiConfigured()) {
                val batch = geminiApi.translateTitlesBatchToUkrainian(missing, geminiKey).getOrDefault(emptyMap())
                if (batch.isNotEmpty()) {
                    TitleLocalizationHelper.cacheTranslations(batch)
                    resolved.putAll(batch)
                }
            }
        }
        return resolved
    }

    private suspend fun normalizeSearchResultsTitles(items: List<TmdbSearchResult>): List<TmdbSearchResult> {
        val invalidTitles = items
            .map { it.title }
            .filter { !TitleLocalizationHelper.isValidDisplayTitle(it) }
            .distinct()
        if (invalidTitles.isEmpty()) return items
        val translated = translateTitlesWithCache(invalidTitles)
        if (translated.isEmpty()) return items
        return items.map { item ->
            val replacement = translated[item.title]
            if (replacement != null) item.copy(title = replacement) else item
        }
    }

    private suspend fun normalizeCollectionResultsTitles(
        cols: List<TmdbCollectionSearchResult>
    ): List<TmdbCollectionSearchResult> {
        val invalidNames = cols
            .map { it.name }
            .filter { !TitleLocalizationHelper.isValidDisplayTitle(it) }
            .distinct()
        if (invalidNames.isEmpty()) return cols
        val translated = translateTitlesWithCache(invalidNames)
        if (translated.isEmpty()) return cols
        return cols.map { col ->
            val replacement = translated[col.name]
            if (replacement != null) col.copy(name = replacement) else col
        }
    }

    private suspend fun normalizeCollectionDetails(details: TmdbCollectionDetails): TmdbCollectionDetails {
        val invalidTexts = buildList {
            if (!TitleLocalizationHelper.isValidDisplayTitle(details.name)) add(details.name)
            details.parts.forEach { part ->
                if (!TitleLocalizationHelper.isValidDisplayTitle(part.title)) add(part.title)
            }
        }.distinct()
        if (invalidTexts.isEmpty()) return details
        val translated = translateTitlesWithCache(invalidTexts)
        if (translated.isEmpty()) return details
        return details.copy(
            name = translated[details.name] ?: details.name,
            parts = details.parts.map { part ->
                val replacement = translated[part.title]
                if (replacement != null) part.copy(title = replacement) else part
            }
        )
    }

    /**
     * Resolves a clean Ukrainian display title for newly added/viewed library items when TMDB
     * returned either a non-Ukrainian/Latin script or an untranslated English-only title
     * (`titleUk == originalTitle` or lacks Ukrainian Cyrillic), preserving `originalTitle` intact.
     */
    private suspend fun resolveCleanUkrainianTitle(details: TmdbDetailedItem): Pair<String, String?> {
        val needsTitleTranslation = !TitleLocalizationHelper.isValidDisplayTitle(details.titleUk) ||
            (!TitleLocalizationHelper.containsUkrainianCyrillic(details.titleUk) &&
                details.titleUk.equals(details.originalTitle, ignoreCase = true))
        val needsColTranslation = !details.collectionName.isNullOrBlank() &&
            !TitleLocalizationHelper.isValidDisplayTitle(details.collectionName)

        if (!needsTitleTranslation && !needsColTranslation) {
            return details.titleUk to details.collectionName
        }

        val toTranslate = buildList {
            if (needsTitleTranslation) add(details.titleUk)
            if (needsColTranslation) details.collectionName?.let { add(it) }
        }
        val translated = translateTitlesWithCache(toTranslate)
        val finalTitle = if (needsTitleTranslation) {
            translated[details.titleUk]?.takeIf { TitleLocalizationHelper.isValidDisplayTitle(it) }
                ?: details.titleUk
        } else {
            details.titleUk
        }
        val finalCol = if (needsColTranslation && details.collectionName != null) {
            translated[details.collectionName]?.takeIf { TitleLocalizationHelper.isValidDisplayTitle(it) }
                ?: details.collectionName
        } else {
            details.collectionName
        }
        return finalTitle to finalCol
    }

    suspend fun searchTmdb(query: String, yearHint: Int? = null): Result<List<TmdbSearchResult>> = runCatching {
        val raw = tmdbApi.searchMulti(query, effectiveTmdbKey(), yearHint = yearHint)
        normalizeSearchResultsTitles(raw)
    }

    suspend fun searchTmdbCollections(query: String): Result<List<TmdbCollectionSearchResult>> = runCatching {
        val raw = tmdbApi.searchCollections(query, effectiveTmdbKey())
        normalizeCollectionResultsTitles(raw)
    }

    suspend fun fetchCollectionDetails(collectionId: Int): Result<TmdbCollectionDetails> = runCatching {
        collectionDetailsCache[collectionId]?.let { return@runCatching it }
        val fetched = normalizeCollectionDetails(tmdbApi.fetchCollectionDetails(collectionId, effectiveTmdbKey()))
        collectionDetailsCache[collectionId] = fetched
        fetched
    }

    suspend fun discoverTmdbMedia(query: TmdbDiscoverQuery): Result<List<TmdbSearchResult>> = runCatching {
        val raw = tmdbApi.discoverMedia(query, effectiveTmdbKey())
        normalizeSearchResultsTitles(raw)
    }

    /**
     * One-time lightweight background backfill for existing movie library items missing collectionId.
     * Persists a checked-ID set in SharedPreferences so standalone movies aren't queried repeatedly.
     */
    private suspend fun runSilentCollectionBackfillOnce() {
        if (collectionBackfillStarted) return
        collectionBackfillStarted = true
        val tmdbKey = effectiveTmdbKey()
        if (tmdbKey.isBlank()) return

        val sp = appContext.getSharedPreferences("kinoteka_collection_backfill", Context.MODE_PRIVATE)
        val checkedSet = (sp.getStringSet("checked_movie_ids", emptySet()) ?: emptySet()).toMutableSet()

        val candidates = filmDao.getAllFilmsOnce().filter {
            it.isPersonal &&
                it.mediaType == "movie" &&
                it.collectionId == null &&
                !checkedSet.contains(it.tmdbId.toString())
        }
        if (candidates.isEmpty()) return

        AppLogger.info(LogSource.TMDB, "Фонове оновлення колекцій для ${candidates.size} фільмів")
        var updatedCount = 0
        for (film in candidates) {
            val meta = tmdbApi.fetchMovieCollectionMeta(film.tmdbId, tmdbKey)
            checkedSet.add(film.tmdbId.toString())
            if (meta != null) {
                val (colId, colName) = meta
                val current = filmDao.getById(film.id)
                if (current != null && current.collectionId == null) {
                    val updated = current.copy(
                        collectionId = colId,
                        collectionName = colName.ifBlank { null },
                        updatedAt = System.currentTimeMillis()
                    )
                    filmDao.upsert(updated)
                    syncFilmToCloudDestinations(updated)
                    updatedCount++
                }
            }
            delay(220L)
        }
        sp.edit().putStringSet("checked_movie_ids", checkedSet).apply()
        if (updatedCount > 0) {
            AppLogger.info(LogSource.TMDB, "Оновлено колекції для $updatedCount фільмів")
        }
    }

    // --- Lightweight JSON Backup & Restore ---

    suspend fun exportBackupJson(): String {
        val films = filmDao.getAllFilmsOnce()
        val lists = customListDao.getAllListsOnce()
        return BackupManager.serialize(films, lists)
    }

    fun getAutoBackupInfo(): AutoBackupInfo? = BackupManager.getAutoBackupInfo(appContext)

    suspend fun restoreFromAutoBackup(): Result<BackupRestoreSummary> {
        val file = BackupManager.autoBackupFile(appContext)
        if (!file.exists()) {
            return Result.failure(IllegalStateException("Файл локального автобекапу не знайдено"))
        }
        val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrElse {
            return Result.failure(it)
        }
        return restoreBackupFromJson(raw)
    }

    suspend fun restoreBackupFromJson(rawJson: String): Result<BackupRestoreSummary> = runCatching {
        val payload = BackupManager.parse(rawJson).getOrThrow()

        var restoredLists = 0
        val existingListNames = customListDao.getAllListsOnce().map { it.name }.toMutableSet()
        payload.lists.forEach { list ->
            if (!existingListNames.contains(list.name)) {
                ensureCustomListExists(list.name)
                existingListNames.add(list.name)
                restoredLists++
            }
        }

        val existingFilms = filmDao.getAllFilmsOnce().filter { it.isPersonal }
        val existingIds = existingFilms.map { it.id }.toMutableSet()
        val existingImdbIds = existingFilms.mapNotNull { ImdbKeyNormalizer.normalize(it.imdbId) }.toMutableSet()
        val addedBy = effectiveAddedBy()

        var restoredMovies = 0
        var skippedMovies = 0
        val toHydrate = mutableListOf<FilmEntity>()

        payload.movies.forEach { entry ->
            val compositeId = "${entry.mediaType}_${entry.tmdbId}"
            val imdbKey = ImdbKeyNormalizer.normalize(entry.imdbId)
            val hasImdbDup = imdbKey != null && existingImdbIds.contains(imdbKey)
            if (existingIds.contains(compositeId) || hasImdbDup) {
                skippedMovies++
                // Merge any missing list memberships without duplicating the movie
                if (entry.listIds.isNotEmpty()) {
                    entry.listIds.forEach { ensureCustomListExists(it) }
                    val existing = filmDao.getById(compositeId)
                    if (existing != null) {
                        val mergedLists = (existing.customLists + entry.listIds).distinct()
                        if (mergedLists != existing.customLists) {
                            updateFilmLists(existing, mergedLists)
                        }
                    }
                }
            } else {
                entry.listIds.forEach { ensureCustomListExists(it) }
                val stub = FilmEntity(
                    id = compositeId,
                    tmdbId = entry.tmdbId,
                    mediaType = entry.mediaType,
                    category = if (entry.mediaType == "tv") MediaCategory.TV.key else MediaCategory.MOVIE.key,
                    titleUk = entry.title,
                    originalTitle = entry.title,
                    overview = "",
                    overviewEn = null,
                    posterUrl = null,
                    year = null,
                    imdbId = entry.imdbId,
                    imdbRating = null,
                    tmdbRating = null,
                    genres = emptyList(),
                    genreIds = emptyList(),
                    countries = emptyList(),
                    runtimeMinutes = null,
                    seasonsCount = null,
                    trailerKey = null,
                    isWatched = entry.isWatched || entry.isRewatch,
                    isRewatch = entry.isRewatch,
                    customLists = entry.listIds,
                    addedBy = addedBy,
                    addedByUid = firebaseManager.currentUid.orEmpty(),
                    addedAt = entry.addedAt,
                    updatedAt = System.currentTimeMillis(),
                    isPersonal = true,
                    collectionId = entry.collectionId,
                    collectionName = entry.collectionName
                )
                filmDao.upsert(stub)
                syncFilmToCloudDestinations(stub)
                existingIds.add(compositeId)
                imdbKey?.let { existingImdbIds.add(it) }
                toHydrate.add(stub)
                restoredMovies++
            }
        }

        // Hydrate missing posters/overviews/ratings/collections from TMDB in the background
        if (toHydrate.isNotEmpty()) {
            repoScope.launch {
                val tmdbKey = effectiveTmdbKey()
                val omdbKey = effectiveOmdbKey()
                if (tmdbKey.isBlank()) return@launch
                AppLogger.info(LogSource.TMDB, "Фонове дозавантаження метаданих для ${toHydrate.size} фільмів із бекапу")
                toHydrate.forEach { stub ->
                    runCatching {
                        val details = tmdbApi.fetchDetails(stub.tmdbId, stub.mediaType, tmdbKey)
                        val imdbRating = omdbApi.fetchImdbRating(details.imdbId ?: stub.imdbId, omdbKey)
                        val (ukOverview, enOverview) = resolveUkrainianOverview(details)
                        val latest = filmDao.getById(stub.id) ?: stub
                        val hydrated = latest.copy(
                            category = MediaCategory.resolve(details.mediaType, details.genreIds).key,
                            titleUk = details.titleUk,
                            originalTitle = details.originalTitle,
                            overview = ukOverview,
                            overviewEn = enOverview,
                            posterUrl = details.posterUrl,
                            year = details.year,
                            imdbId = details.imdbId ?: latest.imdbId,
                            imdbRating = imdbRating,
                            tmdbRating = details.tmdbRating,
                            genres = details.genres,
                            genreIds = details.genreIds,
                            countries = details.countries,
                            runtimeMinutes = details.runtimeMinutes,
                            seasonsCount = details.seasonsCount,
                            trailerKey = details.trailerKey,
                            collectionId = details.collectionId ?: latest.collectionId,
                            collectionName = details.collectionName ?: latest.collectionName,
                            theatricalReleaseDate = details.theatricalReleaseDate ?: latest.theatricalReleaseDate,
                            digitalReleaseDate = details.digitalReleaseDate ?: latest.digitalReleaseDate,
                            director = details.director ?: latest.director,
                            updatedAt = System.currentTimeMillis()
                        )
                        filmDao.upsert(hydrated)
                        syncFilmToCloudDestinations(hydrated)
                    }
                    delay(180L)
                }
            }
        }

        AppLogger.info(
            LogSource.APP,
            "Відновлення бекапу: списків=$restoredLists, фільмів=$restoredMovies, пропущено=$skippedMovies"
        )
        BackupRestoreSummary(
            restoredLists = restoredLists,
            restoredMovies = restoredMovies,
            skippedMovies = skippedMovies
        )
    }

    private suspend fun resolveUkrainianOverview(details: TmdbDetailedItem): Pair<String, String?> {
        if (Formatters.hasUkrainianOverview(details.overviewUk)) {
            return details.overviewUk.trim() to details.overviewEn
        }
        val enText = details.overviewEn?.trim()?.takeIf { it.isNotBlank() }
        if (enText != null) {
            val geminiKey = effectiveGeminiKey()
            if (geminiKey.isNotBlank()) {
                val translated = geminiApi.translateOverviewToUkrainian(
                    title = details.titleUk,
                    englishOverview = enText,
                    apiKey = geminiKey
                ).getOrNull()
                if (Formatters.hasUkrainianOverview(translated)) {
                    return translated!!.trim() to enText
                }
            }
        }
        return "" to enText
    }

    suspend fun getOrFetchFilmForView(
        tmdbId: Int,
        mediaType: String,
        preselectedLists: List<String> = emptyList()
    ): Result<Pair<FilmEntity, Boolean>> =
        runCatching {
            val normalizedType = if (mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
            val id = "${normalizedType}_$tmdbId"
            val existing = filmDao.getById(id)
            if (existing != null && existing.isPersonal) {
                return@runCatching existing to true
            }

            val tmdbKey = effectiveTmdbKey()
            val omdbKey = effectiveOmdbKey()
            val details = tmdbApi.fetchDetails(tmdbId, normalizedType, tmdbKey)
            val imdbRating = omdbApi.fetchImdbRating(details.imdbId, omdbKey)
            val (ukOverview, enOverview) = resolveUkrainianOverview(details)
            val (cleanTitleUk, cleanCollectionName) = resolveCleanUkrainianTitle(details)
            val now = System.currentTimeMillis()
            val cleanedLists = preselectedLists.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val transient = FilmEntity(
                id = id,
                tmdbId = details.tmdbId,
                mediaType = details.mediaType,
                category = MediaCategory.resolve(details.mediaType, details.genreIds).key,
                titleUk = cleanTitleUk,
                originalTitle = details.originalTitle,
                overview = ukOverview,
                overviewEn = enOverview,
                posterUrl = details.posterUrl,
                year = details.year,
                imdbId = details.imdbId,
                imdbRating = imdbRating,
                tmdbRating = details.tmdbRating,
                genres = details.genres,
                genreIds = details.genreIds,
                countries = details.countries,
                runtimeMinutes = details.runtimeMinutes,
                seasonsCount = details.seasonsCount,
                trailerKey = details.trailerKey,
                isWatched = false,
                isRewatch = false,
                customLists = cleanedLists,
                addedBy = effectiveAddedBy(),
                addedByUid = firebaseManager.currentUid.orEmpty(),
                addedAt = now,
                updatedAt = now,
                isPersonal = true,
                collectionId = details.collectionId,
                collectionName = cleanCollectionName,
                theatricalReleaseDate = details.theatricalReleaseDate,
                digitalReleaseDate = details.digitalReleaseDate,
                director = details.director
            )
            transient to false
        }

    private suspend fun sharedDocIdByNameMap(): Map<String, String> =
        customListDao.getAllListsOnce()
            .filter { it.isShared }
            .associate { it.name to it.cloudDocId }

    private fun resolveEmailsForIdentifiers(identifiers: List<String>): List<String> {
        val users = firebaseManager.registeredUsers.value
        val byUid = users.associateBy { it.uid }
        val result = linkedSetOf<String>()
        identifiers.forEach { raw ->
            val clean = raw.trim()
            if (clean.isBlank()) return@forEach
            val matchedUser = byUid[clean] ?: users.firstOrNull { it.matchesIdentifier(clean) }
            if (matchedUser != null && matchedUser.normalizedEmail.isNotBlank()) {
                result.add(matchedUser.normalizedEmail)
            } else if (clean.contains("@")) {
                result.add(clean.lowercase())
            }
        }
        return result.toList()
    }

    private fun syncFilmToCloudDestinations(
        film: FilmEntity,
        previousLists: List<String> = emptyList()
    ): kotlinx.coroutines.Job {
        pendingCloudFilms[film.id] = film to previousLists
        cloudFlushJobs[film.id]?.cancel()
        val job = repoScope.launch {
            delay(cloudWriteDebounceMs)
            val entry = pendingCloudFilms.remove(film.id)
            if (cloudFlushJobs[film.id] === coroutineContext[kotlinx.coroutines.Job]) {
                cloudFlushJobs.remove(film.id)
            }
            if (entry != null) {
                val (latest, latestPrevious) = entry
                runCatching { pushCloudFilm(latest, latestPrevious) }
            }
        }
        cloudFlushJobs[film.id] = job
        return job
    }

    private suspend fun pushCloudFilm(film: FilmEntity, previousLists: List<String>) {
        val sharedDocIdByName = sharedDocIdByNameMap()

        if (film.isPersonal) {
            firebaseManager.pushPersonalFilm(film)
        }

        val newSharedLists = film.customLists.filter { sharedDocIdByName.containsKey(it) }
        val removedSharedLists = previousLists.filter { sharedDocIdByName.containsKey(it) && !film.customLists.contains(it) }

        newSharedLists.forEach { listName ->
            val docId = sharedDocIdByName[listName] ?: return@forEach
            firebaseManager.pushFilmToSharedList(docId, listName, film)
        }
        removedSharedLists.forEach { listName ->
            val docId = sharedDocIdByName[listName] ?: return@forEach
            recentlyRemovedSharedFilms["${docId}_${film.id}"] = System.currentTimeMillis()
            firebaseManager.deleteFilmFromSharedList(docId, film.id)
        }
    }

    suspend fun saveTransientFilm(
        film: FilmEntity,
        customLists: List<String> = film.customLists,
        inWatchlist: Boolean = film.inWatchlist
    ): FilmEntity {
        val cleanedLists = customLists.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        cleanedLists.forEach { ensureCustomListExists(it) }
        val now = System.currentTimeMillis()
        val toSave = film.copy(
            customLists = cleanedLists,
            inWatchlist = inWatchlist,
            addedBy = effectiveAddedBy(),
            addedByUid = firebaseManager.currentUid.orEmpty(),
            addedAt = now,
            updatedAt = now,
            isPersonal = true
        )
        syncMergeMutex.withLock {
            personalFilmsCache = personalFilmsCache + (toSave.id to toSave)
        }
        filmDao.upsert(toSave)
        syncFilmToCloudDestinations(toSave)
        if (!toSave.isWatched) {
            repoScope.launch { evaluateReleasesNow() }
        }
        return toSave
    }

    suspend fun translateFilmOverview(film: FilmEntity): Result<FilmEntity> = runCatching {
        val geminiKey = effectiveGeminiKey()
        require(hasAnyAiConfigured()) {
            "ШІ-провайдер не налаштовано. Адміністратор може додати ключ у Налаштуваннях → Джерела."
        }

        val englishSource = film.overviewEn?.takeIf { it.isNotBlank() }
            ?: film.overview.takeIf { it.isNotBlank() && !Formatters.hasUkrainianOverview(it) }
            ?: tmdbApi.fetchEnglishOverview(film.tmdbId, film.mediaType, effectiveTmdbKey())
            ?: throw IllegalStateException("Оригінальний опис для перекладу відсутній")

        val translated = geminiApi.translateOverviewToUkrainian(
            title = film.titleUk,
            englishOverview = englishSource,
            apiKey = geminiKey
        ).getOrThrow()

        val updated = film.copy(
            overview = translated,
            overviewEn = englishSource,
            updatedAt = System.currentTimeMillis()
        )
        if (filmDao.getById(film.id) != null) {
            filmDao.upsert(updated)
            syncFilmToCloudDestinations(updated)
        }
        updated
    }

    suspend fun addFilmFromTmdb(
        tmdbId: Int,
        mediaType: String,
        isWatched: Boolean = false,
        isRewatch: Boolean = false,
        isFavorite: Boolean = false,
        customLists: List<String> = emptyList(),
        inWatchlist: Boolean = customLists.isEmpty()
    ): Result<FilmEntity> = runCatching {
        val canonicalId = ua.kinoteka.app.util.SharedLibraryReuseHelper.resolveCanonicalId(
            mediaType = mediaType,
            tmdbId = tmdbId
        )
        val cleanedLists = customLists.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        cleanedLists.forEach { ensureCustomListExists(it) }
        val now = System.currentTimeMillis()
        val markWatched = isWatched || isRewatch

        // 1. Reuse existing personal entry by canonical ID (update user-scoped link/state only)
        val existingPersonal = personalFilmsCache[canonicalId]
            ?: filmDao.getById(canonicalId)?.takeIf { it.isPersonal }
        if (existingPersonal != null) {
            val updated = existingPersonal.copy(
                isWatched = existingPersonal.isWatched || markWatched,
                isRewatch = existingPersonal.isRewatch || isRewatch,
                isFavorite = existingPersonal.isFavorite || isFavorite,
                customLists = (existingPersonal.customLists + cleanedLists).distinct(),
                inWatchlist = if (markWatched) false else (existingPersonal.inWatchlist || inWatchlist),
                updatedAt = now
            )
            syncMergeMutex.withLock {
                personalFilmsCache = personalFilmsCache + (updated.id to updated)
            }
            filmDao.upsert(updated)
            syncFilmToCloudDestinations(updated)
            if (!updated.isWatched) {
                repoScope.launch { evaluateReleasesNow() }
            }
            return@runCatching updated
        }

        // 2. Reuse metadata from shared library cache when exact canonical ID already exists
        val existingShared = syncMergeMutex.withLock {
            sharedListFilmsCache.values.firstNotNullOfOrNull { it[canonicalId] }
        } ?: filmDao.getById(canonicalId)?.takeIf { !it.isPersonal }
        if (existingShared != null) {
            val linked = existingShared.copy(
                id = canonicalId,
                isWatched = markWatched,
                isRewatch = isRewatch,
                isFavorite = isFavorite,
                customLists = cleanedLists,
                inWatchlist = if (markWatched) false else inWatchlist,
                addedBy = effectiveAddedBy(),
                addedByUid = firebaseManager.currentUid.orEmpty(),
                addedAt = now,
                updatedAt = now,
                isPersonal = true
            )
            syncMergeMutex.withLock {
                personalFilmsCache = personalFilmsCache + (linked.id to linked)
            }
            filmDao.upsert(linked)
            syncFilmToCloudDestinations(linked)
            if (!linked.isWatched) {
                repoScope.launch { evaluateReleasesNow() }
            }
            return@runCatching linked
        }

        val tmdbKey = effectiveTmdbKey()
        val omdbKey = effectiveOmdbKey()
        val details = tmdbApi.fetchDetails(tmdbId, mediaType, tmdbKey)
        val imdbRating = omdbApi.fetchImdbRating(details.imdbId, omdbKey)
        val (ukOverview, enOverview) = resolveUkrainianOverview(details)
        val (cleanTitleUk, cleanCollectionName) = resolveCleanUkrainianTitle(details)

        val category = MediaCategory.resolve(details.mediaType, details.genreIds).key
        val entity = FilmEntity(
            id = "${details.mediaType}_${details.tmdbId}",
            tmdbId = details.tmdbId,
            mediaType = details.mediaType,
            category = category,
            titleUk = cleanTitleUk,
            originalTitle = details.originalTitle,
            overview = ukOverview,
            overviewEn = enOverview,
            posterUrl = details.posterUrl,
            year = details.year,
            imdbId = details.imdbId,
            imdbRating = imdbRating,
            tmdbRating = details.tmdbRating,
            genres = details.genres,
            genreIds = details.genreIds,
            countries = details.countries,
            runtimeMinutes = details.runtimeMinutes,
            seasonsCount = details.seasonsCount,
            trailerKey = details.trailerKey,
            isWatched = markWatched,
            isRewatch = isRewatch,
            isFavorite = isFavorite,
            customLists = cleanedLists,
            inWatchlist = if (markWatched) false else inWatchlist,
            addedBy = effectiveAddedBy(),
            addedByUid = firebaseManager.currentUid.orEmpty(),
            addedAt = now,
            updatedAt = now,
            isPersonal = true,
            collectionId = details.collectionId,
            collectionName = cleanCollectionName,
            theatricalReleaseDate = details.theatricalReleaseDate,
            digitalReleaseDate = details.digitalReleaseDate,
            director = details.director
        )

        syncMergeMutex.withLock {
            personalFilmsCache = personalFilmsCache + (entity.id to entity)
        }
        filmDao.upsert(entity)
        syncFilmToCloudDestinations(entity)
        if (!entity.isWatched) {
            repoScope.launch { evaluateReleasesNow() }
        }
        entity
    }

    suspend fun toggleWatched(film: FilmEntity): FilmEntity {
        val newWatched = !film.isWatched
        val myUid = firebaseManager.currentUid.orEmpty()
        val isShared = !film.isPersonal
        // Shared item: persist watched state on the shared doc for ALL participants,
        // and sync a personal copy into the current user's library without overwriting reactions.
        if (isShared) {
            val sharedUpdated = film.copy(
                isWatched = newWatched,
                isRewatch = if (newWatched) film.isRewatch else false,
                updatedAt = System.currentTimeMillis()
            )
            // Update shared collection item
            val sharedDocIdByName = sharedDocIdByNameMap()
            // push to all shared lists containing this film
            val listNames = film.customLists.filter { sharedDocIdByName.containsKey(it) }
            listNames.forEach { ln ->
                val docId = sharedDocIdByName[ln] ?: return@forEach
                firebaseManager.pushFilmToSharedList(docId, ln, sharedUpdated)
            }
            if (listNames.isEmpty()) {
                // fallback: try by name
            }
            // Personal copy sync (preserve existing reactions)
            val existingPersonal = personalFilmsCache[film.id]
            val personalUpdated = (existingPersonal ?: film.copy(isPersonal = true)).copy(
                isWatched = newWatched,
                isRewatch = if (newWatched) (existingPersonal?.isRewatch ?: false) else false,
                inWatchlist = false,
                isPersonal = true,
                addedBy = if (film.addedBy.isBlank()) effectiveAddedBy() else film.addedBy,
                addedByUid = if (film.addedByUid.isBlank()) myUid else film.addedByUid,
                addedAt = if (film.addedAt == 0L) System.currentTimeMillis() else film.addedAt,
                updatedAt = System.currentTimeMillis(),
                tasteRating = existingPersonal?.tasteRating,
                isFavorite = existingPersonal?.isFavorite ?: false
            )
            syncMergeMutex.withLock {
                personalFilmsCache = personalFilmsCache + (personalUpdated.id to personalUpdated)
            }
            filmDao.upsert(personalUpdated)
            firebaseManager.pushPersonalFilm(personalUpdated)
            return sharedUpdated
        }
        val isOriginalOwner = film.isPersonal && (film.addedByUid.isBlank() || film.addedByUid == myUid)
        val updated = film.copy(
            isWatched = newWatched,
            isRewatch = if (newWatched) film.isRewatch else false,
            inWatchlist = false,
            isPersonal = true,
            addedBy = if (!film.isPersonal || film.addedBy.isBlank()) effectiveAddedBy() else film.addedBy,
            addedByUid = if (!film.isPersonal || film.addedByUid.isBlank()) myUid else film.addedByUid,
            addedAt = if (!film.isPersonal && film.addedAt == 0L) System.currentTimeMillis() else film.addedAt,
            updatedAt = System.currentTimeMillis()
        )
        syncMergeMutex.withLock {
            personalFilmsCache = personalFilmsCache + (updated.id to updated)
        }
        filmDao.upsert(updated)
        if (isOriginalOwner) {
            syncFilmToCloudDestinations(updated)
        } else {
            firebaseManager.pushPersonalFilm(updated)
        }
        return updated
    }

    suspend fun toggleFavorite(film: FilmEntity): FilmEntity {
        // Strict per-user isolation: reactions on shared items never touch the shared doc.
        if (!film.isPersonal) {
            val existing = personalFilmsCache[film.id]
            val base = existing ?: film.copy(isPersonal = true, isWatched = film.isWatched, tasteRating = null, isRewatch = false)
            val updated = base.copy(isFavorite = !base.isFavorite, updatedAt = System.currentTimeMillis())
            syncMergeMutex.withLock { personalFilmsCache = personalFilmsCache + (updated.id to updated) }
            filmDao.upsert(updated)
            firebaseManager.pushPersonalFilm(updated)
            return updated
        }
        val updated = film.copy(
            isFavorite = !film.isFavorite,
            updatedAt = System.currentTimeMillis()
        )
        if (updated.isPersonal) {
            syncMergeMutex.withLock {
                personalFilmsCache = personalFilmsCache + (updated.id to updated)
            }
        }
        filmDao.upsert(updated)
        syncFilmToCloudDestinations(updated)
        return updated
    }

    suspend fun setFilmTasteRating(filmId: String, rating: Int?): FilmEntity? {
        tasteEvalCache.remove(filmId)
        val film = filmDao.getById(filmId) ?: return null
        return setFilmTasteRating(film, rating)
    }

    suspend fun setFilmTasteRating(film: FilmEntity, rating: Int?): FilmEntity {
        // Strict per-user isolation for shared items.
        if (!film.isPersonal) {
            val existing = personalFilmsCache[film.id]
            val base = existing ?: film.copy(isPersonal = true, isWatched = film.isWatched, isRewatch = false)
            val updated = base.copy(tasteRating = rating, updatedAt = System.currentTimeMillis())
            syncMergeMutex.withLock { personalFilmsCache = personalFilmsCache + (updated.id to updated) }
            filmDao.upsert(updated)
            firebaseManager.pushPersonalFilm(updated)
            return updated
        }
        tasteEvalCache.remove(film.id)
        val updated = film.copy(
            tasteRating = rating,
            updatedAt = System.currentTimeMillis()
        )
        if (updated.isPersonal) {
            syncMergeMutex.withLock {
                personalFilmsCache = personalFilmsCache + (updated.id to updated)
            }
        }
        filmDao.upsert(updated)
        syncFilmToCloudDestinations(updated)
        return updated
    }

    suspend fun setFilmsWatchedBatch(films: List<FilmEntity>, watched: Boolean) {
        if (films.isEmpty()) return
        val now = System.currentTimeMillis()
        val myUid = firebaseManager.currentUid.orEmpty()
        val updatedList = films.map { film ->
            film.copy(
                isWatched = watched,
                isRewatch = if (watched) film.isRewatch else false,
                inWatchlist = false,
                isPersonal = true,
                addedBy = if (!film.isPersonal || film.addedBy.isBlank()) effectiveAddedBy() else film.addedBy,
                addedByUid = if (!film.isPersonal || film.addedByUid.isBlank()) myUid else film.addedByUid,
                addedAt = if (!film.isPersonal && film.addedAt == 0L) now else film.addedAt,
                updatedAt = now
            )
        }
        val sharedDocIdByName = sharedDocIdByNameMap()
        syncMergeMutex.withLock {
            personalFilmsCache = personalFilmsCache + updatedList.associateBy { it.id }
        }
        filmDao.upsertAll(updatedList)
        val originalOwnerFilms = updatedList.filter { it.addedByUid.isBlank() || it.addedByUid == myUid }
        val otherFilms = updatedList.filter { it.addedByUid.isNotBlank() && it.addedByUid != myUid }
        if (originalOwnerFilms.isNotEmpty()) {
            firebaseManager.pushFilmsBatch(originalOwnerFilms, sharedDocIdByName)
        }
        if (otherFilms.isNotEmpty()) {
            otherFilms.forEach { firebaseManager.pushPersonalFilm(it) }
        }
    }

    suspend fun addFilmsToListBatch(films: List<FilmEntity>, listName: String) {
        val trimmed = listName.trim()
        if (films.isEmpty() || trimmed.isBlank()) return
        ensureCustomListExists(trimmed)
        val now = System.currentTimeMillis()
        val myUid = firebaseManager.currentUid.orEmpty()
        val updatedList = films.map { film ->
            val merged = (film.customLists + trimmed).distinct()
            film.copy(
                customLists = merged,
                inWatchlist = false,
                isPersonal = true,
                addedBy = if (!film.isPersonal || film.addedBy.isBlank()) effectiveAddedBy() else film.addedBy,
                addedByUid = if (!film.isPersonal || film.addedByUid.isBlank()) myUid else film.addedByUid,
                addedAt = if (!film.isPersonal && film.addedAt == 0L) now else film.addedAt,
                updatedAt = now
            )
        }
        val sharedDocIdByName = sharedDocIdByNameMap()
        syncMergeMutex.withLock {
            personalFilmsCache = personalFilmsCache + updatedList.associateBy { it.id }
        }
        filmDao.upsertAll(updatedList)
        val originalOwnerFilms = updatedList.filter { it.addedByUid.isBlank() || it.addedByUid == myUid }
        val otherFilms = updatedList.filter { it.addedByUid.isNotBlank() && it.addedByUid != myUid }
        if (originalOwnerFilms.isNotEmpty()) {
            firebaseManager.pushFilmsBatch(originalOwnerFilms, sharedDocIdByName)
        }
        if (otherFilms.isNotEmpty()) {
            otherFilms.forEach { firebaseManager.pushPersonalFilm(it) }
        }
    }

    suspend fun restoreFilm(film: FilmEntity) {
        if (film.isPersonal) {
            syncMergeMutex.withLock {
                personalFilmsCache = personalFilmsCache + (film.id to film)
            }
        }
        filmDao.upsert(film)
        syncFilmToCloudDestinations(film)
    }

    suspend fun restoreFilms(films: List<FilmEntity>) {
        if (films.isEmpty()) return
        val sharedDocIdByName = sharedDocIdByNameMap()
        syncMergeMutex.withLock {
            val personalRestores = films.filter { it.isPersonal }.associateBy { it.id }
            if (personalRestores.isNotEmpty()) {
                personalFilmsCache = personalFilmsCache + personalRestores
            }
        }
        filmDao.upsertAll(films)
        firebaseManager.pushFilmsBatch(films, sharedDocIdByName)
    }

    suspend fun toggleRewatch(film: FilmEntity): FilmEntity {
        if (!film.isWatched) return film
        // Strict per-user isolation for shared items.
        if (!film.isPersonal) {
            val existing = personalFilmsCache[film.id]
            val base = existing ?: film.copy(isPersonal = true, isWatched = film.isWatched, tasteRating = null, isFavorite = false)
            val updated = base.copy(isRewatch = !base.isRewatch, updatedAt = System.currentTimeMillis())
            syncMergeMutex.withLock { personalFilmsCache = personalFilmsCache + (updated.id to updated) }
            filmDao.upsert(updated)
            firebaseManager.pushPersonalFilm(updated)
            return updated
        }
        val updated = film.copy(
            isRewatch = !film.isRewatch,
            updatedAt = System.currentTimeMillis()
        )
        filmDao.upsert(updated)
        syncFilmToCloudDestinations(updated)
        return updated
    }

    suspend fun updateFilmLists(
        film: FilmEntity,
        newLists: List<String>,
        inWatchlist: Boolean = false
    ): FilmEntity {
        val cleaned = newLists.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        cleaned.forEach { ensureCustomListExists(it) }
        val myUid = firebaseManager.currentUid.orEmpty()
        val isOriginalOwner = film.isPersonal && (film.addedByUid.isBlank() || film.addedByUid == myUid)
        val updated = film.copy(
            customLists = cleaned,
            inWatchlist = false,
            isPersonal = true,
            addedBy = if (!film.isPersonal || film.addedBy.isBlank()) effectiveAddedBy() else film.addedBy,
            addedByUid = if (!film.isPersonal || film.addedByUid.isBlank()) myUid else film.addedByUid,
            addedAt = if (!film.isPersonal && film.addedAt == 0L) System.currentTimeMillis() else film.addedAt,
            updatedAt = System.currentTimeMillis()
        )
        val previousLists = film.customLists
        syncMergeMutex.withLock {
            personalFilmsCache = personalFilmsCache + (updated.id to updated)
        }
        filmDao.upsert(updated)
        try {
            if (isOriginalOwner) {
                pushCloudFilm(updated, previousLists = previousLists)
            } else {
                firebaseManager.pushPersonalFilm(updated)
            }
        } catch (e: Exception) {
            filmDao.upsert(film)
            throw e
        }
        return updated
    }

    suspend fun deleteFilm(film: FilmEntity) {
        deleteFilms(listOf(film))
    }

    suspend fun deleteFilms(films: List<FilmEntity>) {
        if (films.isEmpty()) return
        val sharedDocIdByName = sharedDocIdByNameMap()
        val allIds = films.map { it.id }
        val previousFilms = films.map { film -> filmDao.getById(film.id) ?: film }

        syncMergeMutex.withLock {
            val idsToRemove = films.filter { it.isPersonal }.map { it.id }.toSet()
            if (idsToRemove.isNotEmpty()) {
                personalFilmsCache = personalFilmsCache - idsToRemove
            }
        }
        // Single atomic Room delete + single Firestore WriteBatch (zero counter flicker or incremental re-layouts)
        allIds.chunked(500).forEach { chunk ->
            filmDao.deleteByIds(chunk)
        }
        try {
            films.forEach { film ->
                val removedSharedLists = film.customLists.filter { sharedDocIdByName.containsKey(it) }
                removedSharedLists.forEach { listName ->
                    val docId = sharedDocIdByName[listName] ?: return@forEach
                    recentlyRemovedSharedFilms["${docId}_${film.id}"] = System.currentTimeMillis()
                }
            }
            firebaseManager.deleteFilmsBatch(films, sharedDocIdByName)
        } catch (e: Exception) {
            previousFilms.forEach { filmDao.upsert(it) }
            syncMergeMutex.withLock {
                previousFilms.filter { it.isPersonal }.forEach {
                    personalFilmsCache = personalFilmsCache + (it.id to it)
                }
            }
            rebuildMergedRoomState()
            throw e
        }
    }

    suspend fun resolveTrailerKey(film: FilmEntity): String? {
        if (!film.trailerKey.isNullOrBlank()) return film.trailerKey
        val tmdbKey = effectiveTmdbKey()
        if (tmdbKey.isBlank()) return null
        val fetched = tmdbApi.fetchTrailerKey(film.tmdbId, film.mediaType, tmdbKey)
        if (!fetched.isNullOrBlank() && filmDao.getById(film.id) != null) {
            val updated = film.copy(trailerKey = fetched, updatedAt = System.currentTimeMillis())
            filmDao.upsert(updated)
            syncFilmToCloudDestinations(updated)
        }
        return fetched
    }

    suspend fun ensureCustomListExists(
        name: String,
        isShared: Boolean = false,
        sharedWithUids: List<String> = emptyList()
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val existing = customListDao.getAllListsOnce()
        val match = existing.find { it.name.equals(trimmed, ignoreCase = false) }
        val uid = firebaseManager.currentUid.orEmpty()
        val ownerEmail = firebaseManager.currentEmailNormalized.orEmpty()
        val effectiveShared = isShared && firebaseManager.isSignedIn
        val resolvedEmails = if (effectiveShared) resolveEmailsForIdentifiers(sharedWithUids) else emptyList()
        val cleanUids = if (effectiveShared) sharedWithUids.map { it.trim() }.filter { it.isNotBlank() }.distinct() else emptyList()

        if (match == null) {
            val stableListId = if (effectiveShared) UUID.randomUUID().toString() else ""
            val newEntity = CustomListEntity(
                name = trimmed,
                sortOrder = existing.size,
                createdAt = System.currentTimeMillis(),
                isShared = effectiveShared,
                ownerUid = uid,
                sharedWithUids = cleanUids,
                listId = stableListId,
                ownerEmail = if (effectiveShared) ownerEmail else "",
                sharedWithEmails = resolvedEmails
            )
            syncMergeMutex.withLock {
                if (newEntity.isShared) {
                    sharedListsCache = sharedListsCache + (newEntity.cloudDocId to newEntity)
                } else {
                    personalListsCache = personalListsCache + (newEntity.name to newEntity)
                }
                customListDao.insertIgnore(newEntity)
            }
            if (newEntity.isShared) {
                firebaseManager.pushSharedList(newEntity)
                val existingTaggedFilms = filmDao.getAllFilmsOnce().filter { it.customLists.contains(trimmed) }
                existingTaggedFilms.forEach { film ->
                    firebaseManager.pushFilmToSharedList(newEntity.cloudDocId, trimmed, film)
                }
            } else {
                firebaseManager.pushPersonalList(newEntity)
            }
            val prefs = preferencesRepository.getPreferencesOnce()
            if (!prefs.tabOrder.contains(trimmed)) {
                preferencesRepository.setTabOrder(prefs.tabOrder + trimmed)
            }
        } else if (effectiveShared) {
            val stableListId = match.listId.ifBlank { UUID.randomUUID().toString() }
            val updated = match.copy(
                isShared = true,
                ownerUid = match.ownerUid.ifBlank { uid },
                sharedWithUids = cleanUids,
                listId = stableListId,
                ownerEmail = match.ownerEmail.ifBlank { ownerEmail },
                sharedWithEmails = resolvedEmails
            )
            val affectedFilms = filmDao.getAllFilmsOnce().filter { it.customLists.contains(trimmed) }
            syncMergeMutex.withLock {
                personalListsCache = personalListsCache - trimmed
                sharedListsCache = sharedListsCache + (updated.cloudDocId to updated)
                sharedListFilmsCache[updated.cloudDocId] = affectedFilms.associateBy { it.id }
                customListDao.upsert(updated)
            }
            firebaseManager.pushSharedList(updated)
            affectedFilms.forEach { film ->
                firebaseManager.pushFilmToSharedList(updated.cloudDocId, trimmed, film)
            }
        }
    }

    suspend fun updateCustomListSharing(
        name: String,
        isShared: Boolean,
        sharedWithUids: List<String>
    ) {
        val existing = customListDao.getAllListsOnce().find { it.name == name } ?: return
        val effectiveShared = isShared && firebaseManager.isSignedIn
        val oldDocId = existing.cloudDocId
        val stableListId = if (effectiveShared) existing.listId.ifBlank { UUID.randomUUID().toString() } else ""
        val ownerEmail = existing.ownerEmail.ifBlank { firebaseManager.currentEmailNormalized.orEmpty() }
        val cleanUids = if (effectiveShared) sharedWithUids.map { it.trim() }.filter { it.isNotBlank() }.distinct() else emptyList()
        val resolvedEmails = if (effectiveShared) resolveEmailsForIdentifiers(cleanUids) else emptyList()

        val updated = existing.copy(
            isShared = effectiveShared,
            ownerUid = existing.ownerUid.ifBlank { firebaseManager.currentUid.orEmpty() },
            sharedWithUids = cleanUids,
            listId = stableListId,
            ownerEmail = if (effectiveShared) ownerEmail else "",
            sharedWithEmails = resolvedEmails
        )
        val affectedFilms = filmDao.getAllFilmsOnce().filter { it.customLists.contains(name) }

        // Guard against stale Firestore tab-order / list snapshots bouncing the tab bar
        lastLocalTabOrderSaveAtMs = System.currentTimeMillis()
        syncMergeMutex.withLock {
            if (effectiveShared) {
                personalListsCache = personalListsCache - name
                if (oldDocId != updated.cloudDocId) {
                    sharedListsCache = sharedListsCache - oldDocId
                    sharedListFilmsCache.remove(oldDocId)
                }
                sharedListsCache = sharedListsCache + (updated.cloudDocId to updated)
                sharedListFilmsCache[updated.cloudDocId] = affectedFilms.associateBy { it.id }
            } else {
                sharedListsCache = sharedListsCache - oldDocId
                sharedListFilmsCache.remove(oldDocId)
                personalListsCache = personalListsCache + (name to updated)
            }
            customListDao.upsert(updated)
        }

        if (effectiveShared) {
            // Write canonical shared doc + films first so live listeners never see a missing list gap
            firebaseManager.pushSharedList(updated)
            affectedFilms.forEach { film ->
                firebaseManager.pushFilmToSharedList(updated.cloudDocId, name, film)
            }
            if (existing.isShared && oldDocId != updated.cloudDocId) {
                firebaseManager.deleteSharedList(oldDocId)
            }
            firebaseManager.deletePersonalList(name)
        } else {
            firebaseManager.pushPersonalList(updated)
            firebaseManager.deleteSharedList(oldDocId)
        }
    }

    suspend fun forceSyncSharedLists(): Result<String> = runOnAppScope {
        if (!firebaseManager.isSignedIn) {
            return@runOnAppScope Result.failure(IllegalStateException("Необхідно увійти в акаунт для синхронізації"))
        }
        val uid = firebaseManager.currentUid.orEmpty()
        val ownerEmail = firebaseManager.currentEmailNormalized.orEmpty()

        // 1. Re-push all locally owned shared lists (ensuring canonical listId & normalized sharedWithEmails) + their films
        val allLists = customListDao.getAllListsOnce()
        val allFilmsList = filmDao.getAllFilmsOnce()
        val ownedShared = allLists.filter {
            it.isShared && (it.ownerUid.isBlank() || it.ownerUid == uid)
        }
        ownedShared.forEach { list ->
            val oldDocId = list.cloudDocId
            val ensuredId = list.listId.ifBlank { UUID.randomUUID().toString() }
            val resolvedEmails = (list.sharedWithEmails + resolveEmailsForIdentifiers(list.sharedWithUids))
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .distinct()
            val normalized = list.copy(
                ownerUid = list.ownerUid.ifBlank { uid },
                ownerEmail = list.ownerEmail.ifBlank { ownerEmail },
                listId = ensuredId,
                sharedWithEmails = resolvedEmails
            )
            customListDao.upsert(normalized)
            firebaseManager.pushSharedList(normalized)
            val filmsInList = allFilmsList.filter { it.customLists.contains(normalized.name) }
            filmsInList.forEach { film ->
                firebaseManager.pushFilmToSharedList(normalized.cloudDocId, normalized.name, film)
            }
            if (oldDocId != normalized.cloudDocId && oldDocId == list.name) {
                firebaseManager.deleteSharedList(oldDocId)
            }
        }

        // 2. Pull fresh server snapshots across all 3 targeted shared queries + subcollections
        val fetchRes = firebaseManager.forceFetchSharedListsNow()
        fetchRes.map { (remoteLists, remoteFilmsByDocId) ->
            syncMergeMutex.withLock {
                sharedListsCache = remoteLists.associateBy { it.cloudDocId }
                sharedListFilmsCache.clear()
                remoteFilmsByDocId.forEach { (docId, films) ->
                    sharedListFilmsCache[docId] = films.associateBy { it.id }
                }
            }
            rebuildMergedRoomState()
            val stats = firebaseManager.sharedSyncStats.value
            "Синхронізовано спільні списки (вихідних: ${stats.outgoingCount}, вхідних: ${stats.incomingCount})"
        }
    }

    suspend fun resetWatchedInList(listName: String): Int {
        val allFilmsList = filmDao.getAllFilmsOnce()
        val targets = allFilmsList.filter { it.customLists.contains(listName) && it.isWatched }
        val now = System.currentTimeMillis()
        targets.forEach { film ->
            val updated = film.copy(
                isWatched = false,
                isRewatch = false,
                updatedAt = now
            )
            filmDao.upsert(updated)
            syncFilmToCloudDestinations(updated)
        }
        return targets.size
    }

    suspend fun renameCustomList(
        oldName: String,
        newName: String,
        onLocalRenamed: () -> Unit = {}
    ): Result<Unit> = runCatching {
        val trimmedNew = newName.trim()
        require(trimmedNew.isNotEmpty()) { "Назва списку не може бути порожньою" }
        if (oldName == trimmedNew) return@runCatching

        val lists = customListDao.getAllListsOnce()
        require(lists.none { it.name != oldName && it.name.equals(trimmedNew, ignoreCase = true) }) {
            "Список з такою назвою вже існує"
        }

        val oldEntity = lists.find { it.name == oldName }
        val wasShared = oldEntity?.isShared ?: false
        val oldDocId = oldEntity?.cloudDocId.orEmpty().ifBlank { oldName }
        val hasCanonicalId = wasShared && !oldEntity?.listId.isNullOrBlank() && oldEntity?.listId != oldName
        val targetDocId = when {
            !wasShared -> ""
            hasCanonicalId -> oldEntity!!.listId
            else -> UUID.randomUUID().toString()
        }
        val cleanUids = if (wasShared) oldEntity?.sharedWithUids.orEmpty().distinct() else emptyList()
        val cleanEmails = if (wasShared) {
            (oldEntity?.sharedWithEmails.orEmpty() + resolveEmailsForIdentifiers(cleanUids))
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .distinct()
        } else {
            emptyList()
        }
        val renamedEntity = CustomListEntity(
            name = trimmedNew,
            sortOrder = oldEntity?.sortOrder ?: lists.size,
            createdAt = oldEntity?.createdAt ?: System.currentTimeMillis(),
            isShared = wasShared,
            ownerUid = oldEntity?.ownerUid.orEmpty().ifBlank { firebaseManager.currentUid.orEmpty() },
            sharedWithUids = cleanUids,
            listId = targetDocId,
            ownerEmail = if (wasShared) oldEntity?.ownerEmail.orEmpty().ifBlank { firebaseManager.currentEmailNormalized.orEmpty() } else "",
            sharedWithEmails = cleanEmails
        )

        val now = System.currentTimeMillis()
        // Optimistic-lock guard so stale Firestore snapshots do not bounce or reorder tabs during rename
        lastLocalTabOrderSaveAtMs = now

        val updatedFilms: List<FilmEntity>
        syncMergeMutex.withLock {
            val allFilmsList = filmDao.getAllFilmsOnce()
            val affected = allFilmsList.filter { it.customLists.contains(oldName) }
            updatedFilms = affected.map { film ->
                val updatedLists = film.customLists.map { if (it == oldName) trimmedNew else it }.distinct()
                film.copy(customLists = updatedLists, updatedAt = now)
            }

            // Update in-memory sync caches atomically before touching Room or Firestore
            if (wasShared) {
                if (oldDocId != targetDocId) {
                    sharedListsCache = (sharedListsCache - oldDocId) + (targetDocId to renamedEntity)
                } else {
                    sharedListsCache = sharedListsCache + (targetDocId to renamedEntity)
                }
                val movedSharedFilms = if (oldDocId != targetDocId) {
                    sharedListFilmsCache.remove(oldDocId).orEmpty()
                } else {
                    sharedListFilmsCache[targetDocId].orEmpty()
                }
                val updatedSharedMap = (movedSharedFilms + updatedFilms.associateBy { it.id }).mapValues { (_, f) ->
                    val mappedLists = f.customLists.map { if (it == oldName) trimmedNew else it }.distinct()
                    f.copy(customLists = mappedLists, updatedAt = now)
                }
                sharedListFilmsCache[targetDocId] = updatedSharedMap
            } else {
                personalListsCache = (personalListsCache - oldName) + (trimmedNew to renamedEntity)
            }

            val personalUpdates = updatedFilms.filter { it.isPersonal }.associateBy { it.id }
            if (personalUpdates.isNotEmpty()) {
                personalFilmsCache = personalFilmsCache + personalUpdates
            }

            // Atomic Room update: upsert renamed list & updated films BEFORE removing old key
            customListDao.upsert(renamedEntity)
            if (updatedFilms.isNotEmpty()) {
                filmDao.upsertAll(updatedFilms)
            }
            onLocalRenamed()
            if (oldName != trimmedNew) {
                customListDao.deleteByName(oldName)
            }
        }

        // Preserve exact tab position in tabOrder and mainTabId status
        val prefs = preferencesRepository.getPreferencesOnce()
        val updatedOrder = if (prefs.tabOrder.contains(oldName)) {
            prefs.tabOrder.map { if (it == oldName) trimmedNew else it }.distinct()
        } else {
            prefs.tabOrder
        }
        preferencesRepository.setTabOrder(updatedOrder)
        if (prefs.mainTabId == oldName) {
            preferencesRepository.setMainTabId(trimmedNew)
        }
        if (firebaseManager.isSignedIn) {
            firebaseManager.pushUserTabOrder(updatedOrder)
        }

        // Cloud sync: update canonical shared_lists/{listId} IN PLACE so recipients see title update without duplicate tabs
        if (wasShared) {
            firebaseManager.pushSharedList(renamedEntity)
            updatedFilms.forEach { film ->
                firebaseManager.pushFilmToSharedList(targetDocId, trimmedNew, film)
                if (film.isPersonal) {
                    firebaseManager.pushPersonalFilm(film)
                }
            }
            if (!hasCanonicalId && oldDocId != targetDocId) {
                firebaseManager.deleteSharedList(oldDocId)
            }
        } else {
            firebaseManager.pushPersonalList(renamedEntity)
            updatedFilms.forEach { film ->
                if (film.isPersonal) {
                    firebaseManager.pushPersonalFilm(film)
                }
            }
            if (oldName != trimmedNew) {
                firebaseManager.deletePersonalList(oldName)
            }
        }
    }

    suspend fun deleteCustomList(name: String) {
        val existing = customListDao.getAllListsOnce().find { it.name == name }
        val docId = existing?.cloudDocId ?: name
        syncMergeMutex.withLock {
            if (existing?.isShared == true) {
                sharedListsCache = sharedListsCache - docId
                sharedListFilmsCache.remove(docId)
            } else {
                personalListsCache = personalListsCache - name
            }
            customListDao.deleteByName(name)
        }
        if (existing?.isShared == true) {
            firebaseManager.deleteSharedList(docId)
        } else {
            firebaseManager.deletePersonalList(name)
        }
        val allFilmsList = filmDao.getAllFilmsOnce()
        allFilmsList.filter { it.customLists.contains(name) }.forEach { film ->
            val updatedLists = film.customLists.filter { it != name }
            val updated = film.copy(
                customLists = updatedLists,
                updatedAt = System.currentTimeMillis()
            )
            if (!updated.isPersonal && updatedLists.isEmpty()) {
                filmDao.deleteById(updated.id)
            } else {
                filmDao.upsert(updated)
                if (updated.isPersonal) {
                    firebaseManager.pushPersonalFilm(updated)
                }
            }
        }
        val prefs = preferencesRepository.getPreferencesOnce()
        preferencesRepository.setTabOrder(prefs.tabOrder.filter { it != name })
    }

    suspend fun testGeminiConnection(): Result<String> {
        return geminiApi.testConnection(effectiveGeminiKey())
    }

    private val cachedDirectStreamUrls = ConcurrentHashMap<String, String>()

    suspend fun searchStreamingLinks(
        titleUk: String,
        originalTitle: String?,
        year: Int?
    ): List<StreamingSearchResult> {
        val results = whereToWatchService.searchAll(titleUk, originalTitle, year)
        val firstDirect = results.firstOrNull { it.isDirectLink }?.url
        if (!firstDirect.isNullOrBlank()) {
            val cacheKey = "${titleUk.trim().lowercase()}_${year ?: 0}"
            cachedDirectStreamUrls[cacheKey] = firstDirect
        }
        return results
    }

    suspend fun pairTvDevice(code: String): Result<String> = runOnAppScope {
        val res = firebaseManager.resolveTvPairingCode(code)
        res.onSuccess { deviceId ->
            preferencesRepository.setPairedTvDeviceId(deviceId)
        }
        res
    }

    suspend fun unpairTvDevice() {
        preferencesRepository.setPairedTvDeviceId("")
    }

    suspend fun sendFilmToTv(
        film: FilmEntity,
        directUrl: String? = null,
        providerName: String? = null
    ): Result<Unit> = runOnAppScope {
        val prefs = preferencesRepository.getPreferencesOnce()
        if (!prefs.isTvSyncEnabled || prefs.pairedTvDeviceId.isBlank()) {
            return@runOnAppScope Result.failure(IllegalStateException("Телевізор не підключено"))
        }
        val cleanUrl = directUrl?.trim()?.takeIf { it.isNotBlank() }
        firebaseManager.sendTvLaunchCommand(
            tvDeviceId = prefs.pairedTvDeviceId,
            title = film.titleUk,
            originalTitle = film.originalTitle,
            year = film.year,
            mediaType = film.mediaType,
            directUrl = cleanUrl,
            providerName = providerName
        )
    }

    fun observeTvDiagnosticLogs(tvDeviceId: String) =
        firebaseManager.observeTvDiagnosticLogs(tvDeviceId)

    suspend fun fetchTvDiagnosticLogsOnce(tvDeviceId: String) =
        firebaseManager.fetchTvDiagnosticLogsOnce(tvDeviceId)

    suspend fun clearTvDiagnosticLogs(tvDeviceId: String) =
        firebaseManager.clearTvDiagnosticLogs(tvDeviceId)

    suspend fun checkForOtaUpdate(): Result<OtaReleaseInfo?> =
        OtaUpdateManager.checkForUpdate(httpClient)

    suspend fun downloadOtaApk(
        release: OtaReleaseInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = OtaUpdateManager.downloadApk(appContext, httpClient, release, onProgress)

    /**
     * Gemini List Assistant — Mode 1 (Наповнити список):
     * Generates structured movie/series candidates from a natural-language request, searches TMDB/OMDb,
     * saves full metadata to library, and assigns each item to [targetFolder] (if non-null).
     */
    suspend fun fillListWithGemini(
        userPrompt: String,
        targetFolder: String?,
        onProgress: (current: Int, total: Int, statusText: String) -> Unit
    ): Result<GeminiFillSummary> = runCatching {
        val geminiKey = effectiveGeminiKey()
        val tmdbKey = effectiveTmdbKey()
        require(hasAnyAiConfigured()) {
            "ШІ-провайдер не налаштовано. Адміністратор може додати ключ у Налаштуваннях → Джерела."
        }
        require(tmdbKey.isNotBlank()) {
            "API-ключ пошуку не задано. Адміністратор може додати його в Налаштуваннях → Джерела."
        }

        val cleanedFolder = targetFolder?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanedFolder != null) {
            ensureCustomListExists(cleanedFolder)
        }

        onProgress(0, 0, "Підбір стрічок...")
        val suggestions = geminiApi.generateListSuggestions(userPrompt, cleanedFolder, geminiKey).getOrThrow()
        if (suggestions.isEmpty()) {
            throw IllegalStateException("Не знайдено жодного фільму чи серіалу за цим запитом")
        }

        val existingById = filmDao.getAllFilmsOnce().associateBy { it.id }.toMutableMap()
        val addedTitles = mutableListOf<String>()
        val updatedExistingTitles = mutableListOf<String>()
        val notFoundTitles = mutableListOf<String>()

        suggestions.forEachIndexed { index, suggestion ->
            val label = if (suggestion.year != null) "${suggestion.title} (${suggestion.year})" else suggestion.title
            onProgress(index + 1, suggestions.size, "Пошук і додавання: $label")

            val matches = runCatching {
                if (suggestion.type != null) {
                    val typed = tmdbApi.searchTyped(suggestion.title, suggestion.type, suggestion.year, tmdbKey)
                    typed.ifEmpty { tmdbApi.searchMulti(suggestion.title, tmdbKey) }
                } else {
                    tmdbApi.searchMulti(suggestion.title, tmdbKey)
                }
            }.getOrDefault(emptyList())

            val best = if (suggestion.year != null) {
                matches.firstOrNull { it.year == suggestion.year } ?: matches.firstOrNull()
            } else {
                matches.firstOrNull()
            }

            if (best == null) {
                notFoundTitles.add(label)
            } else {
                val existing = existingById[best.compositeId]
                if (existing != null && existing.isPersonal) {
                    if (cleanedFolder != null && !existing.customLists.contains(cleanedFolder)) {
                        val updated = updateFilmLists(existing, existing.customLists + cleanedFolder)
                        existingById[updated.id] = updated
                        updatedExistingTitles.add(updated.titleUk)
                    } else {
                        updatedExistingTitles.add(existing.titleUk)
                    }
                } else {
                    val addRes = addFilmFromTmdb(
                        tmdbId = best.tmdbId,
                        mediaType = best.mediaType,
                        isWatched = false,
                        isRewatch = false,
                        customLists = listOfNotNull(cleanedFolder)
                    )
                    addRes.fold(
                        onSuccess = { added ->
                            existingById[added.id] = added
                            addedTitles.add(added.titleUk)
                        },
                        onFailure = {
                            notFoundTitles.add(label)
                        }
                    )
                }
            }
            if (index < suggestions.lastIndex) {
                delay(140L)
            }
        }

        GeminiFillSummary(
            addedTitles = addedTitles,
            updatedExistingTitles = updatedExistingTitles,
            notFoundTitles = notFoundTitles
        )
    }

    /**
     * Gemini List Assistant — Mode 2 (Автосортування по вкладках):
     * Requests a structured mapping `filmId -> List<tabName>` from Gemini.
     */
    suspend fun suggestAutoSortWithGemini(
        tabNames: List<String>,
        films: List<FilmEntity>
    ): Result<Map<String, List<String>>> {
        return geminiApi.suggestAutoSortMapping(tabNames, films, effectiveGeminiKey())
    }

    /**
     * Applies user-confirmed auto-sort assignments (`filmId -> List<newTabNames>`).
     */
    suspend fun applyAutoSortAssignments(assignments: Map<String, List<String>>): Int {
        var updatedCount = 0
        assignments.forEach { (filmId, tabsToAdd) ->
            if (tabsToAdd.isEmpty()) return@forEach
            val film = filmDao.getById(filmId) ?: return@forEach
            val merged = (film.customLists + tabsToAdd).distinct()
            if (merged != film.customLists) {
                updateFilmLists(film, merged)
                updatedCount++
            }
        }
        return updatedCount
    }

    /**
     * Unified Gemini AI Recommendations: returns `{ fromLibrary, fromImdb }` using `gemini-3.5-flash-lite`
     * (zero `google_search` grounding -> no HTTP 429 grounding errors), resolves `fromImdb` in parallel
     * via TMDB and excludes items already saved in the user's personal library.
     */
    suspend fun getUnifiedGeminiRecommendations(
        userPrompt: String,
        films: List<FilmEntity>
    ): Result<UnifiedRecommendationsResolved> = runCatching {
        val temporalContext = RecommendationChipProvider.buildTemporalContext()
        val raw = geminiApi.generateUnifiedRecommendations(
            userPrompt = userPrompt,
            films = films,
            temporalContext = temporalContext,
            apiKey = effectiveGeminiKey()
        ).getOrThrow()

        val personalFilms = films.filter { it.isPersonal }
        val libCompositeIds = personalFilms.map { it.id }.toSet()
        val libTmdbTyped = personalFilms.map { "${it.mediaType.lowercase()}_${it.tmdbId}" }.toSet()
        val tmdbKey = effectiveTmdbKey()

        val resolvedImdb = if (raw.fromImdb.isNotEmpty() && tmdbKey.isNotBlank()) {
            coroutineScope {
                raw.fromImdb.map { rec ->
                    async {
                        val queryStr = rec.originalTitle?.takeIf { it.isNotBlank() } ?: rec.title
                        val matches = runCatching {
                            val typed = tmdbApi.searchTyped(queryStr, rec.mediaType, rec.year, tmdbKey)
                            typed.ifEmpty { tmdbApi.searchMulti(queryStr, tmdbKey, yearHint = rec.year) }
                        }.getOrDefault(emptyList()).ifEmpty {
                            runCatching { tmdbApi.searchMulti(rec.title, tmdbKey, yearHint = rec.year) }
                                .getOrDefault(emptyList())
                        }
                        val best = matches.firstOrNull {
                            it.mediaType.equals(rec.mediaType, ignoreCase = true) && (rec.year == null || it.year == rec.year)
                        } ?: matches.firstOrNull { rec.year != null && it.year == rec.year }
                            ?: matches.firstOrNull()
                        if (best != null &&
                            !libCompositeIds.contains(best.compositeId) &&
                            !libTmdbTyped.contains(best.compositeId.lowercase())
                        ) {
                            ResolvedExternalRecommendation(item = rec, tmdb = best)
                        } else {
                            null
                        }
                    }
                }.awaitAll().filterNotNull().distinctBy { it.tmdb.compositeId }
            }
        } else {
            emptyList()
        }

        UnifiedRecommendationsResolved(
            fromLibrary = raw.fromLibrary,
            fromImdb = resolvedImdb
        )
    }

    /**
     * Search by Plot / Scene Description («✨ Знайти за сюжетом»):
     * Identifies top 1–3 titles via Gemini and resolves them in parallel against local library & TMDB.
     */
    suspend fun searchByPlotWithGemini(
        plotQuery: String,
        films: List<FilmEntity>
    ): Result<List<ResolvedPlotMatch>> = runCatching {
        val matches = geminiApi.searchByPlotDescription(
            plotDescription = plotQuery,
            apiKey = effectiveGeminiKey()
        ).getOrThrow()
        if (matches.isEmpty()) return@runCatching emptyList()

        val personalById = films.filter { it.isPersonal }.associateBy { it.id }
        val tmdbKey = effectiveTmdbKey()

        coroutineScope {
            matches.map { match ->
                async {
                    val primaryQ = match.originalTitle?.takeIf { it.isNotBlank() } ?: match.title
                    val tmdbHits = if (tmdbKey.isNotBlank()) {
                        runCatching {
                            val typed = tmdbApi.searchTyped(primaryQ, match.mediaType, match.year, tmdbKey)
                            typed.ifEmpty { tmdbApi.searchMulti(primaryQ, tmdbKey, yearHint = match.year) }
                        }.getOrDefault(emptyList()).ifEmpty {
                            runCatching { tmdbApi.searchMulti(match.title, tmdbKey, yearHint = match.year) }
                                .getOrDefault(emptyList())
                        }
                    } else emptyList()

                    val bestTmdb = tmdbHits.firstOrNull {
                        it.mediaType.equals(match.mediaType, ignoreCase = true) && (match.year == null || it.year == match.year)
                    } ?: tmdbHits.firstOrNull { match.year != null && it.year == match.year }
                        ?: tmdbHits.firstOrNull()

                    val savedFilm = bestTmdb?.let { personalById[it.compositeId] }
                        ?: personalById.values.firstOrNull { f ->
                            f.titleUk.equals(match.title, ignoreCase = true) ||
                                (match.originalTitle != null && f.originalTitle.equals(match.originalTitle, ignoreCase = true))
                        }

                    ResolvedPlotMatch(
                        match = match,
                        libraryFilmId = savedFilm?.id,
                        tmdbResult = bestTmdb
                    )
                }
            }.awaitAll().distinctBy { it.stableKey }
        }
    }

    /**
     * Generates and persists 2–3 short Ukrainian Vibe Tags for a saved film across any configured AI provider.
     * Supports explicit user-triggered refresh when [forceRefresh] is true.
     */
    suspend fun ensureVibeTagsForFilm(
        film: FilmEntity,
        forceRefresh: Boolean = false
    ): Result<List<String>> = runOnAppScope {
        if (!film.isPersonal) return@runOnAppScope Result.success(film.vibeTags)
        if (!forceRefresh && film.vibeTags.isNotEmpty()) return@runOnAppScope Result.success(film.vibeTags)
        if (!hasAnyAiConfigured()) {
            return@runOnAppScope Result.failure(
                IllegalStateException("ШІ-провайдер не налаштовано")
            )
        }
        if (vibeTagsInFlight.putIfAbsent(film.id, true) != null) {
            val latest = filmDao.getById(film.id) ?: return@runOnAppScope Result.success(emptyList())
            return@runOnAppScope Result.success(latest.vibeTags)
        }
        try {
            val latest = filmDao.getById(film.id) ?: return@runOnAppScope Result.success(emptyList())
            if (!forceRefresh && latest.vibeTags.isNotEmpty()) {
                return@runOnAppScope Result.success(latest.vibeTags)
            }
            val res = geminiApi.generateVibeTags(latest, effectiveGeminiKey())
            val generated = res.getOrElse { err ->
                AppLogger.error(
                    LogSource.GEMINI,
                    "ensureVibeTagsForFilm failed for filmId=${film.id} title='${film.titleUk}' (${err::class.java.simpleName}): ${err.message}",
                    err
                )
                return@runOnAppScope Result.failure(err)
            }
            if (generated.isNotEmpty()) {
                val updated = latest.copy(
                    vibeTags = generated,
                    updatedAt = System.currentTimeMillis()
                )
                syncMergeMutex.withLock {
                    personalFilmsCache = personalFilmsCache + (updated.id to updated)
                }
                filmDao.upsert(updated)
                runCatching {
                    syncFilmToCloudDestinations(updated)
                }.onFailure { syncErr ->
                    AppLogger.error(
                        LogSource.FIREBASE,
                        "Failed to sync generated vibeTags to Firestore for filmId=${updated.id}: ${syncErr.message}",
                        syncErr
                    )
                }
            } else {
                AppLogger.warn(
                    LogSource.GEMINI,
                    "ensureVibeTagsForFilm received empty vibeTags list for filmId=${film.id} title='${film.titleUk}'"
                )
            }
            Result.success(generated)
        } finally {
            vibeTagsInFlight.remove(film.id)
        }
    }

    /**
     * Finds regular-season themed/holiday episodes for a TV series via the active AI provider chain,
     * merges/replaces them while preserving existing watched marks, and persists inside `users/{uid}/films/{id}`.
     */
    suspend fun findAndSaveThemedEpisodes(
        film: FilmEntity,
        themeQuery: String,
        append: Boolean = true
    ): Result<List<ua.kinoteka.app.data.model.ThemedEpisodeItem>> = runOnAppScope {
        if (!hasAnyAiConfigured()) {
            return@runOnAppScope Result.failure(
                IllegalStateException("ШІ-провайдер не налаштовано. Адміністратор може додати ключ у Налаштуваннях → Джерела.")
            )
        }
        val res = geminiApi.findThemedSeriesEpisodes(
            film = film,
            themeQuery = themeQuery,
            apiKey = effectiveGeminiKey()
        )
        val discovered = res.getOrElse { err ->
            return@runOnAppScope Result.failure(err)
        }
        val latest = filmDao.getById(film.id) ?: film
        val existingList = ua.kinoteka.app.data.model.ThemedEpisodeSerializer.fromJson(latest.themedEpisodesJson)
        val existingWatchedKeys = existingList.filter { it.isWatched }.map { it.stableKey }.toSet()

        val mergedList = if (append && existingList.isNotEmpty()) {
            val byKey = linkedMapOf<String, ua.kinoteka.app.data.model.ThemedEpisodeItem>()
            existingList.forEach { byKey[it.stableKey] = it }
            discovered.forEach { ep ->
                val prev = byKey[ep.stableKey]
                byKey[ep.stableKey] = ep.copy(isWatched = prev?.isWatched ?: existingWatchedKeys.contains(ep.stableKey))
            }
            byKey.values.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
        } else {
            discovered.map { ep ->
                ep.copy(isWatched = existingWatchedKeys.contains(ep.stableKey))
            }
        }

        if (latest.isPersonal && mergedList.isNotEmpty()) {
            val updated = latest.copy(
                themedEpisodesJson = ua.kinoteka.app.data.model.ThemedEpisodeSerializer.toJson(mergedList),
                updatedAt = System.currentTimeMillis()
            )
            syncMergeMutex.withLock {
                personalFilmsCache = personalFilmsCache + (updated.id to updated)
            }
            filmDao.upsert(updated)
            syncFilmToCloudDestinations(updated)
        }
        Result.success(mergedList)
    }

    /**
     * Toggles the watched flag on a single themed episode inside a TV series and syncs to Firestore.
     */
    suspend fun toggleThemedEpisodeWatched(
        filmId: String,
        episodeStableKey: String
    ): List<ua.kinoteka.app.data.model.ThemedEpisodeItem> = runOnAppScope {
        val latest = filmDao.getById(filmId) ?: return@runOnAppScope emptyList()
        val current = ua.kinoteka.app.data.model.ThemedEpisodeSerializer.fromJson(latest.themedEpisodesJson)
        if (current.isEmpty()) return@runOnAppScope emptyList()
        val toggled = current.map { ep ->
            if (ep.stableKey == episodeStableKey) ep.copy(isWatched = !ep.isWatched) else ep
        }
        val updated = latest.copy(
            themedEpisodesJson = ua.kinoteka.app.data.model.ThemedEpisodeSerializer.toJson(toggled),
            updatedAt = System.currentTimeMillis()
        )
        syncMergeMutex.withLock {
            if (updated.isPersonal) {
                personalFilmsCache = personalFilmsCache + (updated.id to updated)
            }
        }
        filmDao.upsert(updated)
        if (updated.isPersonal) {
            syncFilmToCloudDestinations(updated)
        }
        toggled
    }

    /**
     * Cached Personalized Taste Evaluation («✨ Чи підійде мені?») — requires >= 15 watched items.
     */
    suspend fun evaluateTasteForFilm(
        film: FilmEntity,
        watchedFilms: List<FilmEntity>,
        favoriteFilms: List<FilmEntity>
    ): Result<TasteEvaluationResult> {
        if (watchedFilms.size < 15) {
            return Result.failure(IllegalStateException("Потрібно щонайменше 15 переглянутих стрічок для аналізу"))
        }
        tasteEvalCache[film.id]?.let { return Result.success(it) }
        val res = geminiApi.evaluateTasteMatch(
            film = film,
            watchedFilms = watchedFilms,
            favoriteFilms = favoriteFilms,
            apiKey = effectiveGeminiKey()
        )
        res.onSuccess { evaluation -> tasteEvalCache[film.id] = evaluation }
        return res
    }

    private fun scoreExtractedMatch(
        candidate: TmdbSearchResult,
        item: GeminiExtractionResult
    ): Double {
        var score = 0.0
        val normOrigTarget = item.originalTitle
            ?.let { SearchQueryParser.normalize(TitleLocalizationHelper.stripDiacritics(it)) }
            ?.takeIf { it.isNotBlank() }
        val normUkTarget = SearchQueryParser.normalize(TitleLocalizationHelper.stripDiacritics(item.title))
            .takeIf { it.isNotBlank() }
        val normAltTarget = item.altTitle
            ?.let { SearchQueryParser.normalize(TitleLocalizationHelper.stripDiacritics(it)) }
            ?.takeIf { it.isNotBlank() }

        val candOrig = SearchQueryParser.normalize(TitleLocalizationHelper.stripDiacritics(candidate.originalTitle))
        val candEn = SearchQueryParser.normalize(TitleLocalizationHelper.stripDiacritics(candidate.englishTitle))
        val candUk = SearchQueryParser.normalize(TitleLocalizationHelper.stripDiacritics(candidate.title))
        val allCandTitles = listOf(candOrig, candEn, candUk).filter { it.isNotBlank() }

        // Huge exact-match boost on originalTitle / English title (so "Trinity" beats noisy "Триніті" hits)
        if (normOrigTarget != null) {
            when {
                candOrig == normOrigTarget || candEn == normOrigTarget -> score += 12_000.0
                candUk == normOrigTarget -> score += 8_000.0
                candOrig.startsWith("$normOrigTarget ") || candEn.startsWith("$normOrigTarget ") -> score += 3_500.0
                allCandTitles.any { it.contains(normOrigTarget) } -> score += 1_200.0
            }
        }
        if (normUkTarget != null) {
            when {
                allCandTitles.any { it == normUkTarget } -> score += 9_000.0
                allCandTitles.any { it.startsWith("$normUkTarget ") } -> score += 2_500.0
                allCandTitles.any { it.contains(normUkTarget) } -> score += 900.0
            }
        }
        if (normAltTarget != null) {
            if (allCandTitles.any { it == normAltTarget }) score += 6_000.0
        }

        if (item.year != null && candidate.year == item.year) {
            score += 5_000.0
        } else if (item.year != null && candidate.year != null && kotlin.math.abs(candidate.year - item.year) <= 1) {
            score += 1_500.0
        }
        if (item.type != null && candidate.mediaType.equals(item.type, ignoreCase = true)) {
            score += 800.0
        }
        score += kotlin.math.ln(1.0 + candidate.popularity.coerceAtLeast(0.0)) * 75.0
        score += kotlin.math.ln(1.0 + candidate.voteCount.coerceAtLeast(0).toDouble()) * 35.0
        if (candidate.posterPath != null) score += 25.0
        return score
    }

    private suspend fun queryTmdbSingleCandidate(
        query: String,
        mediaType: String?,
        year: Int?,
        tmdbKey: String
    ): List<TmdbSearchResult> {
        val clean = query.trim()
        if (clean.isBlank()) return emptyList()
        return runCatching {
            if (mediaType != null) {
                val typed = tmdbApi.searchTyped(clean, mediaType, year, tmdbKey)
                typed.ifEmpty { tmdbApi.searchMulti(clean, tmdbKey, yearHint = year) }
            } else {
                tmdbApi.searchMulti(clean, tmdbKey, yearHint = year)
            }
        }.getOrDefault(emptyList())
    }

    private val shareLookupCache = ShareLookupCache<Pair<GeminiExtractionResult, List<TmdbSearchResult>>>(ttlMs = 4_500L)

    /**
     * Cascading TMDB/IMDb lookup:
     * 1. (title, year) + non-null originalTitle (year is treated as a soft hint).
     * 2. Fallback WITHOUT year using Ukrainian title / originalTitle / altTitle + multi search.
     */
    private suspend fun searchTmdbWithCascadingFallback(
        item: GeminiExtractionResult,
        tmdbKey: String
    ): List<TmdbSearchResult> {
        val combinedWithYear = coroutineScope {
            val primaryDef = async {
                queryTmdbSingleCandidate(item.title, item.type, item.year, tmdbKey)
            }
            val origDef = item.originalTitle
                ?.takeIf { it.isNotBlank() && !it.equals(item.title, ignoreCase = true) }
                ?.let { orig ->
                    async { queryTmdbSingleCandidate(orig, item.type, item.year, tmdbKey) }
                }
            val origHits = origDef?.await().orEmpty()
            val ukHits = primaryDef.await()
            (origHits + ukHits).distinctBy { it.compositeId }
        }

        val resolved = if (combinedWithYear.isNotEmpty()) {
            combinedWithYear
        } else {
            // Stage 2: Fallback without year (soft hint) using Ukrainian title + multi search
            var found: List<TmdbSearchResult> = emptyList()
            if (item.year != null) {
                val yearlessUk = runCatching {
                    tmdbApi.searchMulti(item.title.trim(), tmdbKey, yearHint = null)
                }.getOrDefault(emptyList())
                val yearlessOrig = item.originalTitle
                    ?.takeIf { it.isNotBlank() && !it.equals(item.title, ignoreCase = true) }
                    ?.let { orig ->
                        runCatching { tmdbApi.searchMulti(orig.trim(), tmdbKey, yearHint = null) }
                            .getOrDefault(emptyList())
                    }.orEmpty()
                val yearlessCombined = (yearlessOrig + yearlessUk).distinctBy { it.compositeId }
                if (yearlessCombined.isNotEmpty()) {
                    AppLogger.info(LogSource.TMDB, "Каскадний fallback без року (multi): \"${item.title}\"")
                    found = yearlessCombined
                }
            }
            if (found.isEmpty()) {
                val fallbackQueries = TitleLocalizationHelper.buildFallbackQueries(
                    title = item.title,
                    originalTitle = item.originalTitle,
                    altTitle = item.altTitle
                )
                for (fallbackQuery in fallbackQueries) {
                    AppLogger.info(LogSource.TMDB, "Каскадний fallback-пошук: \"$fallbackQuery\"")
                    val hits = queryTmdbSingleCandidate(fallbackQuery, item.type, null, tmdbKey)
                    if (hits.isNotEmpty()) {
                        found = hits
                        break
                    }
                }
            }
            found
        }

        // Preserve TMDB's authoritative release year — never overwrite card year with Gemini hint.
        val ranked = resolved.sortedByDescending { scoreExtractedMatch(it, item) }
        return normalizeSearchResultsTitles(ranked)
    }

    suspend fun searchSharedWithoutYear(query: String): Result<List<TmdbSearchResult>> =
        runCatching {
            val clean = query.trim()
            require(clean.isNotBlank()) { "Порожній запит пошуку" }
            val tmdbKey = effectiveTmdbKey()
            val hits = tmdbApi.searchMulti(clean, tmdbKey, yearHint = null)
            normalizeSearchResultsTitles(hits.take(10))
        }

    suspend fun analyzeSharedScreenshot(
        rawBytes: ByteArray?,
        imageUri: Uri?,
        readFailureReason: String? = null
    ): Result<Pair<GeminiExtractionResult, List<TmdbSearchResult>>> =
        runCatching {
            val cacheKey = ShareLookupCache.buildImageKey(rawBytes, imageUri?.toString())
            if (cacheKey != null) {
                shareLookupCache.get(cacheKey)?.let { cached ->
                    AppLogger.info(LogSource.GEMINI, "Використано кеш розпізнавання share-зображення ($cacheKey)")
                    return@runCatching cached
                }
            }
            val geminiKey = effectiveGeminiKey()
            val tmdbKey = effectiveTmdbKey()
            val extracted = geminiApi.extractMovieFromImage(
                rawBytes = rawBytes,
                imageUri = imageUri,
                apiKey = geminiKey,
                readFailureReason = readFailureReason
            ).getOrThrow()

            val combined = searchTmdbWithCascadingFallback(extracted, tmdbKey)
            val result = extracted to combined.take(5)
            if (cacheKey != null) {
                shareLookupCache.put(cacheKey, result)
            }
            result
        }

    suspend fun analyzeSharedText(
        sharedText: String
    ): Result<Pair<List<GeminiExtractionResult>, List<TmdbSearchResult>>> =
        runCatching {
            val geminiKey = effectiveGeminiKey()
            val tmdbKey = effectiveTmdbKey()
            val trimmed = sharedText.trim()
            require(trimmed.isNotBlank()) { "Порожній текст" }

            // 1. Direct IMDb URL shortcut (0 Gemini tokens)
            val imdbMatch = Regex("imdb\\.com/title/(tt\\d{6,10})", RegexOption.IGNORE_CASE).find(trimmed)
            val imdbId = imdbMatch?.let { ImdbKeyNormalizer.fromUrl(it.groupValues[1]) }
            if (imdbId != null) {
                val found = tmdbApi.findByImdbId(imdbId, tmdbKey)
                if (found != null) {
                    val normalized = normalizeSearchResultsTitles(listOf(found))
                    val first = normalized.first()
                    val ext = GeminiExtractionResult(
                        title = first.title,
                        originalTitle = first.originalTitle,
                        year = first.year,
                        type = first.mediaType
                    )
                    return@runCatching listOf(ext) to normalized
                }
            }

            // 2. Direct TMDB URL shortcut (0 Gemini tokens)
            val tmdbUrlMatch = Regex("themoviedb\\.org/(movie|tv)/(\\d+)", RegexOption.IGNORE_CASE).find(trimmed)
            if (tmdbUrlMatch != null) {
                val mediaType = tmdbUrlMatch.groupValues[1].lowercase()
                val tmdbId = tmdbUrlMatch.groupValues[2].toIntOrNull()
                if (tmdbId != null) {
                    val details = runCatching { tmdbApi.fetchDetails(tmdbId, mediaType, tmdbKey) }.getOrNull()
                    if (details != null) {
                        val (cleanTitleUk, _) = resolveCleanUkrainianTitle(details)
                        val asSearch = TmdbSearchResult(
                            tmdbId = details.tmdbId,
                            mediaType = details.mediaType,
                            title = cleanTitleUk,
                            originalTitle = details.originalTitle,
                            overview = details.overviewUk,
                            posterPath = details.posterUrl?.substringAfter("/w500")?.takeIf { it.startsWith("/") },
                            year = details.year,
                            voteAverage = details.tmdbRating,
                            genreIds = details.genreIds
                        )
                        val ext = GeminiExtractionResult(
                            title = cleanTitleUk,
                            originalTitle = details.originalTitle,
                            year = details.year,
                            type = details.mediaType
                        )
                        return@runCatching listOf(ext) to listOf(asSearch)
                    }
                }
            }

            val urlRegex = Regex("https?://[^\\s<>\"')\\]]+", RegexOption.IGNORE_CASE)
            val urls = urlRegex.findAll(trimmed).map { it.value }.toList()
            val nonUrlText = urlRegex.replace(trimmed, "").replace(Regex("\\s+"), " ").trim()
            val isPrimarilyUrl = urls.isNotEmpty() && nonUrlText.length < 30

            val textForGemini = if (isPrimarilyUrl) {
                val targetUrl = urls.first()
                val meta = geminiApi.fetchUrlMetadata(targetUrl)
                val urlSlugHint = runCatching {
                    val pathSeg = Uri.parse(targetUrl).lastPathSegment.orEmpty()
                        .replace(Regex("\\.html?$", RegexOption.IGNORE_CASE), "")
                        .replace(Regex("^\\d+-"), "")
                        .replace('-', ' ')
                        .replace('_', ' ')
                        .trim()
                    pathSeg.takeIf { it.length >= 3 && it.any { ch -> ch.isLetter() } }
                }.getOrNull()

                if (meta.blockedByLoginWall || meta.combinedText.isBlank()) {
                    val fallbackParts = listOfNotNull(
                        nonUrlText.takeIf { it.length >= 3 },
                        urlSlugHint
                    )
                    if (fallbackParts.isNotEmpty()) {
                        fallbackParts.joinToString("\n")
                    } else {
                        throw IllegalStateException(
                            "Не вдалося прочитати пост за посиланням — поділись текстом або скриншотом"
                        )
                    }
                } else {
                    buildString {
                        if (nonUrlText.isNotBlank()) append(nonUrlText).append("\n")
                        append(meta.combinedText)
                        if (!urlSlugHint.isNullOrBlank()) {
                            append("\nURL slug: ").append(urlSlugHint)
                        }
                    }
                }
            } else {
                trimmed
            }

            val extractedList = geminiApi.extractMoviesFromText(textForGemini, geminiKey).getOrThrow()
            if (extractedList.isEmpty()) {
                val msg = if (isPrimarilyUrl) {
                    "Не вдалося прочитати пост за посиланням — поділись текстом або скриншотом"
                } else {
                    "У тексті не знайдено назв фільмів або серіалів"
                }
                throw IllegalStateException(msg)
            }

            val resolved = mutableListOf<TmdbSearchResult>()
            val seenIds = mutableSetOf<String>()
            val singleTitleMode = extractedList.size == 1

            extractedList.take(25).forEachIndexed { idx, item ->
                val matches = searchTmdbWithCascadingFallback(item, tmdbKey)

                if (singleTitleMode) {
                    matches.take(5).forEach { m ->
                        if (seenIds.add(m.compositeId)) resolved.add(m)
                    }
                } else {
                    val best = matches.firstOrNull()
                    if (best != null && seenIds.add(best.compositeId)) {
                        resolved.add(best)
                    }
                    if (idx < extractedList.lastIndex) delay(80L)
                }
            }

            extractedList to resolved
        }

    suspend fun bulkImport(
            items: List<BulkImportItem>,
            extraTargetList: String? = null,
            onProgress: (BulkImportProgress) -> Unit,
            preferredCountryIso: String? = null,
            sourceLabel: String = "Масовий імпорт",
            invalidRows: List<BulkImportRowDiagnostic> = emptyList()
        ): BulkImportSummary {
            val tmdbKey = effectiveTmdbKey()
            val omdbKey = effectiveOmdbKey()
            require(tmdbKey.isNotBlank()) {
                "API-ключ пошуку не задано. Вкажіть його у Налаштуваннях -> API-ключі."
            }

            val settings = BulkImportImportSettings(preferredCountryIso = preferredCountryIso)
            val plan = prepareBulkImport(items, settings)
            val resolver = BulkImportResolver(
                lookup = TmdbBulkImportLookup(tmdbApi),
                cache = BulkImportLookupCache(),
                apiKey = tmdbKey,
                settings = settings
            )

            val existingFilms = filmDao.getAllFilmsOnce().filter { it.isPersonal }
            val existingById = existingFilms.associateBy { it.id }.toMutableMap()
            val existingByCanonical = existingFilms.groupBy { canonicalKeyForFilm(it) }
                .mapValues { it.value.first() }
                .toMutableMap()

            val createdKeys = mutableListOf<String>()
            val createdSnapshots = linkedMapOf<String, Long>()
            val attachedExistingKeys = linkedSetOf<String>()
            val allTargetLists = linkedSetOf<String>()
            // Pre-write idempotency set: canonical keys written in this session batch
            // (protects concurrent/retry writes from duplicate Room/Firestore inserts).
            val sessionWrittenKeys = linkedSetOf<String>()

            val outcomes = mutableListOf<BulkImportRowDiagnostic>()
            val warnings = mutableListOf<BulkImportRowDiagnostic>()
            var imported = 0
            var skipped = 0
            var notFound = 0
            val cloudWriteJobs = mutableListOf<kotlinx.coroutines.Job>()

            fun label(item: BulkImportItem): String =
                if (item.year != null) "${item.query} (${item.year})" else item.query

            fun record(diagnostic: BulkImportRowDiagnostic, warning: Boolean = false) {
                if (warning) warnings.add(diagnostic) else outcomes.add(diagnostic)
                when (diagnostic.status) {
                    BulkImportStatus.IMPORTED -> imported++
                    BulkImportStatus.ALREADY_EXISTS -> skipped++
                    BulkImportStatus.NOT_FOUND -> notFound++
                    else -> {}
                }
            }

            suspend fun ensureLists(lists: List<String>) {
                lists.distinct().forEach { ensureCustomListExists(it) }
            }

            suspend fun bindLists(existing: FilmEntity, lists: List<String>) {
                if (lists.isEmpty()) return
                val merged = mergeCustomLists(existing.customLists, lists)
                if (merged != existing.customLists) {
                    updateFilmLists(existing, merged)
                    if (existing.id !in createdKeys) {
                        attachedExistingKeys.add(existing.id)
                    }
                }
            }

            suspend fun buildSeriesEntity(series: ResolvedBulkImportTarget, now: Long): FilmEntity {
                val seriesKey = canonicalSeriesKey(series.imdbId, series.tmdbId)
                return FilmEntity(
                    id = series.canonicalKey,
                    tmdbId = series.tmdbId,
                    mediaType = "tv",
                    category = MediaCategory.resolve("tv", series.details.genreIds).key,
                    titleUk = series.details.titleUk,
                    originalTitle = series.details.originalTitle,
                    overview = series.details.overviewUk,
                    overviewEn = series.details.overviewEn,
                    posterUrl = series.details.posterUrl,
                    year = series.details.year,
                    imdbId = series.details.imdbId,
                    imdbRating = null,
                    tmdbRating = series.details.tmdbRating,
                    genres = series.details.genres,
                    genreIds = series.details.genreIds,
                    countries = series.details.countries,
                    runtimeMinutes = series.details.runtimeMinutes,
                    seasonsCount = series.details.seasonsCount,
                    trailerKey = series.details.trailerKey,
                    isWatched = false,
                    isRewatch = false,
                    customLists = emptyList(),
                    addedBy = effectiveAddedBy(),
                    addedByUid = firebaseManager.currentUid.orEmpty(),
                    addedAt = now,
                    updatedAt = now,
                    isPersonal = true,
                    collectionId = series.details.collectionId,
                    collectionName = series.details.collectionName,
                    theatricalReleaseDate = series.details.theatricalReleaseDate,
                    digitalReleaseDate = series.details.digitalReleaseDate,
                    director = series.details.director,
                    inWatchlist = false,
                    seasonNumber = 0,
                    episodeNumber = 0,
                    parentTmdbId = series.tmdbId,
                    parentImdbId = series.details.imdbId,
                    parentCanonicalKey = seriesKey,
                    seriesStackKey = seriesKey
                )
            }

suspend fun buildEpisodeEntity(
            target: ResolvedBulkImportTarget,
                item: BulkImportItem,
                combinedLists: List<String>,
                now: Long
            ): FilmEntity {
                val episode = target.episode
                    ?: error("Епізод ${target.canonicalKey} не має метаданих TMDB")
                val series = target
                val seriesKey = canonicalSeriesKey(target.imdbId, target.tmdbId)
                val parentTitle = series.details.titleUk
                val episodeTitle = buildString {
                    if (parentTitle.isNotBlank() && !episode.name.startsWith(parentTitle, ignoreCase = true)) {
                        append(parentTitle).append(": ")
                    }
                    append(episode.name)
                }
                return FilmEntity(
                    id = target.canonicalKey,
                    tmdbId = series.tmdbId,
                    mediaType = "tv",
                    category = MediaCategory.resolve("tv", series.details.genreIds).key,
                    titleUk = episodeTitle,
                    originalTitle = episode.originalName.ifBlank { episode.name },
                    overview = episode.overview,
                    posterUrl = series.details.posterUrl,
                    year = episode.airDate?.take(4)?.toIntOrNull() ?: series.details.year,
                    imdbId = series.details.imdbId,
                    imdbRating = null,
                    tmdbRating = episode.voteAverage,
                    genres = series.details.genres,
                    genreIds = series.details.genreIds,
                    countries = series.details.countries,
                    runtimeMinutes = episode.runtimeMinutes ?: series.details.runtimeMinutes,
                    seasonsCount = series.details.seasonsCount,
                    trailerKey = series.details.trailerKey,
                    isWatched = item.status == "watched" || item.status == "rewatch",
                    isRewatch = item.status == "rewatch",
                    customLists = combinedLists,
                    addedBy = effectiveAddedBy(),
                    addedByUid = firebaseManager.currentUid.orEmpty(),
                    addedAt = now,
                    updatedAt = now,
                    isPersonal = true,
                    collectionId = series.details.collectionId,
                    collectionName = series.details.collectionName,
                    seasonNumber = target.seasonNumber ?: 0,
                    episodeNumber = target.episodeNumber ?: 0,
                    inWatchlist = false,
                    parentTmdbId = series.tmdbId,
                    parentImdbId = series.details.imdbId,
                    parentCanonicalKey = seriesKey,
                    episodeTitle = episode.name,
                    episodeAirYear = episode.airDate?.take(4)?.toIntOrNull(),
                    seriesStackKey = seriesKey
                )
            }

suspend fun buildFilmEntity(
            target: ResolvedBulkImportTarget,
                item: BulkImportItem,
                combinedLists: List<String>,
                now: Long,
                omdbKey: String
            ): FilmEntity = FilmEntity(
                id = if (target.mediaType == "tv") "tv_${target.tmdbId}" else "movie_${target.tmdbId}",
                tmdbId = target.tmdbId,
                mediaType = target.mediaType,
                category = MediaCategory.resolve(target.mediaType, target.details.genreIds).key,
                titleUk = target.details.titleUk,
                originalTitle = target.details.originalTitle,
                overview = target.details.overviewUk,
                overviewEn = target.details.overviewEn,
                posterUrl = target.details.posterUrl,
                year = target.details.year,
                imdbId = target.details.imdbId,
                imdbRating = omdbApi.fetchImdbRating(target.details.imdbId, omdbKey),
                tmdbRating = target.details.tmdbRating,
                genres = target.details.genres,
                genreIds = target.details.genreIds,
                countries = target.details.countries,
                runtimeMinutes = target.details.runtimeMinutes,
                seasonsCount = target.details.seasonsCount,
                trailerKey = target.details.trailerKey,
                isWatched = item.status == "watched" || item.status == "rewatch",
                isRewatch = item.status == "rewatch",
                customLists = combinedLists,
                addedBy = effectiveAddedBy(),
                addedByUid = firebaseManager.currentUid.orEmpty(),
                addedAt = now,
                updatedAt = now,
                isPersonal = true,
                collectionId = target.details.collectionId,
                collectionName = target.details.collectionName,
                theatricalReleaseDate = target.details.theatricalReleaseDate,
                digitalReleaseDate = target.details.digitalReleaseDate,
                director = target.details.director,
                inWatchlist = false
            )

            suspend fun ensureSeriesCard(series: ResolvedBulkImportTarget) {
                val seriesKey = canonicalSeriesKey(series.imdbId, series.tmdbId)
                val seriesExisting = existingByCanonical[seriesKey]
                    ?: existingById["tv_${series.tmdbId}"]
                if (seriesExisting != null) return
                if (!sessionWrittenKeys.add(seriesKey)) return
                val now = System.currentTimeMillis()
                val seriesEntity = buildSeriesEntity(series, now)
                filmDao.upsert(seriesEntity)
                val job = syncFilmToCloudDestinations(seriesEntity)
                cloudWriteJobs.add(job)
                existingById[seriesEntity.id] = seriesEntity
                existingByCanonical[seriesKey] = seriesEntity
                createdKeys.add(seriesEntity.id)
                createdSnapshots[seriesEntity.id] = seriesEntity.updatedAt
            }

            // Pre-resolve canonical TV / series groups ONCE before iterating items,
            // so multiple episode entries never trigger duplicate TMDB show searches per episode year.
            // Ambiguity / missing seasons / missing episodes are kept per row here.
            val preresolvedByProvisionalKey = mutableMapOf<String, BulkImportItemResolution>()
            groupImportItemsBySeries(plan).forEach { group ->
                runCatching {
                    resolver.resolveSeriesGroupDetailed(group).forEach { resolution ->
                        resolution.provisionalKey?.let { preresolvedByProvisionalKey[it] = resolution }
                    }
                }.onFailure { error ->
                    AppLogger.warn(
                        LogSource.TMDB,
                        "BulkImport: попереднє розв'язування групи провалено (${error.message ?: error::class.simpleName}); відкриваю по рядках"
                    )
                }
            }

            // Parse-level and plan-level rows (invalid schema, duplicates) get diagnostics too.
            invalidRows.forEach { row ->
                record(
                    row.copy(
                        status = BulkImportStatus.INVALID,
                        reasonCode = BulkImportReasonCode.INVALID_SCHEMA,
                        stage = BulkImportReasonCode.INVALID_SCHEMA.stage,
                        detail = row.detail.ifBlank { "Некорректна схема рядка" }
                    )
                )
            }
            plan.duplicates.forEach { prepared ->
                val item = prepared.item
                record(
                    BulkImportRowDiagnostic(
                        rowIndex = item.rowIndex,
                        status = BulkImportStatus.DUPLICATE_IN_FILE,
                        reasonCode = BulkImportReasonCode.DUPLICATE_IN_FILE,
                        query = item.query,
                        year = item.year,
                        country = item.country,
                        seasonNumber = item.season,
                        episodeNumber = item.episode,
                        episodeTitle = item.episodeTitle,
                        airDate = item.airDate,
                        stage = BulkImportReasonCode.DUPLICATE_IN_FILE.stage,
                        detail = "Рядок дублює provisionalKey=${prepared.provisionalKey}",
                        canonicalKey = prepared.provisionalKey,
                        item = item
                    )
                )
            }

plan.items.forEachIndexed { index, prepared ->
            val item = prepared.item.copy(rowIndex = prepared.item.rowIndex.takeIf { it >= 0 } ?: index)
            onProgress(
                    BulkImportProgress(
                        current = index + 1,
                        total = plan.items.size,
                        currentTitle = item.query,
                        importedCount = imported,
                        skippedCount = skipped,
                        notFoundCount = notFound
                    )
                )

                try {
                    val combinedLists = (item.lists + listOfNotNull(extraTargetList?.trim()?.takeIf { it.isNotEmpty() })).distinct()
                    allTargetLists.addAll(combinedLists)
                    ensureLists(combinedLists)

                    val resolution = preresolvedByProvisionalKey[prepared.provisionalKey]
                        ?: resolver.resolveTargetDetailed(item)
val target = resolution.target
                if (target == null) {
                    record(resolution.toDiagnostic(item))
                    return@forEachIndexed
                }

                    val existing = if (prepared.isEpisode) {
                        existingByCanonical[target.canonicalKey] ?: existingById[target.canonicalKey]
                    } else {
                        val parentCandidate = existingByCanonical[target.canonicalKey]
                            ?: existingById[if (target.mediaType == "tv") "tv_${target.tmdbId}" else "movie_${target.tmdbId}"]
                        // Isolate parent-series card checks from episode (tv_{id}_S{s}E{e}) and
                        // legacy tt... keys: only a real parent card (season 0, episode 0) counts.
                        parentCandidate?.takeIf { it.seasonNumber == 0 && it.episodeNumber == 0 }
                    }
                    val keyInBatch = sessionWrittenKeys.contains(target.canonicalKey)

                    if (existing != null) {
                        if (existing.id !in createdKeys) bindLists(existing, combinedLists)
                        record(
                            BulkImportRowDiagnostic(
                                rowIndex = item.rowIndex,
                                status = BulkImportStatus.ALREADY_EXISTS,
                                reasonCode = if (keyInBatch) BulkImportReasonCode.KEY_COLLISION_IN_BATCH else null,
                                query = item.query,
                                year = item.year,
                                country = item.country,
                                seasonNumber = item.season,
                                episodeNumber = item.episode ?: target.episodeNumber,
                                episodeTitle = item.episodeTitle ?: target.episode?.name,
                                airDate = item.airDate ?: target.episode?.airDate,
                                stage = "existing",
                                detail = if (keyInBatch) {
                                    "Ключ ${target.canonicalKey} уже записано в цій партії"
                                } else {
                                    "Фільм вже існує в бібліотеці: ${target.canonicalKey}"
                                },
                                resolvedTmdbId = target.tmdbId,
                                seriesTmdbId = if (prepared.isEpisode) target.tmdbId else null,
                                canonicalKey = target.canonicalKey,
                                item = item
                            )
                        )
                        return@forEachIndexed
                    }

                    if (keyInBatch) {
                        record(
                            BulkImportRowDiagnostic(
                                rowIndex = item.rowIndex,
                                status = BulkImportStatus.ALREADY_EXISTS,
                                reasonCode = BulkImportReasonCode.KEY_COLLISION_IN_BATCH,
                                query = item.query,
                                year = item.year,
                                country = item.country,
                                seasonNumber = item.season,
                                episodeNumber = item.episode ?: target.episodeNumber,
                                episodeTitle = item.episodeTitle ?: target.episode?.name,
                                airDate = item.airDate ?: target.episode?.airDate,
                                stage = BulkImportReasonCode.KEY_COLLISION_IN_BATCH.stage,
                                detail = "Ключ ${target.canonicalKey} вже записано в цій партії",
                                resolvedTmdbId = target.tmdbId,
                                seriesTmdbId = if (prepared.isEpisode) target.tmdbId else null,
                                canonicalKey = target.canonicalKey,
                                item = item
                            )
                        )
                        return@forEachIndexed
                    }

                    val now = System.currentTimeMillis()
                    var preparedEntity: FilmEntity? = null
                    val request = BulkImportWriteRequest(
                        rowIndex = item.rowIndex,
                        item = item,
                        target = target,
                        isEpisode = prepared.isEpisode,
                        ensureParentCard = {
                            if (prepared.isEpisode) ensureSeriesCard(target)
                        },
                        prepare = {
                            preparedEntity = if (prepared.isEpisode) {
                                buildEpisodeEntity(target, item, combinedLists, now)
                            } else {
                                buildFilmEntity(target, item, combinedLists, now, omdbKey)
                            }
                        },
                        writeRow = {
                            val entity = preparedEntity ?: error("Екземпляр запису не підготовлено")
                            filmDao.upsert(entity)
                            val job = syncFilmToCloudDestinations(entity)
                            cloudWriteJobs.add(job)
                            existingById[entity.id] = entity
                            existingByCanonical[target.canonicalKey] = entity
                            createdKeys.add(entity.id)
                            createdSnapshots[entity.id] = entity.updatedAt
                        }
                    )

                    val result = BulkImportWriteExecutor.write(request)
                    record(result.row)
                    result.parentFailure?.let { record(it, warning = true) }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val diagnostic = BulkImportRowDiagnostic(
                        rowIndex = item.rowIndex,
                        status = BulkImportStatus.FAILED,
                        reasonCode = if (isRateLimitedOrTimeout(e)) {
                            BulkImportReasonCode.RATE_LIMITED_OR_TIMEOUT
                        } else {
                            BulkImportReasonCode.ROOM_WRITE_FAILED
                        },
                        query = item.query,
                        year = item.year,
                        country = item.country,
                        seasonNumber = item.season,
                        episodeNumber = item.episode,
                        episodeTitle = item.episodeTitle,
                        airDate = item.airDate,
stage = "pipeline",
                            detail = (e.message ?: e::class.simpleName) ?: "unknown",
                            item = item
                    )
                    record(diagnostic)
                    AppLogger.error(
                        LogSource.TMDB,
                        "Помилка імпорту \"${item.query}\": ${diagnostic.toLogMessage()}"
                    )
                }

                if (index < plan.items.lastIndex) {
                    delay(175L)
                }
            }

            // Await all Room/Firestore batch writes before emitting summary and finalizing UI state.
            cloudWriteJobs.forEach { it.join() }

            val summary = buildBulkImportSummary(
                total = items.size + invalidRows.size,
                excludedItems = plan.excluded.map { label(it.item) },
                outcomes = outcomes,
                warnings = warnings
            )

            (outcomes.filter { it.status != BulkImportStatus.IMPORTED } + warnings)
                .forEach { it.logDiagnostic() }
            AppLogger.info(
                LogSource.TMDB,
                "BulkImport: summary total=${summary.total} imported=${summary.importedCount} " +
                    "skipped=${summary.skippedCount} notFound=${summary.notFoundItems.size} " +
                    "ambiguous=${summary.ambiguousCount} invalid=${summary.invalidCount} " +
                    "failed=${summary.failedCount} duplicates=${summary.duplicateItems.size} " +
                    "excluded=${summary.excludedCount} reasons=${summary.reasonCounts.filterValues { it > 0 }}"
            )

            if (createdKeys.isNotEmpty() || attachedExistingKeys.isNotEmpty()) {
                preferencesRepository.recordImportHistory(
                    ImportHistoryEntry(
                        id = UUID.randomUUID().toString(),
                        timestamp = System.currentTimeMillis(),
                        sourceLabel = sourceLabel,
                        itemCount = summary.importedCount,
                        createdKeys = createdKeys.distinct(),
                        targetLists = allTargetLists.toList(),
                        createdSnapshots = createdSnapshots,
                        attachedExistingKeys = attachedExistingKeys.toList()
                    )
                )
            }

            return summary
        }

    val importHistory: Flow<List<ImportHistoryEntry>> = preferencesRepository.importHistoryFlow

    suspend fun rollbackImportHistoryEntry(entryId: String): Result<Int> = runOnAppScope {
        runCatching {
            val entries = preferencesRepository.getImportHistoryOnce()
            val entry = entries.firstOrNull { it.id == entryId }
                ?: error("Запис історії імпорту не знайдено")
            val currentFilms = filmDao.getAllFilmsOnce().filter { it.isPersonal }
            val rollbackPlan = ImportHistoryRollbackPlanner.plan(entry, currentFilms)

            if (rollbackPlan.filmsToDelete.isNotEmpty()) {
                deleteFilms(rollbackPlan.filmsToDelete)
            }
            if (rollbackPlan.detachUpdates.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val updatedFilms = rollbackPlan.detachUpdates.map { (film, remainingLists) ->
                    film.copy(customLists = remainingLists, updatedAt = now)
                }
                updatedFilms.forEach { filmDao.upsert(it) }
                val sharedMap = sharedDocIdByNameMap()
                runCatching {
                    firebaseManager.pushFilmsBatch(updatedFilms, sharedMap)
                }
            }
            preferencesRepository.removeImportHistoryEntry(entryId)
            rollbackPlan.filmsToDelete.size + rollbackPlan.detachUpdates.size
        }
    }

    suspend fun adminAddPendingUser(email: String, displayName: String): Result<ua.kinoteka.app.data.model.AppUser> =
        runOnAppScope { firebaseManager.adminAddPendingUser(email, displayName) }

    suspend fun adminUpdateAllowedContacts(targetUid: String, allowedContacts: List<String>): Result<Unit> =
        runOnAppScope { firebaseManager.adminUpdateAllowedContacts(targetUid, allowedContacts) }

    suspend fun getAllFilmIdsSnapshot(): Set<String> = allFilmIds.first().toSet()
}
